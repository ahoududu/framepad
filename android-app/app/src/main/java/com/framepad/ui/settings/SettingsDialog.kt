package com.framepad.ui.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.framepad.data.haos.HaosAuthHelper
import com.framepad.data.haos.HaosClient
import com.framepad.data.haos.HaosOverview
import com.framepad.data.haos.HaosPickerCategory
import com.framepad.data.haos.HaosSelectableEntity
import com.framepad.ui.dashboard.DenseModalScope
import com.framepad.data.network.ProbeDiagnosticResult
import com.framepad.data.photo.PhotoFrameStyle
import com.framepad.data.photo.PhotoProtocol
import com.framepad.data.photo.PhotoScaleMode
import com.framepad.data.photo.PhotoSortOrder
import com.framepad.data.photo.PhotoTransitionStyle
import com.framepad.data.settings.CalendarDefaultView
import com.framepad.data.settings.DashboardLayoutMode
import com.framepad.data.settings.DashboardWidgetType
import com.framepad.data.settings.FloatingAnchor
import com.framepad.data.settings.FramePadConfig
import com.framepad.data.settings.LayoutConfigHelper
import com.framepad.data.settings.LayoutPreset
import com.framepad.data.settings.ServerDeviceProfile
import com.framepad.data.settings.StackedFramePosition
import com.framepad.service.AppReleaseInfo
import com.framepad.service.AppUpdateHelper
import com.framepad.ui.components.horizontalWheelScrollRow
import kotlinx.coroutines.launch

private enum class HaosPickerField {
  CONTROLS, INDOOR_TEMP, HUMIDITY, OUTDOOR_TEMP, WEATHER, OCCUPANCY, DOORBELL, CHARGER_SWITCH
}

@Composable
fun SettingsDialog(
  config: FramePadConfig,
  initialTab: Int = 0,
  configServerUrl: String?,
  haosOverview: HaosOverview? = null,
  launcherModeEnabled: Boolean,
  diagnostics: List<ProbeDiagnosticResult>,
  isRunningDiagnostics: Boolean,
  onRunDiagnostics: () -> Unit,
  onToggleWebConfig: () -> Unit,
  onToggleLauncherMode: (Boolean) -> Unit,
  onRescanPhotos: () -> Unit,
  onFetchServerProfiles: suspend (String, String) -> Result<List<ServerDeviceProfile>> = { _, _ -> Result.success(emptyList()) },
  onSyncFromServer: suspend (String, String, String) -> Result<Int> = { _, _, _ -> Result.failure(IllegalStateException("未绑定")) },
  onUploadToServer: suspend (String, String, String, String, String) -> Result<Int> = { _, _, _, _, _ -> Result.failure(IllegalStateException("未绑定")) },
  onSave: (FramePadConfig) -> Unit,
  onDismiss: () -> Unit
) {
  val formConfig = remember(config) {
    config.copy(
      photoHiddenUrlsJson = "",
      photoFavoritesJson = "",
      customEventsJson = "",
      applianceRulesJson = "",
      powerTopologyJson = "",
      haosLearnedSchemaJson = ""
    )
  }
  var tab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 5)) }
  var pcHost by remember(formConfig) { mutableStateOf(config.pcHost) }
  var pcPort by remember(formConfig) { mutableStateOf(config.pcPort.toString()) }
  var pcMacAddress by remember(formConfig) { mutableStateOf(config.pcMacAddress) }
  var omvBaseUrl by remember(formConfig) { mutableStateOf(config.omvBaseUrl) }
  var omvWorkbenchUrl by remember(formConfig) { mutableStateOf(config.omvWorkbenchUrl) }
  var pollIntervalSec by remember(formConfig) { mutableStateOf(config.pollIntervalSec.toString()) }
  var pveBaseUrl by remember(formConfig) { mutableStateOf(config.pveBaseUrl) }
  var pveNode by remember(formConfig) { mutableStateOf(config.pveNode) }
  var pveToken by remember(formConfig) { mutableStateOf(config.pveToken) }
  var pveSelfSigned by remember(formConfig) { mutableStateOf(config.pveTrustSelfSigned) }
  var photoProtocol by remember(formConfig) { mutableStateOf(config.photoProtocol) }
  var photoSortOrder by remember(formConfig) { mutableStateOf(config.photoSortOrder) }
  var photoScaleMode by remember(formConfig) { mutableStateOf(config.photoScaleMode) }
  var photoSourceUrl by remember(formConfig) { mutableStateOf(config.photoSourceUrl) }
  var photoUsername by remember(formConfig) { mutableStateOf(config.photoUsername) }
  var photoPassword by remember(formConfig) { mutableStateOf(config.photoPassword) }
  var photoIntervalSec by remember(formConfig) { mutableStateOf(config.photoIntervalSec.toString()) }
  var photoIncludeVideos by remember(formConfig) { mutableStateOf(config.photoIncludeVideos) }
  var photoVideoMuted by remember(formConfig) { mutableStateOf(config.photoVideoMuted) }
  var photoVideoMaxSec by remember(formConfig) { mutableStateOf(config.photoVideoMaxSec.toString()) }
  var photoUseTranscodedVideos by remember(formConfig) { mutableStateOf(config.photoUseTranscodedVideos) }
  var photoTranscodeMaxHeight by remember(formConfig) { mutableStateOf(config.photoTranscodeMaxHeight.toString()) }
  var preferServerHubCache by remember(formConfig) { mutableStateOf(config.preferServerHubCache) }
  var photoFilterText by remember(formConfig) { mutableStateOf(config.photoFilterText) }
  var photoAutoCollage by remember(formConfig) { mutableStateOf(config.photoAutoCollage) }
  var photoPlayMotion by remember(formConfig) { mutableStateOf(config.photoPlayMotion) }
  var photoTransitionStyle by remember(formConfig) { mutableStateOf(config.photoTransitionStyle) }
  var photoFrameStyle by remember(formConfig) { mutableStateOf(config.photoFrameStyle) }
  var photoAmbientPalette by remember(formConfig) { mutableStateOf(config.photoAmbientPalette) }
  var photoFilterNonScenic by remember(formConfig) { mutableStateOf(config.photoFilterNonScenic) }
  var photoCollapseBursts by remember(formConfig) { mutableStateOf(config.photoCollapseBursts) }
  var photoOnThisDayWindowDays by remember(formConfig) { mutableStateOf(config.photoOnThisDayWindowDays.toString()) }
  var photoGuestSafeMode by remember(formConfig) { mutableStateOf(config.photoGuestSafeMode) }
  var photoPauseWhenUnoccupied by remember(formConfig) { mutableStateOf(config.photoPauseWhenUnoccupied) }
  var photoWelcomeOnThisDay by remember(formConfig) { mutableStateOf(config.photoWelcomeOnThisDay) }
  var photoBgmEnabled by remember(formConfig) { mutableStateOf(config.photoBgmEnabled) }
  var photoBgmUrl by remember(formConfig) { mutableStateOf(config.photoBgmUrl) }
  var photoBgmVolumePct by remember(formConfig) { mutableStateOf(config.photoBgmVolumePct.toString()) }
  var photoSyncServerState by remember(formConfig) { mutableStateOf(config.photoSyncServerState) }
  var icsUrl by remember(formConfig) { mutableStateOf(config.icsUrl) }
  var calendarDefaultView by remember(formConfig) { mutableStateOf(config.calendarDefaultView) }
  var haosBaseUrl by remember(formConfig) { mutableStateOf(config.haosBaseUrl) }
  var haosToken by remember(formConfig) { mutableStateOf(config.haosToken) }
  var haosEntityIds by remember(formConfig) { mutableStateOf(config.haosEntityIds) }
  var haosTempEntityId by remember(formConfig) { mutableStateOf(config.haosTempEntityId) }
  var haosHumidityEntityId by remember(formConfig) { mutableStateOf(config.haosHumidityEntityId) }
  var haosOutdoorTempEntityId by remember(formConfig) { mutableStateOf(config.haosOutdoorTempEntityId) }
  var haosWeatherEntityId by remember(formConfig) { mutableStateOf(config.haosWeatherEntityId) }
  var haosOccupancyEntityId by remember(formConfig) { mutableStateOf(config.haosOccupancyEntityId) }
  var haosDoorbellEntityId by remember(formConfig) { mutableStateOf(config.haosDoorbellEntityId) }
  var haosProactiveAlerts by remember(formConfig) { mutableStateOf(config.haosProactiveAlerts) }
  var haosChargerSwitchId by remember(formConfig) { mutableStateOf(config.haosChargerSwitchId) }
  var haosFloorplanYaml by remember(formConfig) { mutableStateOf(config.haosFloorplanYaml) }
  var liveHaosOverview by remember { mutableStateOf(haosOverview) }
  androidx.compose.runtime.LaunchedEffect(haosOverview) {
    if (haosOverview != null) liveHaosOverview = haosOverview
  }
  var activeHaosPicker by remember { mutableStateOf<HaosPickerField?>(null) }
  var showHaosLogin by remember { mutableStateOf(false) }
  var haosUser by remember { mutableStateOf("") }
  var haosPass by remember { mutableStateOf("") }
  var haosFetching by remember { mutableStateOf(false) }
  var haosFetchMsg by remember { mutableStateOf<String?>(null) }
  val uiScope = rememberCoroutineScope()
  var autoBrightness by remember(formConfig) { mutableStateOf(config.autoBrightnessSchedule) }
  var autoNightClockMode by remember(formConfig) { mutableStateOf(config.autoNightClockMode) }
  var autoNightUnoccupiedMinutes by remember(formConfig) { mutableStateOf(config.autoNightUnoccupiedMinutes.toString()) }
  var dayStartHour by remember(formConfig) { mutableStateOf(config.dayStartHour.toString()) }
  var dayBrightnessPct by remember(formConfig) { mutableStateOf(config.dayBrightnessPct.toString()) }
  var eveningStartHour by remember(formConfig) { mutableStateOf(config.eveningStartHour.toString()) }
  var eveningBrightnessPct by remember(formConfig) { mutableStateOf(config.eveningBrightnessPct.toString()) }
  var nightStartHour by remember(formConfig) { mutableStateOf(config.nightStartHour.toString()) }
  var nightBrightnessPct by remember(formConfig) { mutableStateOf(config.nightBrightnessPct.toString()) }
  var batteryProtection by remember(formConfig) { mutableStateOf(config.batteryProtectionEnabled) }
  var batteryMinPct by remember(formConfig) { mutableStateOf(config.batteryMinPct.toString()) }
  var batteryMaxPct by remember(formConfig) { mutableStateOf(config.batteryMaxPct.toString()) }
  var keepScreenOn by remember(formConfig) { mutableStateOf(config.keepScreenOn) }
  var frameSplitRatio by remember(formConfig) { mutableFloatStateOf(config.frameSplitRatio) }
  var showCalendarCard by remember(formConfig) { mutableStateOf(config.showCalendarCard) }
  var showPcCard by remember(formConfig) { mutableStateOf(config.showPcCard) }
  var showPveCard by remember(formConfig) { mutableStateOf(config.showPveCard) }
  var showOmvCard by remember(formConfig) { mutableStateOf(config.showOmvCard) }
  var showSparklines by remember(formConfig) { mutableStateOf(config.showSparklines) }
  var cpuAlertThresholdPct by remember(formConfig) { mutableStateOf(config.cpuAlertThresholdPct.toString()) }
  var tempAlertThresholdC by remember(formConfig) { mutableStateOf(config.tempAlertThresholdC.toString()) }
  var diskAlertThresholdPct by remember(formConfig) { mutableStateOf(config.diskAlertThresholdPct.toString()) }

  var layoutMode by remember(formConfig) { mutableStateOf(config.layoutMode) }
  var stackedFramePosition by remember(formConfig) { mutableStateOf(config.stackedFramePosition) }
  val initialActiveStacked = remember(formConfig) {
    LayoutConfigHelper.resolveStackedWidgets(config)
  }
  var stackedAllOrder by remember(formConfig) {
    mutableStateOf(initialActiveStacked + DashboardWidgetType.entries.filter { it !in initialActiveStacked })
  }
  var stackedEnabledSet by remember(formConfig) {
    mutableStateOf(initialActiveStacked.toSet())
  }
  var stackedAutoRotateEnabled by remember(formConfig) { mutableStateOf(config.stackedAutoRotateEnabled) }
  var stackedPinnedCount by remember(formConfig) { mutableStateOf(config.stackedPinnedCount.toString()) }
  var stackedRotatePageSize by remember(formConfig) { mutableStateOf(config.stackedRotatePageSize.toString()) }
  var widgetRotateIntervalSec by remember(formConfig) { mutableStateOf(config.widgetRotateIntervalSec.toString()) }
  var floatingTopLeft by remember(formConfig) { mutableStateOf(LayoutConfigHelper.parseWidgetList(config.floatingTopLeftCsv)) }
  var floatingTopRight by remember(formConfig) { mutableStateOf(LayoutConfigHelper.parseWidgetList(config.floatingTopRightCsv)) }
  var floatingBottomLeft by remember(formConfig) { mutableStateOf(LayoutConfigHelper.parseWidgetList(config.floatingBottomLeftCsv)) }
  var floatingBottomRight by remember(formConfig) { mutableStateOf(LayoutConfigHelper.parseWidgetList(config.floatingBottomRightCsv)) }
  var floatingBgAlpha by remember(formConfig) { mutableFloatStateOf(config.floatingBgAlpha) }
  var floatingCardScale by remember(formConfig) { mutableFloatStateOf(config.floatingCardScale) }
  var uiScale by remember(formConfig) { mutableFloatStateOf(config.uiScale) }
  var floatingAutoRotate by remember(formConfig) { mutableStateOf(config.floatingAutoRotate) }
  var floatingShowPhotoMeta by remember(formConfig) { mutableStateOf(config.floatingShowPhotoMeta) }
  var guestLockEnabled by remember(formConfig) { mutableStateOf(config.guestLockEnabled) }
  var serverSyncEnabled by remember(formConfig) { mutableStateOf(config.serverSyncEnabled) }
  var serverSyncUrl by remember(formConfig) { mutableStateOf(config.serverSyncUrl) }
  var serverDeviceId by remember(formConfig) { mutableStateOf(config.serverDeviceId) }
  var serverSyncToken by remember(formConfig) { mutableStateOf(config.serverSyncToken) }
  var serverDeviceRoom by remember { mutableStateOf("") }
  var serverProfiles by remember { mutableStateOf<List<ServerDeviceProfile>>(emptyList()) }
  var syncBusy by remember { mutableStateOf(false) }
  var syncStatusText by remember { mutableStateOf<String?>(null) }
  val appCtx = LocalContext.current
  val currentAppVersion = remember(appCtx) {
    runCatching {
      @Suppress("DEPRECATION")
      appCtx.packageManager.getPackageInfo(appCtx.packageName, 0).versionName ?: "0.0.0"
    }.getOrDefault("0.0.0")
  }
  var updateChecking by remember { mutableStateOf(false) }
  var updateDownloading by remember { mutableStateOf(false) }
  var updateProgress by remember { mutableFloatStateOf(0f) }
  var latestRelease by remember { mutableStateOf<AppReleaseInfo?>(null) }
  var updateStatusMsg by remember { mutableStateOf<String?>(null) }

  val mediaPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
    Manifest.permission.READ_MEDIA_IMAGES
  } else {
    Manifest.permission.READ_EXTERNAL_STORAGE
  }
  val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
    if (granted) onRescanPhotos()
  }

  val tabs = listOf(
    "💻 PC / NAS" to "主机与存储探针",
    "🖥️ PVE 集群" to "节点与只读 Token",
    "🖼️ 相框 / 日历" to "画框视听与日程",
    "🏠 HAOS / 调光" to "米家与自动调度",
    "📐 布局 / 组件" to "堆叠浮动与TV预设",
    "🛠️ 专业 / 诊断" to "同步与全链路检测"
  )

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    DenseModalScope {
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = Color(0xFF0B1120),
      contentColor = Color(0xFFE2E8F0),
      border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.42f)),
      modifier = Modifier
        .fillMaxWidth(0.96f)
        .fillMaxHeight(0.94f)
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
      ) {
        // 顶部栏
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("FramePad 数据源与专业设置中心", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFFF1F5F9))
            Text(
              text = configServerUrl?.let { "网页配参已就绪：$it" } ?: "支持浏览器扫码配参、多平板云同步与全链路诊断",
              fontSize = 11.sp,
              color = if (configServerUrl != null) Color(0xFF34D399) else Color(0xFF94A3B8)
            )
          }
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = onToggleWebConfig) {
              Text(if (configServerUrl == null) "开启网页配参" else "停止网页配参", fontSize = 11.sp)
            }
            TextButton(onClick = onDismiss) { Text("取消") }
            Button(onClick = {
              val evStart = (eveningStartHour.toIntOrNull() ?: 20).coerceIn(16, 22)
              val ngStart = (nightStartHour.toIntOrNull() ?: 23).coerceIn((evStart + 1).coerceAtMost(23), 23)
              val bMin = (batteryMinPct.toIntOrNull() ?: 20).coerceIn(5, 85)
              val bMax = (batteryMaxPct.toIntOrNull() ?: 80).coerceIn((bMin + 5).coerceAtMost(99), 99)
              onSave(
                config.copy(
                  pcHost = pcHost.trim(),
                  pcPort = (pcPort.toIntOrNull() ?: 19800).coerceIn(1, 65535),
                  pcMacAddress = pcMacAddress.trim(),
                  omvBaseUrl = omvBaseUrl.trim(),
                  omvWorkbenchUrl = omvWorkbenchUrl.trim(),
                  pollIntervalSec = (pollIntervalSec.toIntOrNull() ?: 5).coerceIn(2, 60),
                  pveBaseUrl = pveBaseUrl.trim(),
                  pveNode = pveNode.trim(),
                  pveToken = pveToken.trim(),
                  pveTrustSelfSigned = pveSelfSigned,
                  photoProtocol = photoProtocol,
                  photoSortOrder = photoSortOrder,
                  photoScaleMode = photoScaleMode,
                  photoSourceUrl = photoSourceUrl.trim(),
                  photoUsername = photoUsername.trim(),
                  photoPassword = photoPassword,
                  photoIntervalSec = (photoIntervalSec.toIntOrNull() ?: 20).coerceIn(5, 300),
                  photoIncludeVideos = photoIncludeVideos,
                  photoVideoMuted = photoVideoMuted,
                  photoVideoMaxSec = (photoVideoMaxSec.toIntOrNull() ?: 30).coerceIn(0, 300),
                  photoUseTranscodedVideos = photoUseTranscodedVideos,
                  photoTranscodeMaxHeight = (photoTranscodeMaxHeight.toIntOrNull() ?: 720).coerceIn(480, 1080),
                  preferServerHubCache = preferServerHubCache,
                  photoFilterText = photoFilterText.trim(),
                  photoAutoCollage = photoAutoCollage,
                  photoPlayMotion = photoPlayMotion,
                  photoTransitionStyle = photoTransitionStyle,
                  photoFrameStyle = photoFrameStyle,
                  photoAmbientPalette = photoAmbientPalette,
                  photoFilterNonScenic = photoFilterNonScenic,
                  photoCollapseBursts = photoCollapseBursts,
                  photoOnThisDayWindowDays = (photoOnThisDayWindowDays.toIntOrNull() ?: 3).coerceIn(0, 15),
                  photoGuestSafeMode = photoGuestSafeMode,
                  photoPauseWhenUnoccupied = photoPauseWhenUnoccupied,
                  photoWelcomeOnThisDay = photoWelcomeOnThisDay,
                  photoBgmEnabled = photoBgmEnabled,
                  photoBgmUrl = photoBgmUrl.trim(),
                  photoBgmVolumePct = (photoBgmVolumePct.toIntOrNull() ?: 30).coerceIn(0, 100),
                  photoSyncServerState = photoSyncServerState,
                  icsUrl = icsUrl.trim(),
                  calendarDefaultView = calendarDefaultView,
                  haosBaseUrl = haosBaseUrl.trim(),
                  haosToken = haosToken.trim(),
                  haosEntityIds = haosEntityIds.trim(),
                  haosTempEntityId = haosTempEntityId.trim(),
                  haosHumidityEntityId = haosHumidityEntityId.trim(),
                  haosOutdoorTempEntityId = haosOutdoorTempEntityId.trim(),
                  haosWeatherEntityId = haosWeatherEntityId.trim(),
                  haosOccupancyEntityId = haosOccupancyEntityId.trim(),
                  haosDoorbellEntityId = haosDoorbellEntityId.trim(),
                  haosProactiveAlerts = haosProactiveAlerts,
                  haosChargerSwitchId = haosChargerSwitchId.trim(),
                  haosFloorplanYaml = haosFloorplanYaml.trim(),
                  autoBrightnessSchedule = autoBrightness,
                  autoNightClockMode = autoNightClockMode,
                  autoNightUnoccupiedMinutes = (autoNightUnoccupiedMinutes.toIntOrNull() ?: 0).coerceIn(0, 240),
                  dayStartHour = (dayStartHour.toIntOrNull() ?: 8).coerceIn(5, 11),
                  dayBrightnessPct = (dayBrightnessPct.toIntOrNull() ?: 70).coerceIn(10, 100),
                  eveningStartHour = evStart,
                  eveningBrightnessPct = (eveningBrightnessPct.toIntOrNull() ?: 25).coerceIn(5, 80),
                  nightStartHour = ngStart,
                  nightBrightnessPct = (nightBrightnessPct.toIntOrNull() ?: 5).coerceIn(3, 50),
                  batteryProtectionEnabled = batteryProtection,
                  batteryMinPct = bMin,
                  batteryMaxPct = bMax,
                  keepScreenOn = keepScreenOn,
                  frameSplitRatio = frameSplitRatio.coerceIn(0.45f, 0.70f),
                  showSparklines = showSparklines,
                  cpuAlertThresholdPct = (cpuAlertThresholdPct.toIntOrNull() ?: 85).coerceIn(50, 99),
                  tempAlertThresholdC = (tempAlertThresholdC.toIntOrNull() ?: 75).coerceIn(45, 105),
                  diskAlertThresholdPct = (diskAlertThresholdPct.toIntOrNull() ?: 85).coerceIn(50, 98),
                  layoutMode = layoutMode,
                  stackedFramePosition = stackedFramePosition,
                  stackedWidgetOrderCsv = LayoutConfigHelper.encodeWidgetList(stackedAllOrder.filter { it in stackedEnabledSet }),
                  stackedAutoRotateEnabled = stackedAutoRotateEnabled,
                  stackedPinnedCount = (stackedPinnedCount.toIntOrNull() ?: 2).coerceIn(0, 5),
                  stackedRotatePageSize = (stackedRotatePageSize.toIntOrNull() ?: 3).coerceIn(1, 5),
                  widgetRotateIntervalSec = (widgetRotateIntervalSec.toIntOrNull() ?: 10).coerceIn(3, 60),
                  floatingTopLeftCsv = LayoutConfigHelper.encodeWidgetList(floatingTopLeft),
                  floatingTopRightCsv = LayoutConfigHelper.encodeWidgetList(floatingTopRight),
                  floatingBottomLeftCsv = LayoutConfigHelper.encodeWidgetList(floatingBottomLeft),
                  floatingBottomRightCsv = LayoutConfigHelper.encodeWidgetList(floatingBottomRight),
                  floatingBgAlpha = floatingBgAlpha.coerceIn(0.15f, 0.80f),
                  floatingCardScale = floatingCardScale.coerceIn(0.80f, 1.30f),
                  uiScale = uiScale.coerceIn(0.55f, 1.35f),
                  floatingAutoRotate = floatingAutoRotate,
                  floatingShowPhotoMeta = floatingShowPhotoMeta,
                  guestLockEnabled = guestLockEnabled,
                  serverSyncEnabled = serverSyncEnabled,
                  serverSyncUrl = serverSyncUrl.trim().trimEnd('/'),
                  serverDeviceId = serverDeviceId.trim(),
                  serverSyncToken = serverSyncToken.trim(),
                  showCalendarCard = DashboardWidgetType.CALENDAR_AGENDA in stackedEnabledSet,
                  showPcCard = DashboardWidgetType.PC_OVERVIEW in stackedEnabledSet,
                  showPveCard = DashboardWidgetType.PVE_CLUSTER in stackedEnabledSet,
                  showOmvCard = DashboardWidgetType.NAS_OVERVIEW in stackedEnabledSet
                )
              )
            }) { Text("保存配置") }
          }
        }

        // 双栏配置区：左分类导航 | 右滚动表单
        Row(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFF0F172A),
            border = BorderStroke(0.8.dp, Color(0xFF22304D)),
            modifier = Modifier
              .weight(0.21f)
              .fillMaxHeight()
          ) {
            Column(
              modifier = Modifier
                .fillMaxSize()
                .padding(7.dp)
                .verticalScroll(rememberScrollState()),
              verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              tabs.forEachIndexed { idx, (title, sub) ->
                val isSel = tab == idx
                Surface(
                  shape = RoundedCornerShape(8.dp),
                  color = if (isSel) Color(0xFF38BDF8).copy(alpha = 0.22f) else Color(0xFF141E33),
                  border = BorderStroke(
                    if (isSel) 1.dp else 0.5.dp,
                    if (isSel) Color(0xFF38BDF8) else Color(0xFF22304D)
                  ),
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { tab = idx }
                ) {
                  Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(title, fontSize = 12.sp, fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium, color = Color(0xFFF1F5F9))
                    Text(sub, fontSize = 9.sp, color = Color(0xFF94A3B8), maxLines = 1, overflow = TextOverflow.Ellipsis)
                  }
                }
              }
            }
          }

          Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFF0F172A),
            border = BorderStroke(0.8.dp, Color(0xFF22304D)),
            modifier = Modifier
              .weight(0.79f)
              .fillMaxHeight()
          ) {
            Column(
              modifier = Modifier
                .fillMaxSize()
                .padding(11.dp)
                .verticalScroll(rememberScrollState()),
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
          when (tab) {
            0 -> {
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = pcHost, onValueChange = { pcHost = it }, label = { Text("Win PC IP（USB 调试 127.0.0.1）") }, singleLine = true, modifier = Modifier.weight(1.4f))
                OutlinedTextField(value = pcPort, onValueChange = { pcPort = it }, label = { Text("WebSocket 端口") }, singleLine = true, modifier = Modifier.weight(0.8f))
              }
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = pcMacAddress, onValueChange = { pcMacAddress = it }, label = { Text("Win PC MAC（WOL 开机）") }, singleLine = true, modifier = Modifier.weight(1.2f))
                OutlinedTextField(value = pollIntervalSec, onValueChange = { pollIntervalSec = it }, label = { Text("轮询周期（2~60 秒）") }, singleLine = true, modifier = Modifier.weight(0.8f))
              }
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = omvBaseUrl, onValueChange = { omvBaseUrl = it }, label = { Text("NAS 探针地址 (Glances/SNMP)") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = omvWorkbenchUrl, onValueChange = { omvWorkbenchUrl = it }, label = { Text("NAS 管理页探测地址") }, singleLine = true, modifier = Modifier.weight(1f))
              }
            }
            1 -> {
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = pveBaseUrl, onValueChange = { pveBaseUrl = it }, label = { Text("PVE API 地址（多台逗号分隔）") }, singleLine = true, modifier = Modifier.weight(1.4f))
                OutlinedTextField(value = pveNode, onValueChange = { pveNode = it }, label = { Text("节点名（留空自动发现）") }, singleLine = true, modifier = Modifier.weight(1f))
              }
              OutlinedTextField(value = pveToken, onValueChange = { pveToken = it }, label = { Text("PVE 只读 Token") }, singleLine = true, modifier = Modifier.fillMaxWidth())
              Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = pveSelfSigned, onCheckedChange = { pveSelfSigned = it })
                Text("允许 PVE 自签名 HTTPS 证书", fontSize = 12.sp)
              }
            }
            2 -> {
              Text("照片来源", fontSize = 12.sp, color = Color(0xFF94A3B8))
              Row(
                modifier = Modifier.horizontalWheelScrollRow(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                PhotoProtocol.entries.forEach { p ->
                  FilterChip(selected = photoProtocol == p, onClick = { photoProtocol = p }, label = { Text(p.label, fontSize = 11.sp) })
                }
              }
              Row(
                modifier = Modifier.horizontalWheelScrollRow(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                PhotoSortOrder.entries.forEach { s ->
                  FilterChip(selected = photoSortOrder == s, onClick = { photoSortOrder = s }, label = { Text(s.label, fontSize = 11.sp) })
                }
                PhotoScaleMode.entries.forEach { m ->
                  FilterChip(selected = photoScaleMode == m, onClick = { photoScaleMode = m }, label = { Text(m.label, fontSize = 11.sp) })
                }
              }
              if (photoProtocol == PhotoProtocol.LOCAL_DEVICE) {
                OutlinedButton(onClick = { permLauncher.launch(mediaPerm) }, modifier = Modifier.fillMaxWidth()) {
                  Text("授权读取平板本机相册并立即扫描")
                }
              } else {
                OutlinedTextField(value = photoSourceUrl, onValueChange = { photoSourceUrl = it }, label = { Text("照片源 URL（WebDAV / Immich / HTTP 目录）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = photoUsername, onValueChange = { photoUsername = it }, label = { Text("照片源用户名（WebDAV 可选）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = photoPassword, onValueChange = { photoPassword = it }, label = { Text("照片源密码或 Immich API Key") }, singleLine = true, modifier = Modifier.fillMaxWidth())
              }
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = photoIntervalSec, onValueChange = { photoIntervalSec = it }, label = { Text("照片间隔(秒)") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = photoVideoMaxSec, onValueChange = { photoVideoMaxSec = it }, label = { Text("视频单段上限(秒,0不限)") }, singleLine = true, modifier = Modifier.weight(1f))
              }
              Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = photoIncludeVideos, onCheckedChange = { photoIncludeVideos = it })
                Text("允许相框混播视频 (.mp4/.mov)", fontSize = 12.sp)
              }
              Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = photoVideoMuted, onCheckedChange = { photoVideoMuted = it })
                Text("视频默认静音轮播（可在相框随时开启声音）", fontSize = 12.sp)
              }
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Checkbox(checked = photoUseTranscodedVideos, onCheckedChange = { photoUseTranscodedVideos = it })
                Text("视频走服务端 VAAPI 转码流（推荐老平板，失败自动回退原片）", fontSize = 12.sp, modifier = Modifier.weight(1f))
              }
              if (photoUseTranscodedVideos) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                  Text("转码档位：", fontSize = 12.sp)
                  listOf(480, 720, 1080).forEach { h ->
                    val sel = (photoTranscodeMaxHeight.toIntOrNull() ?: 720) == h
                    FilterChip(
                      selected = sel,
                      onClick = { photoTranscodeMaxHeight = h.toString() },
                      label = { Text("${h}p", fontSize = 11.sp) }
                    )
                  }
                }
              }
              Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = preferServerHubCache, onCheckedChange = { preferServerHubCache = it })
                Text("优先使用 10.1.1.31 聚合缓存（多平板省电省连接）", fontSize = 12.sp)
              }
              Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = photoAutoCollage, onCheckedChange = { photoAutoCollage = it })
                Text("竖图智能双拼同框（连续竖拍照片左右并排展示）", fontSize = 12.sp)
              }
              Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = photoPlayMotion, onCheckedChange = { photoPlayMotion = it })
                Text("动态照片微动播放（自动播放 MVIMG 内嵌小视频）", fontSize = 12.sp)
              }
              Text("转场动画风格", fontSize = 12.sp, color = Color(0xFF94A3B8))
              Row(
                modifier = Modifier.horizontalWheelScrollRow(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                PhotoTransitionStyle.entries.forEach { t ->
                  FilterChip(selected = photoTransitionStyle == t, onClick = { photoTransitionStyle = t }, label = { Text(t.label, fontSize = 11.sp) })
                }
              }
              Text("画框视觉风格", fontSize = 12.sp, color = Color(0xFF94A3B8))
              Row(
                modifier = Modifier.horizontalWheelScrollRow(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                PhotoFrameStyle.entries.forEach { f ->
                  FilterChip(selected = photoFrameStyle == f, onClick = { photoFrameStyle = f }, label = { Text(f.label, fontSize = 11.sp) })
                }
              }
              Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = photoAmbientPalette, onCheckedChange = { photoAmbientPalette = it })
                Text("照片色调自适应边框微光（Ambient Palette）", fontSize = 12.sp)
              }
              Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = photoFilterNonScenic, onCheckedChange = { photoFilterNonScenic = it })
                Text("净屏过滤（自动跳过白底截图、证件/文档翻拍）", fontSize = 12.sp)
              }
              Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = photoCollapseBursts, onCheckedChange = { photoCollapseBursts = it })
                Text("相似连拍折叠去重（保留精选与收藏）", fontSize = 12.sp)
              }
              Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = photoGuestSafeMode, onCheckedChange = { photoGuestSafeMode = it })
                Text("访客锁启用时仅展示★安全精选收藏相册", fontSize = 12.sp)
              }
              Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = photoPauseWhenUnoccupied, onCheckedChange = { photoPauseWhenUnoccupied = it })
                Text("HAOS 检测到客厅无人超过 3 分钟自动停播省电", fontSize = 12.sp)
              }
              Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = photoWelcomeOnThisDay, onCheckedChange = { photoWelcomeOnThisDay = it })
                Text("清晨回家自动提示「那年今日」回忆", fontSize = 12.sp)
              }
              Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = photoSyncServerState, onCheckedChange = { photoSyncServerState = it })
                Text("全屋多平板云端同步收藏、屏蔽与便签", fontSize = 12.sp)
              }
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = photoOnThisDayWindowDays, onValueChange = { photoOnThisDayWindowDays = it }, label = { Text("那年今日±天数") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = photoBgmVolumePct, onValueChange = { photoBgmVolumePct = it }, label = { Text("BGM音量(0~100)") }, singleLine = true, modifier = Modifier.weight(1f))
              }
              Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = photoBgmEnabled, onCheckedChange = { photoBgmEnabled = it })
                Text("开启相册背景音乐（播放有声视频时自动闪避静音）", fontSize = 12.sp)
              }
              OutlinedTextField(value = photoBgmUrl, onValueChange = { photoBgmUrl = it }, label = { Text("自定义 BGM 音频流 URL（留空自动读取服务端音乐目录）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
              OutlinedTextField(value = photoFilterText, onValueChange = { photoFilterText = it }, label = { Text("相册过滤词（留空显示全部，★ 收藏，on_this_day 那年今日）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
              OutlinedTextField(value = icsUrl, onValueChange = { icsUrl = it }, label = { Text("ICS 日程订阅链接（可选）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
              Text("日历小组件默认视图", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF38BDF8))
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CalendarDefaultView.entries.forEach { view ->
                  FilterChip(
                    selected = calendarDefaultView == view,
                    onClick = { calendarDefaultView = view },
                    label = { Text(view.label, fontSize = 11.sp) }
                  )
                }
              }
            }
            3 -> {
              OutlinedTextField(value = haosBaseUrl, onValueChange = { haosBaseUrl = it }, label = { Text("HAOS 地址（如 http://10.1.1.21:8123）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
              OutlinedTextField(value = haosToken, onValueChange = { haosToken = it }, label = { Text("HAOS Long-Lived Access Token") }, singleLine = true, modifier = Modifier.fillMaxWidth())
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                  enabled = !haosFetching,
                  onClick = {
                    haosFetching = true
                    haosFetchMsg = "正在拉取 HAOS 房间与设备列表..."
                    uiScope.launch {
                      HaosClient.fetchSnapshotWithAreas(haosBaseUrl, haosToken)
                        .onSuccess { ov ->
                          liveHaosOverview = ov
                          haosFetchMsg = "已同步 ${ov.selectableCatalog.size} 个可用设备（${ov.areas.size} 个房间）"
                        }
                        .onFailure { ex ->
                          haosFetchMsg = "拉取失败：${ex.message}"
                        }
                      haosFetching = false
                    }
                  },
                  modifier = Modifier.weight(1f)
                ) {
                  Text(if (haosFetching) "同步中..." else "加载设备选项", fontSize = 12.sp)
                }
                OutlinedButton(
                  enabled = !haosFetching,
                  onClick = { showHaosLogin = !showHaosLogin },
                  modifier = Modifier.weight(1f)
                ) {
                  Text(if (showHaosLogin) "收起账密登录" else "账密获取 Token", fontSize = 12.sp)
                }
              }
              if (showHaosLogin) {
                Surface(color = Color(0xFF17223B), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                  Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("免复制粘贴：输入 HAOS 账号密码自动生成 10 年 Token 并加载设备", fontSize = 11.sp, color = Color(0xFF94A3B8))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                      OutlinedTextField(value = haosUser, onValueChange = { haosUser = it }, label = { Text("用户名") }, singleLine = true, modifier = Modifier.weight(1f))
                      OutlinedTextField(value = haosPass, onValueChange = { haosPass = it }, label = { Text("密码") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Button(
                      enabled = !haosFetching,
                      onClick = {
                        haosFetching = true
                        haosFetchMsg = "正在登录 HAOS 并生成令牌..."
                        uiScope.launch {
                          HaosAuthHelper.createLongLivedToken(haosBaseUrl, haosUser, haosPass)
                            .onSuccess { newTok ->
                              haosToken = newTok
                              haosPass = ""
                              showHaosLogin = false
                              HaosClient.fetchSnapshotWithAreas(haosBaseUrl, newTok)
                                .onSuccess { ov ->
                                  liveHaosOverview = ov
                                  haosFetchMsg = "已自动填入 Token 并同步 ${ov.areas.size} 个房间、${ov.selectableCatalog.size} 个设备！"
                                }
                                .onFailure {
                                  haosFetchMsg = "已自动填入长效 Token，请点「加载设备选项」"
                                }
                            }
                            .onFailure { ex ->
                              haosFetchMsg = "登录失败：${ex.message}"
                            }
                          haosFetching = false
                        }
                      },
                      modifier = Modifier.fillMaxWidth()
                    ) {
                      Text("登录并自动生成 Token", fontSize = 12.sp)
                    }
                  }
                }
              }
              haosFetchMsg?.let { msg ->
                Text(msg, fontSize = 11.sp, color = Color(0xFF38BDF8))
              }

              val ov = liveHaosOverview
              if (ov != null && ov.areas.isNotEmpty()) {
                Text("📍 按所在房间一键自动匹配（免逐个挑）", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF38BDF8))
                Row(
                modifier = Modifier.horizontalWheelScrollRow(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                  ov.areas.forEach { area ->
                    FilterChip(
                      selected = false,
                      onClick = {
                        val preset = ov.recommendRoomPreset(area)
                        preset.tempEntityId?.let { haosTempEntityId = it }
                        preset.humidityEntityId?.let { haosHumidityEntityId = it }
                        haosOccupancyEntityId = preset.occupancyEntityId.orEmpty()
                        if (preset.controlEntityIds.isNotEmpty()) {
                          haosEntityIds = preset.controlEntityIds.joinToString(",")
                        }
                        haosFetchMsg = "已按「$area」自动填入温湿度、人体传感器与 ${preset.controlEntityIds.size} 个常用设备"
                      },
                      label = { Text(area, fontSize = 11.sp) }
                    )
                  }
                }
              }

              val selectedControlIds = remember(haosEntityIds) {
                haosEntityIds.split(',', '，', ';').map { it.trim() }.filter { it.isNotEmpty() }
              }
              val controlSummary = if (selectedControlIds.isEmpty()) {
                "未选择（点击按房间/类型多选设备）"
              } else {
                "已选 ${selectedControlIds.size} 项：" + selectedControlIds.take(3).joinToString("、") { id ->
                  ov?.displayLabel(id) ?: id
                } + if (selectedControlIds.size > 3) " 等" else ""
              }

              HaosPickerFieldRow(
                title = "快捷控制设备（底部栏，支持多选）",
                summary = controlSummary,
                hasValue = selectedControlIds.isNotEmpty(),
                onPick = { activeHaosPicker = HaosPickerField.CONTROLS },
                onClear = { haosEntityIds = "" }
              )
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HaosPickerFieldRow(
                  title = "室内温度传感器",
                  summary = haosTempEntityId.takeIf { it.isNotBlank() }?.let { ov?.displayLabel(it) ?: it } ?: "自动识别室内温度",
                  hasValue = haosTempEntityId.isNotBlank(),
                  onPick = { activeHaosPicker = HaosPickerField.INDOOR_TEMP },
                  onClear = { haosTempEntityId = "" },
                  modifier = Modifier.weight(1f)
                )
                HaosPickerFieldRow(
                  title = "湿度传感器",
                  summary = haosHumidityEntityId.takeIf { it.isNotBlank() }?.let { ov?.displayLabel(it) ?: it } ?: "自动识别室内湿度",
                  hasValue = haosHumidityEntityId.isNotBlank(),
                  onPick = { activeHaosPicker = HaosPickerField.HUMIDITY },
                  onClear = { haosHumidityEntityId = "" },
                  modifier = Modifier.weight(1f)
                )
              }
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HaosPickerFieldRow(
                  title = "室外温度传感器",
                  summary = haosOutdoorTempEntityId.takeIf { it.isNotBlank() }?.let { ov?.displayLabel(it) ?: it } ?: "自动识别室外温度",
                  hasValue = haosOutdoorTempEntityId.isNotBlank(),
                  onPick = { activeHaosPicker = HaosPickerField.OUTDOOR_TEMP },
                  onClear = { haosOutdoorTempEntityId = "" },
                  modifier = Modifier.weight(1f)
                )
                HaosPickerFieldRow(
                  title = "天气预报来源",
                  summary = haosWeatherEntityId.takeIf { it.isNotBlank() }?.let { ov?.displayLabel(it) ?: it } ?: "自动选择首个天气",
                  hasValue = haosWeatherEntityId.isNotBlank(),
                  onPick = { activeHaosPicker = HaosPickerField.WEATHER },
                  onClear = { haosWeatherEntityId = "" },
                  modifier = Modifier.weight(1f)
                )
              }
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HaosPickerFieldRow(
                  title = "人体存在传感器",
                  summary = haosOccupancyEntityId.takeIf { it.isNotBlank() }?.let { ov?.displayLabel(it) ?: it } ?: "未启用无人联动",
                  hasValue = haosOccupancyEntityId.isNotBlank(),
                  onPick = { activeHaosPicker = HaosPickerField.OCCUPANCY },
                  onClear = { haosOccupancyEntityId = "" },
                  modifier = Modifier.weight(1f)
                )
                HaosPickerFieldRow(
                  title = "充电防鼓包插座",
                  summary = haosChargerSwitchId.takeIf { it.isNotBlank() }?.let { ov?.displayLabel(it) ?: it } ?: "未启用插座控制",
                  hasValue = haosChargerSwitchId.isNotBlank(),
                  onPick = { activeHaosPicker = HaosPickerField.CHARGER_SWITCH },
                  onClear = { haosChargerSwitchId = "" },
                  modifier = Modifier.weight(1f)
                )
              }
              HaosPickerFieldRow(
                title = "门铃 / 玄关监控弹屏触发实体（触发时弹出监控画面 30 秒）",
                summary = haosDoorbellEntityId.takeIf { it.isNotBlank() }?.let { ov?.displayLabel(it) ?: it } ?: "未启用来人自动弹屏",
                hasValue = haosDoorbellEntityId.isNotBlank(),
                onPick = { activeHaosPicker = HaosPickerField.DOORBELL },
                onClear = { haosDoorbellEntityId = "" }
              )
              Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = haosProactiveAlerts, onCheckedChange = { haosProactiveAlerts = it })
                Text("启用关键事件主动提醒（洗衣完成 / 打印完成 / UPS停电 / 下雨未关窗）", fontSize = 12.sp)
              }
              OutlinedTextField(
                value = haosFloorplanYaml,
                onValueChange = { haosFloorplanYaml = it },
                label = { Text("全屋灯光户型图 YAML（粘贴 HA picture-elements）") },
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
              )
              Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = autoBrightness, onCheckedChange = { autoBrightness = it })
                Text("启用分时段自动亮度调度", fontSize = 13.sp)
              }
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = dayStartHour, onValueChange = { dayStartHour = it }, label = { Text("日间起(时)") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = dayBrightnessPct, onValueChange = { dayBrightnessPct = it }, label = { Text("日亮度%") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = eveningStartHour, onValueChange = { eveningStartHour = it }, label = { Text("护眼起(时)") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = eveningBrightnessPct, onValueChange = { eveningBrightnessPct = it }, label = { Text("晚亮度%") }, singleLine = true, modifier = Modifier.weight(1f))
              }
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = nightStartHour, onValueChange = { nightStartHour = it }, label = { Text("夜间起(时)") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = nightBrightnessPct, onValueChange = { nightBrightnessPct = it }, label = { Text("夜亮度%") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = batteryMinPct, onValueChange = { batteryMinPct = it }, label = { Text("充电下限%") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = batteryMaxPct, onValueChange = { batteryMaxPct = it }, label = { Text("停充上限%") }, singleLine = true, modifier = Modifier.weight(1f))
              }
              Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = batteryProtection, onCheckedChange = { batteryProtection = it })
                Text("启用电量区间防鼓包插座联动", fontSize = 13.sp)
              }
              Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = keepScreenOn, onCheckedChange = { keepScreenOn = it })
                Text("日间/护眼时段保持屏幕常亮", fontSize = 13.sp)
              }
              Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = autoNightClockMode, onCheckedChange = { autoNightClockMode = it })
                Text("夜间时段自动切入极简纯时钟待机", fontSize = 13.sp)
              }
              OutlinedTextField(value = autoNightUnoccupiedMinutes, onValueChange = { autoNightUnoccupiedMinutes = it }, label = { Text("无人持续自动待机（分钟，0=关闭，需人体传感器）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            4 -> {
              Text("一键布局情景预设", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF34D399))
              Row(
                modifier = Modifier.horizontalWheelScrollRow(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                LayoutPreset.entries.forEach { preset ->
                  FilterChip(
                    selected = false,
                    onClick = {
                      val applied = LayoutConfigHelper.applyPreset(config, preset)
                      layoutMode = applied.layoutMode
                      stackedFramePosition = applied.stackedFramePosition
                      frameSplitRatio = applied.frameSplitRatio
                      stackedAutoRotateEnabled = applied.stackedAutoRotateEnabled
                      stackedPinnedCount = applied.stackedPinnedCount.toString()
                      stackedRotatePageSize = applied.stackedRotatePageSize.toString()
                      widgetRotateIntervalSec = applied.widgetRotateIntervalSec.toString()
                      val active = LayoutConfigHelper.resolveStackedWidgets(applied)
                      stackedAllOrder = active + DashboardWidgetType.entries.filter { it !in active }
                      stackedEnabledSet = active.toSet()
                      floatingBgAlpha = applied.floatingBgAlpha
                      floatingCardScale = applied.floatingCardScale
                      uiScale = applied.uiScale
                      floatingAutoRotate = applied.floatingAutoRotate
                      floatingShowPhotoMeta = applied.floatingShowPhotoMeta
                      floatingTopLeft = LayoutConfigHelper.parseWidgetList(applied.floatingTopLeftCsv)
                      floatingTopRight = LayoutConfigHelper.parseWidgetList(applied.floatingTopRightCsv)
                      floatingBottomLeft = LayoutConfigHelper.parseWidgetList(applied.floatingBottomLeftCsv)
                      floatingBottomRight = LayoutConfigHelper.parseWidgetList(applied.floatingBottomRightCsv)
                      showCalendarCard = applied.showCalendarCard
                      showPcCard = applied.showPcCard
                      showPveCard = applied.showPveCard
                      showOmvCard = applied.showOmvCard
                    },
                    label = { Text(preset.label, fontSize = 11.sp) }
                  )
                }
              }

              Text("排布模式（两种风格自由切换）", fontSize = 12.sp, color = Color(0xFF94A3B8))
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DashboardLayoutMode.entries.forEach { m ->
                  FilterChip(selected = layoutMode == m, onClick = { layoutMode = m }, label = { Text(m.label, fontSize = 12.sp) })
                }
              }

              Text("全局界面缩放比 / 信息密度：${(uiScale * 100).toInt()}%", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF38BDF8))
              Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
              ) {
                listOf(
                  0.58f to "58% 超密",
                  0.68f to "68% 高密",
                  0.78f to "78% 紧凑",
                  0.88f to "88% 偏紧",
                  1.00f to "100% 标准",
                  1.15f to "115% 舒展",
                  1.28f to "128% 大屏"
                ).forEach { (presetScale, lbl) ->
                  FilterChip(
                    selected = kotlin.math.abs(uiScale - presetScale) < 0.025f,
                    onClick = { uiScale = presetScale },
                    label = { Text(lbl, fontSize = 10.sp) }
                  )
                }
              }
              Slider(
                value = uiScale,
                onValueChange = { uiScale = (kotlin.math.round(it * 50f) / 50f).coerceIn(0.55f, 1.35f) },
                valueRange = 0.55f..1.35f
              )

              Text("堆叠排布设置", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF38BDF8))
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StackedFramePosition.entries.forEach { p ->
                  FilterChip(selected = stackedFramePosition == p, onClick = { stackedFramePosition = p }, label = { Text(p.label, fontSize = 11.sp) })
                }
              }
              Text("相框宽度占比：${(frameSplitRatio * 100).toInt()}%", fontSize = 12.sp)
              Slider(
                value = frameSplitRatio,
                onValueChange = { frameSplitRatio = it.coerceIn(0.45f, 0.70f) },
                valueRange = 0.45f..0.70f
              )
              Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = stackedAutoRotateEnabled, onCheckedChange = { stackedAutoRotateEnabled = it })
                Text("堆叠模式启用下部组件自动轮换", fontSize = 12.sp)
              }
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = stackedPinnedCount, onValueChange = { stackedPinnedCount = it }, label = { Text("顶部固定") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = stackedRotatePageSize, onValueChange = { stackedRotatePageSize = it }, label = { Text("每组轮换") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = widgetRotateIntervalSec, onValueChange = { widgetRotateIntervalSec = it }, label = { Text("轮换秒数") }, singleLine = true, modifier = Modifier.weight(1f))
              }
              Text("堆叠组件勾选与上下排序", fontSize = 12.sp, color = Color(0xFF94A3B8))
              stackedAllOrder.forEachIndexed { idx, w ->
                val enabled = w in stackedEnabledSet
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.fillMaxWidth()
                ) {
                  Checkbox(
                    checked = enabled,
                    onCheckedChange = { checked ->
                      stackedEnabledSet = if (checked) stackedEnabledSet + w else stackedEnabledSet - w
                    }
                  )
                  Column(modifier = Modifier.weight(1f)) {
                    Text(w.label, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Text(w.description, fontSize = 10.sp, color = Color(0xFF94A3B8))
                  }
                  IconButton(
                    enabled = idx > 0,
                    onClick = {
                      val list = stackedAllOrder.toMutableList()
                      val tmp = list[idx - 1]
                      list[idx - 1] = list[idx]
                      list[idx] = tmp
                      stackedAllOrder = list
                    },
                    modifier = Modifier.size(28.dp)
                  ) {
                    Icon(Icons.Outlined.ArrowUpward, contentDescription = "上移", modifier = Modifier.size(16.dp))
                  }
                  IconButton(
                    enabled = idx < stackedAllOrder.lastIndex,
                    onClick = {
                      val list = stackedAllOrder.toMutableList()
                      val tmp = list[idx + 1]
                      list[idx + 1] = list[idx]
                      list[idx] = tmp
                      stackedAllOrder = list
                    },
                    modifier = Modifier.size(28.dp)
                  ) {
                    Icon(Icons.Outlined.ArrowDownward, contentDescription = "下移", modifier = Modifier.size(16.dp))
                  }
                }
              }

              Text("浮动排布（全屏照片悬浮组件）", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFA78BFA), modifier = Modifier.padding(top = 6.dp))
              Text("浮层半透明底色浓度：${(floatingBgAlpha * 100).toInt()}%", fontSize = 12.sp)
              Slider(
                value = floatingBgAlpha,
                onValueChange = { floatingBgAlpha = it.coerceIn(0.15f, 0.80f) },
                valueRange = 0.15f..0.80f
              )
              Text("浮层卡片尺寸缩放：${(floatingCardScale * 100).toInt()}%（适配大屏/高分屏）", fontSize = 12.sp)
              Slider(
                value = floatingCardScale,
                onValueChange = { floatingCardScale = it.coerceIn(0.80f, 1.30f) },
                valueRange = 0.80f..1.30f
              )
              Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = floatingAutoRotate, onCheckedChange = { floatingAutoRotate = it })
                Text("多组件角落自动轮换", fontSize = 12.sp)
              }
              Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = floatingShowPhotoMeta, onCheckedChange = { floatingShowPhotoMeta = it })
                Text("浮动模式显示照片标题与进度", fontSize = 12.sp)
              }

              val anchorBindings = listOf(
                FloatingAnchor.TOP_LEFT to floatingTopLeft,
                FloatingAnchor.TOP_RIGHT to floatingTopRight,
                FloatingAnchor.BOTTOM_LEFT to floatingBottomLeft,
                FloatingAnchor.BOTTOM_RIGHT to floatingBottomRight
              )
              anchorBindings.forEach { (anchor, currentList) ->
                Text("${anchor.label}组件（选多个将自动轮换）", fontSize = 11.sp, color = Color(0xFF94A3B8))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                  DashboardWidgetType.entries.forEach { w ->
                    val selected = w in currentList
                    FilterChip(
                      selected = selected,
                      onClick = {
                        val updated = if (selected) currentList - w else currentList + w
                        when (anchor) {
                          FloatingAnchor.TOP_LEFT -> floatingTopLeft = updated
                          FloatingAnchor.TOP_RIGHT -> floatingTopRight = updated
                          FloatingAnchor.BOTTOM_LEFT -> floatingBottomLeft = updated
                          FloatingAnchor.BOTTOM_RIGHT -> floatingBottomRight = updated
                        }
                      },
                      label = { Text(w.label, fontSize = 11.sp) }
                    )
                  }
                }
              }
            }
            5 -> {
              Surface(
                color = Color(0xFF13203A),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(0.8.dp, Color(0xFF38BDF8).copy(alpha = 0.35f))
              ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("服务端集中配置与多设备同步（v${config.configRevision}）", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF38BDF8))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                      Checkbox(checked = serverSyncEnabled, onCheckedChange = { serverSyncEnabled = it })
                      Text("自动同步", fontSize = 11.sp)
                    }
                  }
                  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                      value = serverSyncUrl,
                      onValueChange = { serverSyncUrl = it },
                      label = { Text("控制中心地址") },
                      placeholder = { Text("http://10.1.1.31") },
                      singleLine = true,
                      modifier = Modifier.weight(1.2f)
                    )
                    OutlinedTextField(
                      value = serverDeviceId,
                      onValueChange = { serverDeviceId = it },
                      label = { Text("设备档案 ID") },
                      placeholder = { Text("如 study-xiaomi") },
                      singleLine = true,
                      modifier = Modifier.weight(1f)
                    )
                  }
                  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                      value = serverSyncToken,
                      onValueChange = { serverSyncToken = it },
                      label = { Text("同步密钥 (可选)") },
                      singleLine = true,
                      modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                      value = serverDeviceRoom,
                      onValueChange = { serverDeviceRoom = it },
                      label = { Text("上传房间名 (可选)") },
                      placeholder = { Text("客厅 / 小屋") },
                      singleLine = true,
                      modifier = Modifier.weight(0.9f)
                    )
                  }
                  Row(
                modifier = Modifier.horizontalWheelScrollRow(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                    OutlinedButton(
                      enabled = !syncBusy && serverSyncUrl.isNotBlank(),
                      onClick = {
                        syncBusy = true
                        syncStatusText = "正在读取服务端设备档案..."
                        uiScope.launch {
                          val res = onFetchServerProfiles(serverSyncUrl, serverSyncToken)
                          res.onSuccess { list ->
                            serverProfiles = list
                            syncStatusText = if (list.isEmpty()) "服务端暂无历史档案，可直接上传本机配置新建" else "已获取 ${list.size} 个档案，点击下方标签快速填入"
                          }.onFailure { err ->
                            syncStatusText = "获取档案失败：${err.message}"
                          }
                          syncBusy = false
                        }
                      }
                    ) { Text("读取服务端档案", fontSize = 11.sp) }

                    OutlinedButton(
                      enabled = !syncBusy && serverSyncUrl.isNotBlank() && serverDeviceId.isNotBlank(),
                      onClick = {
                        syncBusy = true
                        syncStatusText = "正在从服务端拉取配置..."
                        uiScope.launch {
                          val res = onSyncFromServer(serverSyncUrl, serverDeviceId, serverSyncToken)
                          res.onSuccess { rev ->
                            serverSyncEnabled = true
                            syncStatusText = "同步成功！已应用服务端配置 (v$rev)，关闭设置即生效"
                          }.onFailure { err ->
                            syncStatusText = "拉取失败：${err.message}"
                          }
                          syncBusy = false
                        }
                      }
                    ) { Text("从服务端拉取", fontSize = 11.sp) }

                    OutlinedButton(
                      enabled = !syncBusy,
                      onClick = {
                        syncBusy = true
                        syncStatusText = "正在双向同步 Web/Android 自动化规则..."
                        uiScope.launch {
                          val res = com.framepad.data.settings.ServerSyncClient()
                            .syncSharedRules(serverSyncUrl.ifBlank { photoSourceUrl }, config.applianceRulesJson)
                          res.onSuccess { (mergedJson, cnt) ->
                            // Apply merged shared rules immediately via save
                            syncStatusText = "规则双向同步完成（上报 $cnt 条，已合并服务端共享规则）"
                            onSave(config.copy(applianceRulesJson = mergedJson))
                          }.onFailure { err ->
                            syncStatusText = "规则同步失败：${err.message}"
                          }
                          syncBusy = false
                        }
                      }
                    ) { Text("同步共享规则", fontSize = 11.sp) }

                    OutlinedButton(
                      enabled = !syncBusy && serverSyncUrl.isNotBlank() && serverDeviceId.isNotBlank(),
                      onClick = {
                        syncBusy = true
                        syncStatusText = "正在上传本机配置到服务端..."
                        uiScope.launch {
                          val devTitle = "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}".trim()
                          val res = onUploadToServer(serverSyncUrl, serverDeviceId, serverSyncToken, devTitle, serverDeviceRoom)
                          res.onSuccess { rev ->
                            serverSyncEnabled = true
                            syncStatusText = "已上传至档案「$serverDeviceId」(v$rev)"
                          }.onFailure { err ->
                            syncStatusText = "上传失败：${err.message}"
                          }
                          syncBusy = false
                        }
                      }
                    ) { Text("上传当前配置", fontSize = 11.sp) }
                  }
                  if (serverProfiles.isNotEmpty()) {
                    Row(
                modifier = Modifier.horizontalWheelScrollRow(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                      serverProfiles.forEach { prof ->
                        FilterChip(
                          selected = serverDeviceId.equals(prof.id, ignoreCase = true),
                          onClick = {
                            serverDeviceId = prof.id
                            if (prof.room.isNotBlank()) serverDeviceRoom = prof.room
                          },
                          label = {
                            val st = if (prof.online) "在线" else "离线"
                            Text("${prof.name.ifBlank { prof.id }} (v${prof.revision}·$st)", fontSize = 11.sp)
                          }
                        )
                      }
                    }
                  }
                  syncStatusText?.let { msg ->
                    Text(msg, fontSize = 11.sp, color = if ("失败" in msg) Color(0xFFF87171) else Color(0xFF34D399))
                  }
                }
              }

              Row(
                modifier = Modifier.horizontalWheelScrollRow(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                FilterChip(selected = showSparklines, onClick = { showSparklines = !showSparklines }, label = { Text("趋势曲线", fontSize = 11.sp) })
              }
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = cpuAlertThresholdPct, onValueChange = { cpuAlertThresholdPct = it }, label = { Text("CPU 告警%") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = tempAlertThresholdC, onValueChange = { tempAlertThresholdC = it }, label = { Text("温度告警°C") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = diskAlertThresholdPct, onValueChange = { diskAlertThresholdPct = it }, label = { Text("存储告警%") }, singleLine = true, modifier = Modifier.weight(1f))
              }

              Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = launcherModeEnabled, onCheckedChange = { onToggleLauncherMode(it) })
                Text("启用独立桌面 (Launcher) 模式，按 Home 键可设为主屏幕", fontSize = 12.sp)
              }
              Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = guestLockEnabled, onCheckedChange = { guestLockEnabled = it })
                Text("开启壁挂访客只读锁（隐藏设置/删图/删日程，长按解锁）", fontSize = 12.sp)
              }
              Surface(
                color = Color(0xFF13203A),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
                border = BorderStroke(0.8.dp, Color(0xFF34D399).copy(alpha = 0.35f))
              ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                  ) {
                    Text("在线版本升级（当前 v$currentAppVersion）", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF34D399))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                      OutlinedButton(
                        enabled = !updateChecking && !updateDownloading,
                        onClick = {
                          updateChecking = true
                          updateStatusMsg = "正在查询服务器镜像与 GitHub Releases..."
                          uiScope.launch {
                            AppUpdateHelper.checkLatestRelease(
                              currentVersionName = currentAppVersion,
                              serverSyncUrl = serverSyncUrl,
                              photoBaseUrl = photoSourceUrl
                            )
                              .onSuccess { rel ->
                                latestRelease = rel
                                val srcLbl = if (rel.source == "server") "服务器镜像" else "GitHub"
                                updateStatusMsg = if (rel.hasNewerVersion) {
                                  "发现新版本 ${rel.tagName}（来源：$srcLbl，${String.format(java.util.Locale.US, "%.1f", rel.apkSizeBytes / (1024f * 1024f))} MB）"
                                } else {
                                  "已是最新版本 (${rel.tagName} · 来源：$srcLbl)"
                                }
                              }
                              .onFailure { err ->
                                updateStatusMsg = "检查失败：${err.message}"
                              }
                            updateChecking = false
                          }
                        }
                      ) {
                        Text(if (updateChecking) "检查中..." else "检查更新", fontSize = 11.sp)
                      }
                      if (latestRelease?.hasNewerVersion == true && !updateDownloading) {
                        Button(
                          onClick = {
                            val rel = latestRelease ?: return@Button
                            updateDownloading = true
                            updateProgress = 0f
                            val srcLbl = if (rel.source == "server") "服务器镜像" else "GitHub"
                            updateStatusMsg = "正在从 $srcLbl 下载 ${rel.apkName}（支持断点续传与自动重试）..."
                            uiScope.launch {
                              AppUpdateHelper.downloadAndInstallApk(
                                context = appCtx,
                                downloadUrl = rel.apkDownloadUrl,
                                fallbackUrl = rel.fallbackDownloadUrl
                              ) { p ->
                                updateProgress = p
                              }.onSuccess {
                                updateStatusMsg = "下载完成，已拉起系统安装器（如签名不同请先卸载旧版）"
                              }.onFailure { err ->
                                updateStatusMsg = "安装失败：${err.message}"
                              }
                              updateDownloading = false
                            }
                          }
                        ) {
                          Text("下载并安装", fontSize = 11.sp)
                        }
                      }
                    }
                  }
                  if (updateDownloading) {
                    androidx.compose.material3.LinearProgressIndicator(
                      progress = { updateProgress },
                      modifier = Modifier.fillMaxWidth()
                    )
                  }
                  updateStatusMsg?.let { msg ->
                    Text(msg, fontSize = 11.sp, color = if ("失败" in msg) Color(0xFFF87171) else Color(0xFF94A3B8))
                  }
                }
              }
              OutlinedButton(
                onClick = onRunDiagnostics,
                enabled = !isRunningDiagnostics,
                modifier = Modifier.fillMaxWidth()
              ) {
                if (isRunningDiagnostics) {
                  CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                  Spacer(Modifier.width(8.dp))
                  Text("正在并行诊断各节点...")
                } else {
                  Icon(Icons.Outlined.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("一键全链路连通性诊断")
                }
              }

              if (diagnostics.isNotEmpty()) {
                Surface(color = Color(0xFF1E293B), shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)) {
                  Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    diagnostics.forEach { d ->
                      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                          imageVector = if (d.ok) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                          contentDescription = null,
                          tint = if (d.ok) Color(0xFF34D399) else Color(0xFFF87171),
                          modifier = Modifier.size(16.dp)
                        )
                        Text(
                          text = "${d.targetName} (${d.latencyMs}ms): ${d.detail}",
                          fontSize = 12.sp,
                          fontWeight = FontWeight.Medium
                        )
                      }
                    }
                  }
                }
              }
            }
          }
        }
          }
        }
      }
    }
    }
  }

  activeHaosPicker?.let { pickerField ->
    val category = when (pickerField) {
      HaosPickerField.CONTROLS -> HaosPickerCategory.CONTROLLABLE
      HaosPickerField.INDOOR_TEMP, HaosPickerField.OUTDOOR_TEMP -> HaosPickerCategory.TEMPERATURE
      HaosPickerField.HUMIDITY -> HaosPickerCategory.HUMIDITY
      HaosPickerField.WEATHER -> HaosPickerCategory.WEATHER
      HaosPickerField.OCCUPANCY, HaosPickerField.DOORBELL -> HaosPickerCategory.OCCUPANCY
      HaosPickerField.CHARGER_SWITCH -> HaosPickerCategory.CHARGER_SWITCH
    }
    val currentSelection = when (pickerField) {
      HaosPickerField.CONTROLS -> haosEntityIds.split(',', '，', ';').map { it.trim() }.filter { it.isNotEmpty() }
      HaosPickerField.INDOOR_TEMP -> listOfNotNull(haosTempEntityId.takeIf { it.isNotBlank() })
      HaosPickerField.HUMIDITY -> listOfNotNull(haosHumidityEntityId.takeIf { it.isNotBlank() })
      HaosPickerField.OUTDOOR_TEMP -> listOfNotNull(haosOutdoorTempEntityId.takeIf { it.isNotBlank() })
      HaosPickerField.WEATHER -> listOfNotNull(haosWeatherEntityId.takeIf { it.isNotBlank() })
      HaosPickerField.OCCUPANCY -> listOfNotNull(haosOccupancyEntityId.takeIf { it.isNotBlank() })
      HaosPickerField.DOORBELL -> listOfNotNull(haosDoorbellEntityId.takeIf { it.isNotBlank() })
      HaosPickerField.CHARGER_SWITCH -> listOfNotNull(haosChargerSwitchId.takeIf { it.isNotBlank() })
    }
    val title = when (pickerField) {
      HaosPickerField.CONTROLS -> "选择快捷控制设备（可多选）"
      HaosPickerField.INDOOR_TEMP -> "选择室内温度传感器"
      HaosPickerField.HUMIDITY -> "选择湿度传感器"
      HaosPickerField.OUTDOOR_TEMP -> "选择室外温度传感器"
      HaosPickerField.WEATHER -> "选择天气预报实体"
      HaosPickerField.OCCUPANCY -> "选择人体存在 / 移动传感器"
      HaosPickerField.DOORBELL -> "选择门铃 / 玄关触发实体"
      HaosPickerField.CHARGER_SWITCH -> "选择充电保护智能插座"
    }
    HaosEntityPickerDialog(
      title = title,
      category = category,
      overview = liveHaosOverview,
      initialSelectedIds = currentSelection,
      onApply = { chosen ->
        val joined = chosen.joinToString(",")
        val single = chosen.firstOrNull().orEmpty()
        when (pickerField) {
          HaosPickerField.CONTROLS -> haosEntityIds = joined
          HaosPickerField.INDOOR_TEMP -> haosTempEntityId = single
          HaosPickerField.HUMIDITY -> haosHumidityEntityId = single
          HaosPickerField.OUTDOOR_TEMP -> haosOutdoorTempEntityId = single
          HaosPickerField.WEATHER -> haosWeatherEntityId = single
          HaosPickerField.OCCUPANCY -> haosOccupancyEntityId = single
          HaosPickerField.DOORBELL -> haosDoorbellEntityId = single
          HaosPickerField.CHARGER_SWITCH -> haosChargerSwitchId = single
        }
        activeHaosPicker = null
      },
      onDismiss = { activeHaosPicker = null }
    )
  }
}

@Composable
private fun HaosPickerFieldRow(
  title: String,
  summary: String,
  hasValue: Boolean,
  onPick: () -> Unit,
  onClear: () -> Unit,
  modifier: Modifier = Modifier
) {
  Surface(
    shape = RoundedCornerShape(10.dp),
    color = Color(0xFF17223B),
    border = BorderStroke(0.8.dp, if (hasValue) Color(0xFF38BDF8).copy(alpha = 0.55f) else Color(0xFF334155)),
    modifier = modifier
      .fillMaxWidth()
      .clickable(onClick = onPick)
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, fontSize = 10.sp, color = Color(0xFF94A3B8))
        Text(
          text = summary,
          fontSize = 12.sp,
          color = if (hasValue) Color(0xFFF1F5F9) else Color(0xFF64748B),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
      if (hasValue) {
        IconButton(onClick = onClear, modifier = Modifier.size(24.dp)) {
          Icon(Icons.Outlined.Close, contentDescription = "清除", tint = Color(0xFF94A3B8), modifier = Modifier.size(14.dp))
        }
      } else {
        Icon(Icons.Outlined.ExpandMore, contentDescription = "选择", tint = Color(0xFF38BDF8), modifier = Modifier.size(18.dp))
      }
    }
  }
}

@Composable
private fun HaosEntityPickerDialog(
  title: String,
  category: HaosPickerCategory,
  overview: HaosOverview?,
  initialSelectedIds: List<String>,
  onApply: (List<String>) -> Unit,
  onDismiss: () -> Unit
) {
  var searchQuery by remember { mutableStateOf("") }
  var selectedArea by remember { mutableStateOf<String?>(null) }
  var subDomainFilter by remember { mutableStateOf("ALL") }
  var chosenList by remember(initialSelectedIds) { mutableStateOf(initialSelectedIds) }
  var manualDraft by remember(initialSelectedIds) { mutableStateOf(initialSelectedIds.joinToString(",")) }

  val candidates = remember(overview, category) {
    overview?.candidatesFor(category).orEmpty()
  }
  val availableAreas = remember(candidates) {
    candidates.mapNotNull { it.areaName?.takeIf { n -> n.isNotBlank() } }.distinct().sorted()
  }
  val hasUnassigned = remember(candidates) { candidates.any { it.areaName.isNullOrBlank() } }

  val viewportMaxHeightDp = (
    LocalContext.current.resources.displayMetrics.heightPixels * 0.68f /
      LocalDensity.current.density.coerceAtLeast(0.5f)
    ).dp
  val viewportListMaxHeightDp = (
    LocalContext.current.resources.displayMetrics.heightPixels * 0.34f /
      LocalDensity.current.density.coerceAtLeast(0.5f)
    ).dp

  AlertDialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
    modifier = Modifier
      .fillMaxWidth(0.86f)
      .imePadding(),
    title = { Text(title, fontSize = 16.sp) },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = viewportMaxHeightDp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
          placeholder = { Text("按设备名、房间或实体 ID 搜索...", fontSize = 12.sp) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        if (category == HaosPickerCategory.CONTROLLABLE) {
          Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("ALL" to "全部", "light" to "灯具", "switch" to "开关/插座", "climate" to "空调", "fan" to "风扇/空净").forEach { (dom, lbl) ->
              FilterChip(
                selected = subDomainFilter == dom,
                onClick = { subDomainFilter = dom },
                label = { Text(lbl, fontSize = 11.sp) }
              )
            }
          }
        }
        if (availableAreas.isNotEmpty()) {
          Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
              selected = selectedArea == null,
              onClick = { selectedArea = null },
              label = { Text("全部房间", fontSize = 11.sp) }
            )
            availableAreas.forEach { area ->
              FilterChip(
                selected = selectedArea == area,
                onClick = { selectedArea = if (selectedArea == area) null else area },
                label = { Text(area, fontSize = 11.sp) }
              )
            }
            if (hasUnassigned) {
              FilterChip(
                selected = selectedArea == "__NONE__",
                onClick = { selectedArea = if (selectedArea == "__NONE__") null else "__NONE__" },
                label = { Text("未分区", fontSize = 11.sp) }
              )
            }
          }
        }

        val q = searchQuery.trim()
        val filtered = candidates.filter { item ->
          val matchArea = when (selectedArea) {
            null -> true
            "__NONE__" -> item.areaName.isNullOrBlank()
            else -> item.areaName == selectedArea
          }
          val matchSub = if (category == HaosPickerCategory.CONTROLLABLE && subDomainFilter != "ALL") {
            item.domain == subDomainFilter
          } else true
          val matchText = q.isEmpty() ||
            item.friendlyName.contains(q, ignoreCase = true) ||
            item.entityId.contains(q, ignoreCase = true) ||
            (item.areaName?.contains(q, ignoreCase = true) == true)
          matchArea && matchSub && matchText
        }

        Column(
          modifier = Modifier
            .weight(1f, fill = false)
            .heightIn(max = viewportListMaxHeightDp)
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          if (overview == null || candidates.isEmpty()) {
            Text(
              text = if (overview == null) "当前尚未连接 HAOS，请先点击上方的「加载设备选项」或下方手动输入实体 ID。"
              else "该分类下暂无可用在线实体。",
              fontSize = 12.sp,
              color = Color(0xFF94A3B8)
            )
          } else if (filtered.isEmpty()) {
            Text("未找到匹配的设备，请调整筛选条件", fontSize = 12.sp, color = Color(0xFF94A3B8))
          } else {
            filtered.take(80).forEach { ent: HaosSelectableEntity ->
              val isSelected = ent.entityId in chosenList
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isSelected) Color(0xFF1E3A5F) else Color(0xFF111A2E),
                border = BorderStroke(0.5.dp, if (isSelected) Color(0xFF38BDF8) else Color(0xFF22304D)),
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable {
                    if (category.multiSelect) {
                      chosenList = if (isSelected) chosenList - ent.entityId else chosenList + ent.entityId
                      manualDraft = chosenList.joinToString(",")
                    } else {
                      onApply(listOf(ent.entityId))
                    }
                  }
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  if (category.multiSelect) {
                    Checkbox(
                      checked = isSelected,
                      onCheckedChange = { checked ->
                        chosenList = if (checked) (chosenList + ent.entityId).distinct() else chosenList - ent.entityId
                        manualDraft = chosenList.joinToString(",")
                      }
                    )
                  }
                  Column(modifier = Modifier.weight(1f)) {
                    val areaPrefix = ent.areaName?.let { "[$it] " }.orEmpty()
                    Text(
                      text = "$areaPrefix${ent.friendlyName}",
                      fontSize = 12.sp,
                      fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                      color = Color(0xFFF1F5F9),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                    Text(
                      text = ent.entityId,
                      fontSize = 10.sp,
                      color = Color(0xFF64748B),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                  }
                  Text(
                    text = "${ent.state}${ent.unit}".trim(),
                    fontSize = 11.sp,
                    color = if (isSelected) Color(0xFF38BDF8) else Color(0xFF94A3B8)
                  )
                }
              }
            }
          }
        }

        HorizontalDivider(color = Color(0xFF22304D))
        OutlinedTextField(
          value = manualDraft,
          onValueChange = {
            manualDraft = it
            chosenList = it.split(',', '，', ';').map { s -> s.trim() }.filter { s -> s.isNotEmpty() }
          },
          label = { Text("高级/手动实体 ID（可选）", fontSize = 11.sp) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
      }
    },
    confirmButton = {
      TextButton(onClick = { onApply(chosenList) }) {
        Text(if (category.multiSelect) "确定 (${chosenList.size})" else "确定")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("取消") }
    }
  )
}
