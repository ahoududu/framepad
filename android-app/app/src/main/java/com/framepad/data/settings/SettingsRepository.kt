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
import com.framepad.data.photo.PhotoFrameStyle
import com.framepad.data.photo.PhotoProtocol
import com.framepad.data.photo.PhotoScaleMode
import com.framepad.data.photo.PhotoSortOrder
import com.framepad.data.photo.PhotoTransitionStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.framePadDataStore: DataStore<Preferences> by preferencesDataStore(name = "framepad_settings")

class SettingsRepository(private val context: Context) {

  private object Keys {
    val pcHost = stringPreferencesKey("pc_host")
    val pcPort = intPreferencesKey("pc_port")
    val pcAutoDiscover = booleanPreferencesKey("pc_auto_discover")
    val pcMacAddress = stringPreferencesKey("pc_mac_address")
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
    val photoIncludeVideos = booleanPreferencesKey("photo_include_videos")
    val photoVideoMuted = booleanPreferencesKey("photo_video_muted")
    val photoVideoMaxSec = intPreferencesKey("photo_video_max_sec")
    val photoUseTranscodedVideos = booleanPreferencesKey("photo_use_transcoded_videos")
    val photoTranscodeMaxHeight = intPreferencesKey("photo_transcode_max_height")
    val preferServerHubCache = booleanPreferencesKey("prefer_server_hub_cache")
    val photoHiddenUrlsJson = stringPreferencesKey("photo_hidden_urls_json")
    val photoFavoritesJson = stringPreferencesKey("photo_favorites_json")
    val photoFilterText = stringPreferencesKey("photo_filter_text")
    val photoAutoCollage = booleanPreferencesKey("photo_auto_collage")
    val photoPlayMotion = booleanPreferencesKey("photo_play_motion")
    val photoTransitionStyle = stringPreferencesKey("photo_transition_style")
    val photoFrameStyle = stringPreferencesKey("photo_frame_style")
    val photoAmbientPalette = booleanPreferencesKey("photo_ambient_palette")
    val photoFilterNonScenic = booleanPreferencesKey("photo_filter_non_scenic")
    val photoCollapseBursts = booleanPreferencesKey("photo_collapse_bursts")
    val photoOnThisDayWindowDays = intPreferencesKey("photo_otd_window_days")
    val photoGuestSafeMode = booleanPreferencesKey("photo_guest_safe_mode")
    val photoPauseWhenUnoccupied = booleanPreferencesKey("photo_pause_when_unoccupied")
    val photoWelcomeOnThisDay = booleanPreferencesKey("photo_welcome_on_this_day")
    val photoBgmEnabled = booleanPreferencesKey("photo_bgm_enabled")
    val photoBgmUrl = stringPreferencesKey("photo_bgm_url")
    val photoBgmVolumePct = intPreferencesKey("photo_bgm_volume_pct")
    val photoSyncServerState = booleanPreferencesKey("photo_sync_server_state")
    val icsUrl = stringPreferencesKey("ics_url")
    val calendarDefaultView = stringPreferencesKey("calendar_default_view")
    val customEventsJson = stringPreferencesKey("custom_events_json")
    val applianceRulesJson = stringPreferencesKey("appliance_rules_json")
    val haosBaseUrl = stringPreferencesKey("haos_base_url")
    val haosToken = stringPreferencesKey("haos_token")
    val haosEntityIds = stringPreferencesKey("haos_entity_ids")
    val haosTempEntityId = stringPreferencesKey("haos_temp_entity_id")
    val haosHumidityEntityId = stringPreferencesKey("haos_humidity_entity_id")
    val haosOutdoorTempEntityId = stringPreferencesKey("haos_outdoor_temp_entity_id")
    val haosWeatherEntityId = stringPreferencesKey("haos_weather_entity_id")
    val haosOccupancyEntityId = stringPreferencesKey("haos_occupancy_entity_id")
    val haosDoorbellEntityId = stringPreferencesKey("haos_doorbell_entity_id")
    val haosProactiveAlerts = booleanPreferencesKey("haos_proactive_alerts")
    val haosChargerSwitchId = stringPreferencesKey("haos_charger_switch_id")
    val haosFloorplanYaml = stringPreferencesKey("haos_floorplan_yaml")
    val powerTopologyJson = stringPreferencesKey("power_topology_json")
    val haosLearnedSchemaJson = stringPreferencesKey("haos_learned_schema_json")
    val autoBrightnessSchedule = booleanPreferencesKey("auto_brightness_schedule")
    val dayStartHour = intPreferencesKey("day_start_hour")
    val dayBrightnessPct = intPreferencesKey("day_brightness_pct")
    val eveningStartHour = intPreferencesKey("evening_start_hour")
    val eveningBrightnessPct = intPreferencesKey("evening_brightness_pct")
    val nightStartHour = intPreferencesKey("night_start_hour")
    val nightBrightnessPct = intPreferencesKey("night_brightness_pct")
    val autoNightClockMode = booleanPreferencesKey("auto_night_clock_mode")
    val autoNightUnoccupiedMinutes = intPreferencesKey("auto_night_unoccupied_minutes")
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
    val layoutMode = stringPreferencesKey("layout_mode")
    val stackedFramePosition = stringPreferencesKey("stacked_frame_position")
    val stackedWidgetOrderCsv = stringPreferencesKey("stacked_widget_order_csv")
    val stackedAutoRotateEnabled = booleanPreferencesKey("stacked_auto_rotate_enabled")
    val stackedPinnedCount = intPreferencesKey("stacked_pinned_count")
    val stackedRotatePageSize = intPreferencesKey("stacked_rotate_page_size")
    val widgetRotateIntervalSec = intPreferencesKey("widget_rotate_interval_sec")
    val floatingTopLeftCsv = stringPreferencesKey("floating_top_left_csv")
    val floatingTopRightCsv = stringPreferencesKey("floating_top_right_csv")
    val floatingBottomLeftCsv = stringPreferencesKey("floating_bottom_left_csv")
    val floatingBottomRightCsv = stringPreferencesKey("floating_bottom_right_csv")
    val floatingBgAlpha = floatPreferencesKey("floating_bg_alpha")
    val floatingCardScale = floatPreferencesKey("floating_card_scale")
    val uiScale = floatPreferencesKey("ui_scale")
    val floatingAutoRotate = booleanPreferencesKey("floating_auto_rotate")
    val floatingShowPhotoMeta = booleanPreferencesKey("floating_show_photo_meta")
    val guestLockEnabled = booleanPreferencesKey("guest_lock_enabled")
    val serverSyncEnabled = booleanPreferencesKey("server_sync_enabled")
    val serverSyncUrl = stringPreferencesKey("server_sync_url")
    val serverDeviceId = stringPreferencesKey("server_device_id")
    val serverSyncToken = stringPreferencesKey("server_sync_token")
    val configRevision = intPreferencesKey("config_revision")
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
      prefs[Keys.pcMacAddress] = next.pcMacAddress.trim()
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
      prefs[Keys.photoIncludeVideos] = next.photoIncludeVideos
      prefs[Keys.photoVideoMuted] = next.photoVideoMuted
      prefs[Keys.photoVideoMaxSec] = next.photoVideoMaxSec.coerceIn(0, 300)
      prefs[Keys.photoUseTranscodedVideos] = next.photoUseTranscodedVideos
      prefs[Keys.photoTranscodeMaxHeight] = next.photoTranscodeMaxHeight.coerceIn(480, 1080)
      prefs[Keys.preferServerHubCache] = next.preferServerHubCache
      prefs[Keys.photoHiddenUrlsJson] = next.photoHiddenUrlsJson
      prefs[Keys.photoFavoritesJson] = next.photoFavoritesJson
      prefs[Keys.photoFilterText] = next.photoFilterText.trim()
      prefs[Keys.photoAutoCollage] = next.photoAutoCollage
      prefs[Keys.photoPlayMotion] = next.photoPlayMotion
      prefs[Keys.photoTransitionStyle] = next.photoTransitionStyle.name
      prefs[Keys.photoFrameStyle] = next.photoFrameStyle.name
      prefs[Keys.photoAmbientPalette] = next.photoAmbientPalette
      prefs[Keys.photoFilterNonScenic] = next.photoFilterNonScenic
      prefs[Keys.photoCollapseBursts] = next.photoCollapseBursts
      prefs[Keys.photoOnThisDayWindowDays] = next.photoOnThisDayWindowDays.coerceIn(0, 15)
      prefs[Keys.photoGuestSafeMode] = next.photoGuestSafeMode
      prefs[Keys.photoPauseWhenUnoccupied] = next.photoPauseWhenUnoccupied
      prefs[Keys.photoWelcomeOnThisDay] = next.photoWelcomeOnThisDay
      prefs[Keys.photoBgmEnabled] = next.photoBgmEnabled
      prefs[Keys.photoBgmUrl] = next.photoBgmUrl.trim()
      prefs[Keys.photoBgmVolumePct] = next.photoBgmVolumePct.coerceIn(0, 100)
      prefs[Keys.photoSyncServerState] = next.photoSyncServerState
      prefs[Keys.icsUrl] = next.icsUrl.trim()
      prefs[Keys.calendarDefaultView] = next.calendarDefaultView.name
      prefs[Keys.customEventsJson] = next.customEventsJson
      prefs[Keys.applianceRulesJson] = next.applianceRulesJson
      prefs[Keys.haosBaseUrl] = next.haosBaseUrl.trim().trimEnd('/')
      prefs[Keys.haosToken] = next.haosToken.trim()
      prefs[Keys.haosEntityIds] = next.haosEntityIds.trim()
      prefs[Keys.haosTempEntityId] = next.haosTempEntityId.trim()
      prefs[Keys.haosHumidityEntityId] = next.haosHumidityEntityId.trim()
      prefs[Keys.haosOutdoorTempEntityId] = next.haosOutdoorTempEntityId.trim()
      prefs[Keys.haosWeatherEntityId] = next.haosWeatherEntityId.trim()
      prefs[Keys.haosOccupancyEntityId] = next.haosOccupancyEntityId.trim()
      prefs[Keys.haosDoorbellEntityId] = next.haosDoorbellEntityId.trim()
      prefs[Keys.haosProactiveAlerts] = next.haosProactiveAlerts
      prefs[Keys.haosChargerSwitchId] = next.haosChargerSwitchId.trim()
      prefs[Keys.haosFloorplanYaml] = next.haosFloorplanYaml.trim()
      prefs[Keys.powerTopologyJson] = next.powerTopologyJson.ifBlank { "{}" }
      prefs[Keys.haosLearnedSchemaJson] = next.haosLearnedSchemaJson.ifBlank { "{}" }
      prefs[Keys.autoBrightnessSchedule] = next.autoBrightnessSchedule
      prefs[Keys.dayStartHour] = next.dayStartHour.coerceIn(5, 11)
      prefs[Keys.dayBrightnessPct] = next.dayBrightnessPct.coerceIn(10, 100)
      val eveningStart = next.eveningStartHour.coerceIn(16, 22)
      prefs[Keys.eveningStartHour] = eveningStart
      prefs[Keys.eveningBrightnessPct] = next.eveningBrightnessPct.coerceIn(5, 80)
      prefs[Keys.nightStartHour] = next.nightStartHour.coerceIn((eveningStart + 1).coerceAtMost(23), 23)
      prefs[Keys.nightBrightnessPct] = next.nightBrightnessPct.coerceIn(3, 50)
      prefs[Keys.autoNightClockMode] = next.autoNightClockMode
      prefs[Keys.autoNightUnoccupiedMinutes] = next.autoNightUnoccupiedMinutes.coerceIn(0, 240)
      prefs[Keys.batteryProtectionEnabled] = next.batteryProtectionEnabled
      prefs[Keys.batteryMinPct] = minBatt
      prefs[Keys.batteryMaxPct] = maxBatt
      prefs[Keys.pollIntervalSec] = next.pollIntervalSec.coerceIn(2, 60)
      prefs[Keys.keepScreenOn] = next.keepScreenOn
      prefs[Keys.frameSplitRatio] = next.frameSplitRatio.let { if (it.isFinite()) it.coerceIn(0.38f, 0.78f) else 0.57f }
      prefs[Keys.showCalendarCard] = next.showCalendarCard
      prefs[Keys.showPcCard] = next.showPcCard
      prefs[Keys.showPveCard] = next.showPveCard
      prefs[Keys.showOmvCard] = next.showOmvCard
      prefs[Keys.showSparklines] = next.showSparklines
      prefs[Keys.cpuAlertThresholdPct] = next.cpuAlertThresholdPct.coerceIn(50, 99)
      prefs[Keys.tempAlertThresholdC] = next.tempAlertThresholdC.coerceIn(45, 105)
      prefs[Keys.diskAlertThresholdPct] = next.diskAlertThresholdPct.coerceIn(50, 98)
      prefs[Keys.layoutMode] = next.layoutMode.name
      prefs[Keys.stackedFramePosition] = next.stackedFramePosition.name
      prefs[Keys.stackedWidgetOrderCsv] = next.stackedWidgetOrderCsv.trim()
      prefs[Keys.stackedAutoRotateEnabled] = next.stackedAutoRotateEnabled
      prefs[Keys.stackedPinnedCount] = next.stackedPinnedCount.coerceIn(0, 5)
      prefs[Keys.stackedRotatePageSize] = next.stackedRotatePageSize.coerceIn(1, 5)
      prefs[Keys.widgetRotateIntervalSec] = next.widgetRotateIntervalSec.coerceIn(3, 60)
      prefs[Keys.floatingTopLeftCsv] = next.floatingTopLeftCsv.trim()
      prefs[Keys.floatingTopRightCsv] = next.floatingTopRightCsv.trim()
      prefs[Keys.floatingBottomLeftCsv] = next.floatingBottomLeftCsv.trim()
      prefs[Keys.floatingBottomRightCsv] = next.floatingBottomRightCsv.trim()
      prefs[Keys.floatingBgAlpha] = next.floatingBgAlpha.let { if (it.isFinite()) it.coerceIn(0.15f, 0.80f) else 0.45f }
      prefs[Keys.floatingCardScale] = next.floatingCardScale.let { if (it.isFinite()) it.coerceIn(0.80f, 1.30f) else 1.0f }
      prefs[Keys.uiScale] = next.uiScale.let { if (it.isFinite()) it.coerceIn(0.55f, 1.35f) else 1.0f }
      prefs[Keys.floatingAutoRotate] = next.floatingAutoRotate
      prefs[Keys.floatingShowPhotoMeta] = next.floatingShowPhotoMeta
      prefs[Keys.guestLockEnabled] = next.guestLockEnabled
      prefs[Keys.serverSyncEnabled] = next.serverSyncEnabled
      prefs[Keys.serverSyncUrl] = next.serverSyncUrl.trim().trimEnd('/')
      prefs[Keys.serverDeviceId] = next.serverDeviceId.trim()
      prefs[Keys.serverSyncToken] = next.serverSyncToken.trim()
      prefs[Keys.configRevision] = next.configRevision.coerceAtLeast(0)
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
    val transitionStyle = prefs[Keys.photoTransitionStyle]?.let { name ->
      runCatching { PhotoTransitionStyle.valueOf(name) }.getOrNull()
    } ?: defaults.photoTransitionStyle
    val frameStyle = prefs[Keys.photoFrameStyle]?.let { name ->
      runCatching { PhotoFrameStyle.valueOf(name) }.getOrNull()
    } ?: defaults.photoFrameStyle
    val savedLayoutMode = prefs[Keys.layoutMode]?.let { name ->
      runCatching { DashboardLayoutMode.valueOf(name) }.getOrNull()
    } ?: defaults.layoutMode
    val savedFramePos = prefs[Keys.stackedFramePosition]?.let { name ->
      runCatching { StackedFramePosition.valueOf(name) }.getOrNull()
    } ?: defaults.stackedFramePosition
    val savedCalendarView = prefs[Keys.calendarDefaultView]?.let { name ->
      runCatching { CalendarDefaultView.valueOf(name) }.getOrNull()
    } ?: defaults.calendarDefaultView

    return FramePadConfig(
      pcHost = prefs[Keys.pcHost] ?: defaults.pcHost,
      pcPort = prefs[Keys.pcPort] ?: defaults.pcPort,
      pcAutoDiscover = prefs[Keys.pcAutoDiscover] ?: defaults.pcAutoDiscover,
      pcMacAddress = prefs[Keys.pcMacAddress] ?: defaults.pcMacAddress,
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
      photoIncludeVideos = prefs[Keys.photoIncludeVideos] ?: defaults.photoIncludeVideos,
      photoVideoMuted = prefs[Keys.photoVideoMuted] ?: defaults.photoVideoMuted,
      photoVideoMaxSec = (prefs[Keys.photoVideoMaxSec] ?: defaults.photoVideoMaxSec).coerceIn(0, 300),
      photoUseTranscodedVideos = prefs[Keys.photoUseTranscodedVideos] ?: defaults.photoUseTranscodedVideos,
      photoTranscodeMaxHeight = (prefs[Keys.photoTranscodeMaxHeight] ?: defaults.photoTranscodeMaxHeight).coerceIn(480, 1080),
      preferServerHubCache = prefs[Keys.preferServerHubCache] ?: defaults.preferServerHubCache,
      photoHiddenUrlsJson = prefs[Keys.photoHiddenUrlsJson] ?: defaults.photoHiddenUrlsJson,
      photoFavoritesJson = prefs[Keys.photoFavoritesJson] ?: defaults.photoFavoritesJson,
      photoFilterText = prefs[Keys.photoFilterText] ?: defaults.photoFilterText,
      photoAutoCollage = prefs[Keys.photoAutoCollage] ?: defaults.photoAutoCollage,
      photoPlayMotion = prefs[Keys.photoPlayMotion] ?: defaults.photoPlayMotion,
      photoTransitionStyle = transitionStyle,
      photoFrameStyle = frameStyle,
      photoAmbientPalette = prefs[Keys.photoAmbientPalette] ?: defaults.photoAmbientPalette,
      photoFilterNonScenic = prefs[Keys.photoFilterNonScenic] ?: defaults.photoFilterNonScenic,
      photoCollapseBursts = prefs[Keys.photoCollapseBursts] ?: defaults.photoCollapseBursts,
      photoOnThisDayWindowDays = (prefs[Keys.photoOnThisDayWindowDays] ?: defaults.photoOnThisDayWindowDays).coerceIn(0, 15),
      photoGuestSafeMode = prefs[Keys.photoGuestSafeMode] ?: defaults.photoGuestSafeMode,
      photoPauseWhenUnoccupied = prefs[Keys.photoPauseWhenUnoccupied] ?: defaults.photoPauseWhenUnoccupied,
      photoWelcomeOnThisDay = prefs[Keys.photoWelcomeOnThisDay] ?: defaults.photoWelcomeOnThisDay,
      photoBgmEnabled = prefs[Keys.photoBgmEnabled] ?: defaults.photoBgmEnabled,
      photoBgmUrl = prefs[Keys.photoBgmUrl] ?: defaults.photoBgmUrl,
      photoBgmVolumePct = (prefs[Keys.photoBgmVolumePct] ?: defaults.photoBgmVolumePct).coerceIn(0, 100),
      photoSyncServerState = prefs[Keys.photoSyncServerState] ?: defaults.photoSyncServerState,
      icsUrl = prefs[Keys.icsUrl] ?: defaults.icsUrl,
      calendarDefaultView = savedCalendarView,
      customEventsJson = prefs[Keys.customEventsJson] ?: defaults.customEventsJson,
      applianceRulesJson = prefs[Keys.applianceRulesJson] ?: defaults.applianceRulesJson,
      haosBaseUrl = prefs[Keys.haosBaseUrl] ?: defaults.haosBaseUrl,
      haosToken = prefs[Keys.haosToken] ?: defaults.haosToken,
      haosEntityIds = prefs[Keys.haosEntityIds] ?: defaults.haosEntityIds,
      haosTempEntityId = prefs[Keys.haosTempEntityId] ?: defaults.haosTempEntityId,
      haosHumidityEntityId = prefs[Keys.haosHumidityEntityId] ?: defaults.haosHumidityEntityId,
      haosOutdoorTempEntityId = prefs[Keys.haosOutdoorTempEntityId] ?: defaults.haosOutdoorTempEntityId,
      haosWeatherEntityId = prefs[Keys.haosWeatherEntityId] ?: defaults.haosWeatherEntityId,
      haosOccupancyEntityId = prefs[Keys.haosOccupancyEntityId] ?: defaults.haosOccupancyEntityId,
      haosDoorbellEntityId = prefs[Keys.haosDoorbellEntityId] ?: defaults.haosDoorbellEntityId,
      haosProactiveAlerts = prefs[Keys.haosProactiveAlerts] ?: defaults.haosProactiveAlerts,
      haosChargerSwitchId = prefs[Keys.haosChargerSwitchId] ?: defaults.haosChargerSwitchId,
      haosFloorplanYaml = prefs[Keys.haosFloorplanYaml] ?: defaults.haosFloorplanYaml,
      powerTopologyJson = prefs[Keys.powerTopologyJson] ?: defaults.powerTopologyJson,
      haosLearnedSchemaJson = prefs[Keys.haosLearnedSchemaJson] ?: defaults.haosLearnedSchemaJson,
      autoBrightnessSchedule = prefs[Keys.autoBrightnessSchedule] ?: defaults.autoBrightnessSchedule,
      dayStartHour = prefs[Keys.dayStartHour] ?: defaults.dayStartHour,
      dayBrightnessPct = prefs[Keys.dayBrightnessPct] ?: defaults.dayBrightnessPct,
      eveningStartHour = prefs[Keys.eveningStartHour] ?: defaults.eveningStartHour,
      eveningBrightnessPct = prefs[Keys.eveningBrightnessPct] ?: defaults.eveningBrightnessPct,
      nightStartHour = prefs[Keys.nightStartHour] ?: defaults.nightStartHour,
      nightBrightnessPct = prefs[Keys.nightBrightnessPct] ?: defaults.nightBrightnessPct,
      autoNightClockMode = prefs[Keys.autoNightClockMode] ?: defaults.autoNightClockMode,
      autoNightUnoccupiedMinutes = (prefs[Keys.autoNightUnoccupiedMinutes] ?: defaults.autoNightUnoccupiedMinutes).coerceIn(0, 240),
      batteryProtectionEnabled = prefs[Keys.batteryProtectionEnabled] ?: defaults.batteryProtectionEnabled,
      batteryMinPct = (prefs[Keys.batteryMinPct] ?: defaults.batteryMinPct).coerceIn(10, 50),
      batteryMaxPct = (prefs[Keys.batteryMaxPct] ?: defaults.batteryMaxPct).coerceIn(20, 98),
      pollIntervalSec = (prefs[Keys.pollIntervalSec] ?: defaults.pollIntervalSec).coerceIn(2, 60),
      keepScreenOn = prefs[Keys.keepScreenOn] ?: defaults.keepScreenOn,
      frameSplitRatio = (prefs[Keys.frameSplitRatio] ?: defaults.frameSplitRatio).let { if (it.isFinite()) it.coerceIn(0.38f, 0.78f) else 0.57f },
      showCalendarCard = prefs[Keys.showCalendarCard] ?: defaults.showCalendarCard,
      showPcCard = prefs[Keys.showPcCard] ?: defaults.showPcCard,
      showPveCard = prefs[Keys.showPveCard] ?: defaults.showPveCard,
      showOmvCard = prefs[Keys.showOmvCard] ?: defaults.showOmvCard,
      showSparklines = prefs[Keys.showSparklines] ?: defaults.showSparklines,
      cpuAlertThresholdPct = prefs[Keys.cpuAlertThresholdPct] ?: defaults.cpuAlertThresholdPct,
      tempAlertThresholdC = prefs[Keys.tempAlertThresholdC] ?: defaults.tempAlertThresholdC,
      diskAlertThresholdPct = prefs[Keys.diskAlertThresholdPct] ?: defaults.diskAlertThresholdPct,
      layoutMode = savedLayoutMode,
      stackedFramePosition = savedFramePos,
      stackedWidgetOrderCsv = prefs[Keys.stackedWidgetOrderCsv] ?: defaults.stackedWidgetOrderCsv,
      stackedAutoRotateEnabled = prefs[Keys.stackedAutoRotateEnabled] ?: defaults.stackedAutoRotateEnabled,
      stackedPinnedCount = (prefs[Keys.stackedPinnedCount] ?: defaults.stackedPinnedCount).coerceIn(0, 5),
      stackedRotatePageSize = (prefs[Keys.stackedRotatePageSize] ?: defaults.stackedRotatePageSize).coerceIn(1, 5),
      widgetRotateIntervalSec = (prefs[Keys.widgetRotateIntervalSec] ?: defaults.widgetRotateIntervalSec).coerceIn(3, 60),
      floatingTopLeftCsv = prefs[Keys.floatingTopLeftCsv] ?: defaults.floatingTopLeftCsv,
      floatingTopRightCsv = prefs[Keys.floatingTopRightCsv] ?: defaults.floatingTopRightCsv,
      floatingBottomLeftCsv = prefs[Keys.floatingBottomLeftCsv] ?: defaults.floatingBottomLeftCsv,
      floatingBottomRightCsv = prefs[Keys.floatingBottomRightCsv] ?: defaults.floatingBottomRightCsv,
      floatingBgAlpha = (prefs[Keys.floatingBgAlpha] ?: defaults.floatingBgAlpha).let { if (it.isFinite()) it.coerceIn(0.15f, 0.80f) else 0.45f },
      floatingCardScale = (prefs[Keys.floatingCardScale] ?: defaults.floatingCardScale).let { if (it.isFinite()) it.coerceIn(0.80f, 1.30f) else 1.0f },
      uiScale = (prefs[Keys.uiScale] ?: defaults.uiScale).let { if (it.isFinite()) it.coerceIn(0.55f, 1.35f) else 1.0f },
      floatingAutoRotate = prefs[Keys.floatingAutoRotate] ?: defaults.floatingAutoRotate,
      floatingShowPhotoMeta = prefs[Keys.floatingShowPhotoMeta] ?: defaults.floatingShowPhotoMeta,
      guestLockEnabled = prefs[Keys.guestLockEnabled] ?: defaults.guestLockEnabled,
      serverSyncEnabled = prefs[Keys.serverSyncEnabled] ?: defaults.serverSyncEnabled,
      serverSyncUrl = prefs[Keys.serverSyncUrl] ?: defaults.serverSyncUrl,
      serverDeviceId = prefs[Keys.serverDeviceId] ?: defaults.serverDeviceId,
      serverSyncToken = prefs[Keys.serverSyncToken] ?: defaults.serverSyncToken,
      configRevision = (prefs[Keys.configRevision] ?: defaults.configRevision).coerceAtLeast(0)
    )
  }
}
