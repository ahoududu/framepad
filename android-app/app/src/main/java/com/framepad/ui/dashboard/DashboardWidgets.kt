package com.framepad.ui.dashboard

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.framepad.data.calendar.AgendaEvent
import com.framepad.data.calendar.CalendarSummary
import com.framepad.data.calendar.EventRepeatRule
import com.framepad.data.pc.SourceState
import com.framepad.data.settings.CalendarDefaultView
import com.framepad.data.settings.DashboardWidgetType
import com.framepad.data.settings.FloatingAnchor
import com.framepad.data.settings.LayoutConfigHelper
import com.framepad.ui.components.BreathingStatusPill
import com.framepad.ui.components.SparklineChart
import com.framepad.ui.components.TactileCard
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlin.math.round

internal val FrameBgDark = Color(0xFF0B1120)
internal val FrameCardBg = Color(0xFF131C31)
internal val FrameCardBorder = Color(0xFF22304D)
internal val FrameAccentBlue = Color(0xFF38BDF8)
internal val FrameAccentGreen = Color(0xFF34D399)
internal val FrameAccentAmber = Color(0xFFFBBF24)
internal val FrameAccentRed = Color(0xFFF87171)
internal val FrameAccentPurple = Color(0xFFA78BFA)
internal val FrameTextPrimary = Color(0xFFF1F5F9)
internal val FrameTextMuted = Color(0xFF94A3B8)

internal enum class DashboardDetailTarget {
  PC, PVE, OMV, CALENDAR, HAOS, FLOORPLAN_LIGHTS, WEATHER, TEMP_HISTORY, ENERGY, APPLIANCES, PHOTO, BRIGHTNESS, WEB_CONFIG
}

internal data class WidgetCallbacks(
  val onOpenDetail: (DashboardDetailTarget) -> Unit,
  val onOpenApplianceCategory: (String) -> Unit = {},
  val onOpenOmvSection: (String) -> Unit = { onOpenDetail(DashboardDetailTarget.OMV) },
  val onOpenSettings: (Int) -> Unit,
  val onSendPcCommand: (String, Int?) -> Unit,
  val onSendWol: () -> Unit,
  val onToggleHaosEntity: (String) -> Unit,
  val onSetHaosNumberValue: (String, Int) -> Unit,
  val onSetHaosEntitySwitch: (String, Boolean, String) -> Unit = { _, _, _ -> },
  val onPressHaosButton: (String, String) -> Unit,
  val onToggleApplianceRule: (String) -> Unit = {},
  val onAddCustomEvent: (String, String, String, EventRepeatRule) -> Unit,
  val onEditCustomEvent: (String, String, String, String, EventRepeatRule) -> Unit,
  val onDeleteCustomEvent: (String) -> Unit,
  val onAdvanceRotation: () -> Unit
)

@Composable
internal fun StackedWidgetColumn(
  state: DashboardUiState,
  callbacks: WidgetCallbacks,
  modifier: Modifier = Modifier
) {
  val cfg = state.config
  val allEnabled = remember(cfg) { LayoutConfigHelper.resolveStackedWidgets(cfg) }
  val (visibleWidgets, pageInfo) = remember(
    allEnabled,
    cfg.stackedAutoRotateEnabled,
    cfg.stackedPinnedCount,
    cfg.stackedRotatePageSize,
    state.widgetRotateTick
  ) {
    LayoutConfigHelper.computeStackedVisibleSlice(
      allEnabled = allEnabled,
      autoRotate = cfg.stackedAutoRotateEnabled,
      pinnedCount = cfg.stackedPinnedCount,
      pageSize = cfg.stackedRotatePageSize,
      tick = state.widgetRotateTick
    )
  }

  val safePinned = if (cfg.stackedAutoRotateEnabled) cfg.stackedPinnedCount.coerceIn(0, visibleWidgets.size) else visibleWidgets.size
  val pinnedList = visibleWidgets.take(safePinned)
  val rotatingList = visibleWidgets.drop(safePinned)

  Column(
    modifier = modifier.verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(6.dp)
  ) {
    if (visibleWidgets.isEmpty()) {
      CompactStatusCardWidget(
        title = "未启用组件",
        icon = Icons.Outlined.Dns,
        accent = FrameAccentAmber,
        badge = "去布局",
        subtitle = "点击前往「布局/组件」勾选要显示的卡片",
        pulse = false,
        floatingStyle = null,
        onClick = { callbacks.onOpenSettings(4) }
      )
    } else {
      pinnedList.forEach { widgetType ->
        DashboardWidgetCard(
          type = widgetType,
          state = state,
          callbacks = callbacks,
          floatingStyle = null
        )
      }
      if (rotatingList.isNotEmpty() || (cfg.stackedAutoRotateEnabled && pageInfo.second > 1)) {
        if (pageInfo.second > 1) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { callbacks.onAdvanceRotation() }
              .padding(horizontal = 4.dp, vertical = 1.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Text(
              text = "自动轮换组件 ${pageInfo.first}/${pageInfo.second}（${cfg.widgetRotateIntervalSec}s）",
              color = FrameTextMuted,
              fontSize = 10.sp
            )
            Text("下一组 ›", color = FrameAccentBlue, fontSize = 10.sp, fontWeight = FontWeight.Medium)
          }
        }
        AnimatedContent(
          targetState = rotatingList,
          transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(200)) },
          label = "stacked_widget_rotate"
        ) { group ->
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            group.forEach { widgetType ->
              DashboardWidgetCard(
                type = widgetType,
                state = state,
                callbacks = callbacks,
                floatingStyle = null
              )
            }
          }
        }
      }
    }
  }
}

@Composable
internal fun FloatingOverlayLayer(
  state: DashboardUiState,
  callbacks: WidgetCallbacks,
  modifier: Modifier = Modifier
) {
  val cfg = state.config
  val glassAlpha = cfg.floatingBgAlpha.coerceIn(0.15f, 0.80f)
  val cardScale = cfg.floatingCardScale.coerceIn(0.80f, 1.30f)
  val glassBg = Color(0xFF0A101F).copy(alpha = glassAlpha)
  val glassBorder = Color.White.copy(alpha = (glassAlpha * 0.35f).coerceIn(0.10f, 0.28f))

  BoxWithConstraints(
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp, vertical = 14.dp)
  ) {
    val maxCornerWidth = (maxWidth * 0.38f * cardScale).coerceIn(140.dp, (maxWidth * 0.45f).coerceAtLeast(140.dp))
    val maxCornerHeight = (maxHeight * 0.42f * cardScale).coerceIn(120.dp, (maxHeight * 0.44f).coerceAtLeast(120.dp))

    FloatingAnchorSlot(
      anchor = FloatingAnchor.TOP_LEFT,
      alignment = Alignment.TopStart,
      state = state,
      callbacks = callbacks,
      glassBg = glassBg,
      glassBorder = glassBorder,
      modifier = Modifier
        .align(Alignment.TopStart)
        .widthIn(min = 170.dp, max = maxCornerWidth)
        .heightIn(max = maxCornerHeight)
    )
    FloatingAnchorSlot(
      anchor = FloatingAnchor.TOP_RIGHT,
      alignment = Alignment.TopEnd,
      state = state,
      callbacks = callbacks,
      glassBg = glassBg,
      glassBorder = glassBorder,
      modifier = Modifier
        .align(Alignment.TopEnd)
        .widthIn(min = 205.dp, max = maxCornerWidth)
        .heightIn(max = maxCornerHeight)
    )
    FloatingAnchorSlot(
      anchor = FloatingAnchor.BOTTOM_LEFT,
      alignment = Alignment.BottomStart,
      state = state,
      callbacks = callbacks,
      glassBg = glassBg,
      glassBorder = glassBorder,
      modifier = Modifier
        .align(Alignment.BottomStart)
        .padding(bottom = 8.dp)
        .widthIn(min = 205.dp, max = maxCornerWidth)
        .heightIn(max = maxCornerHeight)
    )
    FloatingAnchorSlot(
      anchor = FloatingAnchor.BOTTOM_RIGHT,
      alignment = Alignment.BottomEnd,
      state = state,
      callbacks = callbacks,
      glassBg = glassBg,
      glassBorder = glassBorder,
      modifier = Modifier
        .align(Alignment.BottomEnd)
        .padding(bottom = 8.dp)
        .widthIn(min = 205.dp, max = maxCornerWidth)
        .heightIn(max = maxCornerHeight)
    )
  }
}

@Composable
private fun FloatingAnchorSlot(
  anchor: FloatingAnchor,
  alignment: Alignment,
  state: DashboardUiState,
  callbacks: WidgetCallbacks,
  glassBg: Color,
  glassBorder: Color,
  modifier: Modifier = Modifier
) {
  val widgets = remember(state.config, anchor) { LayoutConfigHelper.anchorWidgets(state.config, anchor) }
  if (widgets.isEmpty()) return

  var manualOffset by remember(anchor, widgets.size) { mutableIntStateOf(0) }
  val autoOffset = if (state.config.floatingAutoRotate) state.widgetRotateTick + anchor.ordinal else 0
  val activeIndex = (((autoOffset + manualOffset) % widgets.size) + widgets.size) % widgets.size
  val activeWidget = widgets[activeIndex]
  val floatingStyle = FloatingStyle(bgColor = glassBg, borderColor = glassBorder)
  val cardScale = state.config.floatingCardScale.coerceIn(0.80f, 1.30f)
  val curDensity = LocalDensity.current
  val slotDensity = remember(curDensity, cardScale) {
    Density(density = curDensity.density * cardScale, fontScale = curDensity.fontScale)
  }

  Box(modifier = modifier, contentAlignment = alignment) {
    CompositionLocalProvider(LocalDensity provides slotDensity) {
      Column(
      verticalArrangement = Arrangement.spacedBy(4.dp),
      horizontalAlignment = if (alignment == Alignment.TopEnd || alignment == Alignment.BottomEnd) Alignment.End else Alignment.Start
    ) {
      if (widgets.size > 1) {
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = glassBg,
          border = BorderStroke(0.5.dp, glassBorder),
          modifier = Modifier.clickable { manualOffset = (manualOffset + 1) % widgets.size }
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            widgets.forEachIndexed { idx, _ ->
              Box(
                modifier = Modifier
                  .size(if (idx == activeIndex) 6.dp else 4.dp)
                  .clip(CircleShape)
                  .background(if (idx == activeIndex) FrameAccentBlue else Color.White.copy(alpha = 0.4f))
              )
            }
            Text(activeWidget.label, color = FrameTextMuted, fontSize = 9.sp, maxLines = 1)
          }
        }
      }

      AnimatedContent(
        targetState = activeWidget,
        transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(200)) },
        label = "floating_slot_${anchor.name}"
      ) { widget ->
        Box(modifier = Modifier.verticalScroll(rememberScrollState())) {
            DashboardWidgetCard(
              type = widget,
              state = state,
              callbacks = callbacks,
              floatingStyle = floatingStyle
            )
          }
        }
      }
    }
  }
}

internal data class FloatingStyle(
  val bgColor: Color,
  val borderColor: Color
)

@Composable
private fun DashboardWidgetCard(
  type: DashboardWidgetType,
  state: DashboardUiState,
  callbacks: WidgetCallbacks,
  floatingStyle: FloatingStyle?
) {
  when (type) {
    DashboardWidgetType.CLOCK_ENV -> ClockAndEnvironmentWidget(
      state = state,
      floatingStyle = floatingStyle,
      onOpenWeather = { callbacks.onOpenDetail(DashboardDetailTarget.WEATHER) },
      onOpenTempHistory = { callbacks.onOpenDetail(DashboardDetailTarget.TEMP_HISTORY) },
      onOpenCalendar = { callbacks.onOpenDetail(DashboardDetailTarget.CALENDAR) },
      onOpenSpaces = { callbacks.onOpenApplianceCategory("spaces") },
      onClick = { callbacks.onOpenDetail(DashboardDetailTarget.BRIGHTNESS) }
    )
    DashboardWidgetType.CALENDAR_AGENDA -> CalendarAgendaWidget(
      events = state.agendaEvents,
      defaultView = state.config.calendarDefaultView,
      floatingStyle = floatingStyle,
      onAddEvent = callbacks.onAddCustomEvent,
      onEditEvent = callbacks.onEditCustomEvent,
      onDeleteEvent = callbacks.onDeleteCustomEvent,
      onOpenMonthDialog = { callbacks.onOpenDetail(DashboardDetailTarget.CALENDAR) }
    )
    DashboardWidgetType.PC_OVERVIEW -> PcStatusWidget(
      uiState = state,
      floatingStyle = floatingStyle,
      onSendCommand = callbacks.onSendPcCommand,
      onSendWol = callbacks.onSendWol,
      onClick = {
        if (state.pcState is SourceState.Unconfigured) callbacks.onOpenSettings(0)
        else callbacks.onOpenDetail(DashboardDetailTarget.PC)
      }
    )
    DashboardWidgetType.PVE_CLUSTER -> PveClusterWidget(
      uiState = state,
      floatingStyle = floatingStyle,
      onClick = {
        if (state.pveState is SourceState.Unconfigured) callbacks.onOpenSettings(1)
        else callbacks.onOpenDetail(DashboardDetailTarget.PVE)
      }
    )
    DashboardWidgetType.PVE_NODES_DETAIL -> PveNodesDetailWidget(
      uiState = state,
      floatingStyle = floatingStyle,
      onClick = {
        if (state.pveState is SourceState.Unconfigured) callbacks.onOpenSettings(1)
        else callbacks.onOpenDetail(DashboardDetailTarget.PVE)
      }
    )
    DashboardWidgetType.NAS_OVERVIEW -> NasOverviewWidget(
      uiState = state,
      floatingStyle = floatingStyle,
      onClick = {
        if (state.omvState is SourceState.Unconfigured) callbacks.onOpenSettings(0)
        else callbacks.onOpenOmvSection("all")
      }
    )
    DashboardWidgetType.NAS_TEMPS -> NasTempsWidget(
      uiState = state,
      floatingStyle = floatingStyle,
      onClick = {
        if (state.omvState is SourceState.Unconfigured) callbacks.onOpenSettings(0)
        else callbacks.onOpenOmvSection("temps")
      }
    )
    DashboardWidgetType.NAS_VOLUMES -> NasVolumesWidget(
      uiState = state,
      floatingStyle = floatingStyle,
      onClick = {
        if (state.omvState is SourceState.Unconfigured) callbacks.onOpenSettings(0)
        else callbacks.onOpenOmvSection("volumes")
      }
    )
    DashboardWidgetType.HAOS_ENV -> HaosWidget(
      uiState = state,
      floatingStyle = floatingStyle,
      callbacks = callbacks,
      onToggleEntity = callbacks.onToggleHaosEntity,
      onClick = {
        if (state.haosState is SourceState.Unconfigured) callbacks.onOpenSettings(3)
        else callbacks.onOpenDetail(DashboardDetailTarget.HAOS)
      }
    )
    DashboardWidgetType.ENERGY_POWER -> EnergyPowerWidget(
      uiState = state,
      floatingStyle = floatingStyle,
      onClick = {
        if (state.haosState is SourceState.Unconfigured) callbacks.onOpenSettings(3)
        else callbacks.onOpenDetail(DashboardDetailTarget.ENERGY)
      }
    )
    DashboardWidgetType.HOME_APPLIANCES -> HomeAppliancesWidget(
      uiState = state,
      floatingStyle = floatingStyle,
      onSetHaosNumberValue = callbacks.onSetHaosNumberValue,
      onSetHaosEntitySwitch = callbacks.onSetHaosEntitySwitch,
      onPressHaosButton = callbacks.onPressHaosButton,
      onToggleHaosEntity = callbacks.onToggleHaosEntity,
      onOpenApplianceDetail = callbacks.onOpenApplianceCategory,
      onToggleRule = callbacks.onToggleApplianceRule,
      onClick = {
        if (state.haosState is SourceState.Unconfigured) callbacks.onOpenSettings(3)
        else callbacks.onOpenApplianceCategory("heater")
      }
    )
  }
}

@Composable
private fun WidgetShell(
  accentColor: Color,
  floatingStyle: FloatingStyle?,
  onClick: () -> Unit,
  content: @Composable ColumnScope.() -> Unit
) {
  val bg = floatingStyle?.bgColor ?: FrameCardBg
  val border = floatingStyle?.borderColor ?: FrameCardBorder
  TactileCard(
    backgroundColor = bg,
    borderColor = border,
    accentBorderColor = accentColor,
    onClick = onClick,
    content = content
  )
}

@Composable
private fun ClockAndEnvironmentWidget(
  state: DashboardUiState,
  floatingStyle: FloatingStyle?,
  onOpenWeather: () -> Unit,
  onOpenTempHistory: () -> Unit,
  onOpenCalendar: () -> Unit = {},
  onOpenSpaces: () -> Unit = {},
  onClick: () -> Unit
) {
  val haosData = (state.haosState as? SourceState.Online)?.data
    ?: (state.haosState as? SourceState.Offline)?.lastData
  val brightText = state.manualBrightnessOverride?.let { "手动 ${(it * 100).toInt()}%" }
    ?: state.brightnessDecision.periodLabel
  val haptic = LocalHapticFeedback.current

  WidgetShell(
    accentColor = FrameAccentBlue,
    floatingStyle = floatingStyle,
    onClick = onClick
  ) {
    val pctTxt = if (state.battery.hasBattery && state.battery.levelPercent >= 0) {
      "${state.battery.levelPercent}% · "
    } else {
      "常供电 · "
    }
    val clockTimeBlock: @Composable (androidx.compose.ui.unit.TextUnit) -> Unit = { sz ->
      Text(
        text = state.clock.timeText,
        color = FrameTextPrimary,
        fontSize = sz,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp,
        maxLines = 1,
        softWrap = false
      )
    }
    val dateBlock: @Composable () -> Unit = {
      Column(
        modifier = Modifier
          .clip(RoundedCornerShape(6.dp))
          .clickable {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onOpenCalendar()
          }
          .padding(vertical = 1.dp, horizontal = 2.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp)
      ) {
        Text(
          text = "${state.clock.dateText} ${state.clock.weekdayText} · ${state.clock.lunarText} ›",
          color = FrameTextMuted,
          fontSize = 11.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        state.clock.festivalOrTerm?.let { fest ->
          Text(fest, color = FrameAccentAmber, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
      }
    }
    val batteryRow: @Composable () -> Unit = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
          .clip(RoundedCornerShape(6.dp))
          .clickable {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
          }
          .padding(horizontal = 4.dp, vertical = 2.dp)
      ) {
        Icon(
          Icons.Outlined.BatteryChargingFull,
          contentDescription = null,
          tint = if (state.battery.levelPercent in 0..20) FrameAccentRed else FrameAccentGreen,
          modifier = Modifier.size(13.dp)
        )
        Text(text = "$pctTxt$brightText ›", color = FrameTextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
    }
    val tempPill: @Composable () -> Unit = {
      if (haosData != null && (haosData.indoorTempC != null || haosData.indoorHumidityPct != null || haosData.outdoorTempC != null)) {
        Surface(
          shape = RoundedCornerShape(6.dp),
          color = FrameAccentBlue.copy(alpha = 0.12f),
          border = BorderStroke(0.5.dp, FrameAccentBlue.copy(alpha = 0.32f)),
          modifier = Modifier.clickable(onClick = onOpenTempHistory)
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
          ) {
            Icon(Icons.Outlined.Thermostat, contentDescription = "温湿度曲线", tint = FrameAccentBlue, modifier = Modifier.size(14.dp))
            val indoorPart = listOfNotNull(haosData.indoorTempC, haosData.indoorHumidityPct).joinToString(" · ")
            val outdoorPart = haosData.outdoorTempC?.let { "室外 $it" }
            Text(
              text = listOfNotNull(indoorPart.ifBlank { null }, outdoorPart).joinToString("  |  ") + " ›",
              color = FrameTextPrimary,
              fontSize = 11.sp,
              fontWeight = FontWeight.Medium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }
      }
    }
    val weatherChips: @Composable () -> Unit = {
      haosData?.weatherSummary?.let { w ->
        Surface(
          shape = RoundedCornerShape(6.dp),
          color = FrameAccentBlue.copy(alpha = 0.14f),
          border = BorderStroke(0.5.dp, FrameAccentBlue.copy(alpha = 0.35f)),
          modifier = Modifier.clickable(onClick = onOpenWeather)
        ) {
          Text(
            text = "$w ›",
            color = FrameAccentBlue,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
          )
        }
      }
      haosData?.weatherWarnings?.firstOrNull()?.let { warn ->
        Surface(
          shape = RoundedCornerShape(6.dp),
          color = FrameAccentAmber.copy(alpha = 0.18f),
          border = BorderStroke(0.5.dp, FrameAccentAmber.copy(alpha = 0.45f)),
          modifier = Modifier.clickable(onClick = onOpenWeather)
        ) {
          Text(
            text = "⚠ $warn",
            color = FrameAccentAmber,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
          )
        }
      }
    }
    val timerPill: @Composable () -> Unit = {
      if (state.timerRunning && state.timerRemainingSec > 0) {
        val m = state.timerRemainingSec / 60
        val s = state.timerRemainingSec % 60
        val urgent = state.timerRemainingSec <= 10
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onOpenCalendar()
            }
        ) {
          BreathingStatusPill(
            text = String.format(Locale.US, "⏰ %s %02d:%02d", state.timerLabel.ifBlank { "计时" }, m, s),
            color = if (urgent) FrameAccentRed else FrameAccentAmber,
            pulse = true
          )
        }
      }
    }
    val securityPill: @Composable () -> Unit = {
      if (haosData != null && haosData.securityAlerts.isNotEmpty()) {
        Surface(
          shape = RoundedCornerShape(6.dp),
          color = FrameAccentAmber.copy(alpha = 0.16f),
          border = BorderStroke(0.5.dp, FrameAccentAmber.copy(alpha = 0.45f)),
          modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onOpenSpaces()
            }
        ) {
          Text(
            text = "⚠ ${haosData.securityAlerts.first()} ›",
            color = FrameAccentAmber,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
          )
        }
      }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
      val isCompact = maxWidth < 340.dp
      if (isCompact) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 9.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            clockTimeBlock(if (floatingStyle != null) 30.sp else 27.sp)
            batteryRow()
          }
          dateBlock()
          timerPill()
          tempPill()
          weatherChips()
          securityPill()
        }
      } else {
        val rightMax = maxWidth * 0.56f
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 13.dp, vertical = 9.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.weight(1f).padding(end = 8.dp)
          ) {
            clockTimeBlock(if (floatingStyle != null) 34.sp else 30.sp)
            dateBlock()
            weatherChips()
          }
          Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.widthIn(max = rightMax)
          ) {
            timerPill()
            tempPill()
            securityPill()
            batteryRow()
          }
        }
      }
    }
  }
}

@Composable
private fun CalendarAgendaWidget(
  events: List<AgendaEvent>,
  defaultView: CalendarDefaultView,
  floatingStyle: FloatingStyle?,
  onAddEvent: (String, String, String, EventRepeatRule) -> Unit,
  onEditEvent: (String, String, String, String, EventRepeatRule) -> Unit,
  onDeleteEvent: (String) -> Unit,
  onOpenMonthDialog: () -> Unit
) {
  var expanded by remember(defaultView) { mutableStateOf(defaultView != CalendarDefaultView.COLLAPSED) }
  var showMonthInline by remember(defaultView) { mutableStateOf(defaultView == CalendarDefaultView.MONTH) }
  var inlineMonth by remember { mutableStateOf(YearMonth.now()) }
  var selectedDate by remember { mutableStateOf(LocalDate.now()) }
  var showQuickAdd by remember { mutableStateOf(false) }
  var editingEventId by remember { mutableStateOf<String?>(null) }
  var quickTitle by remember { mutableStateOf("") }
  var quickTime by remember { mutableStateOf("全天") }
  var quickRepeatRule by remember { mutableStateOf(EventRepeatRule.NONE) }
  val haptic = LocalHapticFeedback.current
  val weekCells = remember(selectedDate, events) { CalendarSummary.buildWeekStrip(selectedDate, events) }
  val monthCells = remember(inlineMonth, events) { CalendarSummary.buildMonthGrid(inlineMonth, events) }
  val dayHeaders = remember { listOf("一", "二", "三", "四", "五", "六", "日") }
  val selectedDateEvents = remember(selectedDate, events) { events.filter { it.date == selectedDate } }

  val summaryLine = events.take(2).joinToString("  |  ") { ev ->
    val dayTxt = when (ev.daysRemaining) {
      0L -> "今天 ${ev.timeLabel}"
      1L -> "明天"
      else -> "${ev.daysRemaining}天后"
    }
    "${ev.title} $dayTxt"
  }

  WidgetShell(
    accentColor = FrameAccentPurple,
    floatingStyle = floatingStyle,
    onClick = {
      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
      expanded = !expanded
    }
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = FrameAccentPurple, modifier = Modifier.size(16.dp))
          Text("日历与日程", color = FrameTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
          Icon(
            imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
            contentDescription = if (expanded) "折叠日程" else "展开日程",
            tint = FrameTextMuted,
            modifier = Modifier.size(16.dp)
          )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
          if (expanded) {
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = if (showMonthInline) FrameAccentBlue.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f),
              border = BorderStroke(0.5.dp, if (showMonthInline) FrameAccentBlue else Color.White.copy(alpha = 0.16f)),
              modifier = Modifier.clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                showMonthInline = !showMonthInline
                if (showMonthInline) inlineMonth = YearMonth.from(selectedDate)
              }
            ) {
              Text(
                text = if (showMonthInline) "切周历" else "整月视图",
                color = if (showMonthInline) FrameAccentBlue else FrameTextPrimary,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
              )
            }
          }
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = FrameAccentPurple.copy(alpha = 0.16f),
            border = BorderStroke(0.5.dp, FrameAccentPurple.copy(alpha = 0.45f)),
            modifier = Modifier.clickable {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onOpenMonthDialog()
            }
          ) {
            Text(
              text = "弹框",
              color = FrameAccentPurple,
              fontSize = 10.sp,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
            )
          }
        }
      }

      if (!expanded) {
        Text(
          text = summaryLine.ifBlank { "点击展开周历/整月或添加日程" },
          color = FrameTextMuted,
          fontSize = 11.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }

      AnimatedVisibility(
        visible = expanded,
        enter = expandVertically(tween(220)) + fadeIn(tween(180)),
        exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 2.dp)) {
          if (showMonthInline) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              IconButton(onClick = { inlineMonth = inlineMonth.minusMonths(1) }, modifier = Modifier.size(26.dp)) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "上月", tint = FrameTextPrimary, modifier = Modifier.size(16.dp))
              }
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${inlineMonth.year}年${inlineMonth.monthValue}月", color = FrameTextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(
                  text = "今天",
                  color = FrameAccentBlue,
                  fontSize = 10.sp,
                  fontWeight = FontWeight.SemiBold,
                  modifier = Modifier.clickable {
                    val today = LocalDate.now()
                    selectedDate = today
                    inlineMonth = YearMonth.from(today)
                  }
                )
              }
              IconButton(onClick = { inlineMonth = inlineMonth.plusMonths(1) }, modifier = Modifier.size(26.dp)) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "下月", tint = FrameTextPrimary, modifier = Modifier.size(16.dp))
              }
            }
            Row(modifier = Modifier.fillMaxWidth()) {
              dayHeaders.forEach { d ->
                Text(d, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, color = FrameTextMuted, fontSize = 10.sp)
              }
            }
            val weekRows = remember(monthCells) { monthCells.chunked(7) }
            val monthListState = rememberLazyListState()
            val monthListHeight = if (floatingStyle != null) 128.dp else 148.dp
            LaunchedEffect(showMonthInline, inlineMonth, selectedDate) {
              if (showMonthInline) {
                val targetRow = weekRows.indexOfFirst { row -> row.any { it.isToday } }
                  .takeIf { it >= 0 }
                  ?: weekRows.indexOfFirst { row -> row.any { it.date == selectedDate } }
                if (targetRow >= 0) {
                  monthListState.scrollToItem(targetRow)
                }
              }
            }
            LazyColumn(
              state = monthListState,
              contentPadding = PaddingValues(bottom = (monthListHeight - 36.dp).coerceAtLeast(0.dp)),
              verticalArrangement = Arrangement.spacedBy(2.dp),
              modifier = Modifier
                .fillMaxWidth()
                .height(monthListHeight)
            ) {
              items(weekRows) { week ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                  week.forEach { cell ->
                    val isSel = cell.date == selectedDate
                    val bg = when {
                      isSel -> FrameAccentBlue.copy(alpha = 0.30f)
                      cell.isToday -> FrameAccentBlue.copy(alpha = 0.14f)
                      cell.hasEvent -> FrameAccentPurple.copy(alpha = 0.14f)
                      else -> Color.Transparent
                    }
                    Column(
                      modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(bg)
                        .then(if (isSel) Modifier.border(0.8.dp, FrameAccentBlue, RoundedCornerShape(6.dp)) else Modifier)
                        .clickable {
                          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                          selectedDate = cell.date
                        }
                        .padding(vertical = 2.dp),
                      horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                      Text(
                        text = cell.date.dayOfMonth.toString(),
                        color = if (cell.inCurrentMonth) FrameTextPrimary else FrameTextMuted.copy(alpha = 0.38f),
                        fontSize = 10.sp,
                        fontWeight = if (cell.isToday || isSel) FontWeight.Bold else FontWeight.Normal
                      )
                      Text(
                        text = cell.lunarLabel,
                        color = when {
                          cell.badgeLabel != null -> FrameAccentAmber
                          cell.inCurrentMonth -> FrameTextMuted
                          else -> FrameTextMuted.copy(alpha = 0.35f)
                        },
                        fontSize = 7.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Clip
                      )
                      Box(
                        modifier = Modifier
                          .size(3.dp)
                          .clip(CircleShape)
                          .background(if (cell.hasEvent) FrameAccentPurple else Color.Transparent)
                      )
                    }
                  }
                }
              }
            }
          } else {
            Row(modifier = Modifier.fillMaxWidth()) {
              dayHeaders.forEach { d ->
                Text(d, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, color = FrameTextMuted, fontSize = 10.sp)
              }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
              weekCells.forEach { cell ->
                val isSel = cell.date == selectedDate
                val bg = when {
                  isSel -> FrameAccentBlue.copy(alpha = 0.30f)
                  cell.isToday -> FrameAccentBlue.copy(alpha = 0.12f)
                  cell.hasEvent -> FrameAccentPurple.copy(alpha = 0.14f)
                  else -> Color.Transparent
                }
                Column(
                  modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(bg)
                    .then(if (isSel) Modifier.border(0.8.dp, FrameAccentBlue, RoundedCornerShape(6.dp)) else Modifier)
                    .clickable {
                      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                      selectedDate = cell.date
                    }
                    .padding(vertical = 3.dp),
                  horizontalAlignment = Alignment.CenterHorizontally
                ) {
                  Text(
                    text = cell.date.dayOfMonth.toString(),
                    color = FrameTextPrimary,
                    fontSize = 11.sp,
                    fontWeight = if (cell.isToday || isSel) FontWeight.Bold else FontWeight.Normal
                  )
                  Text(
                    text = cell.lunarLabel,
                    color = if (cell.badgeLabel != null) FrameAccentAmber else FrameTextMuted,
                    fontSize = 8.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                  Box(
                    modifier = Modifier
                      .size(4.dp)
                      .clip(CircleShape)
                      .background(if (cell.hasEvent) FrameAccentPurple else Color.Transparent)
                  )
                }
              }
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Text(
              text = CalendarSummary.describeDateDetail(selectedDate),
              color = FrameAccentBlue,
              fontSize = 10.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f)
            )
            Text(
              text = if (showQuickAdd) "收起" else "+ 速记",
              color = FrameAccentGreen,
              fontSize = 10.sp,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.clickable {
                if (showQuickAdd) {
                  editingEventId = null
                  quickTitle = ""
                  quickTime = "全天"
                  quickRepeatRule = EventRepeatRule.NONE
                }
                showQuickAdd = !showQuickAdd
              }
            )
          }

          if (showQuickAdd) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                OutlinedTextField(
                  value = quickTitle,
                  onValueChange = { quickTitle = it },
                  placeholder = { Text(if (editingEventId != null) "修改日程名称..." else "在 $selectedDate 记事...", fontSize = 11.sp) },
                  singleLine = true,
                  modifier = Modifier.weight(1.4f)
                )
                OutlinedTextField(
                  value = quickTime,
                  onValueChange = { quickTime = it },
                  placeholder = { Text("时间", fontSize = 11.sp) },
                  singleLine = true,
                  modifier = Modifier.weight(0.7f)
                )
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Row(
                  modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  EventRepeatRule.entries.forEach { rule ->
                    FilterChip(
                      selected = quickRepeatRule == rule,
                      onClick = { quickRepeatRule = rule },
                      label = { Text(rule.label, fontSize = 10.sp) }
                    )
                  }
                }
                TextButton(onClick = {
                  val cleanTitle = quickTitle.trim()
                  if (cleanTitle.isEmpty()) {
                    val targetId = editingEventId
                    if (targetId != null) {
                      onEditEvent(targetId, "", selectedDate.toString(), quickTime.ifBlank { "全天" }, quickRepeatRule)
                    } else {
                      onAddEvent("", selectedDate.toString(), quickTime.ifBlank { "全天" }, quickRepeatRule)
                    }
                    return@TextButton
                  }
                  val targetId = editingEventId
                  if (targetId != null) {
                    onEditEvent(targetId, cleanTitle, selectedDate.toString(), quickTime.ifBlank { "全天" }, quickRepeatRule)
                  } else {
                    onAddEvent(cleanTitle, selectedDate.toString(), quickTime.ifBlank { "全天" }, quickRepeatRule)
                  }
                  editingEventId = null
                  quickTitle = ""
                  quickTime = "全天"
                  quickRepeatRule = EventRepeatRule.NONE
                  showQuickAdd = false
                }) {
                  Text(if (editingEventId != null) "更新" else "保存", fontSize = 11.sp)
                }
              }
            }
          }

          val listToShow = if (selectedDateEvents.isNotEmpty()) selectedDateEvents else events.take(4)
          listToShow.forEach { ev ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Row(
                modifier = Modifier
                  .weight(1f)
                  .clip(RoundedCornerShape(6.dp))
                  .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    selectedDate = ev.date
                    inlineMonth = YearMonth.from(ev.date)
                    if (ev.isCustom) {
                      editingEventId = ev.id
                      quickTitle = ev.baseTitle
                      quickTime = ev.timeLabel
                      quickRepeatRule = ev.repeatRule
                      showQuickAdd = true
                    }
                  }
                  .padding(vertical = 2.dp, horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                val badge = when (ev.daysRemaining) {
                  0L -> "今天 ${ev.timeLabel}"
                  1L -> "明天 ${ev.timeLabel}"
                  else -> "${ev.daysRemaining}天"
                }
                Text(badge, color = FrameAccentAmber, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                Text("${ev.title} (${ev.date})", color = FrameTextPrimary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
              if (ev.isCustom) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  IconButton(
                    onClick = {
                      editingEventId = ev.id
                      quickTitle = ev.baseTitle
                      quickTime = ev.timeLabel
                      quickRepeatRule = ev.repeatRule
                      selectedDate = ev.date
                      showQuickAdd = true
                    },
                    modifier = Modifier.size(22.dp)
                  ) {
                    Icon(Icons.Outlined.Edit, contentDescription = "编辑", tint = FrameAccentBlue, modifier = Modifier.size(13.dp))
                  }
                  IconButton(onClick = { onDeleteEvent(ev.id) }, modifier = Modifier.size(22.dp)) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "删除", tint = FrameAccentRed, modifier = Modifier.size(14.dp))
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

@Composable
private fun PcStatusWidget(
  uiState: DashboardUiState,
  floatingStyle: FloatingStyle?,
  onSendCommand: (String, Int?) -> Unit,
  onSendWol: () -> Unit,
  onClick: () -> Unit
) {
  val cfg = uiState.config
  when (val state = uiState.pcState) {
    is SourceState.Online -> {
      val d = state.data
      val validCpuTemp = d.cpu.tempCelsius?.takeIf { it > 0.0 }
      val validGpuTemp = d.gpu?.tempCelsius?.takeIf { it > 0.0 }
      val tempText = validCpuTemp?.let { " · ${it}°C" }.orEmpty()
      val gpuText = d.gpu?.let { "GPU ${it.usagePercent}%${validGpuTemp?.let { t -> " ${t}°C" }.orEmpty()}" }
        ?: "内存 ${d.memory.usedGb}/${d.memory.totalGb}G"
      val alert = d.cpu.usagePercent >= cfg.cpuAlertThresholdPct || (validCpuTemp ?: 0.0) >= cfg.tempAlertThresholdC
      val accent = if (alert) FrameAccentRed else FrameAccentGreen

      MetricCardWidget(
        title = "Win PC (${d.hostname.ifBlank { "主机" }})",
        icon = Icons.Outlined.Computer,
        accent = accent,
        badgeText = if (alert) "负载偏高" else (state.detailNote ?: "在线"),
        primaryLine = "CPU ${d.cpu.usagePercent}%$tempText  |  $gpuText",
        progress = (d.cpu.usagePercent / 100.0).toFloat().coerceIn(0f, 1f),
        subLine = "RAM ${d.memory.usedGb}/${d.memory.totalGb} GB (${d.memory.usagePercent}%)",
        sparklineValues = if (cfg.showSparklines && floatingStyle == null) uiState.pcCpuHistory else emptyList(),
        pulse = true,
        floatingStyle = floatingStyle,
        footerExtra = {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text("↑${d.network.uploadMbps} ↓${d.network.downloadMbps} Mbps", color = FrameTextMuted, fontSize = 10.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
              MiniControlIcon(Icons.Outlined.SkipPrevious, "上一首") { onSendCommand("media_prev", null) }
              MiniControlIcon(Icons.Outlined.PlayArrow, "播放/暂停") { onSendCommand("media_play_pause", null) }
              MiniControlIcon(Icons.Outlined.SkipNext, "下一首") { onSendCommand("media_next", null) }
            }
          }
        },
        onClick = onClick
      )
    }
    is SourceState.Connecting -> CompactStatusCardWidget("Win PC", Icons.Outlined.Computer, FrameAccentAmber, "连接中", "等待 WebSocket :${cfg.pcPort}", true, floatingStyle, onClick)
    is SourceState.Offline -> CompactStatusCardWidget(
      title = "Win PC",
      icon = Icons.Outlined.Computer,
      accent = FrameTextMuted,
      badge = "已离线",
      subtitle = state.reason,
      pulse = false,
      floatingStyle = floatingStyle,
      onClick = onClick,
      actionChip = if (cfg.pcMacAddress.isNotBlank()) {
        {
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = FrameAccentBlue.copy(alpha = 0.18f),
            border = BorderStroke(0.5.dp, FrameAccentBlue.copy(alpha = 0.6f)),
            modifier = Modifier.clickable { onSendWol() }
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
              Icon(Icons.Outlined.PowerSettingsNew, contentDescription = null, tint = FrameAccentBlue, modifier = Modifier.size(12.dp))
              Text("WOL 开机", color = FrameAccentBlue, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            }
          }
        }
      } else null
    )
    is SourceState.Unconfigured -> CompactStatusCardWidget("Win PC", Icons.Outlined.Computer, FrameTextMuted, "去配置", "点击配置 PC IP 或 USB reverse", false, floatingStyle, onClick)
  }
}

@Composable
private fun MiniControlIcon(icon: ImageVector, desc: String, onClick: () -> Unit) {
  Surface(
    shape = CircleShape,
    color = Color.White.copy(alpha = 0.08f),
    modifier = Modifier.size(22.dp).clickable(onClick = onClick)
  ) {
    Box(contentAlignment = Alignment.Center) {
      Icon(icon, contentDescription = desc, tint = FrameTextPrimary, modifier = Modifier.size(14.dp))
    }
  }
}

@Composable
private fun PveClusterWidget(
  uiState: DashboardUiState,
  floatingStyle: FloatingStyle?,
  onClick: () -> Unit
) {
  val cfg = uiState.config
  when (val state = uiState.pveState) {
    is SourceState.Online -> {
      val d = state.data
      val memPct = if (d.totalMemGb > 0) (d.totalMemUsedGb / d.totalMemGb).toFloat().coerceIn(0f, 1f) else 0f
      val title = if (d.nodes.size == 1) "PVE (${d.nodes.first().node})" else "PVE (${d.nodes.size} 节点)"
      val primary = if (d.nodes.size == 1) {
        val n = d.nodes.first()
        "CPU ${n.cpuPercent}% · Load ${n.load1m}"
      } else {
        d.nodes.joinToString("  |  ") { "${it.node} ${it.cpuPercent}%" }
      }
      val memUsed = round(d.totalMemUsedGb * 10.0) / 10.0
      val memTotal = round(d.totalMemGb * 10.0) / 10.0
      val alert = d.nodes.any { it.cpuPercent >= cfg.cpuAlertThresholdPct }
      val accent = if (alert) FrameAccentAmber else FrameAccentBlue

      MetricCardWidget(
        title = title,
        icon = Icons.Outlined.Dns,
        accent = accent,
        badgeText = "VM ${d.totalRunningVms}/${d.totalVms} · LXC ${d.totalRunningLxcs}/${d.totalLxcs}",
        primaryLine = primary,
        progress = memPct,
        subLine = "总内存 $memUsed/$memTotal GB",
        sparklineValues = if (cfg.showSparklines && floatingStyle == null) uiState.pveCpuHistory else emptyList(),
        pulse = true,
        floatingStyle = floatingStyle,
        onClick = onClick
      )
    }
    is SourceState.Connecting -> CompactStatusCardWidget("PVE 集群", Icons.Outlined.Dns, FrameAccentAmber, "连接中", cfg.pveBaseUrl, true, floatingStyle, onClick)
    is SourceState.Offline -> {
      val cached = state.lastData
      if (cached != null) {
        val memPct = if (cached.totalMemGb > 0) (cached.totalMemUsedGb / cached.totalMemGb).toFloat().coerceIn(0f, 1f) else 0f
        val primary = cached.nodes.joinToString("  |  ") { "${it.node} ${it.cpuPercent}%" }
        MetricCardWidget(
          title = "PVE (${cached.nodes.size} 节点)",
          icon = Icons.Outlined.Dns,
          accent = FrameAccentAmber,
          badgeText = "离线缓存",
          primaryLine = primary,
          progress = memPct,
          subLine = "总内存 ${round(cached.totalMemUsedGb * 10.0) / 10.0}/${round(cached.totalMemGb * 10.0) / 10.0} GB (${state.reason})",
          sparklineValues = emptyList(),
          pulse = false,
          floatingStyle = floatingStyle,
          onClick = onClick
        )
      } else {
        CompactStatusCardWidget("PVE 集群", Icons.Outlined.Dns, FrameAccentRed, "离线", state.reason, false, floatingStyle, onClick)
      }
    }
    is SourceState.Unconfigured -> CompactStatusCardWidget("PVE 集群", Icons.Outlined.Dns, FrameTextMuted, "去配置", "点击填入 PVE 地址与只读 Token", false, floatingStyle, onClick)
  }
}

@Composable
private fun PveNodesDetailWidget(
  uiState: DashboardUiState,
  floatingStyle: FloatingStyle?,
  onClick: () -> Unit
) {
  when (val state = uiState.pveState) {
    is SourceState.Online -> {
      val nodes = state.data.nodes
      WidgetShell(accentColor = FrameAccentBlue, floatingStyle = floatingStyle, onClick = onClick) {
        Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Icon(Icons.Outlined.Dns, contentDescription = null, tint = FrameAccentBlue, modifier = Modifier.size(16.dp))
              Text("PVE 节点与虚机", color = FrameTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            BreathingStatusPill("${nodes.size} 节点在线", FrameAccentBlue, pulse = true)
          }
          nodes.forEach { n ->
            val memPct = if (n.memoryTotalGb > 0) (n.memoryUsedGb / n.memoryTotalGb * 100.0) else 0.0
            val runningGuests = n.guests.filter { it.status == "running" }.sortedByDescending { it.cpuPercent }.take(3)
            val guestsSummary = runningGuests.joinToString(" · ") { "${it.name} ${it.cpuPercent}%" }.ifBlank { "无运行中虚机" }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${n.node} (Load ${n.load1m})", color = FrameTextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                Text("CPU ${n.cpuPercent}% · 内存 ${round(memPct * 10) / 10}%", color = FrameAccentBlue, fontSize = 11.sp)
              }
              LinearProgressIndicator(
                progress = { (memPct / 100.0).toFloat().coerceIn(0f, 1f) },
                color = FrameAccentBlue,
                trackColor = Color(0xFF1E293B),
                modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp))
              )
              Text(guestsSummary, color = FrameTextMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
          }
        }
      }
    }
    else -> PveClusterWidget(uiState, floatingStyle, onClick)
  }
}

@Composable
private fun NasOverviewWidget(
  uiState: DashboardUiState,
  floatingStyle: FloatingStyle?,
  onClick: () -> Unit
) {
  val cfg = uiState.config
  when (val state = uiState.omvState) {
    is SourceState.Online -> {
      val d = state.data
      if (!d.probeReady) {
        CompactStatusCardWidget(
          title = "存储 NAS",
          icon = Icons.Outlined.Storage,
          accent = FrameAccentAmber,
          badge = "网络已通",
          subtitle = state.detailNote ?: "管理页可达，待启探针 :61208",
          pulse = true,
          floatingStyle = floatingStyle,
          onClick = onClick
        )
      } else {
        val tempTxt = d.maxSensorTempC?.let { " · 最高 ${it}°C" }.orEmpty()
        val maxDisk = d.filesystems.maxByOrNull { it.percent }
        val fsSummary = maxDisk?.let {
          "${it.mountPoint} ${it.usedTbOrGb}/${it.totalTbOrGb} (${it.percent}%)"
        } ?: "网络 ↓${d.rxMbps} ↑${d.txMbps} Mbps"
        val alert = d.cpuPercent >= cfg.cpuAlertThresholdPct ||
          (d.maxSensorTempC ?: 0.0) >= cfg.tempAlertThresholdC ||
          (maxDisk?.percent ?: 0.0) >= cfg.diskAlertThresholdPct
        val accent = if (alert) FrameAccentRed else FrameAccentGreen

        MetricCardWidget(
          title = "存储 NAS",
          icon = Icons.Outlined.Storage,
          accent = accent,
          badgeText = if (alert) "资源告警" else "探针在线",
          primaryLine = "CPU ${d.cpuPercent}% · MEM ${d.memPercent}%$tempTxt",
          progress = (d.memPercent / 100.0).toFloat().coerceIn(0f, 1f),
          subLine = fsSummary,
          sparklineValues = if (cfg.showSparklines && floatingStyle == null) uiState.omvCpuHistory else emptyList(),
          pulse = true,
          floatingStyle = floatingStyle,
          onClick = onClick
        )
      }
    }
    is SourceState.Connecting -> CompactStatusCardWidget("存储 NAS", Icons.Outlined.Storage, FrameAccentAmber, "探测中", cfg.omvBaseUrl, true, floatingStyle, onClick)
    is SourceState.Offline -> {
      val cached = state.lastData
      if (cached != null && cached.probeReady) {
        val tempTxt = cached.maxSensorTempC?.let { " · 最高 ${it}°C" }.orEmpty()
        MetricCardWidget(
          title = "存储 NAS",
          icon = Icons.Outlined.Storage,
          accent = FrameAccentAmber,
          badgeText = "离线缓存",
          primaryLine = "CPU ${cached.cpuPercent}% · MEM ${cached.memPercent}%$tempTxt",
          progress = (cached.memPercent / 100.0).toFloat().coerceIn(0f, 1f),
          subLine = "重连中：${state.reason}",
          sparklineValues = emptyList(),
          pulse = false,
          floatingStyle = floatingStyle,
          onClick = onClick
        )
      } else {
        CompactStatusCardWidget("存储 NAS", Icons.Outlined.Storage, FrameAccentRed, "离线", state.reason, false, floatingStyle, onClick)
      }
    }
    is SourceState.Unconfigured -> CompactStatusCardWidget("存储 NAS", Icons.Outlined.Storage, FrameTextMuted, "去配置", "点击配置 NAS 探针地址", false, floatingStyle, onClick)
  }
}

@Composable
private fun NasTempsWidget(
  uiState: DashboardUiState,
  floatingStyle: FloatingStyle?,
  onClick: () -> Unit
) {
  val cfg = uiState.config
  val state = uiState.omvState
  val data = (state as? SourceState.Online)?.data?.takeIf { it.probeReady }
    ?: (state as? SourceState.Offline)?.lastData?.takeIf { it.probeReady }
  val isCached = state is SourceState.Offline
  if (data != null) {
      val sensors = data.sensors.take(8)
      val maxT = data.maxSensorTempC ?: 0.0
      val accent = when {
        isCached -> FrameAccentAmber
        maxT >= cfg.tempAlertThresholdC -> FrameAccentRed
        maxT >= cfg.tempAlertThresholdC - 10 -> FrameAccentAmber
        else -> FrameAccentGreen
      }
      WidgetShell(accentColor = accent, floatingStyle = floatingStyle, onClick = onClick) {
        Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Icon(Icons.Outlined.Thermostat, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
              Text("NAS 硬盘温度墙", color = FrameTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            val pillTxt = when {
              isCached && maxT > 0 -> "缓存 ${maxT}°C"
              maxT > 0 -> "最高 ${maxT}°C"
              else -> "无传感器"
            }
            BreathingStatusPill(pillTxt, accent, pulse = !isCached)
          }
          if (sensors.isEmpty()) {
            Text("暂无温度传感器读数", color = FrameTextMuted, fontSize = 11.sp)
          } else {
            sensors.chunked(2).forEach { pair ->
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                pair.forEach { s ->
                  val sColor = when {
                    s.valueC >= cfg.tempAlertThresholdC -> FrameAccentRed
                    s.valueC >= cfg.tempAlertThresholdC - 10 -> FrameAccentAmber
                    else -> FrameAccentGreen
                  }
                  Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = sColor.copy(alpha = 0.12f),
                    border = BorderStroke(0.5.dp, sColor.copy(alpha = 0.35f)),
                    modifier = Modifier.weight(1f)
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically
                    ) {
                      Text(s.label, color = FrameTextPrimary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                      Spacer(Modifier.width(4.dp))
                      Text("${s.valueC}°", color = sColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                  }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
              }
            }
          }
        }
      }
  } else {
    NasOverviewWidget(uiState, floatingStyle, onClick)
  }
}

@Composable
private fun NasVolumesWidget(
  uiState: DashboardUiState,
  floatingStyle: FloatingStyle?,
  onClick: () -> Unit
) {
  val cfg = uiState.config
  val state = uiState.omvState
  val data = (state as? SourceState.Online)?.data?.takeIf { it.probeReady }
    ?: (state as? SourceState.Offline)?.lastData?.takeIf { it.probeReady }
  val isCached = state is SourceState.Offline
  if (data != null) {
      val vols = data.filesystems
        .filterNot { it.mountPoint.endsWith(" /") }
        .ifEmpty { data.filesystems }
        .take(6)
      val maxPct = vols.maxOfOrNull { it.percent } ?: 0.0
      val accent = when {
        isCached -> FrameAccentAmber
        maxPct >= cfg.diskAlertThresholdPct -> FrameAccentAmber
        else -> FrameAccentGreen
      }
      WidgetShell(accentColor = accent, floatingStyle = floatingStyle, onClick = onClick) {
        Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Icon(Icons.Outlined.FolderOpen, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
              Text("NAS 存储卷容量", color = FrameTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            BreathingStatusPill(if (isCached) "缓存 ${vols.size}卷" else "${vols.size} 卷", accent, pulse = !isCached)
          }
          if (vols.isEmpty()) {
            Text("暂无存储卷数据", color = FrameTextMuted, fontSize = 11.sp)
          } else {
            vols.forEach { fs ->
              val vColor = if (fs.percent >= cfg.diskAlertThresholdPct) FrameAccentRed else FrameAccentGreen
              Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                  Text(fs.mountPoint, color = FrameTextPrimary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                  Text("${fs.usedTbOrGb}/${fs.totalTbOrGb} (${fs.percent}%)", color = vColor, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                }
                LinearProgressIndicator(
                  progress = { (fs.percent / 100.0).toFloat().coerceIn(0f, 1f) },
                  color = vColor,
                  trackColor = Color(0xFF1E293B),
                  modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp))
                )
              }
            }
          }
        }
      }
  } else {
    NasOverviewWidget(uiState, floatingStyle, onClick)
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HaosWidget(
  uiState: DashboardUiState,
  floatingStyle: FloatingStyle?,
  callbacks: WidgetCallbacks,
  onToggleEntity: (String) -> Unit,
  onClick: () -> Unit
) {
  when (val state = uiState.haosState) {
    is SourceState.Online, is SourceState.Offline -> {
      val d = (state as? SourceState.Online)?.data ?: (state as? SourceState.Offline)?.lastData
      if (d == null) {
        val reason = (state as? SourceState.Offline)?.reason ?: "连接中"
        CompactStatusCardWidget("米家 / HAOS", Icons.Outlined.Home, FrameAccentRed, "离线", reason, false, floatingStyle, onClick)
        return
      }
      val isReconnecting = state is SourceState.Offline
      val haptic = LocalHapticFeedback.current
      WidgetShell(accentColor = if (isReconnecting) FrameAccentAmber else FrameAccentBlue, floatingStyle = floatingStyle, onClick = onClick) {
        Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Icon(Icons.Outlined.Home, contentDescription = null, tint = FrameAccentBlue, modifier = Modifier.size(16.dp))
              Text("米家环境与开关", color = FrameTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            val occTxt = when (d.isOccupied) {
              true -> "室内有人"
              false -> "无人待机"
              null -> "${d.controls.size} 个设备"
            }
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .clickable {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  callbacks.onOpenApplianceCategory("spaces")
                }
            ) {
              BreathingStatusPill(occTxt, if (d.isOccupied == true) FrameAccentGreen else FrameAccentBlue)
            }
          }
          val envLine = listOfNotNull(
            d.indoorTempC?.let { "室内 $it" },
            d.indoorHumidityPct,
            d.outdoorTempC?.let { "室外 $it" }
          ).joinToString("  ·  ")
          if (envLine.isNotEmpty()) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
              modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  callbacks.onOpenDetail(DashboardDetailTarget.TEMP_HISTORY)
                }
                .padding(vertical = 1.dp, horizontal = 2.dp)
            ) {
              Icon(Icons.Outlined.Thermostat, contentDescription = null, tint = FrameAccentBlue, modifier = Modifier.size(13.dp))
              Text("$envLine ›", color = FrameTextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
          }
          val occupiedNames = remember(d.spaceZones) {
            d.spaceZones.filter { it.occupied == true }.map { it.name }
          }
          if (occupiedNames.isNotEmpty() || d.waterLeakAlerts.isNotEmpty()) {
            val statusLine = if (d.waterLeakAlerts.isNotEmpty()) {
              "🚨 水浸告警：${d.waterLeakAlerts.joinToString("、")}"
            } else {
              "🟢 正在有人：${occupiedNames.take(5).joinToString(" · ")} ›"
            }
            Text(
              text = statusLine,
              color = if (d.waterLeakAlerts.isNotEmpty()) FrameAccentRed else FrameAccentGreen,
              fontSize = 10.sp,
              fontWeight = FontWeight.Medium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  callbacks.onOpenApplianceCategory("spaces")
                }
                .padding(vertical = 1.dp)
            )
          }
          if (d.securityAlerts.isNotEmpty()) {
            Text(
              text = "⚠ 安防提醒：${d.securityAlerts.joinToString(" · ")} ›",
              color = FrameAccentAmber,
              fontSize = 10.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  callbacks.onOpenApplianceCategory("spaces")
                }
                .padding(vertical = 1.dp)
            )
          }
          if (d.controls.isNotEmpty()) {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              d.controls.take(6).forEach { entity ->
                val activeCol = when {
                  entity.domain == "climate" -> FrameAccentBlue
                  entity.domain == "light" -> FrameAccentAmber
                  else -> FrameAccentGreen
                }
                val cleanName = compactHaosDisplayName(entity.friendlyName)
                val extra = entity.extraLabel?.let { " · $it" }.orEmpty()
                Surface(
                  shape = RoundedCornerShape(9.dp),
                  color = if (entity.isActive) activeCol.copy(alpha = 0.20f) else Color(0xFF141E32),
                  border = BorderStroke(0.75.dp, if (entity.isActive) activeCol.copy(alpha = 0.8f) else FrameCardBorder),
                  modifier = Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .combinedClickable(
                      onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleEntity(entity.entityId)
                      },
                      onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        when (entity.domain) {
                          "climate" -> callbacks.onOpenApplianceCategory("climate")
                          "fan" -> callbacks.onOpenApplianceCategory("printer_env")
                          else -> callbacks.onOpenDetail(DashboardDetailTarget.HAOS)
                        }
                      }
                    )
                ) {
                  Text(
                    text = "$cleanName$extra",
                    fontSize = 11.sp,
                    fontWeight = if (entity.isActive) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (entity.isActive) activeCol else FrameTextPrimary,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                  )
                }
              }
            }
          }
          Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf(
              "spaces" to "🏡 空间",
              "climate" to "🌡 空调",
              "heater" to "🔥 热水",
              "washer" to "🧺 洗衣",
              "yuba" to "♨ 浴霸",
              "kitchen_stove" to "🍳 灶烟",
              "media_tv" to "📺 电视·音箱",
              "printer_env" to "📷 监控·插座",
              "rules" to "🎙 小爱·情景"
            ).forEach { (cat, lbl) ->
              ApplianceMiniPill(text = lbl, accent = FrameAccentBlue) {
                callbacks.onOpenApplianceCategory(cat)
              }
            }
          }
        }
      }
    }
    is SourceState.Connecting -> CompactStatusCardWidget("米家 / HAOS", Icons.Outlined.Home, FrameAccentAmber, "连接中", "正在读取 HAOS 实体...", true, floatingStyle, onClick)
    is SourceState.Unconfigured -> CompactStatusCardWidget("米家 / HAOS", Icons.Outlined.Home, FrameTextMuted, "去配置", "点击接入 Home Assistant 温湿度与插座", false, floatingStyle, onClick)
  }
}

@Composable
private fun EnergyPowerWidget(
  uiState: DashboardUiState,
  floatingStyle: FloatingStyle?,
  onClick: () -> Unit
) {
  val energy = (uiState.haosState as? SourceState.Online)?.data?.energySummary
    ?: (uiState.haosState as? SourceState.Offline)?.lastData?.energySummary
  if (energy == null) {
    CompactStatusCardWidget(
      title = "全屋用电与功率",
      icon = Icons.Outlined.BatteryChargingFull,
      accent = FrameAccentAmber,
      badge = "等待数据",
      subtitle = "接入 HAOS 国网/智能插座后自动汇总实时功率",
      pulse = false,
      floatingStyle = floatingStyle,
      onClick = onClick
    )
    return
  }
  val topLine = buildString {
    append("实时 ${energy.totalPowerWatts.toInt()} W")
    energy.lastDayKwh?.let { append("  ·  昨日 ${it} kWh") }
    energy.monthChargeCny?.let { append("  ·  本月 ¥${it.toInt()}") }
  }
  val sub = energy.powerDevices.filter { it.powerWatts > 0.0 && !it.isExcluded }.take(3)
    .joinToString(" · ") { "${it.name} ${it.powerWatts.toInt()}W" }
    .let { s ->
      val dedupTag = if (energy.deduplicatedWatts > 0.0) "已去重 ${energy.deduplicatedWatts.toInt()}W" else ""
      listOfNotNull(s.ifBlank { null }, dedupTag.ifBlank { null }).joinToString(" | ")
    }
    .ifBlank { "点击查看全屋分项电量与国网阶梯详情" }
  MetricCardWidget(
    title = "全屋用电 (${energy.currentTier ?: "国网"})",
    icon = Icons.Outlined.BatteryChargingFull,
    accent = FrameAccentAmber,
    badgeText = "${energy.totalPowerWatts.toInt()} W",
    primaryLine = topLine,
    progress = (energy.totalPowerWatts / 3000.0).toFloat().coerceIn(0.02f, 1f),
    subLine = sub,
    sparklineValues = emptyList(),
    pulse = energy.totalPowerWatts > 0.0,
    floatingStyle = floatingStyle,
    onClick = onClick
  )
}

@Composable
private fun MetricCardWidget(
  title: String,
  icon: ImageVector,
  accent: Color,
  badgeText: String,
  primaryLine: String,
  progress: Float,
  subLine: String,
  sparklineValues: List<Float>,
  pulse: Boolean,
  floatingStyle: FloatingStyle?,
  footerExtra: (@Composable () -> Unit)? = null,
  onClick: () -> Unit
) {
  val animatedProgress by animateFloatAsState(
    targetValue = progress,
    animationSpec = tween(durationMillis = 550),
    label = "metric_bar_progress"
  )

  WidgetShell(accentColor = accent, floatingStyle = floatingStyle, onClick = onClick) {
    Column(
      modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
          Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
          Text(title, color = FrameTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(4.dp))
        BreathingStatusPill(badgeText, accent, pulse = pulse)
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Text(
          text = primaryLine,
          color = FrameTextPrimary,
          fontSize = 12.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f)
        )
        if (sparklineValues.size >= 2) {
          SparklineChart(
            values = sparklineValues,
            lineColor = accent,
            height = 14.dp,
            modifier = Modifier.width(64.dp)
          )
        }
      }
      LinearProgressIndicator(
        progress = { animatedProgress },
        color = accent,
        trackColor = Color(0xFF1E293B),
        modifier = Modifier
          .fillMaxWidth()
          .height(4.dp)
          .clip(RoundedCornerShape(2.dp))
      )
      Text(subLine, color = FrameTextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
      footerExtra?.invoke()
    }
  }
}

@Composable
private fun CompactStatusCardWidget(
  title: String,
  icon: ImageVector,
  accent: Color,
  badge: String,
  subtitle: String,
  pulse: Boolean,
  floatingStyle: FloatingStyle?,
  onClick: () -> Unit,
  actionChip: (@Composable () -> Unit)? = null
) {
  WidgetShell(accentColor = accent, floatingStyle = floatingStyle, onClick = onClick) {
    Column(
      modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
      verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
          Text(title, color = FrameTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          actionChip?.invoke()
          BreathingStatusPill(badge, accent, pulse = pulse)
        }
      }
      Text(subtitle, color = FrameTextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
  }
}

@Composable
private fun HomeAppliancesWidget(
  uiState: DashboardUiState,
  floatingStyle: FloatingStyle?,
  onSetHaosNumberValue: (String, Int) -> Unit,
  onSetHaosEntitySwitch: (String, Boolean, String) -> Unit,
  onPressHaosButton: (String, String) -> Unit,
  onToggleHaosEntity: (String) -> Unit,
  onOpenApplianceDetail: (String) -> Unit,
  onToggleRule: (String) -> Unit = {},
  onClick: () -> Unit
) {
  when (val state = uiState.haosState) {
    is SourceState.Online, is SourceState.Offline -> {
      val haosOnline = (state as? SourceState.Online)?.data ?: (state as? SourceState.Offline)?.lastData
      if (haosOnline == null) {
        CompactStatusCardWidget(
          title = "家电 · 网络 · UPS",
          icon = Icons.Outlined.Home,
          accent = FrameAccentBlue,
          badge = if (state is SourceState.Offline) "离线" else "未配置",
          subtitle = "接入 HAOS 后自动汇总热水器、洗衣机、浴霸、净烟机与 UPS",
          pulse = false,
          floatingStyle = floatingStyle,
          onClick = onClick
        )
        return
      }
      val apSummary = haosOnline.appliances
      val items = apSummary?.items.orEmpty()
      val activeCount = items.count { it.isActive }
      val accent = if (apSummary?.networkHealthy == false) FrameAccentRed else if (activeCount > 0) FrameAccentAmber else FrameAccentBlue
      val interactiveCats = setOf("heater", "washer", "yuba", "kitchen_stove")
      val haptic = LocalHapticFeedback.current
      WidgetShell(accentColor = accent, floatingStyle = floatingStyle, onClick = onClick) {
        Column(
          modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Icon(Icons.Outlined.Home, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
              Text("家电精控 · 联动 · UPS", color = FrameTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            BreathingStatusPill(
              text = if (activeCount > 0) "${activeCount} 项运行中" else "${items.size} 项就绪",
              color = if (activeCount > 0) FrameAccentAmber else FrameAccentGreen,
              pulse = activeCount > 0
            )
          }
          apSummary?.networkStatusText?.let { netTxt ->
            Text(
              text = "🌐 网关路由：$netTxt ›",
              color = if (apSummary.networkHealthy) FrameAccentGreen else FrameAccentAmber,
              fontSize = 10.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onOpenApplianceDetail("spaces")
                }
                .padding(vertical = 1.dp)
            )
          }
          val activeRulesCount = uiState.applianceRules.count { it.enabled }
          if (activeRulesCount > 0) {
            Text(
              text = "🎙 已激活 $activeRulesCount 条小爱智能联动 ›",
              color = FrameAccentBlue,
              fontSize = 10.sp,
              maxLines = 1,
              modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onOpenApplianceDetail("rules")
                }
                .padding(vertical = 1.dp)
            )
          }
          if (items.isEmpty()) {
            Text("暂未发现热水器/洗衣机/浴霸/净烟机/UPS 实体", color = FrameTextMuted, fontSize = 11.sp)
          } else {
            items.forEach { ap ->
              val mappedTab = when (ap.category) {
                "printer" -> "printer_env"
                "ups" -> "spaces"
                in interactiveCats -> ap.category
                else -> null
              }
              val isRich = mappedTab != null
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isRich) Color(0xFF10192D) else Color.Transparent,
                border = if (isRich) BorderStroke(0.6.dp, FrameCardBorder.copy(alpha = 0.7f)) else null,
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(10.dp))
                  .clickable(enabled = isRich) {
                    if (mappedTab != null) {
                      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                      onOpenApplianceDetail(mappedTab)
                    }
                  }
              ) {
                Column(
                  modifier = Modifier.padding(horizontal = if (isRich) 8.dp else 0.dp, vertical = if (isRich) 6.dp else 1.dp),
                  verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(ap.title, color = FrameTextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        if (isRich) {
                          Text("详控 ›", color = FrameAccentBlue, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                        }
                      }
                      if (ap.detailText.isNotBlank()) {
                        Text(ap.detailText, color = FrameTextMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                      }
                    }
                    Text(
                      text = ap.statusText,
                      color = if (ap.isActive) FrameAccentAmber else FrameAccentGreen,
                      fontSize = 11.sp,
                      fontWeight = FontWeight.SemiBold,
                      maxLines = 1
                    )
                  }
                  if (ap.category == "heater" && !ap.tempNumberEntityId.isNullOrBlank()) {
                    val curDeg = ap.targetTempC ?: 42
                    Row(
                      horizontalArrangement = Arrangement.spacedBy(5.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                      ApplianceMiniPill(text = "-1°", accent = FrameAccentBlue) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSetHaosNumberValue(ap.tempNumberEntityId, (curDeg - 1).coerceIn(32, 60))
                      }
                      Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = FrameAccentAmber.copy(alpha = 0.2f),
                        border = BorderStroke(0.7.dp, FrameAccentAmber),
                        modifier = Modifier
                          .clip(RoundedCornerShape(8.dp))
                          .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenApplianceDetail("heater")
                          }
                      ) {
                        Text(
                          text = "${curDeg}°C · 调温/模式",
                          fontSize = 10.sp,
                          fontWeight = FontWeight.Bold,
                          color = FrameAccentAmber,
                          modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                      }
                      ApplianceMiniPill(text = "+1°", accent = FrameAccentAmber) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSetHaosNumberValue(ap.tempNumberEntityId, (curDeg + 1).coerceIn(32, 60))
                      }
                    }
                  } else if (ap.category == "washer" && (!ap.pauseButtonEntityId.isNullOrBlank() || !ap.startButtonEntityId.isNullOrBlank())) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                      if (ap.isActive && !ap.pauseButtonEntityId.isNullOrBlank()) {
                        ApplianceMiniPill(text = "⏸ 暂停", accent = FrameAccentAmber) {
                          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                          onPressHaosButton(ap.pauseButtonEntityId, "暂停洗衣")
                        }
                      } else if (!ap.isActive && !ap.startButtonEntityId.isNullOrBlank()) {
                        ApplianceMiniPill(text = "▶ 开始", accent = FrameAccentGreen) {
                          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                          onPressHaosButton(ap.startButtonEntityId, "开始洗衣")
                        }
                      }
                      ApplianceMiniPill(text = "⚙ 程序/小爱提醒", accent = FrameAccentBlue) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenApplianceDetail("washer")
                      }
                      val washerRule = uiState.applianceRules.firstOrNull {
                        it.category == "washer" && (it.actionCommand == "press" || it.triggerType == "numeric_lte")
                      }
                      if (washerRule != null) {
                        val threshTag = washerRule.triggerValue.takeIf { it.isNotBlank() }?.let { "${it}m" } ?: "条件"
                        ApplianceMiniPill(
                          text = if (washerRule.enabled) "🛡 ${threshTag}暂停·开" else "🔄 启用${threshTag}加液暂停",
                          accent = if (washerRule.enabled) FrameAccentAmber else FrameAccentGreen
                        ) {
                          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                          onToggleRule(washerRule.id)
                        }
                      }
                    }
                  } else if (ap.category == "yuba") {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                      ap.lightEntityId?.let { lid ->
                        ApplianceMiniPill(text = "💡 照明", accent = FrameAccentAmber) {
                          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                          onToggleHaosEntity(lid)
                        }
                      }
                      ap.switchEntityId?.let { hid ->
                        ApplianceMiniPill(text = "♨ 暖风/开关", accent = FrameAccentBlue) {
                          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                          onToggleHaosEntity(hid)
                        }
                      }
                      ApplianceMiniPill(text = "吹风/换气/定时", accent = FrameAccentGreen) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenApplianceDetail("yuba")
                      }
                    }
                  } else if (ap.category == "kitchen_stove") {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                      ap.switchEntityId?.let { sid ->
                        ApplianceMiniPill(text = "💨 烟机", accent = FrameAccentBlue) {
                          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                          onToggleHaosEntity(sid)
                        }
                      }
                      ap.lightEntityId?.let { lid ->
                        ApplianceMiniPill(text = "💡 照明", accent = FrameAccentAmber) {
                          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                          onToggleHaosEntity(lid)
                        }
                      }
                      ApplianceMiniPill(text = "风速/灶具/提醒", accent = FrameAccentGreen) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenApplianceDetail("kitchen_stove")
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
    else -> CompactStatusCardWidget(
      title = "家电 · 网络 · UPS",
      icon = Icons.Outlined.Home,
      accent = FrameAccentBlue,
      badge = if (state is SourceState.Offline) "离线" else "未配置",
      subtitle = "接入 HAOS 后自动汇总热水器、洗衣机、浴霸、净烟机与 UPS",
      pulse = false,
      floatingStyle = floatingStyle,
      onClick = onClick
    )
  }
}

private fun compactHaosDisplayName(raw: String): String {
  var s = raw.trim()
  s = s.replace("客厅左开关 ", "").replace("客厅右开关 ", "").replace("走廊右开关 ", "")
  s = s.replace(" 开关 按键", "").replace(" 开关 开关", "").replace(" 开关", "")
  s = s.replace(" 灯", "").replace(" 空调", "").replace(" 中键", "").replace(" 左键", "").replace(" 右键", "")
  return s.trim().ifBlank { raw }.take(10)
}

@Composable
private fun ApplianceMiniPill(
  text: String,
  accent: Color,
  onClick: () -> Unit
) {
  Surface(
    shape = RoundedCornerShape(8.dp),
    color = accent.copy(alpha = 0.14f),
    border = BorderStroke(0.7.dp, accent.copy(alpha = 0.55f)),
    modifier = Modifier
      .clip(RoundedCornerShape(8.dp))
      .clickable(onClick = onClick)
  ) {
    Text(
      text = text,
      fontSize = 10.sp,
      fontWeight = FontWeight.SemiBold,
      color = accent,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
    )
  }
}
