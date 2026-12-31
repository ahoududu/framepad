package com.framepad.data.settings

import com.framepad.data.network.HttpClientFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URI
import java.net.URLEncoder

@Serializable
data class ServerDeviceProfile(
  val id: String = "",
  val name: String = "",
  val room: String = "",
  val revision: Int = 0,
  val online: Boolean = false
)

@Serializable
data class ServerQueuedCommand(
  val command: String = "",
  val payload: Map<String, String> = emptyMap()
)

@Serializable
data class HeartbeatPayload(
  @SerialName("device_id") val deviceId: String,
  val name: String,
  val model: String,
  @SerialName("app_version") val appVersion: String,
  val ip: String,
  @SerialName("http_port") val httpPort: Int,
  @SerialName("battery_pct") val batteryPct: Int,
  val charging: Boolean,
  @SerialName("applied_revision") val appliedRevision: Int,
  @SerialName("current_photo") val currentPhoto: String
)

@Serializable
data class FamilyNoteDto(
  val id: String = "",
  val text: String = "",
  val author: String = "",
  @SerialName("target_device") val targetDevice: String = "",
  @SerialName("created_at") val createdAt: Double = 0.0,
  @SerialName("expires_at") val expiresAt: Double = 0.0
)

@Serializable
data class HeartbeatResponse(
  val ok: Boolean = false,
  @SerialName("device_id") val deviceId: String = "",
  @SerialName("server_revision") val serverRevision: Int = 0,
  @SerialName("config_update") val configUpdate: FramePadConfig? = null,
  val commands: List<ServerQueuedCommand> = emptyList(),
  val notes: List<FamilyNoteDto> = emptyList(),
  val error: String? = null
)

@Serializable
data class PullConfigResponse(
  val ok: Boolean = false,
  @SerialName("device_id") val deviceId: String = "",
  val name: String = "",
  val room: String = "",
  val revision: Int = 0,
  val config: FramePadConfig? = null,
  val error: String? = null
)

@Serializable
private data class ProfilesResponse(
  val ok: Boolean = false,
  val profiles: List<ServerDeviceProfile> = emptyList()
)

@Serializable
private data class UploadPayload(
  @SerialName("device_id") val deviceId: String,
  val name: String,
  val room: String,
  val config: FramePadConfig
)

@Serializable
private data class UploadResponse(
  val ok: Boolean = false,
  val device: ServerDeviceProfile? = null,
  val error: String? = null
)

class ServerSyncClient(
  private val json: Json = Json { ignoreUnknownKeys = true; isLenient = true; encodeDefaults = true },
  private val client: OkHttpClient = HttpClientFactory.shared
) {

  suspend fun fetchProfiles(serverUrl: String, syncToken: String): Result<List<ServerDeviceProfile>> =
    withContext(Dispatchers.IO) {
      val candidates = normalizeAdminCandidates(serverUrl)
      if (candidates.isEmpty()) return@withContext Result.failure(IllegalArgumentException("服务端地址为空"))
      var lastErr: Throwable? = null
      for (base in candidates) {
        val attempt = runCatching {
          val req = Request.Builder()
            .url("$base/api/device/profiles")
            .apply { if (syncToken.isNotBlank()) header("X-FramePad-Sync-Token", syncToken.trim()) }
            .get()
            .build()
          client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) error("HTTP ${resp.code}: ${body.take(120)}")
            val parsed = json.decodeFromString<ProfilesResponse>(body)
            if (!parsed.ok) error("服务端返回失败")
            parsed.profiles
          }
        }
        if (attempt.isSuccess) return@withContext attempt
        lastErr = attempt.exceptionOrNull()
      }
      Result.failure(lastErr ?: IllegalStateException("无法连接控制中心"))
    }

  suspend fun sendHeartbeat(
    serverUrl: String,
    syncToken: String,
    payload: HeartbeatPayload
  ): HeartbeatResponse? = withContext(Dispatchers.IO) {
    val bodyStr = json.encodeToString(payload)
    for (base in normalizeAdminCandidates(serverUrl)) {
      val res = postJson<HeartbeatResponse>("$base/api/device/heartbeat", bodyStr, syncToken)
      if (res != null && res.ok) return@withContext res
    }
    null
  }

  suspend fun pullDeviceConfig(
    serverUrl: String,
    syncToken: String,
    deviceId: String
  ): Result<PullConfigResponse> = withContext(Dispatchers.IO) {
    val candidates = normalizeAdminCandidates(serverUrl)
    if (candidates.isEmpty()) return@withContext Result.failure(IllegalArgumentException("服务端地址为空"))
    val encId = URLEncoder.encode(deviceId.trim(), "UTF-8")
    var lastErr: Throwable? = null
    for (base in candidates) {
      val attempt = runCatching {
        val req = Request.Builder()
          .url("$base/api/device/config?device_id=$encId")
          .apply { if (syncToken.isNotBlank()) header("X-FramePad-Sync-Token", syncToken.trim()) }
          .get()
          .build()
        client.newCall(req).execute().use { resp ->
          val body = resp.body?.string().orEmpty()
          if (!resp.isSuccessful) error("HTTP ${resp.code}: ${body.take(140)}")
          val parsed = json.decodeFromString<PullConfigResponse>(body)
          if (!parsed.ok || parsed.config == null) error(parsed.error ?: "服务端未找到该设备配置")
          parsed
        }
      }
      if (attempt.isSuccess) return@withContext attempt
      lastErr = attempt.exceptionOrNull()
    }
    Result.failure(lastErr ?: IllegalStateException("拉取配置失败"))
  }

  suspend fun uploadConfig(
    serverUrl: String,
    syncToken: String,
    deviceId: String,
    name: String,
    room: String,
    config: FramePadConfig
  ): Result<Int> = withContext(Dispatchers.IO) {
    val candidates = normalizeAdminCandidates(serverUrl)
    if (candidates.isEmpty()) return@withContext Result.failure(IllegalArgumentException("服务端地址为空"))
    val exportCfg = config.copy(
      photoHiddenUrlsJson = "[]",
      photoFavoritesJson = "[]",
      customEventsJson = "[]",
      applianceRulesJson = "[]",
      serverSyncEnabled = false,
      serverSyncUrl = "",
      serverDeviceId = "",
      serverSyncToken = "",
      configRevision = 0
    )
    val bodyStr = json.encodeToString(UploadPayload(deviceId.trim(), name.trim(), room.trim(), exportCfg))
    var lastErr: Throwable? = null
    for (base in candidates) {
      val attempt = runCatching {
        val req = Request.Builder()
          .url("$base/api/device/upload")
          .apply { if (syncToken.isNotBlank()) header("X-FramePad-Sync-Token", syncToken.trim()) }
          .post(bodyStr.toRequestBody("application/json; charset=utf-8".toMediaType()))
          .build()
        client.newCall(req).execute().use { resp ->
          val body = resp.body?.string().orEmpty()
          if (!resp.isSuccessful) error("HTTP ${resp.code}: ${body.take(140)}")
          val parsed = json.decodeFromString<UploadResponse>(body)
          if (!parsed.ok) error(parsed.error ?: "上传失败")
          parsed.device?.revision ?: 1
        }
      }
      if (attempt.isSuccess) return@withContext attempt
      lastErr = attempt.exceptionOrNull()
    }
    Result.failure(lastErr ?: IllegalStateException("上传配置失败"))
  }

  private inline fun <reified T> postJson(url: String, jsonBody: String, syncToken: String): T? {
    return runCatching {
      val req = Request.Builder()
        .url(url)
        .apply { if (syncToken.isNotBlank()) header("X-FramePad-Sync-Token", syncToken.trim()) }
        .post(jsonBody.toRequestBody("application/json; charset=utf-8".toMediaType()))
        .build()
      client.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return@use null
        val text = resp.body?.string().orEmpty()
        if (text.isBlank()) return@use null
        json.decodeFromString<T>(text)
      }
    }.getOrNull()
  }

  companion object {
    fun mergeSyncedConfig(
      local: FramePadConfig,
      remote: FramePadConfig,
      serverRevision: Int
    ): FramePadConfig = remote.copy(
      photoHiddenUrlsJson = remote.photoHiddenUrlsJson.takeIf { it.isNotBlank() && it != "[]" } ?: local.photoHiddenUrlsJson,
      photoFavoritesJson = remote.photoFavoritesJson.takeIf { it.isNotBlank() && it != "[]" } ?: local.photoFavoritesJson,
      customEventsJson = remote.customEventsJson.takeIf { it.isNotBlank() && it != "[]" } ?: local.customEventsJson,
      applianceRulesJson = remote.applianceRulesJson.takeIf { it.isNotBlank() && it != "[]" } ?: local.applianceRulesJson,
      powerTopologyJson = remote.powerTopologyJson.takeIf { it.isNotBlank() && it != "{}" } ?: local.powerTopologyJson,
      haosLearnedSchemaJson = remote.haosLearnedSchemaJson.takeIf { it.isNotBlank() && it != "{}" } ?: local.haosLearnedSchemaJson,
      serverSyncEnabled = local.serverSyncEnabled || remote.serverSyncEnabled,
      serverSyncUrl = local.serverSyncUrl.ifBlank { remote.serverSyncUrl },
      serverDeviceId = local.serverDeviceId.ifBlank { remote.serverDeviceId },
      serverSyncToken = local.serverSyncToken.ifBlank { remote.serverSyncToken },
      configRevision = serverRevision.coerceAtLeast(1)
    )

    fun normalizeAdminCandidates(rawUrl: String): List<String> {
      val trimmed = rawUrl.trim().trimEnd('/')
      if (trimmed.isEmpty()) return emptyList()
      val withScheme = if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
        trimmed
      } else {
        "http://$trimmed"
      }
      val out = linkedSetOf<String>()
      runCatching {
        val uri = URI(withScheme)
        val scheme = uri.scheme ?: "http"
        val host = uri.host ?: return@runCatching
        val port = uri.port
        val rawPath = (uri.rawPath ?: "").trimEnd('/')
        val authority = if (port > 0) "$host:$port" else host
        val originNoPort = "$scheme://$host"

        if (rawPath.isNotEmpty() && !rawPath.endsWith("/framepad-photos") && !rawPath.endsWith("/photos.txt")) {
          out.add("$scheme://$authority$rawPath")
        }
        if (port <= 0 || port == 80 || port == 443) {
          out.add("$scheme://$authority/framepad-admin")
          out.add("$originNoPort:61209/admin")
          out.add("$originNoPort:61211")
        } else if (port == 61209) {
          out.add("$scheme://$authority/admin")
          out.add("$originNoPort/framepad-admin")
          out.add("$originNoPort:61211")
        } else if (port == 61211) {
          out.add("$scheme://$authority")
        } else {
          out.add("$scheme://$authority/admin")
          out.add("$scheme://$authority/framepad-admin")
        }
      }
      if (out.isEmpty()) out.add(withScheme)
      return out.toList()
    }
  }

  suspend fun syncSharedRules(
    serverUrl: String,
    localApplianceRulesJson: String
  ): Result<Pair<String, Int>> = withContext(Dispatchers.IO) {
    val host = runCatching {
      val clean = if (serverUrl.startsWith("http://", true) || serverUrl.startsWith("https://", true)) serverUrl else "http://$serverUrl"
      URI(clean).host
    }.getOrNull().orEmpty()
    val cands = linkedSetOf<String>()
    if (host.isNotBlank()) cands.add("http://$host:61209")
    cands.add("http://10.1.1.31:61209")
    var lastErr: Throwable? = null
    for (base in cands) {
      val attempt = runCatching {
        val localArr = runCatching {
          json.parseToJsonElement(localApplianceRulesJson.ifBlank { "[]" }) as? kotlinx.serialization.json.JsonArray
        }.getOrNull() ?: kotlinx.serialization.json.JsonArray(emptyList())
        val payloadObj = kotlinx.serialization.json.buildJsonObject {
          put("android_rules", localArr)
        }
        val payload = payloadObj.toString()
        val req = Request.Builder()
          .url("$base/display/hub/rules/sync")
          .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
          .build()
        client.newCall(req).execute().use { resp ->
          val body = resp.body?.string().orEmpty()
          if (!resp.isSuccessful) error("HTTP ${resp.code}")
          val root = json.parseToJsonElement(body) as? kotlinx.serialization.json.JsonObject
            ?: error("返回格式无效")
          val remoteArr = root["android_rules"] as? kotlinx.serialization.json.JsonArray
            ?: kotlinx.serialization.json.JsonArray(emptyList())
          // Merge by id: keep ALL local rule fields intact, only append unseen remote rules
          val mergedMap = linkedMapOf<String, kotlinx.serialization.json.JsonElement>()
          localArr.forEach { el ->
            val id = (el as? kotlinx.serialization.json.JsonObject)?.get("id")?.let {
              (it as? kotlinx.serialization.json.JsonPrimitive)?.content
            }
            if (!id.isNullOrBlank()) mergedMap[id] = el
          }
          remoteArr.forEach { el ->
            val id = (el as? kotlinx.serialization.json.JsonObject)?.get("id")?.let {
              (it as? kotlinx.serialization.json.JsonPrimitive)?.content
            }
            if (!id.isNullOrBlank() && id !in mergedMap) mergedMap[id] = el
          }
          val merged = root["merged_from_android"]?.toString()?.toIntOrNull() ?: 0
          kotlinx.serialization.json.JsonArray(mergedMap.values.toList()).toString() to merged
        }
      }
      if (attempt.isSuccess) return@withContext attempt
      lastErr = attempt.exceptionOrNull()
    }
    Result.failure(lastErr ?: IllegalStateException("同步共享规则失败"))
  }
}
