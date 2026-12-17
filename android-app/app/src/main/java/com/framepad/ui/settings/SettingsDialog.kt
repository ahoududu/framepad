package com.framepad.ui.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.framepad.data.network.ProbeDiagnosticResult
import com.framepad.data.photo.PhotoProtocol
import com.framepad.data.photo.PhotoScaleMode
import com.framepad.data.photo.PhotoSortOrder
import com.framepad.data.settings.DashboardLayoutMode
import com.framepad.data.settings.DashboardWidgetType
import com.framepad.data.settings.FloatingAnchor
import com.framepad.data.settings.FramePadConfig
import com.framepad.data.settings.LayoutConfigHelper
import com.framepad.data.settings.StackedFramePosition

@Composable
fun SettingsDialog(
  config: FramePadConfig,
  initialTab: Int = 0,
  configServerUrl: String?,
  launcherModeEnabled: Boolean,
  diagnostics: List<ProbeDiagnosticResult>,
  isRunningDiagnostics: Boolean,
  onRunDiagnostics: () -> Unit,
  onToggleWebConfig: () -> Unit,
  onToggleLauncherMode: (Boolean) -> Unit,
  onRescanPhotos: () -> Unit,
  onSave: (FramePadConfig) -> Unit,
  onDismiss: () -> Unit
) {
  var tab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 5)) }
  var pcHost by remember { mutableStateOf(config.pcHost) }
  var pcPort by remember { mutableStateOf(config.pcPort.toString()) }
  var pcMacAddress by remember { mutableStateOf(config.pcMacAddress) }
  var omvBaseUrl by remember { mutableStateOf(config.omvBaseUrl) }
  var omvWorkbenchUrl by remember { mutableStateOf(config.omvWorkbenchUrl) }
  var pollIntervalSec by remember { mutableStateOf(config.pollIntervalSec.toString()) }
  var pveBaseUrl by remember { mutableStateOf(config.pveBaseUrl) }
  var pveNode by remember { mutableStateOf(config.pveNode) }
  var pveToken by remember { mutableStateOf(config.pveToken) }
  var pveSelfSigned by remember { mutableStateOf(config.pveTrustSelfSigned) }
  var photoProtocol by remember { mutableStateOf(config.photoProtocol) }
  var photoSortOrder by remember { mutableStateOf(config.photoSortOrder) }
  var photoScaleMode by remember { mutableStateOf(config.photoScaleMode) }
  var photoSourceUrl by remember { mutableStateOf(config.photoSourceUrl) }
  var photoUsername by remember { mutableStateOf(config.photoUsername) }
  var photoPassword by remember { mutableStateOf(config.photoPassword) }
  var photoIntervalSec by remember { mutableStateOf(config.photoIntervalSec.toString()) }
  var photoIncludeVideos by remember { mutableStateOf(config.photoIncludeVideos) }
  var photoVideoMuted by remember { mutableStateOf(config.photoVideoMuted) }
  var photoVideoMaxSec by remember { mutableStateOf(config.photoVideoMaxSec.toString()) }
  var photoFilterText by remember { mutableStateOf(config.photoFilterText) }
  var icsUrl by remember { mutableStateOf(config.icsUrl) }
  var haosBaseUrl by remember { mutableStateOf(config.haosBaseUrl) }
  var haosToken by remember { mutableStateOf(config.haosToken) }
  var haosEntityIds by remember { mutableStateOf(config.haosEntityIds) }
  var haosTempEntityId by remember { mutableStateOf(config.haosTempEntityId) }
  var haosHumidityEntityId by remember { mutableStateOf(config.haosHumidityEntityId) }
  var haosOccupancyEntityId by remember { mutableStateOf(config.haosOccupancyEntityId) }
  var haosChargerSwitchId by remember { mutableStateOf(config.haosChargerSwitchId) }
  var autoBrightness by remember { mutableStateOf(config.autoBrightnessSchedule) }
  var autoNightClockMode by remember { mutableStateOf(config.autoNightClockMode) }
  var autoNightUnoccupiedMinutes by remember { mutableStateOf(config.autoNightUnoccupiedMinutes.toString()) }
  var dayStartHour by remember { mutableStateOf(config.dayStartHour.toString()) }
  var dayBrightnessPct by remember { mutableStateOf(config.dayBrightnessPct.toString()) }
  var eveningStartHour by remember { mutableStateOf(config.eveningStartHour.toString()) }
  var eveningBrightnessPct by remember { mutableStateOf(config.eveningBrightnessPct.toString()) }
  var nightStartHour by remember { mutableStateOf(config.nightStartHour.toString()) }
  var nightBrightnessPct by remember { mutableStateOf(config.nightBrightnessPct.toString()) }
  var batteryProtection by remember { mutableStateOf(config.batteryProtectionEnabled) }
  var batteryMinPct by remember { mutableStateOf(config.batteryMinPct.toString()) }
  var batteryMaxPct by remember { mutableStateOf(config.batteryMaxPct.toString()) }
  var keepScreenOn by remember { mutableStateOf(config.keepScreenOn) }
  var frameSplitRatio by remember { mutableFloatStateOf(config.frameSplitRatio) }
  var showCalendarCard by remember { mutableStateOf(config.showCalendarCard) }
  var showPcCard by remember { mutableStateOf(config.showPcCard) }
  var showPveCard by remember { mutableStateOf(config.showPveCard) }
  var showOmvCard by remember { mutableStateOf(config.showOmvCard) }
  var showSparklines by remember { mutableStateOf(config.showSparklines) }
  var cpuAlertThresholdPct by remember { mutableStateOf(config.cpuAlertThresholdPct.toString()) }
  var tempAlertThresholdC by remember { mutableStateOf(config.tempAlertThresholdC.toString()) }
  var diskAlertThresholdPct by remember { mutableStateOf(config.diskAlertThresholdPct.toString()) }

  var layoutMode by remember { mutableStateOf(config.layoutMode) }
  var stackedFramePosition by remember { mutableStateOf(config.stackedFramePosition) }
  val initialActiveStacked = remember(config) {
    LayoutConfigHelper.resolveStackedWidgets(config)
  }
  var stackedAllOrder by remember(config.stackedWidgetOrderCsv) {
    mutableStateOf(initialActiveStacked + DashboardWidgetType.entries.filter { it !in initialActiveStacked })
  }
  var stackedEnabledSet by remember(config.stackedWidgetOrderCsv) {
    mutableStateOf(initialActiveStacked.toSet())
  }
  var stackedAutoRotateEnabled by remember { mutableStateOf(config.stackedAutoRotateEnabled) }
  var stackedPinnedCount by remember { mutableStateOf(config.stackedPinnedCount.toString()) }
  var stackedRotatePageSize by remember { mutableStateOf(config.stackedRotatePageSize.toString()) }
  var widgetRotateIntervalSec by remember { mutableStateOf(config.widgetRotateIntervalSec.toString()) }
  var floatingTopLeft by remember { mutableStateOf(LayoutConfigHelper.parseWidgetList(config.floatingTopLeftCsv)) }
  var floatingTopRight by remember { mutableStateOf(LayoutConfigHelper.parseWidgetList(config.floatingTopRightCsv)) }
  var floatingBottomLeft by remember { mutableStateOf(LayoutConfigHelper.parseWidgetList(config.floatingBottomLeftCsv)) }
  var floatingBottomRight by remember { mutableStateOf(LayoutConfigHelper.parseWidgetList(config.floatingBottomRightCsv)) }
  var floatingBgAlpha by remember { mutableFloatStateOf(config.floatingBgAlpha) }
  var floatingAutoRotate by remember { mutableStateOf(config.floatingAutoRotate) }
  var floatingShowPhotoMeta by remember { mutableStateOf(config.floatingShowPhotoMeta) }

  val mediaPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
    Manifest.permission.READ_MEDIA_IMAGES
  } else {
    Manifest.permission.READ_EXTERNAL_STORAGE
  }
  val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
    if (granted) onRescanPhotos()
  }

  val tabs = listOf("PC/NAS", "PVE", "相框/日历", "HAOS/调光", "布局/组件", "专业/诊断")

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("数据源与专业设置") },
    text = {
      Column(modifier = Modifier.fillMaxWidth()) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth()
        ) {
          Text(
            text = configServerUrl?.let { "网页配参：$it" } ?: "支持电脑浏览器扫码配参及 JSON 导出",
            fontSize = 12.sp,
            modifier = Modifier.weight(1f)
          )
          TextButton(onClick = onToggleWebConfig) {
            Text(if (configServerUrl == null) "开启网页配参" else "停止")
          }
        }

        PrimaryScrollableTabRow(selectedTabIndex = tab, edgePadding = 0.dp) {
          tabs.forEachIndexed { idx, title ->
            Tab(selected = tab == idx, onClick = { tab = idx }, text = { Text(title, fontSize = 12.sp) })
          }
        }

        Column(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 370.dp)
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          when (tab) {
            0 -> {
              OutlinedTextField(value = pcHost, onValueChange = { pcHost = it }, label = { Text("Win PC IP（USB 调试用 127.0.0.1）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
              OutlinedTextField(value = pcPort, onValueChange = { pcPort = it }, label = { Text("Win PC WebSocket 端口") }, singleLine = true, modifier = Modifier.fillMaxWidth())
              OutlinedTextField(value = pcMacAddress, onValueChange = { pcMacAddress = it }, label = { Text("Win PC 网卡 MAC（用于 WOL 开机，如 AA:BB:CC:DD:EE:FF）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
              OutlinedTextField(value = omvBaseUrl, onValueChange = { omvBaseUrl = it }, label = { Text("NAS 探针地址 (Glances/SNMP)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
              OutlinedTextField(value = omvWorkbenchUrl, onValueChange = { omvWorkbenchUrl = it }, label = { Text("NAS 管理页探测地址") }, singleLine = true, modifier = Modifier.fillMaxWidth())
              OutlinedTextField(value = pollIntervalSec, onValueChange = { pollIntervalSec = it }, label = { Text("PVE/NAS 轮询周期（2~60 秒）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            1 -> {
              OutlinedTextField(value = pveBaseUrl, onValueChange = { pveBaseUrl = it }, label = { Text("PVE API 地址（多台独立 PVE 逗号分隔）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
              OutlinedTextField(value = pveNode, onValueChange = { pveNode = it }, label = { Text("PVE 节点名（留空自动发现，多节点逗号分隔）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
              OutlinedTextField(value = pveToken, onValueChange = { pveToken = it }, label = { Text("PVE 只读 Token") }, singleLine = true, modifier = Modifier.fillMaxWidth())
              Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = pveSelfSigned, onCheckedChange = { pveSelfSigned = it })
                Text("允许 PVE 自签名 HTTPS 证书", fontSize = 13.sp)
              }
            }
            2 -> {
              Text("照片来源", fontSize = 12.sp, color = Color(0xFF94A3B8))
              Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PhotoProtocol.entries.forEach { p ->
                  FilterChip(selected = photoProtocol == p, onClick = { photoProtocol = p }, label = { Text(p.label, fontSize = 11.sp) })
                }
              }
              Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
              OutlinedTextField(value = photoFilterText, onValueChange = { photoFilterText = it }, label = { Text("相册过滤词（留空显示全部，填 ★ 只看收藏）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
              OutlinedTextField(value = icsUrl, onValueChange = { icsUrl = it }, label = { Text("ICS 日程订阅链接（可选）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            3 -> {
              OutlinedTextField(value = haosBaseUrl, onValueChange = { haosBaseUrl = it }, label = { Text("HAOS 地址（如 http://10.1.1.x:8123）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
              OutlinedTextField(value = haosToken, onValueChange = { haosToken = it }, label = { Text("HAOS Long-Lived Access Token") }, singleLine = true, modifier = Modifier.fillMaxWidth())
              OutlinedTextField(value = haosEntityIds, onValueChange = { haosEntityIds = it }, label = { Text("快捷控制实体 ID（逗号分隔）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = haosTempEntityId, onValueChange = { haosTempEntityId = it }, label = { Text("温度实体") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = haosHumidityEntityId, onValueChange = { haosHumidityEntityId = it }, label = { Text("湿度实体") }, singleLine = true, modifier = Modifier.weight(1f))
              }
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = haosOccupancyEntityId, onValueChange = { haosOccupancyEntityId = it }, label = { Text("人体传感器") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = haosChargerSwitchId, onValueChange = { haosChargerSwitchId = it }, label = { Text("充电插座实体") }, singleLine = true, modifier = Modifier.weight(1f))
              }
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
              Text("排布模式（两种风格自由切换）", fontSize = 12.sp, color = Color(0xFF94A3B8))
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DashboardLayoutMode.entries.forEach { m ->
                  FilterChip(selected = layoutMode == m, onClick = { layoutMode = m }, label = { Text(m.label, fontSize = 12.sp) })
                }
              }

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
              Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
    },
    confirmButton = {
      TextButton(onClick = {
        onSave(
          config.copy(
            pcHost = pcHost,
            pcPort = pcPort.toIntOrNull() ?: 19800,
            pcMacAddress = pcMacAddress,
            omvBaseUrl = omvBaseUrl,
            omvWorkbenchUrl = omvWorkbenchUrl,
            pollIntervalSec = pollIntervalSec.toIntOrNull() ?: 5,
            pveBaseUrl = pveBaseUrl,
            pveNode = pveNode,
            pveToken = pveToken,
            pveTrustSelfSigned = pveSelfSigned,
            photoProtocol = photoProtocol,
            photoSortOrder = photoSortOrder,
            photoScaleMode = photoScaleMode,
            photoSourceUrl = photoSourceUrl,
            photoUsername = photoUsername,
            photoPassword = photoPassword,
            photoIntervalSec = photoIntervalSec.toIntOrNull() ?: 20,
            photoIncludeVideos = photoIncludeVideos,
            photoVideoMuted = photoVideoMuted,
            photoVideoMaxSec = photoVideoMaxSec.toIntOrNull() ?: 30,
            photoFilterText = photoFilterText,
            icsUrl = icsUrl,
            haosBaseUrl = haosBaseUrl,
            haosToken = haosToken,
            haosEntityIds = haosEntityIds,
            haosTempEntityId = haosTempEntityId,
            haosHumidityEntityId = haosHumidityEntityId,
            haosOccupancyEntityId = haosOccupancyEntityId,
            haosChargerSwitchId = haosChargerSwitchId,
            autoBrightnessSchedule = autoBrightness,
            autoNightClockMode = autoNightClockMode,
            autoNightUnoccupiedMinutes = autoNightUnoccupiedMinutes.toIntOrNull() ?: 0,
            dayStartHour = dayStartHour.toIntOrNull() ?: 8,
            dayBrightnessPct = dayBrightnessPct.toIntOrNull() ?: 70,
            eveningStartHour = eveningStartHour.toIntOrNull() ?: 20,
            eveningBrightnessPct = eveningBrightnessPct.toIntOrNull() ?: 25,
            nightStartHour = nightStartHour.toIntOrNull() ?: 23,
            nightBrightnessPct = nightBrightnessPct.toIntOrNull() ?: 5,
            batteryProtectionEnabled = batteryProtection,
            batteryMinPct = batteryMinPct.toIntOrNull() ?: 20,
            batteryMaxPct = batteryMaxPct.toIntOrNull() ?: 80,
            keepScreenOn = keepScreenOn,
            frameSplitRatio = frameSplitRatio,
            showSparklines = showSparklines,
            cpuAlertThresholdPct = cpuAlertThresholdPct.toIntOrNull() ?: 85,
            tempAlertThresholdC = tempAlertThresholdC.toIntOrNull() ?: 75,
            diskAlertThresholdPct = diskAlertThresholdPct.toIntOrNull() ?: 85,
            layoutMode = layoutMode,
            stackedFramePosition = stackedFramePosition,
            stackedWidgetOrderCsv = LayoutConfigHelper.encodeWidgetList(stackedAllOrder.filter { it in stackedEnabledSet }),
            stackedAutoRotateEnabled = stackedAutoRotateEnabled,
            stackedPinnedCount = stackedPinnedCount.toIntOrNull() ?: 2,
            stackedRotatePageSize = stackedRotatePageSize.toIntOrNull() ?: 3,
            widgetRotateIntervalSec = widgetRotateIntervalSec.toIntOrNull() ?: 10,
            floatingTopLeftCsv = LayoutConfigHelper.encodeWidgetList(floatingTopLeft),
            floatingTopRightCsv = LayoutConfigHelper.encodeWidgetList(floatingTopRight),
            floatingBottomLeftCsv = LayoutConfigHelper.encodeWidgetList(floatingBottomLeft),
            floatingBottomRightCsv = LayoutConfigHelper.encodeWidgetList(floatingBottomRight),
            floatingBgAlpha = floatingBgAlpha,
            floatingAutoRotate = floatingAutoRotate,
            floatingShowPhotoMeta = floatingShowPhotoMeta,
            showCalendarCard = DashboardWidgetType.CALENDAR_AGENDA in stackedEnabledSet,
            showPcCard = DashboardWidgetType.PC_OVERVIEW in stackedEnabledSet,
            showPveCard = DashboardWidgetType.PVE_CLUSTER in stackedEnabledSet,
            showOmvCard = DashboardWidgetType.NAS_OVERVIEW in stackedEnabledSet
          )
        )
      }) {
        Text("保存")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("取消") }
    }
  )
}
