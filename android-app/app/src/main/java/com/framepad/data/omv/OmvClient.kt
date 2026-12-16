package com.framepad.data.omv

import com.framepad.data.network.HttpClientFactory
import com.framepad.data.pc.SourceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import kotlin.math.roundToInt

class OmvClient(
  private val json: Json = Json { ignoreUnknownKeys = true; isLenient = true },
  private val client: OkHttpClient = HttpClientFactory.shared
) {
  suspend fun fetchOnce(
    glancesBaseUrl: String,
    workbenchUrl: String,
    previous: OmvOverview? = null,
    previousUpdatedAt: Long? = null
  ): SourceState<OmvOverview> = withContext(Dispatchers.IO) {
    val rawBase = glancesBaseUrl.trim().trimEnd('/')
    if (rawBase.isEmpty()) {
      return@withContext SourceState.Unconfigured
    }
    val cleanBase = if (rawBase.startsWith("http://", true) || rawBase.startsWith("https://", true)) {
      rawBase
    } else {
      "http://$rawBase"
    }

    return@withContext try {
      val quicklook = getJson<GlancesQuicklookDto>("$cleanBase/api/4/quicklook")
      val sensors = runCatching { getJson<List<GlancesSensorDto>>("$cleanBase/api/4/sensors") }
        .getOrDefault(emptyList())
        .filter { it.type.contains("temperature", ignoreCase = true) || it.value in 1.0..120.0 }
        .map { OmvSensorItem(it.label, round1(it.value), it.type) }

      val fsList = runCatching { getJson<List<GlancesFsDto>>("$cleanBase/api/4/fs") }
        .getOrDefault(emptyList())
        .filter { it.size > 0 && !it.mntPoint.startsWith("/boot") }
        .distinctBy { it.mntPoint }
        .map {
          OmvFsItem(
            mountPoint = it.mntPoint,
            usedTbOrGb = formatBytes(it.used),
            totalTbOrGb = formatBytes(it.size),
            percent = round1(it.percent)
          )
        }

      val nets = runCatching { getJson<List<GlancesNetworkDto>>("$cleanBase/api/4/network") }
        .getOrDefault(emptyList())
        .filter { it.interfaceName != "lo" && !it.interfaceName.startsWith("docker") && !it.interfaceName.startsWith("veth") }

      val rxMbps = round1(nets.sumOf { it.bytesRecvRatePerSec } * 8.0 / 1_000_000.0)
      val txMbps = round1(nets.sumOf { it.bytesSentRatePerSec } * 8.0 / 1_000_000.0)

      SourceState.Online(
        data = OmvOverview(
          cpuPercent = round1(quicklook.cpu),
          memPercent = round1(quicklook.mem),
          maxSensorTempC = sensors.maxOfOrNull { it.valueC },
          sensors = sensors,
          filesystems = fsList,
          rxMbps = rxMbps,
          txMbps = txMbps,
          probeReady = true,
          workbenchReachable = true
        ),
        updatedAtMs = System.currentTimeMillis()
      )
    } catch (ex: Exception) {
      val workbenchOk = checkHttpAlive(workbenchUrl)
      if (workbenchOk) {
        SourceState.Online(
          data = OmvOverview(
            cpuPercent = 0.0,
            memPercent = 0.0,
            maxSensorTempC = null,
            sensors = emptyList(),
            filesystems = emptyList(),
            rxMbps = 0.0,
            txMbps = 0.0,
            probeReady = false,
            workbenchReachable = true
          ),
          updatedAtMs = System.currentTimeMillis(),
          detailNote = "NAS 在线 · 待启 Glances :61208"
        )
      } else {
        SourceState.Offline(
          reason = ex.message ?: "连接失败",
          lastData = previous,
          lastUpdatedAtMs = previousUpdatedAt
        )
      }
    }
  }

  private fun checkHttpAlive(url: String): Boolean {
    val clean = url.trim().trimEnd('/')
    if (clean.isEmpty()) return false
    return runCatching {
      val req = Request.Builder().url(clean).head().build()
      client.newCall(req).execute().use { it.code in 200..499 }
    }.getOrDefault(false)
  }

  private inline fun <reified T> getJson(url: String): T {
    val req = Request.Builder().url(url).get().build()
    client.newCall(req).execute().use { resp ->
      if (!resp.isSuccessful) error("HTTP ${resp.code}")
      val body = resp.body?.string() ?: error("空响应")
      return json.decodeFromString(body)
    }
  }

  private fun formatBytes(bytes: Long): String {
    val tb = bytes / (1024.0 * 1024.0 * 1024.0 * 1024.0)
    if (tb >= 1.0) return "${round1(tb)}T"
    val gb = bytes / (1024.0 * 1024.0 * 1024.0)
    return "${round1(gb)}G"
  }

  private fun round1(v: Double): Double = (v * 10.0).roundToInt() / 10.0
}
