package com.framepad.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.framepad.data.photo.PhotoProtocol
import com.framepad.data.photo.PhotoScaleMode
import com.framepad.data.photo.PhotoSortOrder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.framePadDataStore: DataStore<Preferences> by preferencesDataStore(name = "framepad_settings")

class SettingsRepository(private val context: Context) {

  private object Keys {
    val pcHost = stringPreferencesKey("pc_host")
    val pcPort = intPreferencesKey("pc_port")
    val pcAutoDiscover = booleanPreferencesKey("pc_auto_discover")
    val pveBaseUrl = stringPreferencesKey("pve_base_url")
    val pveNode = stringPreferencesKey("pve_node")
    val pveToken = stringPreferencesKey("pve_token")
    val pveTrustSelfSigned = booleanPreferencesKey("pve_trust_self_signed")
    val omvBaseUrl = stringPreferencesKey("omv_base_url")
    val omvWorkbenchUrl = stringPreferencesKey("omv_workbench_url")
    val photoProtocol = stringPreferencesKey("photo_protocol")
    val photoSortOrder = stringPreferencesKey("photo_sort_order")
    val photoScaleMode = stringPreferencesKey("photo_scale_mode")
    val photoSourceUrl = stringPreferencesKey("photo_source_url")
    val photoUsername = stringPreferencesKey("photo_username")
    val photoPassword = stringPreferencesKey("photo_password")
    val photoIntervalSec = intPreferencesKey("photo_interval_sec")
    val icsUrl = stringPreferencesKey("ics_url")
    val customEventsJson = stringPreferencesKey("custom_events_json")
    val haosBaseUrl = stringPreferencesKey("haos_base_url")
    val haosToken = stringPreferencesKey("haos_token")
    val haosEntityIds = stringPreferencesKey("haos_entity_ids")
    val haosTempEntityId = stringPreferencesKey("haos_temp_entity_id")
    val haosHumidityEntityId = stringPreferencesKey("haos_humidity_entity_id")
    val haosOccupancyEntityId = stringPreferencesKey("haos_occupancy_entity_id")
    val haosChargerSwitchId = stringPreferencesKey("haos_charger_switch_id")
    val autoBrightnessSchedule = booleanPreferencesKey("auto_brightness_schedule")
    val dayStartHour = intPreferencesKey("day_start_hour")
    val dayBrightnessPct = intPreferencesKey("day_brightness_pct")
    val eveningStartHour = intPreferencesKey("evening_start_hour")
    val eveningBrightnessPct = intPreferencesKey("evening_brightness_pct")
    val nightStartHour = intPreferencesKey("night_start_hour")
    val nightBrightnessPct = intPreferencesKey("night_brightness_pct")
    val batteryProtectionEnabled = booleanPreferencesKey("battery_protection_enabled")
    val batteryMinPct = intPreferencesKey("battery_min_pct")
    val batteryMaxPct = intPreferencesKey("battery_max_pct")
    val pollIntervalSec = intPreferencesKey("poll_interval_sec")
    val keepScreenOn = booleanPreferencesKey("keep_screen_on")
    val frameSplitRatio = floatPreferencesKey("frame_split_ratio")
    val showCalendarCard = booleanPreferencesKey("show_calendar_card")
    val showPcCard = booleanPreferencesKey("show_pc_card")
    val showPveCard = booleanPreferencesKey("show_pve_card")
    val showOmvCard = booleanPreferencesKey("show_omv_card")
    val showSparklines = booleanPreferencesKey("show_sparklines")
    val cpuAlertThresholdPct = intPreferencesKey("cpu_alert_threshold_pct")
    val tempAlertThresholdC = intPreferencesKey("temp_alert_threshold_c")
    val diskAlertThresholdPct = intPreferencesKey("disk_alert_threshold_pct")
  }

  val configFlow: Flow<FramePadConfig> = context.framePadDataStore.data.map { prefs ->
    fromPrefs(prefs)
  }

  suspend fun updateConfig(transform: (FramePadConfig) -> FramePadConfig) {
    context.framePadDataStore.edit { prefs ->
      val next = transform(fromPrefs(prefs))
      val minBatt = next.batteryMinPct.coerceIn(10, 50)
      val maxBatt = next.batteryMaxPct.coerceIn(minBatt + 10, 98)

      prefs[Keys.pcHost] = next.pcHost.trim()
      prefs[Keys.pcPort] = next.pcPort.coerceIn(1, 65535)
      prefs[Keys.pcAutoDiscover] = next.pcAutoDiscover
      prefs[Keys.pveBaseUrl] = next.pveBaseUrl.trim().trimEnd('/')
      prefs[Keys.pveNode] = next.pveNode.trim()
      prefs[Keys.pveToken] = next.pveToken.trim()
      prefs[Keys.pveTrustSelfSigned] = next.pveTrustSelfSigned
      prefs[Keys.omvBaseUrl] = next.omvBaseUrl.trim().trimEnd('/')
      prefs[Keys.omvWorkbenchUrl] = next.omvWorkbenchUrl.trim().trimEnd('/')
      prefs[Keys.photoProtocol] = next.photoProtocol.name
      prefs[Keys.photoSortOrder] = next.photoSortOrder.name
      prefs[Keys.photoScaleMode] = next.photoScaleMode.name
      prefs[Keys.photoSourceUrl] = next.photoSourceUrl.trim().trimEnd('/')
      prefs[Keys.photoUsername] = next.photoUsername.trim()
      prefs[Keys.photoPassword] = next.photoPassword
      prefs[Keys.photoIntervalSec] = next.photoIntervalSec.coerceIn(5, 300)
      prefs[Keys.icsUrl] = next.icsUrl.trim()
      prefs[Keys.customEventsJson] = next.customEventsJson
      prefs[Keys.haosBaseUrl] = next.haosBaseUrl.trim().trimEnd('/')
      prefs[Keys.haosToken] = next.haosToken.trim()
      prefs[Keys.haosEntityIds] = next.haosEntityIds.trim()
      prefs[Keys.haosTempEntityId] = next.haosTempEntityId.trim()
      prefs[Keys.haosHumidityEntityId] = next.haosHumidityEntityId.trim()
      prefs[Keys.haosOccupancyEntityId] = next.haosOccupancyEntityId.trim()
      prefs[Keys.haosChargerSwitchId] = next.haosChargerSwitchId.trim()
      prefs[Keys.autoBrightnessSchedule] = next.autoBrightnessSchedule
      prefs[Keys.dayStartHour] = next.dayStartHour.coerceIn(5, 11)
      prefs[Keys.dayBrightnessPct] = next.dayBrightnessPct.coerceIn(10, 100)
      prefs[Keys.eveningStartHour] = next.eveningStartHour.coerceIn(16, 22)
      prefs[Keys.eveningBrightnessPct] = next.eveningBrightnessPct.coerceIn(5, 80)
      prefs[Keys.nightStartHour] = next.nightStartHour.coerceIn(21, 23)
      prefs[Keys.nightBrightnessPct] = next.nightBrightnessPct.coerceIn(3, 50)
      prefs[Keys.batteryProtectionEnabled] = next.batteryProtectionEnabled
      prefs[Keys.batteryMinPct] = minBatt
      prefs[Keys.batteryMaxPct] = maxBatt
      prefs[Keys.pollIntervalSec] = next.pollIntervalSec.coerceIn(2, 60)
      prefs[Keys.keepScreenOn] = next.keepScreenOn
      prefs[Keys.frameSplitRatio] = next.frameSplitRatio.coerceIn(0.45f, 0.70f)
      prefs[Keys.showCalendarCard] = next.showCalendarCard
      prefs[Keys.showPcCard] = next.showPcCard
      prefs[Keys.showPveCard] = next.showPveCard
      prefs[Keys.showOmvCard] = next.showOmvCard
      prefs[Keys.showSparklines] = next.showSparklines
      prefs[Keys.cpuAlertThresholdPct] = next.cpuAlertThresholdPct.coerceIn(50, 99)
      prefs[Keys.tempAlertThresholdC] = next.tempAlertThresholdC.coerceIn(45, 105)
      prefs[Keys.diskAlertThresholdPct] = next.diskAlertThresholdPct.coerceIn(50, 98)
    }
  }

  private fun fromPrefs(prefs: Preferences): FramePadConfig {
    val defaults = FramePadConfig()
    val proto = prefs[Keys.photoProtocol]?.let { name ->
      runCatching { PhotoProtocol.valueOf(name) }.getOrNull()
    } ?: defaults.photoProtocol
    val sortOrder = prefs[Keys.photoSortOrder]?.let { name ->
      runCatching { PhotoSortOrder.valueOf(name) }.getOrNull()
    } ?: defaults.photoSortOrder
    val scaleMode = prefs[Keys.photoScaleMode]?.let { name ->
      runCatching { PhotoScaleMode.valueOf(name) }.getOrNull()
    } ?: defaults.photoScaleMode

    return FramePadConfig(
      pcHost = prefs[Keys.pcHost] ?: defaults.pcHost,
      pcPort = prefs[Keys.pcPort] ?: defaults.pcPort,
      pcAutoDiscover = prefs[Keys.pcAutoDiscover] ?: defaults.pcAutoDiscover,
      pveBaseUrl = prefs[Keys.pveBaseUrl] ?: defaults.pveBaseUrl,
      pveNode = prefs[Keys.pveNode] ?: defaults.pveNode,
      pveToken = prefs[Keys.pveToken] ?: defaults.pveToken,
      pveTrustSelfSigned = prefs[Keys.pveTrustSelfSigned] ?: defaults.pveTrustSelfSigned,
      omvBaseUrl = prefs[Keys.omvBaseUrl] ?: defaults.omvBaseUrl,
      omvWorkbenchUrl = prefs[Keys.omvWorkbenchUrl] ?: defaults.omvWorkbenchUrl,
      photoProtocol = proto,
      photoSortOrder = sortOrder,
      photoScaleMode = scaleMode,
      photoSourceUrl = prefs[Keys.photoSourceUrl] ?: defaults.photoSourceUrl,
      photoUsername = prefs[Keys.photoUsername] ?: defaults.photoUsername,
      photoPassword = prefs[Keys.photoPassword] ?: defaults.photoPassword,
      photoIntervalSec = (prefs[Keys.photoIntervalSec] ?: defaults.photoIntervalSec).coerceIn(5, 300),
      icsUrl = prefs[Keys.icsUrl] ?: defaults.icsUrl,
      customEventsJson = prefs[Keys.customEventsJson] ?: defaults.customEventsJson,
      haosBaseUrl = prefs[Keys.haosBaseUrl] ?: defaults.haosBaseUrl,
      haosToken = prefs[Keys.haosToken] ?: defaults.haosToken,
      haosEntityIds = prefs[Keys.haosEntityIds] ?: defaults.haosEntityIds,
      haosTempEntityId = prefs[Keys.haosTempEntityId] ?: defaults.haosTempEntityId,
      haosHumidityEntityId = prefs[Keys.haosHumidityEntityId] ?: defaults.haosHumidityEntityId,
      haosOccupancyEntityId = prefs[Keys.haosOccupancyEntityId] ?: defaults.haosOccupancyEntityId,
      haosChargerSwitchId = prefs[Keys.haosChargerSwitchId] ?: defaults.haosChargerSwitchId,
      autoBrightnessSchedule = prefs[Keys.autoBrightnessSchedule] ?: defaults.autoBrightnessSchedule,
      dayStartHour = prefs[Keys.dayStartHour] ?: defaults.dayStartHour,
      dayBrightnessPct = prefs[Keys.dayBrightnessPct] ?: defaults.dayBrightnessPct,
      eveningStartHour = prefs[Keys.eveningStartHour] ?: defaults.eveningStartHour,
      eveningBrightnessPct = prefs[Keys.eveningBrightnessPct] ?: defaults.eveningBrightnessPct,
      nightStartHour = prefs[Keys.nightStartHour] ?: defaults.nightStartHour,
      nightBrightnessPct = prefs[Keys.nightBrightnessPct] ?: defaults.nightBrightnessPct,
      batteryProtectionEnabled = prefs[Keys.batteryProtectionEnabled] ?: defaults.batteryProtectionEnabled,
      batteryMinPct = prefs[Keys.batteryMinPct] ?: defaults.batteryMinPct,
      batteryMaxPct = prefs[Keys.batteryMaxPct] ?: defaults.batteryMaxPct,
      pollIntervalSec = (prefs[Keys.pollIntervalSec] ?: defaults.pollIntervalSec).coerceIn(2, 60),
      keepScreenOn = prefs[Keys.keepScreenOn] ?: defaults.keepScreenOn,
      frameSplitRatio = (prefs[Keys.frameSplitRatio] ?: defaults.frameSplitRatio).coerceIn(0.45f, 0.70f),
      showCalendarCard = prefs[Keys.showCalendarCard] ?: defaults.showCalendarCard,
      showPcCard = prefs[Keys.showPcCard] ?: defaults.showPcCard,
      showPveCard = prefs[Keys.showPveCard] ?: defaults.showPveCard,
      showOmvCard = prefs[Keys.showOmvCard] ?: defaults.showOmvCard,
      showSparklines = prefs[Keys.showSparklines] ?: defaults.showSparklines,
      cpuAlertThresholdPct = prefs[Keys.cpuAlertThresholdPct] ?: defaults.cpuAlertThresholdPct,
      tempAlertThresholdC = prefs[Keys.tempAlertThresholdC] ?: defaults.tempAlertThresholdC,
      diskAlertThresholdPct = prefs[Keys.diskAlertThresholdPct] ?: defaults.diskAlertThresholdPct
    )
  }
}
