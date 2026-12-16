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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import com.framepad.data.settings.FramePadConfig

@Composable
fun SettingsDialog(
  config: FramePadConfig,
  initialTab: Int = 0,
  configServerUrl: String?,
  diagnostics: List<ProbeDiagnosticResult>,
  isRunningDiagnostics: Boolean,
  onRunDiagnostics: () -> Unit,
  onToggleWebConfig: () -> Unit,
  onRescanPhotos: () -> Unit,
  onSave: (FramePadConfig) -> Unit,
  onDismiss: () -> Unit
) {
  var tab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 4)) }
  var pcHost by remember { mutableStateOf(config.pcHost) }
  var pcPort by remember { mutableStateOf(config.pcPort.toString()) }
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
  var icsUrl by remember { mutableStateOf(config.icsUrl) }
  var haosBaseUrl by remember { mutableStateOf(config.haosBaseUrl) }
  var haosToken by remember { mutableStateOf(config.haosToken) }
  var haosEntityIds by remember { mutableStateOf(config.haosEntityIds) }
  var haosTempEntityId by remember { mutableStateOf(config.haosTempEntityId) }
  var haosHumidityEntityId by remember { mutableStateOf(config.haosHumidityEntityId) }
  var haosOccupancyEntityId by remember { mutableStateOf(config.haosOccupancyEntityId) }
  var haosChargerSwitchId by remember { mutableStateOf(config.haosChargerSwitchId) }
  var autoBrightness by remember { mutableStateOf(config.autoBrightnessSchedule) }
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

  val mediaPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
    Manifest.permission.READ_MEDIA_IMAGES
  } else {
    Manifest.permission.READ_EXTERNAL_STORAGE
  }
  val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
    if (granted) onRescanPhotos()
  }

  val tabs = listOf("PC/OMV", "PVE", "相框/日历", "HAOS/调光", "专业/诊断")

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
              OutlinedTextField(value = omvBaseUrl, onValueChange = { omvBaseUrl = it }, label = { Text("OMV Glances 地址") }, singleLine = true, modifier = Modifier.fillMaxWidth())
              OutlinedTextField(value = omvWorkbenchUrl, onValueChange = { omvWorkbenchUrl = it }, label = { Text("OMV Workbench 探测地址") }, singleLine = true, modifier = Modifier.fillMaxWidth())
              OutlinedTextField(value = pollIntervalSec, onValueChange = { pollIntervalSec = it }, label = { Text("PVE/OMV 轮询周期（2~60 秒）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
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
              OutlinedTextField(value = photoIntervalSec, onValueChange = { photoIntervalSec = it }, label = { Text("轮播间隔（秒）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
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
            }
            4 -> {
              Text("左侧相框宽度占比：${(frameSplitRatio * 100).toInt()}%", fontSize = 12.sp)
              Slider(
                value = frameSplitRatio,
                onValueChange = { frameSplitRatio = it.coerceIn(0.45f, 0.70f) },
                valueRange = 0.45f..0.70f
              )
              Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = showCalendarCard, onClick = { showCalendarCard = !showCalendarCard }, label = { Text("日历卡", fontSize = 11.sp) })
                FilterChip(selected = showPcCard, onClick = { showPcCard = !showPcCard }, label = { Text("Win PC", fontSize = 11.sp) })
                FilterChip(selected = showPveCard, onClick = { showPveCard = !showPveCard }, label = { Text("PVE", fontSize = 11.sp) })
                FilterChip(selected = showOmvCard, onClick = { showOmvCard = !showOmvCard }, label = { Text("OMV", fontSize = 11.sp) })
                FilterChip(selected = showSparklines, onClick = { showSparklines = !showSparklines }, label = { Text("趋势曲线", fontSize = 11.sp) })
              }
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = cpuAlertThresholdPct, onValueChange = { cpuAlertThresholdPct = it }, label = { Text("CPU 告警%") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = tempAlertThresholdC, onValueChange = { tempAlertThresholdC = it }, label = { Text("温度告警°C") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = diskAlertThresholdPct, onValueChange = { diskAlertThresholdPct = it }, label = { Text("存储告警%") }, singleLine = true, modifier = Modifier.weight(1f))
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
            icsUrl = icsUrl,
            haosBaseUrl = haosBaseUrl,
            haosToken = haosToken,
            haosEntityIds = haosEntityIds,
            haosTempEntityId = haosTempEntityId,
            haosHumidityEntityId = haosHumidityEntityId,
            haosOccupancyEntityId = haosOccupancyEntityId,
            haosChargerSwitchId = haosChargerSwitchId,
            autoBrightnessSchedule = autoBrightness,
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
            showCalendarCard = showCalendarCard,
            showPcCard = showPcCard,
            showPveCard = showPveCard,
            showOmvCard = showOmvCard,
            showSparklines = showSparklines,
            cpuAlertThresholdPct = cpuAlertThresholdPct.toIntOrNull() ?: 85,
            tempAlertThresholdC = tempAlertThresholdC.toIntOrNull() ?: 75,
            diskAlertThresholdPct = diskAlertThresholdPct.toIntOrNull() ?: 85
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
