package com.framepad.data.haos

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

enum class HaosPickerCategory(val label: String, val multiSelect: Boolean) {
  TEMPERATURE("温度传感器", false),
  HUMIDITY("湿度传感器", false),
  WEATHER("天气预报实体", false),
  OCCUPANCY("人体存在 / 移动传感器", false),
  CHARGER_SWITCH("充电保护插座 / 开关", false),
  CONTROLLABLE("底部快捷控制设备", true)
}

data class HaosSelectableEntity(
  val entityId: String,
  val friendlyName: String,
  val domain: String,
  val state: String,
  val deviceClass: String = "",
  val areaName: String? = null,
  val unit: String = "",
  val isPrimaryCn: Boolean = false
)

data class HaosRoomPreset(
  val areaName: String,
  val tempEntityId: String?,
  val humidityEntityId: String?,
  val occupancyEntityId: String?,
  val controlEntityIds: List<String>
)

data class HaosControlEntity(
  val entityId: String,
  val friendlyName: String,
  val domain: String,
  val state: String,
  val extraLabel: String? = null,
  val brightnessPct: Int? = null,
  val targetTempC: Double? = null,
  val currentTempC: Double? = null,
  val hvacModes: List<String> = emptyList(),
  val fanPercentage: Int? = null,
  val areaName: String? = null
) {
  val isActive: Boolean
    get() = state.equals("on", true) ||
      state.equals("heat", true) ||
      state.equals("cool", true) ||
      state.equals("auto", true) ||
      state.equals("dry", true) ||
      state.equals("fan_only", true)
}

data class HaosWeatherForecastItem(
  val datetimeIso: String,
  val condition: String,
  val tempHighC: Double? = null,
  val tempLowC: Double? = null,
  val precipitationMm: Double? = null,
  val windBearing: String? = null,
  val humidityPct: Double? = null
)

data class HaosWeatherDetail(
  val entityId: String,
  val title: String,
  val condition: String,
  val conditionDesc: String,
  val temperatureText: String,
  val humidityPct: String? = null,
  val pressureText: String? = null,
  val windText: String? = null,
  val visibilityText: String? = null,
  val aqi: String? = null,
  val sunriseText: String? = null,
  val sunsetText: String? = null,
  val forecastMinutely: String? = null,
  val forecastHourlyTip: String? = null,
  val forecastKeypoint: String? = null,
  val updatedTime: String? = null,
  val shortIndexes: List<Pair<String, String>> = emptyList(),
  val dailyForecasts: List<HaosWeatherForecastItem> = emptyList(),
  val hourlyForecasts: List<HaosWeatherForecastItem> = emptyList()
)

@Serializable
data class PowerTopologyConfig(
  val parents: Map<String, String> = emptyMap(),
  val excluded: Set<String> = emptySet()
)

data class HaosPowerDevice(
  val name: String,
  val entityId: String,
  val powerWatts: Double,
  val todayKwh: Double? = null,
  val monthKwh: Double? = null,
  val areaName: String? = null,
  val parentEntityId: String? = null,
  val parentName: String? = null,
  val isExcluded: Boolean = false,
  val childrenCount: Int = 0,
  val childrenWatts: Double = 0.0,
  val unaccountedWatts: Double? = null
) {
  val countsTowardTotal: Boolean
    get() = !isExcluded && parentEntityId == null
}

data class HaosEnergySummary(
  val totalPowerWatts: Double = 0.0,
  val rawSumPowerWatts: Double = 0.0,
  val deduplicatedWatts: Double = 0.0,
  val lastDayKwh: Double? = null,
  val monthKwh: Double? = null,
  val monthChargeCny: Double? = null,
  val monthEstimateCny: Double? = null,
  val yearKwh: Double? = null,
  val yearChargeCny: Double? = null,
  val balanceCny: Double? = null,
  val currentTier: String? = null,
  val tier1RemainKwh: String? = null,
  val tier2RemainKwh: String? = null,
  val peakCostCny: Double? = null,
  val valleyCostCny: Double? = null,
  val peakPrice: String? = null,
  val valleyPrice: String? = null,
  val powerDevices: List<HaosPowerDevice> = emptyList()
)

data class HaosRichEntity(
  val entityId: String,
  val friendlyName: String,
  val domain: String,
  val state: String,
  val unit: String = "",
  val minVal: Double? = null,
  val maxVal: Double? = null,
  val stepVal: Double? = null,
  val options: List<String> = emptyList(),
  val percentage: Int? = null
)

@Serializable
data class ApplianceRuleAction(
  val entityId: String = "",
  val command: String = "turn_off", // press, turn_off, turn_on, set_temp, xiaoai_directive
  val value: String = "",
  val label: String = ""
)

@Serializable
data class ApplianceAutomationRule(
  val id: String,
  val category: String, // heater, washer, yuba, kitchen_stove, custom
  val title: String,
  val triggerType: String, // state_match, state_become_idle, numeric_gte, numeric_lte, timer_countdown
  val watchEntityId: String = "",
  val triggerValue: String = "",
  val guardEntityId: String = "", // optional entity that must be active (not idle/off/paused)
  val requirePositive: Boolean = true, // for numeric_lte, ignore <= 0 (e.g., idle 0 left_time)
  val oneShot: Boolean = true, // disable rule after firing once to prevent pause/restart loops
  val delayMinutes: Int = 0,
  val actionEntityId: String = "",
  val actionCommand: String = "", // turn_off, turn_on, press, notify_only
  val speakText: String = "",
  val speakerEntityIds: List<String> = emptyList(),
  val extraActions: List<ApplianceRuleAction> = emptyList(),
  val enabled: Boolean = true,
  val triggerAtMs: Long = 0L,
  val createdAtMs: Long = 0L
)

data class HaosApplianceItem(
  val title: String,
  val statusText: String,
  val detailText: String,
  val isActive: Boolean = false,
  val category: String = "appliance", // washer, heater, yuba, kitchen_stove, printer, ups
  val rawState: String = "",
  val targetTempC: Int? = null,
  val tempNumberEntityId: String? = null,
  val pauseButtonEntityId: String? = null,
  val startButtonEntityId: String? = null,
  val switchEntityId: String? = null,
  val fanEntityId: String? = null,
  val lightEntityId: String? = null
)

data class HaosAppliancesSummary(
  val items: List<HaosApplianceItem> = emptyList(),
  val networkStatusText: String? = null,
  val networkHealthy: Boolean = true,
  val rainDetected: Boolean = false,
  val openWindowsCount: Int = 0
)

data class HaosSpaceZone(
  val name: String,
  val occupied: Boolean? = null,
  val tempC: String? = null,
  val humidityPct: String? = null,
  val windowOpen: Boolean = false,
  val waterLeak: Boolean = false,
  val deviceCount: Int = 0,
  val activeDeviceCount: Int = 0
)

@Serializable
data class LearnedHaosSchema(
  val deviceCategoryOverrides: Map<String, String> = emptyMap(),
  val roleBindings: Map<String, String> = emptyMap()
)

data class HaosDiscoveredDevice(
  val deviceKey: String,
  val name: String,
  val manufacturer: String = "",
  val model: String = "",
  val areaName: String? = null,
  val platforms: List<String> = emptyList(),
  val inferredCategory: String,
  val autoCategory: String,
  val isUserTaught: Boolean = false,
  val entities: List<HaosRichEntity> = emptyList()
)

data class HaosMediaPlayer(
  val entityId: String,
  val name: String,
  val state: String,
  val volumeLevel: Float? = null,
  val isMuted: Boolean? = null,
  val mediaTitle: String? = null,
  val source: String? = null,
  val sourceList: List<String> = emptyList(),
  val areaName: String? = null
)

data class HaosRouterStats(
  val routerName: String,
  val wanIp: String? = null,
  val wanUptime: String? = null,
  val uploadRate: String? = null,
  val downloadRate: String? = null,
  val reconnectButtonId: String? = null,
  val gateways: List<Triple<String, String, String>> = emptyList()
)

data class HaosLogEntry(
  val whenIso: String,
  val name: String,
  val message: String,
  val entityId: String = ""
)

data class HaosOverview(
  val indoorTempC: String? = null,
  val indoorHumidityPct: String? = null,
  val outdoorTempC: String? = null,
  val weatherSummary: String? = null,
  val weatherWarnings: List<String> = emptyList(),
  val weatherDetail: HaosWeatherDetail? = null,
  val energySummary: HaosEnergySummary? = null,
  val appliances: HaosAppliancesSummary? = null,
  val applianceEntities: Map<String, List<HaosRichEntity>> = emptyMap(),
  val spaceZones: List<HaosSpaceZone> = emptyList(),
  val waterLeakAlerts: List<String> = emptyList(),
  val isOccupied: Boolean? = null,
  val doorbellTriggered: Boolean? = null,
  val chargerSwitchState: String? = null,
  val securityAlerts: List<String> = emptyList(),
  val areas: List<String> = emptyList(),
  val controls: List<HaosControlEntity> = emptyList(),
  val allControllable: List<HaosControlEntity> = emptyList(),
  val speakers: List<HaosControlEntity> = emptyList(),
  val cameras: List<HaosControlEntity> = emptyList(),
  val selectableCatalog: List<HaosSelectableEntity> = emptyList(),
  val entityStates: Map<String, String> = emptyMap(),
  val totalEntityCount: Int = 0,
  val discoveredDevices: List<HaosDiscoveredDevice> = emptyList(),
  val platformCounts: Map<String, Int> = emptyMap(),
  val serviceDomains: Map<String, List<String>> = emptyMap(),
  val resolvedRoles: Map<String, String> = emptyMap(),
  val mediaPlayers: List<HaosMediaPlayer> = emptyList(),
  val haosScenesAndAutomations: List<HaosRichEntity> = emptyList(),
  val notifyTargets: List<HaosControlEntity> = emptyList(),
  val routerStats: HaosRouterStats? = null,
  val hasAssist: Boolean = false
) {
  fun candidatesFor(category: HaosPickerCategory): List<HaosSelectableEntity> = when (category) {
    HaosPickerCategory.TEMPERATURE -> selectableCatalog.filter {
      it.domain == "sensor" && it.deviceClass.equals("temperature", true)
    }
    HaosPickerCategory.HUMIDITY -> selectableCatalog.filter {
      it.domain == "sensor" && it.deviceClass.equals("humidity", true)
    }
    HaosPickerCategory.WEATHER -> selectableCatalog.filter { it.domain == "weather" }
    HaosPickerCategory.OCCUPANCY -> selectableCatalog.filter {
      it.domain == "binary_sensor" && (
        it.deviceClass.lowercase() in setOf("occupancy", "presence", "motion") ||
          "人在" in it.friendlyName || "存在" in it.friendlyName || "人体" in it.friendlyName
      )
    }
    HaosPickerCategory.CHARGER_SWITCH -> selectableCatalog.filter { it.domain == "switch" }
    HaosPickerCategory.CONTROLLABLE -> selectableCatalog.filter {
      it.domain in setOf("climate", "light", "fan", "switch", "scene", "script")
    }
  }

  fun displayLabel(entityId: String): String {
    val clean = entityId.trim()
    if (clean.isEmpty()) return ""
    val found = selectableCatalog.firstOrNull { it.entityId == clean }
      ?: allControllable.firstOrNull { it.entityId == clean }?.let {
        HaosSelectableEntity(it.entityId, it.friendlyName, it.domain, it.state, areaName = it.areaName)
      }
      ?: return clean
    val areaTag = found.areaName?.let { "[$it] " }.orEmpty()
    val stateTxt = "${found.state}${found.unit}".trim()
    return "$areaTag${found.friendlyName} ($stateTxt)"
  }

  fun recommendRoomPreset(areaName: String): HaosRoomPreset {
    val inArea = selectableCatalog.filter { it.areaName == areaName }
    val temp = inArea
      .filter { it.domain == "sensor" && it.deviceClass.equals("temperature", true) }
      .sortedWith(
        compareBy<HaosSelectableEntity>(
          { if ("设备温度" in it.friendlyName || "空调" in it.friendlyName || "筒灯" in it.friendlyName || "浴霸" in it.friendlyName) 1 else 0 },
          { if (it.isPrimaryCn) 0 else 1 },
          { it.friendlyName }
        )
      )
      .firstOrNull()?.entityId
    val hum = inArea
      .filter { it.domain == "sensor" && it.deviceClass.equals("humidity", true) }
      .sortedWith(compareBy<HaosSelectableEntity>({ if (it.isPrimaryCn) 0 else 1 }, { it.friendlyName }))
      .firstOrNull()?.entityId
    val occ = inArea
      .filter {
        it.domain == "binary_sensor" && (
          it.deviceClass.lowercase() in setOf("occupancy", "presence", "motion") ||
            "人在" in it.friendlyName || "存在" in it.friendlyName
        )
      }
      .sortedWith(
        compareBy<HaosSelectableEntity>(
          { if ("全局" in it.friendlyName || it.deviceClass.equals("occupancy", true)) 0 else 1 },
          { if (it.isPrimaryCn) 0 else 1 },
          { it.entityId }
        )
      )
      .firstOrNull()?.entityId
    val controls = inArea
      .filter { it.domain in setOf("light", "switch", "climate", "fan") }
      .filterNot {
        it.domain == "switch" && listOf("插座", "电源", "pve", "路由器", "洗衣机", "净水", "电饭", "电饼", "喇叭").any { k ->
          k in it.friendlyName.lowercase() || k in it.entityId.lowercase()
        }
      }
      .sortedWith(
        compareBy<HaosSelectableEntity>(
          {
            when (it.domain) {
              "light" -> 0
              "switch" -> 1
              "fan" -> 2
              "climate" -> 3
              else -> 4
            }
          },
          { if (it.isPrimaryCn) 0 else 1 },
          { it.friendlyName }
        )
      )
      .take(6)
      .map { it.entityId }
    return HaosRoomPreset(
      areaName = areaName,
      tempEntityId = temp,
      humidityEntityId = hum,
      occupancyEntityId = occ,
      controlEntityIds = controls
    )
  }
}

@Serializable
internal data class HaosIncomingMessage(
  val type: String = "",
  val id: Int? = null,
  val success: Boolean? = null,
  val result: JsonElement? = null,
  val event: HaosEventDto? = null
)

@Serializable
internal data class HaosEventDto(
  @SerialName("event_type") val eventType: String = "",
  val data: HaosStateChangedDataDto? = null
)

@Serializable
internal data class HaosStateChangedDataDto(
  @SerialName("entity_id") val entityId: String = "",
  @SerialName("new_state") val newState: HaosStateDto? = null
)

@Serializable
internal data class HaosStateDto(
  @SerialName("entity_id") val entityId: String = "",
  val state: String = "",
  val attributes: JsonObject? = null
)

@Serializable
internal data class HaosAreaDto(
  @SerialName("area_id") val areaId: String = "",
  val name: String = ""
)

@Serializable
internal data class HaosDeviceDto(
  val id: String = "",
  @SerialName("area_id") val areaId: String? = null,
  val name: String? = null,
  @SerialName("name_by_user") val nameByUser: String? = null,
  val manufacturer: String? = null,
  val model: String? = null
)

@Serializable
internal data class HaosEntityRegistryDto(
  @SerialName("entity_id") val entityId: String = "",
  @SerialName("device_id") val deviceId: String? = null,
  @SerialName("area_id") val areaId: String? = null,
  val platform: String? = null,
  @SerialName("entity_category") val entityCategory: String? = null,
  @SerialName("translation_key") val translationKey: String? = null
)

data class TempPoint(
  val timestampMs: Long,
  val value: Float
)

data class HaosTempHistoryData(
  val hours: Int = 24,
  val indoorLabel: String = "室内温度",
  val indoorPoints: List<TempPoint> = emptyList(),
  val outdoorLabel: String = "室外温度",
  val outdoorPoints: List<TempPoint> = emptyList(),
  val humidityLabel: String = "室内湿度",
  val humidityPoints: List<TempPoint> = emptyList(),
  val errorMessage: String? = null
)
