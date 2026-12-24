package com.framepad.data.pve

import com.framepad.data.network.HttpClientFactory
import com.framepad.data.pc.SourceState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import kotlin.math.roundToInt

class PveClient(
  private val json: Json = Json { ignoreUnknownKeys = true; isLenient = true }
) {
  suspend fun fetchOnce(
    baseUrl: String,
    nodeConfig: String,
    token: String,
    trustSelfSigned: Boolean,
    previous: PveOverview? = null,
    previousUpdatedAt: Long? = null
  ): SourceState<PveOverview> = withContext(Dispatchers.IO) {
    val urls = baseUrl.split(',', '，', ';')
      .map { it.trim().trimEnd('/') }
      .filter { it.isNotEmpty() }
      .map { raw ->
        if (raw.startsWith("http://", true) || raw.startsWith("https://", true)) raw else "https://$raw"
      }

    if (urls.isEmpty() || token.isBlank()) {
      return@withContext SourceState.Unconfigured
    }

    val configuredNodes = nodeConfig.split(',', '，', ';')
      .map { it.trim() }
      .filter { it.isNotEmpty() && it != "*" }

    val client = HttpClientFactory.createClient(trustSelfSigned)
    val authHeader = normalizeAuthHeader(token)

    return@withContext try {
      val collectedNodes = mutableListOf<PveNodeOverview>()
      val seenNodes = mutableSetOf<String>()
      var lastError: Exception? = null

      for (cleanBase in urls) {
        try {
          val needDiscovery = configuredNodes.isEmpty() || urls.size > 1
          val clusterNodes = if (needDiscovery) {
            runCatching { discoverNodes(client, cleanBase, authHeader) }.getOrDefault(emptyList())
          } else emptyList()
          val targetNodes = when {
            configuredNodes.isEmpty() -> clusterNodes
            clusterNodes.isNotEmpty() -> configuredNodes.filter { it in clusterNodes }.ifEmpty { configuredNodes }
            else -> configuredNodes
          }

          for (node in targetNodes) {
            if (!seenNodes.add(node)) continue
            runCatching { fetchSingleNode(client, cleanBase, node, authHeader) }
              .onSuccess { collectedNodes.add(it) }
              .onFailure { ex ->
                if (ex is CancellationException) throw ex
                seenNodes.remove(node)
                if (lastError == null) lastError = ex as? Exception ?: Exception(ex.message)
              }
          }
        } catch (ce: CancellationException) {
          throw ce
        } catch (ex: Exception) {
          if (lastError == null) lastError = ex
        }
      }

      if (collectedNodes.isNotEmpty()) {
        SourceState.Online(PveOverview(collectedNodes), System.currentTimeMillis())
      } else {
        throw lastError ?: IllegalStateException("未发现可用 PVE 节点")
      }
    } catch (ce: CancellationException) {
      throw ce
    } catch (ex: Exception) {
      SourceState.Offline(
        reason = ex.message ?: "连接失败",
        lastData = previous,
        lastUpdatedAtMs = previousUpdatedAt
      )
    }
  }

  private fun discoverNodes(client: OkHttpClient, cleanBase: String, authHeader: String): List<String> {
    val list = getJson<PveResponse<List<PveClusterNodeDto>>>(client, "$cleanBase/api2/json/nodes", authHeader).data
    val online = list.filter { it.node.isNotBlank() && (it.status.isBlank() || it.status == "online") }.map { it.node }
    return online.ifEmpty { list.map { it.node }.filter { it.isNotBlank() } }
  }

  private fun fetchSingleNode(client: OkHttpClient, cleanBase: String, node: String, authHeader: String): PveNodeOverview {
    val status = getJson<PveResponse<PveNodeStatusDto>>(
      client, "$cleanBase/api2/json/nodes/$node/status", authHeader
    ).data
    val qemus = runCatching {
      getJson<PveResponse<List<PveGuestDto>>>(client, "$cleanBase/api2/json/nodes/$node/qemu", authHeader).data
    }.getOrDefault(emptyList())
    val lxcs = runCatching {
      getJson<PveResponse<List<PveGuestDto>>>(client, "$cleanBase/api2/json/nodes/$node/lxc", authHeader).data
    }.getOrDefault(emptyList())
    val storages = runCatching {
      getJson<PveResponse<List<PveStorageDto>>>(client, "$cleanBase/api2/json/nodes/$node/storage", authHeader).data
    }.getOrDefault(emptyList())

    val guests = (qemus.map { it.toGuest("VM") } + lxcs.map { it.toGuest("LXC") })
      .sortedWith(compareByDescending<PveGuestItem> { it.status == "running" }.thenBy { it.vmid })

    return PveNodeOverview(
      node = node,
      cpuPercent = round1(status.cpu * 100.0),
      load1m = status.loadavg.firstOrNull()?.toDoubleOrNull() ?: 0.0,
      memoryUsedGb = bytesToGb(status.memory.used),
      memoryTotalGb = bytesToGb(status.memory.total),
      uptimeSec = status.uptime,
      runningVms = qemus.count { it.status == "running" },
      totalVms = qemus.size,
      runningLxcs = lxcs.count { it.status == "running" },
      totalLxcs = lxcs.size,
      guests = guests,
      storages = storages.filter { it.total > 0 && it.active != 0 }.map {
        PveStorageItem(it.storage, it.type, bytesToGb(it.used), bytesToGb(it.total))
      }
    )
  }

  private inline fun <reified T> getJson(client: OkHttpClient, url: String, authHeader: String): T {
    val req = Request.Builder()
      .url(url)
      .header("Authorization", authHeader)
      .get()
      .build()
    client.newCall(req).execute().use { resp ->
      if (!resp.isSuccessful) {
        error("HTTP ${resp.code}")
      }
      val body = resp.body?.string() ?: error("空响应")
      return json.decodeFromString(body)
    }
  }

  private fun PveGuestDto.toGuest(type: String) = PveGuestItem(
    vmid = vmid,
    name = name.ifBlank { "$type-$vmid" },
    type = type,
    status = status,
    cpuPercent = round1(cpu * 100.0),
    memUsedGb = bytesToGb(mem),
    memMaxGb = bytesToGb(maxmem)
  )

  private fun normalizeAuthHeader(raw: String): String {
    val trimmed = raw.trim()
    return if (trimmed.startsWith("PVEAPIToken=", ignoreCase = true)) trimmed else "PVEAPIToken=$trimmed"
  }

  private fun bytesToGb(bytes: Long): Double = round1(bytes / (1024.0 * 1024.0 * 1024.0))
  private fun round1(v: Double): Double = (v * 10.0).roundToInt() / 10.0
}
