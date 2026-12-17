package com.framepad.data.haos

import com.framepad.data.network.HttpClientFactory
import com.framepad.data.pc.SourceState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt

data class HaosWatchConfig(
  val baseUrl: String,
  val token: String,
  val controlEntityIds: List<String>,
  val tempEntityId: String,
  val humidityEntityId: String,
  val occupancyEntityId: String,
  val chargerSwitchId: String
)

class HaosClient(
  private val json: Json = Json { ignoreUnknownKeys = true; isLenient = true }
) {
  private val _state = MutableStateFlow<SourceState<HaosOverview>>(SourceState.Unconfigured)
  val state: StateFlow<SourceState<HaosOverview>> = _state.asStateFlow()

  private val stateMap = ConcurrentHashMap<String, HaosStateDto>()
  private val cmdId = AtomicInteger(10)
  private var activeSocket: WebSocket? = null
  private var loopJob: Job? = null
  private var currentConfig: HaosWatchConfig? = null

  fun start(scope: CoroutineScope, config: HaosWatchConfig) {
    stop()
    currentConfig = config
    val cleanBase = config.baseUrl.trim().trimEnd('/')
    if (cleanBase.isEmpty() || config.token.isBlank()) {
      _state.value = SourceState.Unconfigured
      return
    }

    val wsUrl = toWsUrl(cleanBase)
    loopJob = scope.launch(Dispatchers.IO) {
      var backoffMs = 1500L
      while (isActive) {
        _state.value = SourceState.Connecting
        val closed = CompletableDeferred<String>()
        val req = Request.Builder().url(wsUrl).build()
        val client = HttpClientFactory.createClient(trustSelfSigned = true)

        val ws = client.newWebSocket(
          req,
          object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
              handleIncoming(webSocket, text, config) { backoffMs = 1500L }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
              closed.complete(reason.ifBlank { "HAOS 连接关闭 ($code)" })
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
              closed.complete(t.message ?: "无法连接 HAOS")
            }
          }
        )
        activeSocket = ws
        val reason = closed.await()
        activeSocket = null

        val prev = (_state.value as? SourceState.Online)?.data ?: (_state.value as? SourceState.Offline)?.lastData
        val prevAt = (_state.value as? SourceState.Online)?.updatedAtMs ?: (_state.value as? SourceState.Offline)?.lastUpdatedAtMs
        _state.value = SourceState.Offline(reason, prev, prevAt)
        delay(backoffMs)
        backoffMs = (backoffMs * 2).coerceAtMost(15_000L)
      }
    }
  }

  fun toggleEntity(entityId: String) {
    val ws = activeSocket ?: return
    val domain = entityId.substringBefore('.', "")
    if (domain.isEmpty()) return
    val service = when (domain) {
      "scene", "script" -> "turn_on"
      "climate" -> if (stateMap[entityId]?.state.equals("off", true)) "turn_on" else "turn_off"
      else -> "toggle"
    }
    callService(entityId, domain, service)
  }

  fun callService(entityId: String, domain: String, service: String) {
    callServiceWithData(entityId, domain, service, null)
  }

  fun setLightBrightness(entityId: String, brightnessPct: Int) {
    val pct = brightnessPct.coerceIn(0, 100)
    if (pct <= 0) {
      callService(entityId, "light", "turn_off")
    } else {
      callServiceWithData(entityId, "light", "turn_on", """{"brightness_pct":$pct}""")
    }
  }

  fun setClimateTemperature(entityId: String, targetTempC: Double) {
    val clamped = targetTempC.coerceIn(10.0, 35.0)
    val formatted = String.format(Locale.US, "%.1f", clamped)
    callServiceWithData(entityId, "climate", "set_temperature", """{"temperature":$formatted}""")
  }

  internal fun buildCallServicePayload(
    id: Int,
    entityId: String,
    domain: String,
    service: String,
    serviceDataJson: String? = null
  ): String {
    val dataSegment = if (!serviceDataJson.isNullOrBlank()) ""","service_data":$serviceDataJson""" else ""
    return """{"id":$id,"type":"call_service","domain":"$domain","service":"$service"$dataSegment,"target":{"entity_id":"$entityId"}}"""
  }

  fun callServiceWithData(entityId: String, domain: String, service: String, serviceDataJson: String?) {
    val ws = activeSocket ?: return
    val id = cmdId.incrementAndGet()
    ws.send(buildCallServicePayload(id, entityId, domain, service, serviceDataJson))
  }

  internal fun handleIncoming(webSocket: WebSocket, text: String, config: HaosWatchConfig, onAuthed: () -> Unit) {
    runCatching {
      val msg = json.decodeFromString<HaosIncomingMessage>(text)
      when (msg.type) {
        "auth_required" -> {
          val safeToken = config.token.replace("\"", "")
          webSocket.send("""{"type":"auth","access_token":"$safeToken"}""")
        }
        "auth_ok" -> {
          onAuthed()
          webSocket.send("""{"id":1,"type":"get_states"}""")
          webSocket.send("""{"id":2,"type":"subscribe_events","event_type":"state_changed"}""")
        }
        "auth_invalid" -> {
          _state.value = SourceState.Offline("HAOS Token 无效")
          webSocket.close(1000, "invalid token")
        }
        "result" -> {
          if (msg.id == 1 && msg.success == true && msg.result != null) {
            val states = json.decodeFromJsonElement<List<HaosStateDto>>(msg.result)
            stateMap.clear()
            states.forEach { stateMap[it.entityId] = it }
            publishSnapshot(config)
          }
        }
        "event" -> {
          val changed = msg.event?.data
          if (changed != null && changed.newState != null) {
            stateMap[changed.entityId] = changed.newState
            publishSnapshot(config)
          }
        }
      }
    }
  }

  internal fun buildSnapshotForTest(statesJson: String, config: HaosWatchConfig): HaosOverview {
    val states = json.decodeFromString<List<HaosStateDto>>(statesJson)
    stateMap.clear()
    states.forEach { stateMap[it.entityId] = it }
    return buildOverview(config)
  }

  private fun publishSnapshot(config: HaosWatchConfig) {
    _state.value = SourceState.Online(buildOverview(config), System.currentTimeMillis())
  }

  private fun buildOverview(config: HaosWatchConfig): HaosOverview {
    val temp = findSensorValue(config.tempEntityId, "temperature", "°C")
    val humidity = findSensorValue(config.humidityEntityId, "humidity", "%")
    val occupied = config.occupancyEntityId.takeIf { it.isNotBlank() }?.let { id ->
      stateMap[id]?.state?.equals("on", ignoreCase = true)
    }
    val chargerState = config.chargerSwitchId.takeIf { it.isNotBlank() }?.let { stateMap[it]?.state }

    val targetIds = if (config.controlEntityIds.isNotEmpty()) {
      config.controlEntityIds
    } else {
      stateMap.keys
        .filter { id ->
          val d = id.substringBefore('.')
          d in setOf("light", "switch", "climate", "scene") && id != config.chargerSwitchId
        }
        .sorted()
        .take(8)
    }

    val allControllable = stateMap.values
      .filter { dto ->
        val domain = dto.entityId.substringBefore('.')
        domain in setOf("light", "switch", "climate", "scene", "fan", "script") && !isNoiseControllable(dto)
      }
      .sortedWith(
        compareBy<HaosStateDto>(
          { domainPriority(it.entityId.substringBefore('.')) },
          { if ("_cn_" in it.entityId) 0 else 1 },
          { it.attributes.str("friendly_name") ?: it.entityId }
        )
      )
      .map { dto -> toControlEntity(dto) }

    val controls = targetIds.mapNotNull { id ->
      val dto = stateMap[id] ?: return@mapNotNull null
      toControlEntity(dto)
    }

    return HaosOverview(
      indoorTempC = temp,
      indoorHumidityPct = humidity,
      isOccupied = occupied,
      chargerSwitchState = chargerState,
      controls = controls,
      allControllable = allControllable,
      totalEntityCount = stateMap.size
    )
  }

  private fun findSensorValue(explicitId: String, deviceClassHint: String, unitFallback: String): String? {
    val dto = if (explicitId.isNotBlank()) {
      stateMap[explicitId]
    } else {
      stateMap.values.firstOrNull {
        it.entityId.startsWith("sensor.") &&
          it.attributes.str("device_class")?.equals(deviceClassHint, true) == true &&
          it.state != "unavailable" && it.state != "unknown"
      }
    } ?: return null

    if (dto.state == "unavailable" || dto.state == "unknown") return null
    val unit = dto.attributes.str("unit_of_measurement") ?: unitFallback
    return "${dto.state}$unit"
  }

  internal fun toControlEntity(dto: HaosStateDto): HaosControlEntity {
    val domain = dto.entityId.substringBefore('.')
    val friendly = dto.attributes.str("friendly_name") ?: dto.entityId.substringAfter('.')
    val brightnessPct = if (domain == "light") {
      dto.attributes.str("brightness")?.toDoubleOrNull()?.let { raw ->
        (raw / 255.0 * 100.0).roundToInt().coerceIn(0, 100)
      }
    } else {
      null
    }
    val targetTempC = if (domain == "climate") {
      dto.attributes.str("temperature")?.toDoubleOrNull()
    } else {
      null
    }
    val extra = when (domain) {
      "climate" -> targetTempC?.let {
        if (it % 1.0 == 0.0) "${it.toInt()}°C" else String.format(Locale.US, "%.1f°C", it)
      } ?: dto.attributes.str("temperature")?.let { "${it}°C" }
      "light" -> brightnessPct?.takeIf { dto.state.equals("on", true) }?.let { "$it%" }
      else -> null
    }
    return HaosControlEntity(
      entityId = dto.entityId,
      friendlyName = friendly,
      domain = domain,
      state = dto.state,
      extraLabel = extra,
      brightnessPct = brightnessPct,
      targetTempC = targetTempC
    )
  }

  internal fun isNoiseControllable(dto: HaosStateDto): Boolean {
    if (dto.state == "unavailable") return true
    val id = dto.entityId.lowercase()
    val fn = dto.attributes.str("friendly_name")?.lowercase().orEmpty()
    return NOISE_TOKENS.any { it in id || it in fn }
  }

  private fun domainPriority(domain: String): Int = when (domain) {
    "climate" -> 0
    "light" -> 1
    "fan" -> 2
    "switch" -> 3
    "scene", "script" -> 4
    else -> 5
  }

  private fun JsonObject?.str(key: String): String? =
    this?.get(key)?.jsonPrimitive?.contentOrNull

  private fun toWsUrl(baseUrl: String): String {
    val withScheme = if (baseUrl.startsWith("http://", true) || baseUrl.startsWith("https://", true) ||
      baseUrl.startsWith("ws://", true) || baseUrl.startsWith("wss://", true)
    ) {
      baseUrl
    } else {
      "http://$baseUrl"
    }
    val wsBase = withScheme
      .replaceFirst("https://", "wss://", ignoreCase = true)
      .replaceFirst("http://", "ws://", ignoreCase = true)
    return if (wsBase.endsWith("/api/websocket")) wsBase else "$wsBase/api/websocket"
  }

  fun stop() {
    loopJob?.cancel()
    loopJob = null
    activeSocket?.cancel()
    activeSocket = null
  }

  private companion object {
    val NOISE_TOKENS = listOf(
      "indicator_light", "指示灯", "physical_control", "物理控制",
      "功率保护", "充电保护", "倒计时", "过度用电", "anti_flicker", "防闪烁",
      "noise_reduction", "降噪", "condensation", "凝水", "enable_switch",
      "remote_control_addable", "遥控器", "air_management", "空气管理",
      "alarm_p_", "提示音", "mute_p_", "sleep_mode", "睡眠模式",
      "babycry", "pet_detection", "pet_tracking", "face_detection",
      "human_detection", "human_close_up", "human_tracking",
      "motion_detection", "move_detection", "sound_detection",
      "hand_gesture", "glimmer_full_color", "image_distortion",
      "time_watermark", "virtual_fence", "people_fence", "cruise_switch",
      "dialog_ejected", "a1_03919d"
    )
  }
}
