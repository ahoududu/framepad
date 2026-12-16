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
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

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
      else -> "toggle"
    }
    callService(entityId, domain, service)
  }

  fun callService(entityId: String, domain: String, service: String) {
    val ws = activeSocket ?: return
    val id = cmdId.incrementAndGet()
    val payload = """{"id":$id,"type":"call_service","domain":"$domain","service":"$service","target":{"entity_id":"$entityId"}}"""
    ws.send(payload)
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
        domain in setOf("light", "switch", "climate", "scene", "fan", "script")
      }
      .sortedBy { it.entityId }
      .map { dto ->
        val domain = dto.entityId.substringBefore('.')
        val friendly = dto.attributes.str("friendly_name") ?: dto.entityId.substringAfter('.')
        val extra = if (domain == "climate") dto.attributes.str("temperature")?.let { "${it}°C" } else null
        HaosControlEntity(dto.entityId, friendly, domain, dto.state, extra)
      }

    val controls = targetIds.mapNotNull { id ->
      val dto = stateMap[id] ?: return@mapNotNull null
      val domain = id.substringBefore('.')
      val friendly = dto.attributes.str("friendly_name") ?: id.substringAfter('.')
      val extra = when (domain) {
        "climate" -> dto.attributes.str("temperature")?.let { "${it}°C" }
        else -> null
      }
      HaosControlEntity(id, friendly, domain, dto.state, extra)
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
}
