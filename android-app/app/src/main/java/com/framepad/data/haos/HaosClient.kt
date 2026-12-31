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
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.net.URLEncoder
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt

data class HaosWatchConfig(
  val baseUrl: String,
  val token: String,
  val controlEntityIds: List<String>,
  val tempEntityId: String,
  val humidityEntityId: String,
  val outdoorTempEntityId: String = "",
  val weatherEntityId: String = "",
  val occupancyEntityId: String,
  val chargerSwitchId: String,
  val doorbellEntityId: String = "",
  val powerTopologyJson: String = "{}",
  val learnedSchemaJson: String = "{}"
)

class HaosClient(
  private val json: Json = Json { ignoreUnknownKeys = true; isLenient = true }
) {
  private val _state = MutableStateFlow<SourceState<HaosOverview>>(SourceState.Unconfigured)
  val state: StateFlow<SourceState<HaosOverview>> = _state.asStateFlow()

  private val stateMap = ConcurrentHashMap<String, HaosStateDto>()
  private val areaNameMap = ConcurrentHashMap<String, String>()
  private val deviceAreaMap = ConcurrentHashMap<String, String>()
  private val deviceRegistryMap = ConcurrentHashMap<String, HaosDeviceDto>()
  private val entityAreaMap = ConcurrentHashMap<String, String>()
  private val entityRegMap = ConcurrentHashMap<String, HaosEntityRegistryDto>()
  private val serviceDomainsMap = ConcurrentHashMap<String, List<String>>()
  private val forecastRequestMap = ConcurrentHashMap<Int, Pair<String, String>>()
  private val dailyForecastCache = ConcurrentHashMap<String, List<HaosWeatherForecastItem>>()
  private val hourlyForecastCache = ConcurrentHashMap<String, List<HaosWeatherForecastItem>>()
  private val registrySyncDone = java.util.Collections.synchronizedSet(mutableSetOf<Int>())
  private val cmdId = AtomicInteger(10)
  @Volatile
  private var activeSocket: WebSocket? = null
  private var loopJob: Job? = null
  @Volatile
  private var eventPublishJob: Job? = null
  @Volatile
  private var wsScope: CoroutineScope? = null
  @Volatile
  private var currentConfig: HaosWatchConfig? = null
  @Volatile
  private var authInvalidated = false

  fun start(scope: CoroutineScope, config: HaosWatchConfig) {
    stop()
    wsScope = scope
    stateMap.clear()
    areaNameMap.clear()
    deviceAreaMap.clear()
    deviceRegistryMap.clear()
    entityAreaMap.clear()
    entityRegMap.clear()
    serviceDomainsMap.clear()
    forecastRequestMap.clear()
    dailyForecastCache.clear()
    hourlyForecastCache.clear()
    registrySyncDone.clear()
    currentConfig = config
    val cleanBase = config.baseUrl.trim().trimEnd('/')
    if (cleanBase.isEmpty() || config.token.isBlank()) {
      _state.value = SourceState.Unconfigured
      return
    }

    val wsUrl = toWsUrl(cleanBase)
    loopJob = scope.launch(Dispatchers.IO) {
      val backoffMs = java.util.concurrent.atomic.AtomicLong(1500L)
      while (isActive) {
        authInvalidated = false
        val existingData = (_state.value as? SourceState.Online)?.data
          ?: (_state.value as? SourceState.Offline)?.lastData
        if (existingData == null) {
          _state.value = SourceState.Connecting
        }
        val closed = CompletableDeferred<String>()
        val req = runCatching { Request.Builder().url(wsUrl).build() }.getOrElse { ex ->
          _state.value = SourceState.Offline("HAOS 地址无效: ${ex.message}", existingData, (_state.value as? SourceState.Offline)?.lastUpdatedAtMs)
          delay(10_000L)
          continue
        }
        val client = HttpClientFactory.createWebSocketClient(trustSelfSigned = true)

        val ws = client.newWebSocket(
          req,
          object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
              if (webSocket !== activeSocket) return
              handleIncoming(webSocket, text, currentConfig ?: config) {
                backoffMs.set(1500L)
                authInvalidated = false
              }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
              if (webSocket !== activeSocket) return
              val msg = if (authInvalidated || reason == "invalid token") {
                authInvalidated = true
                "HAOS Token 无效"
              } else {
                reason.ifBlank { "HAOS 连接关闭 ($code)" }
              }
              closed.complete(msg)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
              if (webSocket !== activeSocket) return
              closed.complete(if (authInvalidated) "HAOS Token 无效" else (t.message ?: "无法连接 HAOS"))
            }
          }
        )
        activeSocket = ws
        val reason = closed.await()
        if (!isActive) break
        if (activeSocket === ws) activeSocket = null

        val prev = (_state.value as? SourceState.Online)?.data ?: (_state.value as? SourceState.Offline)?.lastData
        val prevAt = (_state.value as? SourceState.Online)?.updatedAtMs ?: (_state.value as? SourceState.Offline)?.lastUpdatedAtMs
        _state.value = SourceState.Offline(reason, prev, prevAt)
        delay(if (authInvalidated) 30_000L else backoffMs.get())
        val nextBackoff = (backoffMs.get() * 2L).coerceAtMost(15_000L)
        backoffMs.set(nextBackoff)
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
      "vacuum" -> if (stateMap[entityId]?.state.equals("cleaning", true)) "pause" else "start"
      "cover" -> if (stateMap[entityId]?.state.equals("open", true)) "close_cover" else "open_cover"
      "lock" -> if (stateMap[entityId]?.state.equals("locked", true)) "unlock" else "lock"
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

  fun setClimateHvacMode(entityId: String, hvacMode: String) {
    val cleanMode = hvacMode.trim()
    if (cleanMode.isEmpty()) return
    val escapedMode = json.encodeToString(cleanMode)
    callServiceWithData(entityId, "climate", "set_hvac_mode", """{"hvac_mode":$escapedMode}""")
  }

  fun setFanPercentage(entityId: String, percentage: Int) {
    val pct = percentage.coerceIn(0, 100)
    if (pct <= 0) {
      callService(entityId, "fan", "turn_off")
    } else {
      callServiceWithData(entityId, "fan", "set_percentage", """{"percentage":$pct}""")
    }
  }

  fun speakText(entityIds: List<String>, text: String): Int {
    val cleanText = text.trim()
    if (cleanText.isEmpty() || entityIds.isEmpty()) return 0
    val escaped = json.encodeToString(cleanText)
    var sent = 0
    entityIds.distinct().forEach { id ->
      val ws = activeSocket ?: return sent
      val msgId = cmdId.incrementAndGet()
      ws.send(buildCallServicePayload(msgId, id, "text", "set_value", """{"value":$escaped}"""))
      sent++
    }
    return sent
  }

  private fun resolveDirectiveEntityId(speakerEntityId: String): String? {
    if ("execute_text_directive" in speakerEntityId) return speakerEntityId
    val prefix = speakerEntityId.substringBefore("_play_text").substringBeforeLast('_')
    val discovered = stateMap.keys.firstOrNull {
      it.startsWith("text.") && it.startsWith(prefix) && "execute_text_directive" in it
    }
    if (discovered != null) return discovered
    if ("play_text" in speakerEntityId) {
      return speakerEntityId.replace("play_text", "execute_text_directive")
    }
    return null
  }

  fun executeTextDirective(entityIds: List<String>, directive: String): Int {
    val clean = directive.trim()
    if (clean.isEmpty() || entityIds.isEmpty()) return 0
    val escaped = json.encodeToString(clean)
    var sent = 0
    entityIds.distinct().forEach { id ->
      val directiveId = resolveDirectiveEntityId(id) ?: return@forEach
      val ws = activeSocket ?: return sent
      val msgId = cmdId.incrementAndGet()
      ws.send(buildCallServicePayload(msgId, directiveId, "text", "set_value", """{"value":$escaped}"""))
      sent++
    }
    return sent
  }

  fun turnOffEntities(entityIds: List<String>): Int {
    var sent = 0
    entityIds.distinct().forEach { id ->
      val domain = id.substringBefore('.', "")
      if (domain in setOf("light", "switch", "climate", "fan") && activeSocket != null) {
        callService(id, domain, "turn_off")
        sent++
      }
    }
    return sent
  }

  internal fun buildCallServicePayload(
    id: Int,
    entityId: String,
    domain: String,
    service: String,
    serviceDataJson: String? = null
  ): String {
    val parsedData = serviceDataJson?.takeIf { it.isNotBlank() }?.let { raw ->
      runCatching { json.parseToJsonElement(raw) }.getOrNull()
    }
    return buildJsonObject {
      put("id", id)
      put("type", "call_service")
      put("domain", domain.trim())
      put("service", service.trim())
      if (parsedData != null) put("service_data", parsedData)
      if (entityId.isNotBlank()) {
        put("target", buildJsonObject { put("entity_id", entityId.trim()) })
      }
    }.toString()
  }

  fun setNumberValue(entityId: String, value: Int) {
    val cleanId = entityId.trim()
    if (cleanId.isEmpty()) return
    callServiceWithData(cleanId, "number", "set_value", """{"value":$value}""")
  }

  fun setNumberDoubleValue(entityId: String, value: Double) {
    val cleanId = entityId.trim()
    if (cleanId.isEmpty()) return
    val str = if (value % 1.0 == 0.0) value.toInt().toString() else String.format(Locale.US, "%.1f", value)
    callServiceWithData(cleanId, "number", "set_value", """{"value":$str}""")
  }

  fun setSelectOption(entityId: String, option: String) {
    val cleanId = entityId.trim()
    if (cleanId.isEmpty() || option.isEmpty()) return
    val escaped = json.encodeToString(option)
    callServiceWithData(cleanId, "select", "select_option", """{"option":$escaped}""")
  }

  fun setEntitySwitch(entityId: String, turnOn: Boolean) {
    val cleanId = entityId.trim()
    if (cleanId.isEmpty()) return
    val domain = cleanId.substringBefore('.', "switch")
    callService(cleanId, domain, if (turnOn) "turn_on" else "turn_off")
  }

  fun setWaterHeaterTemp(entityId: String, tempC: Double) {
    val cleanId = entityId.trim()
    if (cleanId.isEmpty()) return
    val clamped = tempC.coerceIn(30.0, 65.0)
    val str = String.format(Locale.US, "%.1f", clamped)
    callServiceWithData(cleanId, "water_heater", "set_temperature", """{"temperature":$str}""")
  }

  fun setWaterHeaterMode(entityId: String, mode: String) {
    val cleanId = entityId.trim()
    if (cleanId.isEmpty() || mode.isBlank()) return
    val escaped = json.encodeToString(mode.trim())
    callServiceWithData(cleanId, "water_heater", "set_operation_mode", """{"operation_mode":$escaped}""")
  }

  fun pressButton(entityId: String) {
    val cleanId = entityId.trim()
    if (cleanId.isEmpty()) return
    callService(cleanId, "button", "press")
  }

  fun sendPersistentNotification(title: String, message: String) {
    val t = json.encodeToString(title.trim())
    val m = json.encodeToString(message.trim())
    callServiceWithData("", "persistent_notification", "create", """{"title":$t,"message":$m}""")
  }

  fun setMediaVolume(entityId: String, volume01: Float) {
    val cleanId = entityId.trim()
    if (cleanId.isEmpty()) return
    val clamped = volume01.coerceIn(0f, 1f)
    val str = String.format(Locale.US, "%.2f", clamped)
    callServiceWithData(cleanId, "media_player", "volume_set", """{"volume_level":$str}""")
  }

  fun mediaPlayerCommand(entityId: String, service: String, value: String? = null) {
    val cleanId = entityId.trim()
    if (cleanId.isEmpty() || service.isBlank()) return
    when (service) {
      "select_source" -> {
        val src = value?.trim().orEmpty()
        if (src.isNotEmpty()) {
          val escaped = json.encodeToString(src)
          callServiceWithData(cleanId, "media_player", "select_source", """{"source":$escaped}""")
        }
      }
      "volume_mute" -> {
        val muted = value.equals("true", ignoreCase = true)
        callServiceWithData(cleanId, "media_player", "volume_mute", """{"is_volume_muted":$muted}""")
      }
      else -> callService(cleanId, "media_player", service)
    }
  }

  fun sendNotifyMessage(notifyEntityId: String, title: String, message: String) {
    val cleanMsg = message.trim()
    if (cleanMsg.isEmpty()) return
    val serviceName = notifyEntityId.substringAfter("notify.", "").trim()
    if (serviceName.isEmpty()) return
    val t = json.encodeToString(title.ifBlank { "FramePad 家庭通知" })
    val m = json.encodeToString(cleanMsg)
    callServiceWithData("", "notify", serviceName, """{"title":$t,"message":$m}""")
  }

  suspend fun processConversation(text: String): Result<String> = withContext(Dispatchers.IO) {
    val cleanText = text.trim()
    if (cleanText.isEmpty()) return@withContext Result.failure(IllegalArgumentException("指令内容为空"))
    val cfg = currentConfig ?: return@withContext Result.failure(IllegalStateException("HAOS 未连接"))
    val cleanBase = normalizeHttpBase(cfg.baseUrl)
    if (cleanBase.isEmpty() || cfg.token.isBlank()) {
      return@withContext Result.failure(IllegalStateException("HAOS 未配置"))
    }
    runCatching {
      val payload = buildJsonObject {
        put("text", cleanText)
        put("language", "zh-CN")
      }.toString()
      val client = HttpClientFactory.createClient(trustSelfSigned = true).newBuilder()
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
      val req = Request.Builder()
        .url("$cleanBase/api/conversation/process")
        .header("Authorization", "Bearer ${cfg.token.trim()}")
        .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
        .build()
      client.newCall(req).execute().use { resp ->
        val body = resp.body?.string().orEmpty()
        if (!resp.isSuccessful) error("HAOS Assist HTTP ${resp.code}")
        val root = json.parseToJsonElement(body).jsonObject
        val speech = root["response"]?.jsonObject
          ?.get("speech")?.jsonObject
          ?.get("plain")?.jsonObject
          ?.get("speech")?.jsonPrimitive?.contentOrNull
        speech?.takeIf { it.isNotBlank() } ?: "已发送至 Home Assistant 执行"
      }
    }
  }

  suspend fun fetchLogbookEntries(hours: Int = 12): Result<List<HaosLogEntry>> = withContext(Dispatchers.IO) {
    val cfg = currentConfig ?: return@withContext Result.failure(IllegalStateException("HAOS 未连接"))
    val cleanBase = normalizeHttpBase(cfg.baseUrl)
    if (cleanBase.isEmpty() || cfg.token.isBlank()) {
      return@withContext Result.failure(IllegalStateException("HAOS 未配置"))
    }
    val nowUtc = OffsetDateTime.now(ZoneOffset.UTC)
    val startIso = URLEncoder.encode(nowUtc.minusHours(hours.coerceIn(1, 48).toLong()).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME), "UTF-8")
    val endIso = URLEncoder.encode(nowUtc.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME), "UTF-8")
    runCatching {
      val client = HttpClientFactory.createClient(trustSelfSigned = true).newBuilder()
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
      val req = Request.Builder()
        .url("$cleanBase/api/logbook/$startIso?end_time=$endIso")
        .header("Authorization", "Bearer ${cfg.token.trim()}")
        .get()
        .build()
      client.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) error("HAOS Logbook HTTP ${resp.code}")
        val body = resp.body?.string().orEmpty()
        val arr = json.parseToJsonElement(body).jsonArray
        arr.mapNotNull { elem ->
          val obj = elem as? JsonObject ?: return@mapNotNull null
          val name = obj.str("name").orEmpty()
          val msg = obj.str("message") ?: obj.str("state").orEmpty()
          val whenIso = obj.str("when").orEmpty()
          val eid = obj.str("entity_id").orEmpty()
          if (name.isBlank() || msg.isBlank()) return@mapNotNull null
          if ("logbook" in eid || "updater" in eid || "time" in eid) return@mapNotNull null
          HaosLogEntry(whenIso = whenIso, name = name, message = msg, entityId = eid)
        }.reversed().take(40)
      }
    }
  }

  private fun normalizeHttpBase(rawBase: String): String {
    val t = rawBase.trim().trimEnd('/')
    return when {
      t.isEmpty() -> ""
      t.startsWith("http://", true) || t.startsWith("https://", true) -> t
      t.startsWith("ws://", true) -> "http://${t.drop(5)}"
      t.startsWith("wss://", true) -> "https://${t.drop(6)}"
      else -> "http://$t"
    }
  }

  suspend fun createHaosAutomation(rule: ApplianceAutomationRule): Result<String> = withContext(Dispatchers.IO) {
    val cfg = currentConfig ?: return@withContext Result.failure(IllegalStateException("HAOS 未连接"))
    val rawBase = cfg.baseUrl.trim().trimEnd('/')
    if (rawBase.isEmpty() || cfg.token.isBlank()) return@withContext Result.failure(IllegalStateException("HAOS 地址或 Token 未配置"))
    val cleanBase = when {
      rawBase.startsWith("http://", true) || rawBase.startsWith("https://", true) -> rawBase
      rawBase.startsWith("ws://", true) -> "http://${rawBase.drop(5)}"
      rawBase.startsWith("wss://", true) -> "https://${rawBase.drop(6)}"
      else -> "http://$rawBase"
    }
    if (rule.triggerType == "timer_countdown") {
      return@withContext Result.success("本地倒计时智能任务已激活 (${rule.delayMinutes} 分钟后执行)")
    }
    runCatching {
      val autoId = "framepad_${rule.id.replace(Regex("[^a-zA-Z0-9_]"), "").take(28)}"
      val payloadJson = buildAutomationConfigPayload(autoId, rule)

      val client = HttpClientFactory.createClient(trustSelfSigned = true)
      val req = Request.Builder()
        .url("$cleanBase/api/config/automation/config/$autoId")
        .header("Authorization", "Bearer ${cfg.token.trim()}")
        .post(payloadJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
        .build()
      client.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) error("HAOS API HTTP ${resp.code}")
      }
      "已同步写入 HAOS 服务端自动化 ($autoId)"
    }
  }

  internal fun buildAutomationConfigPayload(autoId: String, rule: ApplianceAutomationRule): String {
    val actions = mutableListOf<kotlinx.serialization.json.JsonObject>()
    if (rule.actionEntityId.isNotBlank() && rule.actionCommand != "notify_only") {
      val dom = rule.actionEntityId.substringBefore('.', "switch")
      when (rule.actionCommand) {
        "turn_off" -> actions.add(
          buildJsonObject {
            put("service", "$dom.turn_off")
            put("target", buildJsonObject { put("entity_id", rule.actionEntityId) })
          }
        )
        "turn_on" -> actions.add(
          buildJsonObject {
            put("service", "$dom.turn_on")
            put("target", buildJsonObject { put("entity_id", rule.actionEntityId) })
          }
        )
        "press" -> actions.add(
          buildJsonObject {
            put("service", "$dom.press")
            put("target", buildJsonObject { put("entity_id", rule.actionEntityId) })
          }
        )
      }
    }
    rule.extraActions.forEach { extra ->
      when (extra.command) {
        "turn_off", "turn_on", "press" -> if (extra.entityId.isNotBlank()) {
          val dom = extra.entityId.substringBefore('.', "switch")
          actions.add(
            buildJsonObject {
              put("service", "$dom.${extra.command}")
              put("target", buildJsonObject { put("entity_id", extra.entityId) })
            }
          )
        }
        "set_temp" -> {
          val num = extra.value.toDoubleOrNull()
          if (extra.entityId.isNotBlank() && num != null) {
            val dom = extra.entityId.substringBefore('.', "number")
            val svc = if (dom == "water_heater" || dom == "climate") "$dom.set_temperature" else "number.set_value"
            val dataKey = if (dom == "water_heater" || dom == "climate") "temperature" else "value"
            actions.add(
              buildJsonObject {
                put("service", svc)
                put("target", buildJsonObject { put("entity_id", extra.entityId) })
                put("data", buildJsonObject { put(dataKey, num) })
              }
            )
          }
        }
        "xiaoai_directive" -> if (extra.value.isNotBlank() && rule.speakerEntityIds.isNotEmpty()) {
          rule.speakerEntityIds.distinct().forEach { sp ->
            val dirEntity = resolveDirectiveEntityId(sp) ?: return@forEach
            actions.add(
              buildJsonObject {
                put("service", "text.set_value")
                put("target", buildJsonObject { put("entity_id", dirEntity) })
                put("data", buildJsonObject { put("value", extra.value) })
              }
            )
          }
        }
      }
    }
    if (rule.speakText.isNotBlank() && rule.speakerEntityIds.isNotEmpty()) {
      rule.speakerEntityIds.distinct().forEach { sp ->
        actions.add(
          buildJsonObject {
            put("service", "text.set_value")
            put("target", buildJsonObject { put("entity_id", sp) })
            put("data", buildJsonObject { put("value", rule.speakText) })
          }
        )
      }
    }
    actions.add(
      buildJsonObject {
        put("service", "persistent_notification.create")
        put("data", buildJsonObject {
          put("title", "FramePad 家电联动：${rule.title}")
          put("message", rule.speakText.ifBlank { rule.title })
        })
      }
    )
    if (rule.oneShot) {
      actions.add(
        buildJsonObject {
          put("service", "automation.turn_off")
          put("target", buildJsonObject { put("entity_id", "automation.$autoId") })
          put("data", buildJsonObject { put("stop_actions", false) })
        }
      )
    }

    val trigObj = when (rule.triggerType) {
      "numeric_gte" -> buildJsonObject {
        put("platform", "numeric_state")
        put("entity_id", rule.watchEntityId)
        put("above", rule.triggerValue.toDoubleOrNull() ?: 45.0)
      }
      "numeric_lte" -> buildJsonObject {
        put("platform", "numeric_state")
        put("entity_id", rule.watchEntityId)
        put("below", (rule.triggerValue.toDoubleOrNull() ?: 18.0) + 0.5)
        if (rule.requirePositive) put("above", 0)
      }
      "state_become_idle" -> buildJsonObject {
        put("platform", "state")
        put("entity_id", rule.watchEntityId)
        put("to", "idle")
      }
      else -> buildJsonObject {
        put("platform", "state")
        put("entity_id", rule.watchEntityId)
        if (rule.triggerValue.isNotBlank()) put("to", rule.triggerValue)
      }
    }
    val conditions = if (rule.guardEntityId.isNotBlank()) {
      listOf(
        buildJsonObject {
          put("condition", "template")
          put(
            "value_template",
            "{{ states('${rule.guardEntityId}') | lower not in ['off','idle','standby','finish','finished','pause','paused','unavailable','unknown'] }}"
          )
        }
      )
    } else emptyList()

    return buildJsonObject {
      put("id", autoId)
      put("alias", "FramePad · ${rule.title}")
      put("description", "Created by FramePad Tablet Control Center")
      put("mode", "single")
      put("trigger", JsonArray(listOf(trigObj)))
      put("condition", JsonArray(conditions))
      put("action", JsonArray(actions))
    }.toString()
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
          val tokenJson = json.encodeToString(config.token.trim())
          webSocket.send("""{"type":"auth","access_token":$tokenJson}""")
        }
        "auth_ok" -> {
          onAuthed()
          webSocket.send("""{"id":1,"type":"get_states"}""")
          webSocket.send("""{"id":2,"type":"subscribe_events","event_type":"state_changed"}""")
          webSocket.send("""{"id":3,"type":"config/area_registry/list"}""")
          webSocket.send("""{"id":4,"type":"config/device_registry/list"}""")
          webSocket.send("""{"id":5,"type":"config/entity_registry/list"}""")
          webSocket.send("""{"id":6,"type":"get_services"}""")
        }
        "auth_invalid" -> {
          authInvalidated = true
          _state.value = SourceState.Offline("HAOS Token 无效")
          webSocket.close(1000, "invalid token")
        }
        "result" -> {
          val reqId = msg.id
          if (msg.success != true || msg.result == null) {
            if (reqId != null) forecastRequestMap.remove(reqId)
          } else {
            val activeCfg = currentConfig ?: config
            when (reqId) {
              1 -> {
                val states = json.decodeFromJsonElement<List<HaosStateDto>>(msg.result)
                stateMap.clear()
                states.forEach { stateMap[it.entityId] = it }
                registrySyncDone.add(1)
                publishSnapshot(activeCfg)
                resolveTargetWeatherEntityId(activeCfg)?.let { requestWeatherForecasts(it) }
              }
              3 -> {
                val areas = json.decodeFromJsonElement<List<HaosAreaDto>>(msg.result)
                areaNameMap.clear()
                areas.forEach { if (it.areaId.isNotBlank() && it.name.isNotBlank()) areaNameMap[it.areaId] = it.name.trim() }
                registrySyncDone.add(3)
                if (stateMap.isNotEmpty()) publishSnapshot(activeCfg)
              }
              4 -> {
                val devs = json.decodeFromJsonElement<List<HaosDeviceDto>>(msg.result)
                deviceAreaMap.clear()
                deviceRegistryMap.clear()
                devs.forEach { d ->
                  if (d.id.isNotBlank()) deviceRegistryMap[d.id] = d
                  d.areaId?.takeIf { it.isNotBlank() }?.let { deviceAreaMap[d.id] = it }
                }
                // Backfill entityAreaMap for entities whose registry entry arrived before device_registry
                entityRegMap.values.forEach { r ->
                  val aid = r.areaId?.takeIf { it.isNotBlank() } ?: r.deviceId?.let { deviceAreaMap[it] }
                  if (aid != null) entityAreaMap[r.entityId] = aid
                }
                registrySyncDone.add(4)
                if (stateMap.isNotEmpty()) publishSnapshot(activeCfg)
              }
              5 -> {
                val regs = json.decodeFromJsonElement<List<HaosEntityRegistryDto>>(msg.result)
                entityAreaMap.clear()
                entityRegMap.clear()
                regs.forEach { r ->
                  if (r.entityId.isNotBlank()) entityRegMap[r.entityId] = r
                  val aid = r.areaId?.takeIf { it.isNotBlank() } ?: r.deviceId?.let { deviceAreaMap[it] }
                  if (aid != null) entityAreaMap[r.entityId] = aid
                }
                registrySyncDone.add(5)
                if (stateMap.isNotEmpty()) publishSnapshot(activeCfg)
              }
              6 -> {
                val obj = runCatching { msg.result.jsonObject }.getOrNull()
                if (obj != null) {
                  serviceDomainsMap.clear()
                  obj.forEach { (dom, elem) ->
                    val svcNames = runCatching { elem.jsonObject.keys.sorted() }.getOrDefault(emptyList())
                    if (svcNames.isNotEmpty()) serviceDomainsMap[dom] = svcNames
                  }
                  if (stateMap.isNotEmpty()) publishSnapshot(activeCfg)
                }
              }
              else -> {
                val target = if (reqId != null) forecastRequestMap.remove(reqId) else null
                if (target != null) {
                  val (wEntityId, fType) = target
                  val list = parseForecastResponse(msg.result, wEntityId)
                  if (list.isNotEmpty()) {
                    if (fType == "hourly") {
                      hourlyForecastCache[wEntityId] = list
                      if (list.size < 3) maybeFetchHourlyFallbackFromMirror(wEntityId, activeCfg)
                    } else dailyForecastCache[wEntityId] = list
                    publishSnapshot(activeCfg)
                  } else if (fType == "hourly") {
                    maybeFetchHourlyFallbackFromMirror(wEntityId, activeCfg)
                  }
                }
              }
            }
          }
        }
        "event" -> {
          val changed = msg.event?.data
          if (changed != null && changed.newState != null) {
            stateMap[changed.entityId] = changed.newState
            scheduleEventPublish(config)
          }
        }
      }
    }
  }

  internal fun buildSnapshotForTest(
    statesJson: String,
    config: HaosWatchConfig,
    devicesJson: String? = null,
    entityRegJson: String? = null
  ): HaosOverview {
    val states = json.decodeFromString<List<HaosStateDto>>(statesJson)
    stateMap.clear()
    states.forEach { stateMap[it.entityId] = it }
    deviceRegistryMap.clear()
    deviceAreaMap.clear()
    if (!devicesJson.isNullOrBlank()) {
      json.decodeFromString<List<HaosDeviceDto>>(devicesJson).forEach { d ->
        if (d.id.isNotBlank()) deviceRegistryMap[d.id] = d
        d.areaId?.takeIf { it.isNotBlank() }?.let { deviceAreaMap[d.id] = it }
      }
    }
    entityRegMap.clear()
    entityAreaMap.clear()
    if (!entityRegJson.isNullOrBlank()) {
      json.decodeFromString<List<HaosEntityRegistryDto>>(entityRegJson).forEach { r ->
        if (r.entityId.isNotBlank()) entityRegMap[r.entityId] = r
        val aid = r.areaId?.takeIf { it.isNotBlank() } ?: r.deviceId?.let { deviceAreaMap[it] }
        if (aid != null) entityAreaMap[r.entityId] = aid
      }
    }
    return buildOverview(config)
  }

  suspend fun fetchTemperatureHistory(hours: Int = 24): HaosTempHistoryData = withContext(Dispatchers.IO) {
    val cfg = currentConfig ?: return@withContext HaosTempHistoryData(hours = hours, errorMessage = "尚未配置 HAOS")
    val rawBase = cfg.baseUrl.trim().trimEnd('/')
    if (rawBase.isEmpty() || cfg.token.isBlank()) {
      return@withContext HaosTempHistoryData(hours = hours, errorMessage = "HAOS 地址或 Token 未配置")
    }
    val cleanBase = when {
      rawBase.startsWith("http://", true) || rawBase.startsWith("https://", true) -> rawBase
      rawBase.startsWith("ws://", true) -> "http://${rawBase.drop(5)}"
      rawBase.startsWith("wss://", true) -> "https://${rawBase.drop(6)}"
      else -> "http://$rawBase"
    }

    val indoorId = resolveHistoryEntityId(cfg.tempEntityId, "temperature", preferOutdoor = false)
    val outdoorId = resolveHistoryEntityId(cfg.outdoorTempEntityId, "temperature", preferOutdoor = true)
    val humId = resolveHistoryEntityId(cfg.humidityEntityId, "humidity", preferOutdoor = false)
    val entityIds = listOfNotNull(indoorId, outdoorId, humId).distinct()
    if (entityIds.isEmpty()) {
      return@withContext HaosTempHistoryData(hours = hours, errorMessage = "未绑定室内/室外温度传感器实体")
    }

    val clampedHours = hours.coerceIn(1, 72)
    val nowUtc = OffsetDateTime.now(ZoneOffset.UTC)
    val url = buildHistoryUrl(cleanBase, entityIds, clampedHours, nowUtc)

    val client = HttpClientFactory.createClient(trustSelfSigned = true).newBuilder()
      .readTimeout(25, TimeUnit.SECONDS)
      .build()
    runCatching {
      val req = Request.Builder()
        .url(url)
        .header("Authorization", "Bearer ${cfg.token.trim()}")
        .get()
        .build()
      client.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) error("HAOS HTTP ${resp.code}")
        val body = resp.body?.string().orEmpty()
        val (inPts, outPts, humPts) = parseHistoryResponse(body, indoorId, outdoorId, humId)
        val inLabel = indoorId?.let { stateMap[it]?.attributes?.str("friendly_name") } ?: "室内温度"
        val outLabel = outdoorId?.let { stateMap[it]?.attributes?.str("friendly_name") } ?: "室外温度"
        val humLabel = humId?.let { stateMap[it]?.attributes?.str("friendly_name") } ?: "室内湿度"
        HaosTempHistoryData(
          hours = clampedHours,
          indoorLabel = inLabel,
          indoorPoints = downsamplePoints(inPts, 240),
          outdoorLabel = outLabel,
          outdoorPoints = downsamplePoints(outPts, 240),
          humidityLabel = humLabel,
          humidityPoints = downsamplePoints(humPts, 240)
        )
      }
    }.getOrElse { err ->
      HaosTempHistoryData(hours = clampedHours, errorMessage = err.message ?: "读取 HAOS 历史数据失败")
    }
  }

  internal fun buildHistoryUrl(
    cleanBase: String,
    entityIds: List<String>,
    hours: Int,
    nowUtc: OffsetDateTime = OffsetDateTime.now(ZoneOffset.UTC)
  ): String {
    val startIso = nowUtc.minusHours(hours.toLong()).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
    val endIso = nowUtc.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
    val startEnc = URLEncoder.encode(startIso, "UTF-8")
    val endEnc = URLEncoder.encode(endIso, "UTF-8")
    val filterParam = URLEncoder.encode(entityIds.joinToString(","), "UTF-8")
    return "$cleanBase/api/history/period/$startEnc?end_time=$endEnc&filter_entity_id=$filterParam&minimal_response&no_attributes"
  }

  private fun resolveHistoryEntityId(configuredId: String, deviceClass: String, preferOutdoor: Boolean): String? {
    val clean = configuredId.trim()
    if (clean.isNotEmpty()) return clean
    return stateMap.values.firstOrNull { dto ->
      dto.entityId.startsWith("sensor.") &&
        dto.attributes.str("device_class")?.equals(deviceClass, true) == true &&
        (!preferOutdoor || dto.attributes.str("friendly_name")?.contains("室外") == true)
    }?.entityId
  }

  internal fun parseHistoryResponse(
    body: String,
    indoorId: String?,
    outdoorId: String?,
    humidityId: String?
  ): Triple<List<TempPoint>, List<TempPoint>, List<TempPoint>> {
    if (body.isBlank()) return Triple(emptyList(), emptyList(), emptyList())
    val root = runCatching { json.parseToJsonElement(body).jsonArray }.getOrNull()
      ?: return Triple(emptyList(), emptyList(), emptyList())

    val map = mutableMapOf<String, List<TempPoint>>()
    root.forEach { seriesElem ->
      val arr = seriesElem as? JsonArray ?: return@forEach
      var seriesId = ""
      val pts = mutableListOf<TempPoint>()
      arr.forEach { itemElem ->
        val obj = itemElem as? JsonObject ?: return@forEach
        if (seriesId.isBlank()) {
          seriesId = obj["entity_id"]?.jsonPrimitive?.contentOrNull.orEmpty()
        }
        val stateVal = obj["state"]?.jsonPrimitive?.contentOrNull?.toFloatOrNull() ?: return@forEach
        if (!stateVal.isFinite()) return@forEach
        val tsRaw = obj["last_changed"]?.jsonPrimitive?.contentOrNull
          ?: obj["last_updated"]?.jsonPrimitive?.contentOrNull
          ?: return@forEach
        val tsMs = parseIsoTimestampMs(tsRaw) ?: return@forEach
        pts.add(TempPoint(tsMs, stateVal))
      }
      if (seriesId.isNotBlank() && pts.isNotEmpty()) {
        map[seriesId] = pts.sortedBy { it.timestampMs }
      }
    }
    return Triple(
      indoorId?.let { map[it] }.orEmpty(),
      outdoorId?.let { map[it] }.orEmpty(),
      humidityId?.let { map[it] }.orEmpty()
    )
  }

  private fun parseIsoTimestampMs(raw: String): Long? =
    runCatching { OffsetDateTime.parse(raw).toInstant().toEpochMilli() }
      .recoverCatching { Instant.parse(raw).toEpochMilli() }
      .getOrNull()

  private fun downsamplePoints(points: List<TempPoint>, maxCount: Int): List<TempPoint> {
    if (points.size <= maxCount) return points
    val step = (points.size - 1).toFloat() / (maxCount - 1).toFloat()
    val out = ArrayList<TempPoint>(maxCount)
    for (i in 0 until maxCount) {
      val idx = (i * step).roundToInt().coerceIn(0, points.lastIndex)
      out.add(points[idx])
    }
    return out
  }

  private fun scheduleEventPublish(config: HaosWatchConfig) {
    val scope = wsScope
    if (scope == null) {
      publishSnapshot(currentConfig ?: config)
      return
    }
    eventPublishJob?.cancel()
    eventPublishJob = scope.launch(Dispatchers.IO) {
      delay(200L)
      publishSnapshot(currentConfig ?: config)
    }
  }

  fun updatePowerTopology(topologyJson: String) {
    val cur = currentConfig ?: return
    val clean = topologyJson.ifBlank { "{}" }
    if (cur.powerTopologyJson == clean) return
    val next = cur.copy(powerTopologyJson = clean)
    currentConfig = next
    if (stateMap.isNotEmpty()) {
      publishSnapshot(next)
    }
  }

  fun updateLearnedSchema(schemaJson: String) {
    val cur = currentConfig ?: return
    val clean = schemaJson.ifBlank { "{}" }
    if (cur.learnedSchemaJson == clean) return
    val next = cur.copy(learnedSchemaJson = clean)
    currentConfig = next
    if (stateMap.isNotEmpty()) {
      publishSnapshot(next)
    }
  }

  fun forceSyncSchema(): Boolean {
    val ws = activeSocket ?: return false
    ws.send("""{"id":1,"type":"get_states"}""")
    ws.send("""{"id":3,"type":"config/area_registry/list"}""")
    ws.send("""{"id":4,"type":"config/device_registry/list"}""")
    ws.send("""{"id":5,"type":"config/entity_registry/list"}""")
    ws.send("""{"id":6,"type":"get_services"}""")
    return true
  }

  private fun publishSnapshot(config: HaosWatchConfig) {
    _state.value = SourceState.Online(buildOverview(config), System.currentTimeMillis())
  }

  private fun buildOverview(config: HaosWatchConfig): HaosOverview {
    val temp = findSensorValue(config.tempEntityId, "temperature", "°C")
    val humidity = findSensorValue(config.humidityEntityId, "humidity", "%")
    val outdoorTemp = if (config.outdoorTempEntityId.isNotBlank()) {
      findSensorValue(config.outdoorTempEntityId, "temperature", "°C")
    } else {
      stateMap.values.firstOrNull { dto ->
        dto.entityId.startsWith("sensor.") &&
          dto.attributes.str("device_class")?.equals("temperature", true) == true &&
          dto.state != "unavailable" && dto.state != "unknown" &&
          (dto.attributes.str("friendly_name")?.contains("室外") == true)
      }?.let { dto ->
        val unit = dto.attributes.str("unit_of_measurement") ?: "°C"
        "${dto.state}$unit"
      }
    }
    val occupied = config.occupancyEntityId.takeIf { it.isNotBlank() }?.let { id ->
      stateMap[id]?.state?.equals("on", ignoreCase = true)
    }
    val doorbellTriggered = config.doorbellEntityId.takeIf { it.isNotBlank() }?.let { id ->
      val st = stateMap[id]?.state?.lowercase()
      st == "on" || st == "has one" || st == "true" || st == "ringing" || st == "motion"
    }
    val chargerState = config.chargerSwitchId.takeIf { it.isNotBlank() }?.let { stateMap[it]?.state }

    val securityAlerts = stateMap.values
      .filter { dto ->
        dto.entityId.startsWith("binary_sensor.") &&
          dto.state.equals("on", ignoreCase = true) &&
          dto.attributes.str("device_class")?.lowercase() in setOf("moisture", "smoke", "gas", "door", "window")
      }
      .map { dto ->
        val rawName = dto.attributes.str("friendly_name") ?: dto.entityId.substringAfter('.')
        rawName.replace(Regex("\\s+"), " ").trim()
      }
      .distinct()
      .sorted()
      .take(6)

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

    val weatherDto = resolveTargetWeatherEntityId(config)?.let { stateMap[it] }

    val weatherDetail = weatherDto?.let { buildWeatherDetail(it) }

    val weatherSummary = weatherDto?.let { dto ->
      val city = (dto.attributes.str("friendly_name") ?: dto.entityId.substringAfter('.'))
        .replace("天气", "").trim().split(' ').firstOrNull().orEmpty()
      val cond = dto.attributes.str("condition_desc") ?: translateWeatherState(dto.state)
      val tempVal = dto.attributes.str("temperature")
      val unit = dto.attributes.str("temperature_unit") ?: "°C"
      val wind = dto.attributes.str("wind_bearing")
      listOfNotNull(
        listOfNotNull(city.ifBlank { null }, cond).joinToString(" "),
        tempVal?.let { "$it$unit" },
        wind
      ).joinToString(" · ").ifBlank { null }
    }

    val learnedSchema = runCatching {
      json.decodeFromString<LearnedHaosSchema>(config.learnedSchemaJson.ifBlank { "{}" })
    }.getOrDefault(LearnedHaosSchema())
    val discoveredDevices = buildDiscoveredDevices(learnedSchema)
    val platformCounts = entityRegMap.values
      .mapNotNull { it.platform?.trim()?.takeIf { p -> p.isNotEmpty() } }
      .groupingBy { it }
      .eachCount()
      .entries
      .sortedByDescending { it.value }
      .associate { it.key to it.value }
    val applianceEntities = buildApplianceEntitiesMap(discoveredDevices)
    val resolvedRoles = resolveApplianceRoles(applianceEntities, learnedSchema)

    val speakers = stateMap.values
      .filter { dto ->
        dto.state != "unavailable" && (
          (dto.entityId.startsWith("text.") && ("play_text" in dto.entityId || "speak" in dto.entityId)) ||
            (dto.entityId.startsWith("text.") && discoveredDevices.any { dev -> dev.inferredCategory == "xiaoai_ctrl" && dev.entities.any { it.entityId == dto.entityId } })
          )
      }
      .sortedWith(compareBy<HaosStateDto>({ if ("_cn_" in it.entityId) 0 else 1 }, { it.entityId }))
      .distinctBy { dto ->
        (dto.attributes.str("friendly_name") ?: dto.entityId).trim()
      }
      .map { dto -> toControlEntity(dto) }

    val cameras = stateMap.values
      .filter { dto -> dto.entityId.startsWith("camera.") && dto.state != "unavailable" }
      .sortedBy { it.entityId }
      .map { dto -> toControlEntity(dto) }

    val sensorSelectable = stateMap.values
      .mapNotNull { dto -> toSelectableSensorOrWeather(dto) }

    val controlSelectable = allControllable.map { ctl ->
      HaosSelectableEntity(
        entityId = ctl.entityId,
        friendlyName = ctl.friendlyName,
        domain = ctl.domain,
        state = ctl.state,
        areaName = ctl.areaName,
        unit = ctl.extraLabel?.let { " $it" }.orEmpty(),
        isPrimaryCn = "_cn_" in ctl.entityId
      )
    }

    val selectableCatalog = (sensorSelectable + controlSelectable)
      .distinctBy { it.entityId }
      .sortedWith(
        compareBy<HaosSelectableEntity>(
          { if (it.isPrimaryCn) 0 else 1 },
          { it.areaName ?: "zzz" },
          { it.friendlyName },
          { it.entityId }
        )
      )

    val areaList = selectableCatalog
      .mapNotNull { it.areaName?.takeIf { n -> n.isNotBlank() } }
      .distinct()
      .sorted()

    val energySummary = buildEnergySummary(config.powerTopologyJson)
    val weatherWarnings = buildWeatherWarnings()
    val appliancesSummary = buildAppliancesSummary(applianceEntities, resolvedRoles, discoveredDevices)
    val spaceZones = buildSpaceZones(allControllable)
    val waterLeakAlerts = buildWaterLeakAlerts()
    val mediaPlayers = buildMediaPlayers()
    val haosScenesAndAutomations = buildScenesAndAutomations()
    val notifyTargets = buildNotifyTargets()
    val routerStats = buildRouterStats()
    val hasAssist = serviceDomainsMap.containsKey("conversation") || stateMap.keys.any { it.startsWith("conversation.") }

    return HaosOverview(
      indoorTempC = temp,
      indoorHumidityPct = humidity,
      outdoorTempC = outdoorTemp,
      weatherSummary = weatherSummary,
      weatherWarnings = weatherWarnings,
      weatherDetail = weatherDetail,
      energySummary = energySummary,
      appliances = appliancesSummary,
      applianceEntities = applianceEntities,
      spaceZones = spaceZones,
      waterLeakAlerts = waterLeakAlerts,
      isOccupied = occupied,
      doorbellTriggered = doorbellTriggered,
      chargerSwitchState = chargerState,
      securityAlerts = securityAlerts,
      areas = areaList,
      controls = controls,
      allControllable = allControllable,
      speakers = speakers,
      cameras = cameras,
      selectableCatalog = selectableCatalog,
      entityStates = stateMap.mapValues { it.value.state },
      totalEntityCount = stateMap.size,
      discoveredDevices = discoveredDevices,
      platformCounts = platformCounts,
      serviceDomains = serviceDomainsMap.toMap(),
      resolvedRoles = resolvedRoles,
      mediaPlayers = mediaPlayers,
      haosScenesAndAutomations = haosScenesAndAutomations,
      notifyTargets = notifyTargets,
      routerStats = routerStats,
      hasAssist = hasAssist
    )
  }

  private fun findSensorValue(explicitId: String, deviceClassHint: String, unitFallback: String): String? {
    val dto = if (explicitId.isNotBlank()) {
      stateMap[explicitId]
    } else {
      stateMap.values
        .filter {
          it.entityId.startsWith("sensor.") &&
            it.attributes.str("device_class")?.equals(deviceClassHint, true) == true &&
            it.state != "unavailable" && it.state != "unknown"
        }
        .sortedBy {
          val id = it.entityId.lowercase()
          val fn = it.attributes.str("friendly_name")?.lowercase().orEmpty()
          val isExternal = listOf("outdoor", "室外", "weather", "天气", "disk", "cpu").any { k -> k in id || k in fn }
          if (isExternal) "1_${it.entityId}" else "0_${it.entityId}"
        }
        .firstOrNull()
    } ?: return null

    if (dto.state == "unavailable" || dto.state == "unknown") return null
    val unit = dto.attributes.str("unit_of_measurement") ?: unitFallback
    return "${dto.state}$unit"
  }

  private fun resolveAreaName(entityId: String): String? {
    val aid = entityAreaMap[entityId]
      ?: entityRegMap[entityId]?.let { it.areaId?.takeIf { a -> a.isNotBlank() } ?: it.deviceId?.let { d -> deviceAreaMap[d] } }
    return aid?.let { areaNameMap[it] }
      ?.removePrefix("四季经典 ")
      ?.trim()
  }

  private fun toSelectableSensorOrWeather(dto: HaosStateDto): HaosSelectableEntity? {
    if (dto.state == "unavailable" || dto.state == "unknown") return null
    val domain = dto.entityId.substringBefore('.')
    val friendly = dto.attributes.str("friendly_name") ?: dto.entityId.substringAfter('.')
    val dc = dto.attributes.str("device_class")?.lowercase().orEmpty()
    val unit = dto.attributes.str("unit_of_measurement").orEmpty()
    val keep = when (domain) {
      "weather" -> true
      "sensor" -> dc in setOf("temperature", "humidity")
      "binary_sensor" -> dc in setOf("occupancy", "presence", "motion") ||
        "人在" in friendly || "存在" in friendly || "人体" in friendly
      else -> false
    }
    if (!keep) return null
    val displayState = if (domain == "weather") {
      dto.attributes.str("condition_desc") ?: translateWeatherState(dto.state)
    } else dto.state
    val displayUnit = if (domain == "weather") {
      dto.attributes.str("temperature")?.let { " $it${dto.attributes.str("temperature_unit") ?: "°C"}" }.orEmpty()
    } else unit
    return HaosSelectableEntity(
      entityId = dto.entityId,
      friendlyName = friendly,
      domain = domain,
      state = displayState,
      deviceClass = dc,
      areaName = resolveAreaName(dto.entityId),
      unit = displayUnit,
      isPrimaryCn = "_cn_" in dto.entityId
    )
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
    val currentTempC = if (domain == "climate") {
      dto.attributes.str("current_temperature")?.toDoubleOrNull()
    } else {
      null
    }
    val hvacModes = if (domain == "climate") {
      (dto.attributes?.get("hvac_modes") as? JsonArray)
        ?.mapNotNull { it.jsonPrimitive.contentOrNull }
        .orEmpty()
    } else {
      emptyList()
    }
    val fanPct = if (domain == "fan") {
      dto.attributes.str("percentage")?.toDoubleOrNull()?.roundToInt()?.coerceIn(0, 100)
    } else {
      null
    }
    val extra = when (domain) {
      "climate" -> {
        val modeTxt = hvacModeLabel(dto.state)
        val tempTxt = targetTempC?.let {
          if (it % 1.0 == 0.0) "${it.toInt()}°C" else String.format(Locale.US, "%.1f°C", it)
        }
        listOfNotNull(modeTxt.takeIf { !dto.state.equals("off", true) }, tempTxt).joinToString(" ").ifBlank { null }
      }
      "light" -> brightnessPct?.takeIf { dto.state.equals("on", true) }?.let { "$it%" }
      "fan" -> fanPct?.takeIf { dto.state.equals("on", true) }?.let { "$it%" }
      else -> null
    }
    val resolvedArea = resolveAreaName(dto.entityId)
    return HaosControlEntity(
      entityId = dto.entityId,
      friendlyName = friendly,
      domain = domain,
      state = dto.state,
      extraLabel = extra,
      brightnessPct = brightnessPct,
      targetTempC = targetTempC,
      currentTempC = currentTempC,
      hvacModes = hvacModes,
      fanPercentage = fanPct,
      areaName = resolvedArea
    )
  }

  private fun translateWeatherState(state: String): String = when (state.lowercase()) {
    "sunny", "clear-night" -> "晴"
    "partlycloudy" -> "多云"
    "cloudy" -> "阴"
    "rainy", "pouring" -> "雨"
    "snowy" -> "雪"
    "fog" -> "雾"
    else -> state
  }

  private fun resolveTargetWeatherEntityId(config: HaosWatchConfig): String? =
    config.weatherEntityId.takeIf { it.isNotBlank() }?.let { stateMap[it] }
      ?.takeIf { it.state != "unavailable" && it.state != "unknown" }
      ?.entityId
      ?: stateMap.values
        .filter { it.entityId.startsWith("weather.") && it.state != "unavailable" && it.state != "unknown" }
        .sortedBy { it.entityId }
        .firstOrNull()
        ?.entityId

  fun requestWeatherForecasts(weatherEntityId: String? = null) {
    val ws = activeSocket ?: return
    val cfg = currentConfig ?: return
    val targetId = weatherEntityId?.takeIf { it.isNotBlank() } ?: resolveTargetWeatherEntityId(cfg) ?: return
    listOf("daily", "hourly").forEach { ftype ->
      val id = cmdId.incrementAndGet()
      forecastRequestMap[id] = targetId to ftype
      val escapedId = json.encodeToString(targetId)
      val payload = """{"id":$id,"type":"call_service","domain":"weather","service":"get_forecasts","service_data":{"type":"$ftype"},"target":{"entity_id":$escapedId},"return_response":true}"""
      ws.send(payload)
    }
  }

  private val hourlyFallbackLastFetch = ConcurrentHashMap<String, Long>()

  private fun deriveServerWeatherUrl(cfg: HaosWatchConfig): String? {
    val raw = cfg.baseUrl.trim()
    val host = runCatching { java.net.URI(raw).host }.getOrNull() ?: return null
    // Prefer standard FramePad server on same subnet (.31) if configured via fallback env or same host
    return if (host.isNotBlank()) "http://$host:61209/display/weather" else null
  }

  private fun maybeFetchHourlyFallbackFromMirror(weatherEntityId: String, activeCfg: HaosWatchConfig) {
    val cur = hourlyForecastCache[weatherEntityId].orEmpty()
    if (cur.size >= 3) return
    val now = System.currentTimeMillis()
    val prev = hourlyFallbackLastFetch[weatherEntityId] ?: 0L
    if (now - prev < 20 * 60 * 1000L) return
    hourlyFallbackLastFetch[weatherEntityId] = now
    val cands = linkedSetOf<String>()
    // Prefer LAN FramePad server 10.1.1.31 directly instead of timing out on HAOS host:61209
    if (activeCfg.baseUrl.contains("10.1.1.")) {
      cands.add("http://10.1.1.31:61209/display/weather")
    }
    deriveServerWeatherUrl(activeCfg)?.let { cands.add(it) }
    Thread {
      for (url in cands) {
        val parsed = runCatching {
          val req = okhttp3.Request.Builder().url(url).get().build()
          com.framepad.data.network.HttpClientFactory.shared.newBuilder()
            .connectTimeout(3, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(4, java.util.concurrent.TimeUnit.SECONDS)
            .build()
            .newCall(req).execute().use { resp ->
              if (!resp.isSuccessful) return@use emptyList()
              val body = resp.body?.string().orEmpty()
              val root = json.parseToJsonElement(body).jsonObject
              val arr = root["hourly"] as? JsonArray ?: return@use emptyList()
              val todayStr = java.time.LocalDate.now().toString()
              arr.mapNotNull { el ->
                val obj = el as? JsonObject ?: return@mapNotNull null
                val hm = obj.str("time") ?: return@mapNotNull null
                val dtIso = if (hm.length == 5 && ':' in hm) "${todayStr}T${hm}:00+08:00" else hm
                val temp = obj.str("temp")?.toDoubleOrNull()
                val hum = obj.str("humidity")?.toDoubleOrNull()
                val prc = obj.str("precip")?.toDoubleOrNull()
                val cond = obj.str("condition") ?: "cloudy"
                HaosWeatherForecastItem(dtIso, cond, temp, temp, prc, null, hum)
              }
            }
        }.getOrDefault(emptyList())
        if (parsed.size >= 3) {
          hourlyForecastCache[weatherEntityId] = parsed
          publishSnapshot(activeCfg)
          break
        }
      }
    }.apply { isDaemon = true; name = "fp-wx-fallback" }.start()
  }

  private fun parseForecastResponse(resultEl: kotlinx.serialization.json.JsonElement, entityId: String): List<HaosWeatherForecastItem> {
    return runCatching {
      val respObj = resultEl.jsonObject["response"]?.jsonObject ?: return emptyList()
      val arr = respObj[entityId]?.jsonObject?.get("forecast") as? JsonArray ?: return emptyList()
      parseForecastArray(arr)
    }.getOrDefault(emptyList())
  }

  private fun parseForecastArray(arr: JsonArray?): List<HaosWeatherForecastItem> {
    if (arr == null) return emptyList()
    return arr.mapNotNull { el ->
      val obj = el as? JsonObject ?: return@mapNotNull null
      val dt = obj.str("datetime") ?: return@mapNotNull null
      val cond = obj.str("condition") ?: "cloudy"
      val high = (obj.str("temperature") ?: obj.str("native_temperature"))?.toDoubleOrNull()
      val low = (obj.str("templow") ?: obj.str("native_templow"))?.toDoubleOrNull()
      val precip = (obj.str("precipitation") ?: obj.str("native_precipitation"))?.toDoubleOrNull()
      val wind = obj.str("wind_bearing")
      val hum = obj.str("humidity")?.toDoubleOrNull()
      HaosWeatherForecastItem(dt, cond, high, low, precip, wind, hum)
    }
  }

  internal fun buildWeatherDetail(dto: HaosStateDto): HaosWeatherDetail {
    val attrs = dto.attributes
    val tempUnit = attrs.str("temperature_unit") ?: "°C"
    val tempVal = attrs.str("temperature")
    val condDesc = attrs.str("condition_desc") ?: translateWeatherState(dto.state)
    val hum = attrs.str("humidity")?.let { "$it%" }
    val pressure = attrs.str("pressure")?.let { "$it ${attrs.str("pressure_unit") ?: "hPa"}" }
    val windBear = attrs.str("wind_bearing").orEmpty()
    val windSpd = attrs.str("wind_speed")?.let { "$it ${attrs.str("wind_speed_unit") ?: "km/h"}" }.orEmpty()
    val windTxt = listOf(windBear, windSpd).filter { it.isNotBlank() }.joinToString(" ").ifBlank { null }
    val vis = attrs.str("visibility")?.let { "$it ${attrs.str("visibility_unit") ?: "km"}" }
    val sunAttrs = stateMap["sun.sun"]?.attributes
    val sunrise = sunAttrs?.str("next_rising")?.let { formatLocalClockTime(it) }
    val sunset = sunAttrs?.str("next_setting")?.let { formatLocalClockTime(it) }
    val shortIdx = (attrs?.get("indexes_short") as? JsonObject)?.entries
      ?.mapNotNull { (k, v) -> v.jsonPrimitive.contentOrNull?.takeIf { it.isNotBlank() }?.let { k to it } }
      ?.take(12)
      .orEmpty()
    val attrDaily = parseForecastArray(attrs?.get("forecast") as? JsonArray)
    val daily = dailyForecastCache[dto.entityId]?.takeIf { it.isNotEmpty() } ?: attrDaily
    val hourly = hourlyForecastCache[dto.entityId].orEmpty()

    return HaosWeatherDetail(
      entityId = dto.entityId,
      title = attrs.str("friendly_name") ?: dto.entityId.substringAfter('.'),
      condition = dto.state,
      conditionDesc = condDesc,
      temperatureText = tempVal?.let { "$it$tempUnit" } ?: "--",
      humidityPct = hum,
      pressureText = pressure,
      windText = windTxt,
      visibilityText = vis,
      aqi = attrs.str("aqi"),
      sunriseText = sunrise,
      sunsetText = sunset,
      forecastMinutely = attrs.str("forecast_minutely"),
      forecastHourlyTip = attrs.str("forecast_hourly"),
      forecastKeypoint = attrs.str("forecast_keypoint"),
      updatedTime = attrs.str("updated_time"),
      shortIndexes = shortIdx,
      dailyForecasts = daily,
      hourlyForecasts = hourly
    )
  }

  private fun formatLocalClockTime(iso: String): String? {
    return runCatching {
      OffsetDateTime.parse(iso)
        .atZoneSameInstant(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("HH:mm:ss"))
    }.getOrNull()
  }

  private fun normalizePowerDeviceName(raw: String): String {
    var s = raw.replace(Regex("\\s+"), " ").trim()
    val cutTokens = listOf(" 功耗参数", " 电功率", " 功率", " 电源", " 日电量", " 月电量", " 耗电量")
    for (tok in cutTokens) {
      val idx = s.indexOf(tok)
      if (idx > 0) s = s.substring(0, idx)
    }
    return s.trim()
  }

  internal fun buildEnergySummary(topologyJson: String = "{}"): HaosEnergySummary? {
    fun sensorDouble(containsToken: String): Double? = stateMap.values
      .firstOrNull { it.entityId.startsWith("sensor.") && containsToken in it.entityId && it.state != "unavailable" && it.state != "unknown" }
      ?.state?.toDoubleOrNull()

    fun sensorStr(containsToken: String): String? = stateMap.values
      .firstOrNull { it.entityId.startsWith("sensor.") && containsToken in it.entityId && it.state != "unavailable" && it.state != "unknown" }
      ?.state?.trim()?.takeIf { it.isNotEmpty() }

    val lastDay = sensorDouble("last_electricity_usage_")
    val monthKwh = sensorDouble("month_electricity_usage_")
    val monthCharge = sensorDouble("month_electricity_charge_")
    val monthEst = sensorDouble("benyue_yueji_feiyong")
    val yearKwh = sensorDouble("yearly_electricity_usage_")
    val yearCharge = sensorDouble("yearly_electricity_charge_")
    val balance = sensorDouble("electricity_charge_balance_")
    val tier = sensorStr("dangqian_jieti")
    val tier1Rem = sensorStr("diyi_jieti_yuliang")?.let { "${it} kWh" }
    val tier2Rem = sensorStr("dier_jieti_yuliang")?.let { "${it} kWh" }
    val peakCost = sensorDouble("fengdian_yuji_feiyong")
    val valleyCost = sensorDouble("gudian_yuji_feiyong")
    val peakPrice = sensorStr("feng_dianjia")
    val valleyPrice = sensorStr("gu_dianjia")

    // Collect today/month kWh keyed by normalized device name
    val todayKwhMap = mutableMapOf<String, Double>()
    val monthKwhMap = mutableMapOf<String, Double>()
    stateMap.values.forEach { dto ->
      if (!dto.entityId.startsWith("sensor.")) return@forEach
      val valNum = dto.state.toDoubleOrNull()?.takeIf { it.isFinite() } ?: return@forEach
      val fn = dto.attributes.str("friendly_name") ?: return@forEach
      if (dto.entityId.endsWith("_power_cost_today") || ("日电量" in fn && "昨日" !in fn)) {
        val key = normalizePowerDeviceName(fn)
        todayKwhMap.putIfAbsent(key, valNum)
      } else if (dto.entityId.endsWith("_power_cost_month") || "月电量" in fn) {
        val key = normalizePowerDeviceName(fn)
        monthKwhMap.putIfAbsent(key, valNum)
      }
    }

    // Deduplicated live power sensors (skip number.* thresholds, *_electric_power_2, and prefer _cn_ when both integrations exist)
    val chosenPowerByDevice = linkedMapOf<String, Pair<HaosStateDto, Double>>()
    val candidates = stateMap.values
      .filter { dto ->
        dto.entityId.startsWith("sensor.") &&
          dto.state != "unavailable" && dto.state != "unknown" &&
          !dto.entityId.endsWith("electric_power_2") &&
          (dto.attributes.str("device_class")?.equals("power", true) == true ||
            dto.attributes.str("unit_of_measurement").equals("W", true) ||
            "electric_power" in dto.entityId)
      }
      .sortedWith(
        compareBy<HaosStateDto>(
          { if ("_cn_" in it.entityId) 0 else 1 },
          { it.entityId }
        )
      )

    for (dto in candidates) {
      val watts = dto.state.toDoubleOrNull()?.takeIf { it.isFinite() } ?: continue
      val unit = dto.attributes.str("unit_of_measurement") ?: "W"
      val normalizedWatts = if (unit.equals("kW", true)) watts * 1000.0 else watts
      val rawName = dto.attributes.str("friendly_name") ?: dto.entityId.substringAfter('.')
      val devName = normalizePowerDeviceName(rawName)
      if (devName.isBlank()) continue
      val existing = chosenPowerByDevice[devName]
      if (existing == null || (existing.second == 0.0 && normalizedWatts > 0.0 && "_cn_" !in existing.first.entityId)) {
        chosenPowerByDevice[devName] = dto to normalizedWatts
      }
    }

    val topology = runCatching {
      json.decodeFromString<PowerTopologyConfig>(topologyJson.ifBlank { "{}" })
    }.getOrDefault(PowerTopologyConfig())

    val baseItems = chosenPowerByDevice.entries.map { (name, pair) ->
      val (dto, watts) = pair
      Triple(name, dto.entityId, kotlin.math.round(watts * 10.0) / 10.0)
    }
    val validIds = baseItems.map { it.second }.toSet()
    val idToName = baseItems.associate { it.second to it.first }
    val excludedSet = topology.excluded.filter { it in validIds }.toSet()

    fun resolveDirectParent(childId: String): String? {
      if (childId in excludedSet) return null
      // Walk up past any excluded parent so non-excluded children don't silently vanish from totalPowerWatts
      var cand = topology.parents[childId]?.trim()?.takeIf { it.isNotEmpty() && it != childId && it in validIds }
        ?: return null
      val visited = hashSetOf(childId)
      while (cand in excludedSet) {
        if (!visited.add(cand)) return null
        cand = topology.parents[cand]?.trim()?.takeIf { it.isNotEmpty() && it != cand && it in validIds }
          ?: return null
      }
      // Guard against cycles across the entire ancestor chain
      val chainSeen = HashSet(visited).apply { add(cand) }
      var cur: String? = topology.parents[cand]?.trim()?.takeIf { it in validIds }
      while (cur != null) {
        if (!chainSeen.add(cur)) return null
        cur = topology.parents[cur]?.trim()?.takeIf { it in validIds }
      }
      return cand
    }

    val directParentMap = baseItems.associate { (_, eid, _) -> eid to resolveDirectParent(eid) }
    val childrenByParent = mutableMapOf<String, MutableList<Pair<String, Double>>>()
    baseItems.forEach { (_, eid, watts) ->
      if (eid !in excludedSet) {
        val pid = directParentMap[eid]
        if (pid != null) {
          childrenByParent.getOrPut(pid) { mutableListOf() }.add(eid to watts)
        }
      }
    }

    val powerDevices = baseItems
      .map { (name, eid, watts) ->
        val parentId = directParentMap[eid]
        val isExcl = eid in excludedSet
        val childList = childrenByParent[eid].orEmpty()
        val childSum = kotlin.math.round(childList.sumOf { it.second } * 10.0) / 10.0
        val unaccounted = if (childList.isNotEmpty()) {
          kotlin.math.round((watts - childSum).coerceAtLeast(0.0) * 10.0) / 10.0
        } else null
        HaosPowerDevice(
          name = name,
          entityId = eid,
          powerWatts = watts,
          todayKwh = todayKwhMap[name],
          monthKwh = monthKwhMap[name],
          areaName = resolveAreaName(eid),
          parentEntityId = parentId,
          parentName = parentId?.let { idToName[it] },
          isExcluded = isExcl,
          childrenCount = childList.size,
          childrenWatts = childSum,
          unaccountedWatts = unaccounted
        )
      }
      .sortedWith(compareByDescending<HaosPowerDevice> { it.powerWatts }.thenByDescending { it.monthKwh ?: 0.0 }.thenBy { it.name })

    val hasGrid = lastDay != null || monthKwh != null || monthCharge != null || yearKwh != null
    if (!hasGrid && powerDevices.isEmpty()) return null

    val rawSumW = kotlin.math.round(powerDevices.sumOf { it.powerWatts } * 10.0) / 10.0
    val totalW = kotlin.math.round(powerDevices.filter { it.countsTowardTotal }.sumOf { it.powerWatts } * 10.0) / 10.0
    val dedupW = kotlin.math.round((rawSumW - totalW).coerceAtLeast(0.0) * 10.0) / 10.0
    return HaosEnergySummary(
      totalPowerWatts = totalW,
      rawSumPowerWatts = rawSumW,
      deduplicatedWatts = dedupW,
      lastDayKwh = lastDay,
      monthKwh = monthKwh,
      monthChargeCny = monthCharge,
      monthEstimateCny = monthEst,
      yearKwh = yearKwh,
      yearChargeCny = yearCharge,
      balanceCny = balance,
      currentTier = tier,
      tier1RemainKwh = tier1Rem,
      tier2RemainKwh = tier2Rem,
      peakCostCny = peakCost,
      valleyCostCny = valleyCost,
      peakPrice = peakPrice,
      valleyPrice = valleyPrice,
      powerDevices = powerDevices
    )
  }

  internal fun buildWeatherWarnings(): List<String> {
    return stateMap.values
      .filter { dto ->
        dto.entityId.startsWith("binary_sensor.") &&
          dto.entityId.endsWith("_warning") &&
          dto.state.equals("on", ignoreCase = true)
      }
      .mapNotNull { dto ->
        val raw = dto.attributes.str("title") ?: dto.attributes.str("friendly_name") ?: return@mapNotNull null
        raw.trim().takeIf { it.isNotEmpty() }
      }
      .distinct()
  }

  internal fun buildAppliancesSummary(
    applianceEntities: Map<String, List<HaosRichEntity>> = emptyMap(),
    resolvedRoles: Map<String, String> = emptyMap(),
    discoveredDevices: List<HaosDiscoveredDevice> = emptyList()
  ): HaosAppliancesSummary? {
    fun validState(id: String): HaosStateDto? =
      stateMap[id]?.takeIf { it.state != "unavailable" && it.state != "unknown" && it.state.isNotBlank() }

    fun findActiveBySuffix(vararg suffixes: String): HaosStateDto? =
      stateMap.values.firstOrNull { dto ->
        dto.state != "unavailable" && dto.state != "unknown" && dto.state.isNotBlank() &&
          suffixes.any { suf -> dto.entityId.endsWith(suf) }
      }

    fun validRoleOrSuffix(roleKey: String, vararg fallbackSuffixes: String): HaosStateDto? {
      val boundId = resolvedRoles[roleKey]
      if (!boundId.isNullOrBlank()) {
        validState(boundId)?.let { return it }
      }
      return findActiveBySuffix(*fallbackSuffixes)
    }

    val list = mutableListOf<HaosApplianceItem>()

    val washerRun = validRoleOrSuffix("washer.run_status", "_run_status", "_washer")
    if (washerRun != null) {
      val runVal = washerRun.state.lowercase()
      val isRunning = runVal in setOf("washing", "spinning", "rinsing", "drying", "busy", "running")
      val statusTxt = when (runVal) {
        "washing" -> "洗涤中"
        "rinsing" -> "漂洗中"
        "spinning" -> "脱水中"
        "drying" -> "烘干中"
        "idle", "standby", "off" -> "待机"
        "delay" -> "预约中"
        "paused", "pause" -> "已暂停"
        else -> washerRun.state
      }
      val leftMin = validRoleOrSuffix("washer.left_time", "_left_time", "_remaining_time")?.state?.toIntOrNull()
      val mode = resolvedRoles["washer.mode"]?.let { validState(it)?.state }
        ?: applianceEntities["washer"].orEmpty().firstOrNull { it.domain == "select" && "mode" in it.entityId.lowercase() }?.state
        ?: stateMap.values.firstOrNull {
          it.entityId.startsWith("select.") && "mode" in it.entityId && "mibx" in it.entityId && it.state != "unavailable"
        }?.state
      val detail = listOfNotNull(
        leftMin?.takeIf { it > 0 }?.let { "剩余 ${it} 分钟" },
        mode?.takeIf { it.isNotBlank() && it != "unknown" }?.let { "模式 $it" }
      ).joinToString(" · ").ifBlank { "门锁已就绪" }
      val pauseBtn = resolvedRoles["washer.pause"]
        ?: stateMap.keys.firstOrNull { it.startsWith("button.") && "mibx" in it && it.endsWith("_pause") }
      val startBtn = resolvedRoles["washer.start"]
        ?: stateMap.keys.firstOrNull { it.startsWith("button.") && "mibx" in it && it.endsWith("_start_wash") }
      val switchId = resolvedRoles["washer.power"]
        ?: stateMap.keys.firstOrNull { it.startsWith("switch.") && "mibx" in it && it.endsWith("_switch_status") }
      list.add(
        HaosApplianceItem(
          title = "洗衣机",
          statusText = statusTxt,
          detailText = detail,
          isActive = isRunning,
          category = "washer",
          rawState = runVal,
          pauseButtonEntityId = pauseBtn,
          startButtonEntityId = startBtn,
          switchEntityId = switchId
        )
      )
    }

    val heaterOut = validRoleOrSuffix("heater.out_temp", "_outwatertemp")?.state
    val heaterIn = validRoleOrSuffix("heater.in_temp", "_inwatertemp")?.state
    val heaterTargetNum = validRoleOrSuffix("heater.target_temp", "_targettemp")
    val heaterTarget = heaterTargetNum?.state
    val heaterFlame = validRoleOrSuffix("heater.flame", "_flamestatus")?.state?.equals("on", true) == true
    val heaterFlow = validRoleOrSuffix("heater.flow", "_flowstatus")?.state?.equals("on", true) == true
    val heaterSwitch = resolvedRoles["heater.power"]?.let { validState(it) }
      ?: stateMap.values.firstOrNull {
        "haier_" in it.entityId && it.entityId.endsWith("_onoffstatus") &&
          it.state != "unavailable" && it.state != "unknown"
      }
    if (heaterOut != null || heaterTarget != null || heaterSwitch != null) {
      val statusTxt = when {
        heaterSwitch?.state.equals("off", true) -> "已关机"
        heaterFlame -> "🔥 加热中"
        heaterFlow -> "💧 用水中"
        else -> "待机保温"
      }
      val modeTxt = stateMap.values.firstOrNull { "haier_" in it.entityId && it.entityId.endsWith("_scourstate") && it.state != "unavailable" }?.state
        ?: applianceEntities["heater"].orEmpty().firstOrNull { it.domain == "select" && it.state != "unavailable" }?.state
      val detail = listOfNotNull(
        heaterOut?.let { "出水 ${it}°C" },
        heaterTarget?.let { "设定 ${it}°C" },
        heaterIn?.let { "进水 ${it}°C" },
        modeTxt
      ).joinToString(" · ")
      list.add(
        HaosApplianceItem(
          title = "燃气热水器",
          statusText = statusTxt,
          detailText = detail,
          isActive = heaterFlame || heaterFlow,
          category = "heater",
          rawState = if (heaterFlame) "heating" else "idle",
          targetTempC = heaterTarget?.toDoubleOrNull()?.roundToInt(),
          tempNumberEntityId = heaterTargetNum?.entityId?.takeIf { it.startsWith("number.") },
          switchEntityId = heaterSwitch?.entityId
        )
      )
    }

    // Yuba (Zinguo bath heater)
    val yubaMain = validState("switch.zinguo_b5m_3d31_switch_status") ?: validState("switch.zinguo_cn_621265156_b5m_on_p_2_1")
    val yubaHeat1 = validState("switch.zinguo_b5m_3d31_heating") ?: validState("switch.zinguo_cn_621265156_b5m_heating_p_3_6")
    val yubaHeat2 = validState("switch.zinguo_b5m_3d31_heating_2") ?: validState("switch.zinguo_cn_621265156_b5m_heating_p_3_13")
    val yubaBlow = validState("switch.zinguo_b5m_3d31_blow") ?: validState("switch.zinguo_cn_621265156_b5m_blow_p_3_7")
    val yubaVent = validState("switch.zinguo_b5m_3d31_ventilation") ?: validState("switch.zinguo_cn_621265156_b5m_ventilation_p_3_8")
    val yubaLight = validState("light.zinguo_cn_621265156_b5m_s_4_light") ?: validState("light.zinguo_b5m_3d31_switch_status")
    val yubaTemp = validState("sensor.zinguo_b5m_3d31_temperature") ?: validState("sensor.zinguo_cn_621265156_b5m_temperature_p_3_5")
    if (yubaMain != null || yubaHeat1 != null || yubaTemp != null) {
      val activeModes = buildList {
        if (yubaHeat1?.state.equals("on", true)) add("暖风1")
        if (yubaHeat2?.state.equals("on", true)) add("暖风2")
        if (yubaBlow?.state.equals("on", true)) add("吹风")
        if (yubaVent?.state.equals("on", true)) add("换气")
        if (yubaLight?.state.equals("on", true)) add("照明")
      }
      val anyOn = activeModes.isNotEmpty() || yubaMain?.state.equals("on", true)
      val statusTxt = if (activeModes.isNotEmpty()) activeModes.joinToString("+") else if (yubaMain?.state.equals("on", true)) "已开机" else "待机"
      val detail = listOfNotNull(
        yubaTemp?.state?.let { "浴室 ${it}°C" },
        validState("select.zinguo_b5m_3d31_link")?.state?.takeIf { it != "Noset" }?.let { "联动 $it" }
      ).joinToString(" · ").ifBlank { "照明 / 暖风 / 吹风 / 换气" }
      list.add(
        HaosApplianceItem(
          title = "卫生间浴霸",
          statusText = statusTxt,
          detailText = detail,
          isActive = anyOn,
          category = "yuba",
          rawState = if (anyOn) "on" else "off",
          switchEntityId = (yubaHeat1 ?: yubaMain)?.entityId,
          lightEntityId = yubaLight?.entityId
        )
      )
    }

    // Kitchen Hood & Gas Stove (Mijia cykj.hood)
    val hoodSwitch = validState("switch.cykj_cn_752673387_jyj22_on_p_2_1")
      ?: stateMap.values.firstOrNull { "cykj_" in it.entityId && it.entityId.startsWith("switch.") && it.entityId.endsWith("_on_p_2_1") }
    val hoodFan = validState("fan.cykj_cn_752673387_jyj22_s_3_fan_control")
      ?: validState("fan.cykj_jyj22_27bc_switch_status")
    val hoodLight = validState("light.cykj_cn_752673387_jyj22_s_6_light")
      ?: validState("light.cykj_jyj22_27bc_switch_status")
    val leftStove = stateMap.values.firstOrNull { "cykj_" in it.entityId && "left_stove_level" in it.entityId }
    val rightStove = stateMap.values.firstOrNull { "cykj_" in it.entityId && "right_stove_level" in it.entityId }
    val kitchenPm = validState("sensor.cykj_cn_752673387_jyj22_pm2_5_density_p_4_4")
      ?: validState("sensor.cykj_jyj22_27bc_pm25_density")
    if (hoodSwitch != null || hoodFan != null || leftStove != null || kitchenPm != null) {
      val leftOn = leftStove != null && !leftStove.state.equals("close", true) && !leftStove.state.equals("0", true) && leftStove.state != "unknown"
      val rightOn = rightStove != null && !rightStove.state.equals("close", true) && !rightStove.state.equals("0", true) && rightStove.state != "unknown"
      val fanOn = hoodFan?.state.equals("on", true) || hoodSwitch?.state.equals("on", true)
      val pct = hoodFan?.attributes?.str("percentage")?.toDoubleOrNull()?.roundToInt()
      val statusTxt = when {
        leftOn || rightOn -> "🔥 燃气灶使用中"
        fanOn -> "💨 净烟机 ${pct ?: 0}%"
        hoodLight?.state.equals("on", true) -> "💡 照明开启"
        else -> "待机"
      }
      val detail = listOfNotNull(
        kitchenPm?.state?.let { "PM2.5 ${it}μg/m³" },
        leftStove?.takeIf { leftOn }?.let { "左灶 ${it.state}" },
        rightStove?.takeIf { rightOn }?.let { "右灶 ${it.state}" },
        validState("switch.cykj_jyj22_27bc_hood_stove_switch")?.state?.let { if (it.equals("on", true)) "烟灶联动" else null }
      ).joinToString(" · ").ifBlank { "烟机 / 燃气灶实时监测" }
      list.add(
        HaosApplianceItem(
          title = "净烟机 · 燃气灶",
          statusText = statusTxt,
          detailText = detail,
          isActive = fanOn || leftOn || rightOn,
          category = "kitchen_stove",
          rawState = if (leftOn || rightOn) "cooking" else if (fanOn) "fan_on" else "idle",
          switchEntityId = hoodSwitch?.entityId,
          fanEntityId = hoodFan?.entityId,
          lightEntityId = hoodLight?.entityId
        )
      )
    }

    val printStatus = findActiveBySuffix("_print_status")
    if (printStatus != null) {
      val stLower = printStatus.state.lowercase()
      val active = stLower in setOf("running", "printing", "prepare", "pause", "paused")
      val progress = findActiveBySuffix("_print_progress")?.state?.toDoubleOrNull()?.roundToInt()
      val remMin = findActiveBySuffix("_remaining_time")?.state?.toIntOrNull()
      val nozzle = findActiveBySuffix("_nozzle_temperature")?.state
      val bed = findActiveBySuffix("_bed_temperature")?.state
      val taskName = findActiveBySuffix("_task_name")?.state
      val statusTxt = when (stLower) {
        "running", "printing" -> "打印中 ${progress ?: 0}%"
        "prepare" -> "准备中"
        "pause", "paused" -> "已暂停 ${progress ?: 0}%"
        "finish", "finished" -> "已完成"
        "idle" -> "待机"
        else -> printStatus.state
      }
      val detail = listOfNotNull(
        taskName?.takeIf { it.isNotBlank() && it != "unknown" },
        remMin?.takeIf { it > 0 }?.let { "剩 ${it} 分钟" },
        nozzle?.let { "喷嘴 ${it}°C" },
        bed?.let { "热床 ${it}°C" }
      ).joinToString(" · ")
      val printerTitle = printStatus.attributes.str("friendly_name")
        ?.replace(" 打印状态", "")?.replace(" print_status", "")?.trim()
        ?.takeIf { it.isNotBlank() }
        ?: if ("a1_" in printStatus.entityId.lowercase()) "拓竹 A1 打印机" else "3D 打印机"
      list.add(HaosApplianceItem(printerTitle, statusTxt, detail, isActive = active, category = "printer", rawState = stLower))
    } else {
      val inkjetCandidates = stateMap.values.filter { dto ->
        val id = dto.entityId.lowercase()
        dto.state != "unavailable" && dto.state != "unknown" &&
          dto.entityId.startsWith("sensor.") &&
          ("hannto_" in id || "printer_state" in id) &&
          (id.contains("_status_p_") || id.endsWith("_printer_state") || id.contains("_printer_state_p_"))
      }
      val inkjetStatus = inkjetCandidates.firstOrNull { "_status_p_" in it.entityId.lowercase() }
        ?: inkjetCandidates.firstOrNull()
      if (inkjetStatus != null) {
        val rawState = inkjetStatus.state.trim()
        val stLower = rawState.lowercase()
        val stDisplay = when (stLower) {
          "sleep" -> "休眠"
          "idle", "standby" -> "待机"
          "printing", "busy", "running" -> "打印中"
          else -> rawState
        }
        val active = stLower in setOf("printing", "busy", "running", "copying", "scanning") || "打印中" in rawState
        val nameRaw = inkjetStatus.attributes.str("friendly_name").orEmpty()
          .substringBefore('*')
          .replace("打印机 工作状态", "")
          .replace("工作状态", "")
          .replace("  ", " ")
          .trim()
          .ifBlank { "打印机" }
        val categoryTxt = stateMap.values.firstOrNull {
          it.entityId.startsWith("sensor.") && "printer_category" in it.entityId.lowercase() && it.state != "unavailable"
        }?.state?.takeIf { it != "unknown" && it.isNotBlank() }
        list.add(
          HaosApplianceItem(
            title = nameRaw,
            statusText = stDisplay,
            detailText = categoryTxt ?: "打印机状态监测",
            isActive = active,
            category = "printer",
            rawState = stLower
          )
        )
      }
    }

    val upsStatus = validState("sensor.qnapups_status_2") ?: validState("sensor.qnapups_status")
    val upsCharge = validState("sensor.qnapups_battery_charge_2") ?: validState("sensor.qnapups_battery_charge")
    val upsLoad = validState("sensor.qnapups_load_2") ?: validState("sensor.qnapups_load")
    val upsVolt = validState("sensor.qnapups_output_voltage")
    if (upsStatus != null || upsCharge != null) {
      val onBattery = "OB" in upsStatus?.state.orEmpty() || "Disch" in upsStatus?.state.orEmpty()
      val detail = listOfNotNull(
        upsCharge?.let { "电池 ${it.state}%" },
        upsLoad?.let { "负载 ${it.state}%" },
        upsVolt?.let { "${it.state}V" }
      ).joinToString(" · ")
      list.add(
        HaosApplianceItem(
          title = "NAS UPS 电源",
          statusText = if (onBattery) "⚠ 电池供电" else (upsStatus?.state ?: "Online"),
          detailText = detail,
          isActive = onBattery,
          category = "ups",
          rawState = if (onBattery) "on_battery" else "online"
        )
      )
    }

    // Home Network (prefer active WAN router like iKuai or taught monitor when pfSense acts as bypass LAN gateway)
    val roleNet = resolvedRoles["network.wan_monitor"]?.let { validState(it) }
    val ikuaiWanIp = findActiveBySuffix("ikuai_wan_ip")
    val ikuaiWanUp = ikuaiWanIp?.state?.let { '.' in it && it != "0.0.0.0" } == true
    val wanStatus = findActiveBySuffix("_wan_status_2") ?: findActiveBySuffix("_wan_status")
    val lanGw = findActiveBySuffix("_langw_status_2") ?: findActiveBySuffix("_langw2_status_2")
    val lanGwOk = lanGw == null || lanGw.state.equals("online", true) || lanGw.state.equals("up", true)
    val netOk = when {
      roleNet != null -> ('.' in roleNet.state && roleNet.state != "0.0.0.0") || roleNet.state.equals("up", true) || roleNet.state.equals("online", true) || roleNet.state.equals("on", true)
      ikuaiWanIp != null -> ikuaiWanUp && lanGwOk
      else -> (wanStatus == null || wanStatus.state.equals("up", true) || wanStatus.state.equals("online", true)) && lanGwOk
    }
    val netTxt = when {
      roleNet != null -> "${roleNet.attributes.str("friendly_name") ?: "WAN"} ${roleNet.state}"
      ikuaiWanIp != null -> listOfNotNull(
        "iKuai ${ikuaiWanIp.state}",
        lanGw?.let { "网关 ${it.state}" }
      ).joinToString(" · ")
      wanStatus != null || lanGw != null -> listOfNotNull(
        wanStatus?.let { "WAN ${it.state}" },
        lanGw?.let { "网关 ${it.state}" }
      ).joinToString(" · ")
      else -> null
    }

    val rainHit = stateMap.values.any { dto ->
      val fn = dto.attributes.str("friendly_name").orEmpty()
      ("雨水" in fn || "雨感" in fn || "rain" in dto.entityId.lowercase()) &&
        dto.state.equals("on", true)
    }
    val openWinCnt = stateMap.values.count { dto ->
      dto.entityId.startsWith("binary_sensor.") &&
        dto.attributes.str("device_class")?.equals("window", true) == true &&
        dto.state.equals("on", true)
    }

    return if (list.isEmpty() && netTxt == null) null else HaosAppliancesSummary(
      items = list,
      networkStatusText = netTxt,
      networkHealthy = netOk,
      rainDetected = rainHit,
      openWindowsCount = openWinCnt
    )
  }

  internal fun buildMediaPlayers(): List<HaosMediaPlayer> = stateMap.values
    .filter { it.entityId.startsWith("media_player.") && it.state != "unavailable" }
    .map { dto ->
      val attrs = dto.attributes
      val srcList = (attrs?.get("source_list") as? JsonArray)
        ?.mapNotNull { it.jsonPrimitive.contentOrNull }
        .orEmpty()
      HaosMediaPlayer(
        entityId = dto.entityId,
        name = attrs.str("friendly_name")?.trim().orEmpty().ifBlank { dto.entityId.substringAfter('.') },
        state = dto.state,
        volumeLevel = attrs.str("volume_level")?.toFloatOrNull(),
        isMuted = attrs?.get("is_volume_muted")?.jsonPrimitive?.contentOrNull?.equals("true", true),
        mediaTitle = attrs.str("media_title"),
        source = attrs.str("source"),
        sourceList = srcList,
        areaName = resolveAreaName(dto.entityId)
      )
    }
    .sortedWith(
      compareBy<HaosMediaPlayer>(
        { if (it.sourceList.isNotEmpty()) 0 else 1 },
        { if ("_cn_" in it.entityId) 0 else 1 },
        { it.name }
      )
    )

  private fun buildScenesAndAutomations(): List<HaosRichEntity> = stateMap.values
    .filter { dto ->
      val dom = dto.entityId.substringBefore('.')
      dom in setOf("scene", "script", "automation") && dto.state != "unavailable"
    }
    .map(::toRichEntity)
    .sortedWith(
      compareBy<HaosRichEntity>(
        { when (it.domain) { "scene" -> 0; "script" -> 1; else -> 2 } },
        { it.friendlyName }
      )
    )

  private fun buildNotifyTargets(): List<HaosControlEntity> = stateMap.values
    .filter { dto ->
      val id = dto.entityId.lowercase()
      dto.entityId.startsWith("notify.") &&
        dto.state != "unavailable" &&
        listOf("_set_ac_", "_start_check", "_sync_manual", "_play_text", "_execute_text", "_emit_virtual").none { it in id }
    }
    .sortedBy { it.entityId }
    .map { toControlEntity(it) }

  internal fun buildRouterStats(): HaosRouterStats? {
    fun validVal(idSuffix: String): String? = stateMap.values
      .firstOrNull { it.entityId.endsWith(idSuffix, true) && it.state != "unavailable" && it.state != "unknown" && it.state.isNotBlank() }
      ?.state

    val wanIp = validVal("ikuai_wan_ip")
    val wanUptime = validVal("ikuai_wan_uptime")
    val up = stateMap["sensor.ikuai_upload"]?.let { s ->
      if (s.state != "unavailable" && s.state != "unknown") "${s.state}${s.attributes.str("unit_of_measurement").orEmpty()}" else null
    }
    val down = stateMap["sensor.ikuai_download"]?.let { s ->
      if (s.state != "unavailable" && s.state != "unknown") "${s.state}${s.attributes.str("unit_of_measurement").orEmpty()}" else null
    }
    val reButton = stateMap.keys.firstOrNull { it == "button.ikuai_reconnect_wan" }

    val gateways = stateMap.values
      .filter { dto ->
        dto.entityId.startsWith("sensor.") &&
          "_gateway_" in dto.entityId &&
          dto.entityId.endsWith("_status_2") &&
          dto.state != "unavailable"
      }
      .map { dto ->
        val gwToken = dto.entityId.removePrefix("sensor.").removeSuffix("_status_2")
        val delay = stateMap["sensor.${gwToken}_delay_2"]?.state?.takeIf { it != "unavailable" && it != "unknown" }
        val loss = stateMap["sensor.${gwToken}_loss_2"]?.state?.takeIf { it != "unavailable" && it != "unknown" }
        val gwName = dto.attributes.str("friendly_name")?.replace("pfsense Gateway ", "")?.replace(" status", "")?.trim()
          ?: gwToken.substringAfter("gateway_").uppercase()
        val metric = listOfNotNull(delay?.let { "${it}ms" }, loss?.let { "丢包 ${it}%" }).joinToString(" · ")
        Triple(gwName, dto.state, metric)
      }

    if (wanIp == null && gateways.isEmpty()) return null
    return HaosRouterStats(
      routerName = if (wanIp != null) "iKuai + pfSense 路由集群" else "pfSense 网关路由",
      wanIp = wanIp,
      wanUptime = wanUptime,
      uploadRate = up,
      downloadRate = down,
      reconnectButtonId = reButton,
      gateways = gateways
    )
  }

  private fun toRichEntity(dto: HaosStateDto): HaosRichEntity {
    val domain = dto.entityId.substringBefore('.')
    val attrs = dto.attributes
    val fn = attrs.str("friendly_name")?.trim().orEmpty().ifBlank { dto.entityId.substringAfter('.') }
    val unit = attrs.str("unit_of_measurement")?.trim().orEmpty()
    val minV = attrs.str("min")?.toDoubleOrNull() ?: attrs.str("min_temp")?.toDoubleOrNull()
    val maxV = attrs.str("max")?.toDoubleOrNull() ?: attrs.str("max_temp")?.toDoubleOrNull()
    val stepV = attrs.str("step")?.toDoubleOrNull() ?: attrs.str("target_temp_step")?.toDoubleOrNull()
    val optionsList = (attrs?.get("options") as? JsonArray ?: attrs?.get("operation_list") as? JsonArray)
      ?.mapNotNull { it.jsonPrimitive.contentOrNull }
      .orEmpty()
    val pct = attrs.str("percentage")?.toDoubleOrNull()?.roundToInt()
    return HaosRichEntity(
      entityId = dto.entityId,
      friendlyName = fn,
      domain = domain,
      state = dto.state,
      unit = unit,
      minVal = minV,
      maxVal = maxV,
      stepVal = stepV,
      options = optionsList,
      percentage = pct
    )
  }

  private fun inferDeviceCategory(
    deviceName: String,
    manufacturer: String,
    model: String,
    platforms: List<String>,
    entities: List<HaosRichEntity>
  ): String {
    val corpus = buildString {
      append(deviceName).append(' ')
      append(manufacturer).append(' ')
      append(model).append(' ')
      platforms.forEach { append(it).append(' ') }
      entities.forEach { append(it.entityId).append(' ').append(it.friendlyName).append(' ') }
    }.lowercase()
    val domains = entities.map { it.domain }.toSet()

    return when {
      "water_heater" in domains || listOf("热水器", "water_heater", "gas_water", "outwatertemp", "haier_").any { it in corpus } -> "heater"
      listOf("洗衣机", "洗烘", "烘干机", "washer", "washing_machine", "drum_clean", "mibx").any { it in corpus } ||
        ("_run_status" in corpus && "_left_time" in corpus) -> "washer"
      listOf("浴霸", "yuba", "bath_heater", "zinguo").any { it in corpus } ||
        ("heating" in corpus && ("ventilation" in corpus || "blow" in corpus)) -> "yuba"
      listOf("净烟机", "油烟机", "抽油烟机", "燃气灶", "灶具", "cooktop", "cykj", "left_stove", "right_stove").any { it in corpus } -> "kitchen_stove"
      listOf("打印机", "3d打印", "nozzle_temperature", "bed_temperature", "print_status", "bambu", "hannto", "空气净化器", "净化器", "purifier", "新风", "air_fresh", "加湿器", "humidifier", "zhimi_v6").any { it in corpus } -> "printer_env"
      "climate" in domains -> "climate"
      listOf("play_text", "execute_text_directive", "小爱音箱", "xiaoai", "lx06").any { it in corpus } -> "xiaoai_ctrl"
      "vacuum" in domains || "cover" in domains || "lawn_mower" in domains || listOf("扫地", "拖地", "窗帘").any { it in corpus } -> "cover_vacuum"
      "camera" in domains || "lock" in domains || listOf("门锁", "摄像头", "摄像机", "ptz_camera", "c302", "门窗", "水浸", "烟雾", "人在传感器", "雨感", "chuangmi", "linp_rs1").any { it in corpus } -> "security_cam"
      "nut" in platforms || listOf("qnapups", "ups ", "battery_charge").any { it in corpus } -> "ups"
      "switch" in domains && (entities.any { "electric_power" in it.entityId || it.unit.equals("W", true) } || listOf("插座", "排插", "plug", "cuco_v3", "zncz01").any { it in corpus }) -> "plugs"
      else -> "other"
    }
  }

  internal fun buildDiscoveredDevices(learned: LearnedHaosSchema = LearnedHaosSchema()): List<HaosDiscoveredDevice> {
    val grouped = linkedMapOf<String, MutableList<HaosStateDto>>()
    stateMap.values.forEach { dto ->
      val dom = dto.entityId.substringBefore('.')
      if (dom in setOf("update", "event", "sun", "zone", "person")) return@forEach
      if (dto.state == "unavailable") return@forEach
      val reg = entityRegMap[dto.entityId]
      val devId = reg?.deviceId?.takeIf { it.isNotBlank() }
        ?: ("standalone_" + dto.entityId.substringAfter('.').split('_').take(2).joinToString("_"))
      grouped.getOrPut(devId) { mutableListOf() }.add(dto)
    }

    val result = mutableListOf<HaosDiscoveredDevice>()
    for ((devKey, dtos) in grouped) {
      val devDto = deviceRegistryMap[devKey]
      val rich = dtos
        .filter { dto ->
          val reg = entityRegMap[dto.entityId]
          reg?.entityCategory != "diagnostic" || dto.entityId.substringBefore('.') == "sensor"
        }
        .map(::toRichEntity)
        .distinctBy { "${it.domain}|${it.friendlyName.replace("  ", " ")}" }
        .sortedWith(compareBy<HaosRichEntity>({ it.domain }, { it.entityId }))
      if (rich.isEmpty()) continue

      val hasUsefulDomain = rich.any {
        it.domain in setOf("switch", "light", "climate", "water_heater", "fan", "number", "select", "button", "vacuum", "cover", "lock", "text", "camera")
      } || devDto != null
      if (!hasUsefulDomain) continue

      val platforms = dtos.mapNotNull { entityRegMap[it.entityId]?.platform?.takeIf { p -> p.isNotBlank() } }.distinct()
      val areaName = dtos.firstNotNullOfOrNull { resolveAreaName(it.entityId) }
        ?: devDto?.areaId?.let { areaNameMap[it]?.removePrefix("四季经典 ")?.trim() }
      val devName = devDto?.nameByUser?.takeIf { it.isNotBlank() }
        ?: devDto?.name?.takeIf { it.isNotBlank() }
        ?: rich.first().friendlyName.substringBefore(' ').ifBlank { devKey }
      val mfg = devDto?.manufacturer.orEmpty()
      val model = devDto?.model.orEmpty()

      val autoCat = inferDeviceCategory(devName, mfg, model, platforms, rich)
      val taughtCat = learned.deviceCategoryOverrides[devKey]?.takeIf { it.isNotBlank() }
      if (taughtCat == "ignored") continue

      result.add(
        HaosDiscoveredDevice(
          deviceKey = devKey,
          name = devName,
          manufacturer = mfg,
          model = model,
          areaName = areaName,
          platforms = platforms,
          inferredCategory = taughtCat ?: autoCat,
          autoCategory = autoCat,
          isUserTaught = taughtCat != null && taughtCat != autoCat,
          entities = rich
        )
      )
    }

    return result.sortedWith(
      compareBy<HaosDiscoveredDevice>(
        { if (it.isUserTaught) 0 else 1 },
        { if (it.inferredCategory == "other") 1 else 0 },
        { it.inferredCategory },
        { it.name }
      )
    )
  }

  internal fun resolveApplianceRoles(
    applianceEntities: Map<String, List<HaosRichEntity>>,
    learned: LearnedHaosSchema = LearnedHaosSchema()
  ): Map<String, String> {
    val roles = linkedMapOf<String, String>()
    fun pick(roleKey: String, cat: String, domainFilter: Set<String>?, vararg keywords: String) {
      val bound = learned.roleBindings[roleKey]?.takeIf { stateMap.containsKey(it) }
      if (bound != null) {
        roles[roleKey] = bound
        return
      }
      val pool = applianceEntities[cat].orEmpty()
      val matched = pool.firstOrNull { ent ->
        (domainFilter == null || ent.domain in domainFilter) &&
          keywords.any { kw -> kw in ent.entityId.lowercase() || kw in ent.friendlyName.lowercase() }
      }
      if (matched != null) roles[roleKey] = matched.entityId
    }
    pick("washer.run_status", "washer", setOf("sensor", "binary_sensor"), "_run_status", "washer_state", "运行状态", "_washer")
    pick("washer.left_time", "washer", setOf("sensor", "number"), "_left_time", "remaining_time", "剩余时间", "剩余时长")
    pick("washer.pause", "washer", setOf("button"), "_pause", "pause", "暂停")
    pick("washer.start", "washer", setOf("button"), "_start_wash", "start", "开始")
    pick("washer.power", "washer", setOf("switch"), "_switch_status", "_on", "电源", "开关")
    pick("washer.mode", "washer", setOf("select"), "mode", "模式")

    pick("heater.target_temp", "heater", setOf("number", "water_heater"), "_targettemp", "target_temp", "目标水温", "设定温度")
    pick("heater.out_temp", "heater", setOf("sensor"), "_outwatertemp", "出水温度")
    pick("heater.in_temp", "heater", setOf("sensor"), "_inwatertemp", "进水温度")
    pick("heater.flame", "heater", setOf("binary_sensor"), "_flamestatus", "燃烧")
    pick("heater.flow", "heater", setOf("binary_sensor"), "_flowstatus", "水流")
    pick("heater.power", "heater", setOf("switch"), "_onoffstatus", "switch_status", "电源", "开关")
    return roles
  }

  internal fun buildApplianceEntitiesMap(discoveredDevices: List<HaosDiscoveredDevice> = emptyList()): Map<String, List<HaosRichEntity>> {
    val hiddenHeaterSuffixes = setOf("_datedd", "_datemm", "_dateyy", "_timehh", "_timemm", "_week", "_prtlversion", "_curvemanualsetsuccess", "_altitudeadaptationstatus", "_targetratedpower", "_ratedpower")
    val byCatFromDevices = mutableMapOf<String, MutableList<HaosRichEntity>>()
    discoveredDevices.forEach { dev ->
      val bucketKey = if (dev.inferredCategory == "climate") "climate_features" else dev.inferredCategory
      val bucket = byCatFromDevices.getOrPut(bucketKey) { mutableListOf() }
      dev.entities.forEach { ent ->
        val id = ent.entityId.lowercase()
        val dom = ent.domain
        if ("_indicator_light" in id || "_fault" in id) return@forEach
        if (dev.inferredCategory == "heater" && hiddenHeaterSuffixes.any { id.endsWith(it) }) return@forEach
        if (dev.inferredCategory == "climate" && (dom != "switch" || "_switch_status" in id)) return@forEach
        if (dev.inferredCategory == "washer" && id.endsWith("_2")) return@forEach
        if (dev.inferredCategory == "plugs" && (dom !in setOf("switch", "sensor") || "_switch_status_2" in id)) return@forEach
        if (dev.inferredCategory == "xiaoai_ctrl" && dom !in setOf("switch", "button", "sensor", "text", "media_player")) return@forEach
        bucket.add(ent)
      }
    }

    fun pickLegacyFallback(cat: String): List<HaosRichEntity> = stateMap.values
      .filter { dto ->
        val id = dto.entityId.lowercase()
        val dom = id.substringBefore('.')
        if (dom == "update" || dom == "event" || "_info" in id || dto.state == "unavailable") return@filter false
        when (cat) {
          "heater" -> ("haier_" in id || dom == "water_heater" || "outwatertemp" in id) && hiddenHeaterSuffixes.none { id.endsWith(it) }
          "washer" -> ("mibx" in id || "washer" in id) && !id.endsWith("_2") && !id.endsWith("_fault") && "fault" !in id.substringAfter('.')
          "yuba" -> "zinguo_" in id && ("_cn_" !in id || "heating" in id || "blow" in id || "ventilation" in id || "_on_" in id || "_s_4_light" in id || "temperature" in id)
          "kitchen_stove" -> "cykj_" in id && !id.endsWith("_fault_p_2_2") && !id.endsWith("jyj22_27bc_switch_status")
          "printer_env" -> (
            "a1_03919d" in id || "lemesh_wy0d02_43e1" in id || "zhimi_v6_a481" in id || "zhimi_cn_75293555" in id ||
              ("hannto_" in id && dom in setOf("sensor", "select", "switch", "button")) ||
              ("air_fresh" in id && dom == "fan")
            ) && "_indicator_light" !in id
          "climate_features" -> ("xiaomi_rr6r00_c3b1_" in id || "lumi_mcn02_0a57_" in id || "lumi_v2_27e9_" in id || "lumi_v2_8b62_" in id) && dom == "switch" && "_switch_status" !in id
          "security_cam" -> (
            "chuangmi_" in id || "isa_hlc7_" in id || "lumi_wbmcn1" in id || "isa_dw2hl" in id || "lumi_bmcn01" in id || "linp_rs1bb" in id ||
              "ptz_camera" in id || ("_c302_" in id && dom in setOf("switch", "binary_sensor", "sensor", "button", "light"))
            ) && dom in setOf("switch", "binary_sensor", "sensor", "button", "light", "camera")
          "plugs" -> ("cuco_v3_" in id || "zimi_zncz01_" in id) && dom in setOf("switch", "sensor") && ("_switch" in id || "_on_p_2_1" in id || "electric_power" in id) && "_switch_status_2" !in id && "_indicator" !in id
          "xiaoai_ctrl" -> ("xiaomi_lx06_" in id || "xiaomi_cn_570106609" in id || "xiaomi_cn_7013" in id) && dom in setOf("switch", "button", "sensor")
          else -> false
        }
      }
      .map(::toRichEntity)

    fun mergeCategory(cat: String): List<HaosRichEntity> {
      val combined = byCatFromDevices[cat].orEmpty() + pickLegacyFallback(cat)
      return combined
        .distinctBy { "${it.domain}|${it.friendlyName.replace("  ", " ")}" }
        .sortedWith(compareBy<HaosRichEntity>({ it.domain }, { it.entityId }))
    }

    return mapOf(
      "heater" to mergeCategory("heater"),
      "washer" to mergeCategory("washer"),
      "yuba" to mergeCategory("yuba"),
      "kitchen_stove" to mergeCategory("kitchen_stove"),
      "printer_env" to mergeCategory("printer_env"),
      "climate_features" to mergeCategory("climate_features"),
      "security_cam" to mergeCategory("security_cam"),
      "plugs" to mergeCategory("plugs"),
      "xiaoai_ctrl" to mergeCategory("xiaoai_ctrl")
    ).filterValues { it.isNotEmpty() }
  }

  private fun buildWaterLeakAlerts(): List<String> = stateMap.values
    .filter { dto ->
      dto.entityId.startsWith("binary_sensor.") &&
        (dto.attributes.str("device_class").equals("moisture", true) || "水浸" in dto.attributes.str("friendly_name").orEmpty()) &&
        "雨水" !in dto.attributes.str("friendly_name").orEmpty() &&
        dto.state.equals("on", true)
    }
    .mapNotNull { it.attributes.str("friendly_name")?.trim()?.takeIf { n -> n.isNotEmpty() } }
    .distinct()

  private fun buildSpaceZones(allControllable: List<HaosControlEntity>): List<HaosSpaceZone> {
    val zoneOrder = listOf("客厅", "餐厅", "主卧", "小屋", "奶奶屋", "厨房", "厕所", "走廊", "大阳台", "小阳台")
    val detectedNames = linkedSetOf<String>().apply {
      addAll(zoneOrder)
      areaNameMap.values.forEach { n ->
        val clean = n.removePrefix("四季经典 ").trim()
        if (clean.isNotEmpty()) add(clean)
      }
    }
    val out = mutableListOf<HaosSpaceZone>()
    for (zone in detectedNames) {
      val occSensors = stateMap.values.filter { dto ->
        dto.entityId.startsWith("binary_sensor.") &&
          dto.state != "unavailable" && dto.state != "unknown" &&
          (dto.attributes.str("device_class")?.lowercase() in setOf("occupancy", "presence", "motion") || "人在" in dto.attributes.str("friendly_name").orEmpty()) &&
          zone in dto.attributes.str("friendly_name").orEmpty()
      }
      val globalOcc = occSensors.firstOrNull { "全局" in it.attributes.str("friendly_name").orEmpty() }
      val occupied: Boolean? = when {
        globalOcc != null -> globalOcc.state.equals("on", true)
        occSensors.isNotEmpty() -> occSensors.any { it.state.equals("on", true) }
        else -> null
      }
      val roomTemp = stateMap.values.firstOrNull { dto ->
        dto.entityId.startsWith("sensor.") &&
          dto.attributes.str("device_class").equals("temperature", true) &&
          dto.state != "unavailable" && dto.state != "unknown" &&
          zone in (dto.attributes.str("friendly_name").orEmpty() + resolveAreaName(dto.entityId).orEmpty())
      }?.state?.let { "${it}°C" }
      val roomHum = stateMap.values.firstOrNull { dto ->
        dto.entityId.startsWith("sensor.") &&
          dto.attributes.str("device_class").equals("humidity", true) &&
          dto.state != "unavailable" && dto.state != "unknown" &&
          zone in (dto.attributes.str("friendly_name").orEmpty() + resolveAreaName(dto.entityId).orEmpty())
      }?.state?.let { "${it}%" }
      val winOpen = stateMap.values.any { dto ->
        dto.entityId.startsWith("binary_sensor.") &&
          dto.attributes.str("device_class").equals("window", true) &&
          dto.state.equals("on", true) &&
          zone in dto.attributes.str("friendly_name").orEmpty()
      }
      val leak = stateMap.values.any { dto ->
        dto.entityId.startsWith("binary_sensor.") &&
          (dto.attributes.str("device_class").equals("moisture", true) || "水浸" in dto.attributes.str("friendly_name").orEmpty()) &&
          "雨水" !in dto.attributes.str("friendly_name").orEmpty() &&
          dto.state.equals("on", true) &&
          zone in dto.attributes.str("friendly_name").orEmpty()
      }
      val devs = allControllable.filter { it.areaName == zone || zone in it.friendlyName }
      if (occupied != null || roomTemp != null || devs.isNotEmpty() || winOpen || leak) {
        out.add(
          HaosSpaceZone(
            name = zone,
            occupied = occupied,
            tempC = roomTemp,
            humidityPct = roomHum,
            windowOpen = winOpen,
            waterLeak = leak,
            deviceCount = devs.size,
            activeDeviceCount = devs.count { it.isActive }
          )
        )
      }
    }
    return out
  }

  internal fun hvacModeLabel(mode: String): String = when (mode.lowercase()) {
    "off" -> "关机"
    "cool" -> "制冷"
    "heat" -> "制热"
    "auto" -> "自动"
    "heat_cool" -> "冷暖"
    "dry" -> "除湿"
    "fan_only" -> "送风"
    else -> mode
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
    eventPublishJob?.cancel()
    eventPublishJob = null
    wsScope = null
    loopJob?.cancel()
    loopJob = null
    activeSocket?.cancel()
    activeSocket = null
  }

  companion object {
    suspend fun fetchSnapshotWithAreas(baseUrl: String, token: String): Result<HaosOverview> = withContext(Dispatchers.IO) {
      runCatching {
        val cleanBase = baseUrl.trim().trimEnd('/')
        require(cleanBase.isNotEmpty() && token.isNotBlank()) { "请先填写 HAOS 地址与 Token" }
        val tmp = HaosClient()
        val job = Job()
        val scope = CoroutineScope(Dispatchers.IO + job)
        try {
          tmp.start(
            scope,
            HaosWatchConfig(
              baseUrl = cleanBase,
              token = token.trim(),
              controlEntityIds = emptyList(),
              tempEntityId = "",
              humidityEntityId = "",
              occupancyEntityId = "",
              chargerSwitchId = ""
            )
          )
          val resultOverview: HaosOverview = withTimeout(10_000L) {
            var onlineLoops = 0
            var resolved: HaosOverview? = null
            while (resolved == null) {
              val st = tmp.state.value
              if (st is SourceState.Offline && st.reason.contains("Token")) {
                throw IllegalStateException(st.reason)
              }
              val synced = tmp.registrySyncDone.containsAll(listOf(1, 3, 4, 5))
              if (st is SourceState.Online && synced) {
                resolved = st.data
              } else if (st is SourceState.Online) {
                onlineLoops++
                if (onlineLoops >= 12) resolved = st.data
              }
              if (resolved == null) delay(150L)
            }
            resolved
          }
          resultOverview
        } finally {
          tmp.stop()
          job.cancel()
        }
      }
    }

    private val NOISE_TOKENS = listOf(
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
