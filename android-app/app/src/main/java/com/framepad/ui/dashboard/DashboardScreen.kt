package com.framepad.ui.dashboard

import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Brightness6
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.outlined.Grain
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.drawable.toBitmap
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import coil.Coil
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Scale
import com.framepad.data.calendar.AgendaEvent
import com.framepad.data.calendar.CalendarSummary
import com.framepad.data.calendar.EventRepeatRule
import com.framepad.data.haos.ApplianceAutomationRule
import com.framepad.data.haos.ApplianceRuleAction
import com.framepad.data.haos.Floorplan3DModel
import com.framepad.data.haos.Floorplan3DScene
import com.framepad.data.haos.FloorplanParser
import com.framepad.data.haos.HaosControlEntity
import com.framepad.data.haos.HaosEnergySummary
import com.framepad.data.haos.HaosLogEntry
import com.framepad.data.haos.HaosMediaPlayer
import com.framepad.data.haos.HaosOverview
import com.framepad.data.haos.HaosRichEntity
import com.framepad.data.haos.HaosSpaceZone
import com.framepad.data.haos.HaosTempHistoryData
import com.framepad.data.haos.HaosWeatherDetail
import com.framepad.data.haos.HaosWeatherForecastItem
import com.framepad.data.haos.PowerTopologyConfig
import com.framepad.data.haos.TempPoint
import com.framepad.data.omv.OmvOverview
import com.framepad.data.pc.PcMetrics
import com.framepad.data.pc.SourceState
import com.framepad.data.photo.MediaType
import com.framepad.data.photo.PhotoFrameStyle
import com.framepad.data.photo.PhotoItem
import com.framepad.data.photo.PhotoScaleMode
import com.framepad.data.photo.PhotoSourceClient
import com.framepad.data.photo.PhotoTransitionStyle
import com.framepad.data.pve.PveOverview
import com.framepad.data.settings.DashboardLayoutMode
import com.framepad.data.settings.FloatingAnchor
import com.framepad.data.settings.LayoutConfigHelper
import com.framepad.data.settings.LayoutPreset
import com.framepad.data.settings.ServerDeviceProfile
import com.framepad.data.settings.StackedFramePosition
import com.framepad.ui.components.BreathingStatusPill
import com.framepad.ui.components.QrCodeHelper
import com.framepad.ui.components.SparklineChart
import com.framepad.ui.components.TactileCard
import com.framepad.ui.components.TvFocusHoverIndication
import com.framepad.ui.components.horizontalWheelScroll
import com.framepad.ui.components.horizontalWheelScrollRow
import com.framepad.ui.settings.SettingsDialog
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round
import kotlin.math.roundToInt

private val BgDark = Color(0xFF0B1120)
private val CardBg = Color(0xFF131C31)
private val CardBorder = Color(0xFF22304D)
private val AccentBlue = Color(0xFF38BDF8)
private val AccentGreen = Color(0xFF34D399)
private val AccentAmber = Color(0xFFFBBF24)
private val AccentRed = Color(0xFFF87171)
private val AccentPurple = Color(0xFFA78BFA)
private val TextPrimary = Color(0xFFF1F5F9)
private val TextMuted = Color(0xFF94A3B8)

@Composable
fun DashboardScreen(
  state: DashboardUiState,
  onRefresh: () -> Unit,
  onRescanPhotos: () -> Unit,
  onLoadNextPhotoBatch: () -> Unit = {},
  onRunDiagnostics: () -> Unit,
  onSaveConfig: (com.framepad.data.settings.FramePadConfig) -> Unit,
  onTogglePureFrame: () -> Unit,
  onToggleFloatingHudHidden: () -> Unit,
  onAdvanceWidgetRotation: () -> Unit,
  onToggleWebConfig: () -> Unit,
  onNextPhoto: () -> Unit,
  onPrevPhoto: () -> Unit,
  onStepPhoto: (Int) -> Unit,
  onPhotoLoadSuccess: () -> Unit,
  onPhotoLoadError: () -> Unit,
  onTogglePhotoPause: () -> Unit,
  onToggleVideoMute: () -> Unit,
  onToggleFavoritePhoto: () -> Unit,
  onSetPhotoFilter: (String) -> Unit,
  onHideCurrentPhoto: () -> Unit,
  onClearHiddenPhotos: () -> Unit,
  onSendPcCommand: (String, Int?) -> Unit,
  onSendWol: () -> Unit,
  onToggleHaosEntity: (String) -> Unit,
  onSetHaosLightBrightness: (String, Int) -> Unit,
  onSetHaosClimateTemp: (String, Double) -> Unit,
  onSetHaosClimateMode: (String, String) -> Unit,
  onSetHaosFanPercentage: (String, Int) -> Unit,
  onSetHaosNumberValue: (String, Int) -> Unit,
  onSetHaosNumberDoubleValue: (String, Double, String) -> Unit = { _, _, _ -> },
  onSetHaosSelectOption: (String, String, String) -> Unit = { _, _, _ -> },
  onSetHaosEntitySwitch: (String, Boolean, String) -> Unit = { _, _, _ -> },
  onSetHaosWaterHeaterTemp: (String, Double) -> Unit = { _, _ -> },
  onSetHaosWaterHeaterMode: (String, String) -> Unit = { _, _ -> },
  onCallHaosDomainService: (String, String, String, String) -> Unit = { _, _, _, _ -> },
  onSetHaosMediaVolume: (String, Float) -> Unit = { _, _ -> },
  onSendHaosMediaCommand: (String, String, String?) -> Unit = { _, _, _ -> },
  onSendHaosNotify: (String, String) -> Unit = { _, _ -> },
  onTriggerHaosSceneOrAutomation: (String, String) -> Unit = { _, _ -> },
  onAskHaosAssist: (String) -> Unit = {},
  onLoadHaosLogbook: () -> Unit = {},
  onSyncHaosSchemaNow: () -> Unit = {},
  onTeachHaosDeviceCategory: (String, String?, String) -> Unit = { _, _, _ -> },
  onTeachHaosRoleBinding: (String, String?, String) -> Unit = { _, _, _ -> },
  onPressHaosButton: (String, String) -> Unit,
  onBroadcastXiaoAi: (List<String>, String) -> Unit,
  onExecuteXiaoAiDirective: (List<String>, String) -> Unit = { _, _ -> },
  onAddApplianceRule: (ApplianceAutomationRule, Boolean) -> Unit = { _, _ -> },
  onUpdateApplianceRule: (ApplianceAutomationRule, Boolean) -> Unit = { _, _ -> },
  onToggleApplianceRule: (String) -> Unit = {},
  onDeleteApplianceRule: (String) -> Unit = {},
  onTurnOffHaosEntities: (List<String>, String) -> Unit,
  onRefreshWeatherForecasts: () -> Unit,
  onLoadTempHistory: (Int) -> Unit,
  onLoadCities: () -> Unit,
  onToggleAutoCollage: () -> Unit,
  onTogglePlayMotion: () -> Unit,
  onCyclePhotoTransition: () -> Unit = {},
  onCyclePhotoFrameStyle: () -> Unit = {},
  onTogglePhotoBgm: () -> Unit = {},
  onLoadStoriesAndTimeline: (String, String, String, Boolean, Int) -> Unit = { _, _, _, _, _ -> },
  onJumpToPhoto: (PhotoItem) -> Unit = {},
  onSavePhotoCaption: (String, String) -> Unit = { _, _ -> },
  onPinPhotoToFrames: (String, String, String) -> Unit = { _, _, _ -> },
  onClearPinnedPhoto: () -> Unit = {},
  onUnflagNonScenic: (String) -> Unit = {},
  onDismissHomeAlert: () -> Unit,
  onDismissFamilyNote: (String) -> Unit,
  onDismissDoorbellCamera: () -> Unit,
  onFetchServerProfiles: suspend (String, String) -> Result<List<ServerDeviceProfile>>,
  onSyncFromServer: suspend (String, String, String) -> Result<Int>,
  onUploadToServer: suspend (String, String, String, String, String) -> Result<Int>,
  onTogglePinHaosEntity: (String) -> Unit,
  onStartQuickTimer: (Int, String) -> Unit,
  onCancelQuickTimer: () -> Unit,
  onStartCleanLock: (Int) -> Unit,
  onUnlockCleanLock: () -> Unit,
  onToggleGuestLock: (Boolean) -> Unit,
  onUpdateUiScale: (Float) -> Unit = {},
  onApplyLayoutPreset: (LayoutPreset) -> Unit = {},
  onUpdatePowerTopology: (PowerTopologyConfig) -> Unit = {},
  onAddCustomEvent: (String, String, String, EventRepeatRule) -> Unit,
  onEditCustomEvent: (String, String, String, String, EventRepeatRule) -> Unit,
  onDeleteCustomEvent: (String) -> Unit,
  onSetManualBrightness: (Float?) -> Unit,
  onSetNightClockMode: (Boolean?) -> Unit,
  onToggleLauncherMode: (Boolean) -> Unit,
  onClearFeedback: () -> Unit
) {
  var showSettingsTab by remember { mutableStateOf<Int?>(null) }
  var showPhotoGridWall by remember { mutableStateOf(false) }
  var detailTarget by remember { mutableStateOf<DashboardDetailTarget?>(null) }
  var selectedApplianceCategory by remember { mutableStateOf("heater") }
  var selectedOmvSection by remember { mutableStateOf("all") }
  val snackbarHostState = remember { SnackbarHostState() }
  val haptic = LocalHapticFeedback.current
  val frameInteraction = remember { MutableInteractionSource() }
  val isFrameHovered by frameInteraction.collectIsHoveredAsState()
  val isFrameFocused by frameInteraction.collectIsFocusedAsState()
  var lastWheelStepMs by remember { mutableLongStateOf(0L) }
  val baseDensity = LocalDensity.current
  val uiScale = state.config.uiScale.coerceIn(0.55f, 1.35f)
  val scaledDensity = remember(baseDensity, uiScale) {
    Density(density = baseDensity.density * uiScale, fontScale = baseDensity.fontScale)
  }
  val widgetCallbacks = remember(
    state.config,
    onSendPcCommand,
    onSendWol,
    onToggleHaosEntity,
    onSetHaosNumberValue,
    onSetHaosEntitySwitch,
    onPressHaosButton,
    onToggleApplianceRule,
    onAddCustomEvent,
    onEditCustomEvent,
    onDeleteCustomEvent,
    onAdvanceWidgetRotation
  ) {
    WidgetCallbacks(
      onOpenDetail = { detailTarget = it },
      onOpenApplianceCategory = { cat ->
        selectedApplianceCategory = cat
        detailTarget = DashboardDetailTarget.APPLIANCES
      },
      onOpenOmvSection = { sec ->
        selectedOmvSection = sec
        detailTarget = DashboardDetailTarget.OMV
      },
      onOpenSettings = { if (!state.config.guestLockEnabled) showSettingsTab = it },
      onSendPcCommand = onSendPcCommand,
      onSendWol = onSendWol,
      onToggleHaosEntity = onToggleHaosEntity,
      onSetHaosNumberValue = onSetHaosNumberValue,
      onSetHaosEntitySwitch = onSetHaosEntitySwitch,
      onPressHaosButton = onPressHaosButton,
      onToggleApplianceRule = onToggleApplianceRule,
      onAddCustomEvent = onAddCustomEvent,
      onEditCustomEvent = onEditCustomEvent,
      onDeleteCustomEvent = onDeleteCustomEvent,
      onAdvanceRotation = onAdvanceWidgetRotation
    )
  }

  LaunchedEffect(state.feedbackMessage) {
    val msg = state.feedbackMessage
    if (!msg.isNullOrBlank()) {
      snackbarHostState.showSnackbar(msg)
      onClearFeedback()
    }
  }

  BackHandler(
    enabled = showPhotoGridWall || detailTarget != null || showSettingsTab != null || state.nightClockMode || state.pureFrameMode
  ) {
    when {
      showPhotoGridWall -> showPhotoGridWall = false
      detailTarget != null -> detailTarget = null
      showSettingsTab != null -> showSettingsTab = null
      state.nightClockMode -> onSetNightClockMode(false)
      state.pureFrameMode -> onTogglePureFrame()
    }
  }

  CompositionLocalProvider(
    LocalIndication provides TvFocusHoverIndication,
    LocalDensity provides scaledDensity
  ) {
  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(BgDark)
      .onPreviewKeyEvent { ev ->
        if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        val anyModalOpen = showPhotoGridWall || detailTarget != null || showSettingsTab != null
        if (state.nightClockMode && ev.key in setOf(Key.DirectionCenter, Key.Enter, Key.Spacebar, Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight)) {
          onSetNightClockMode(false)
          return@onPreviewKeyEvent true
        }
        if (anyModalOpen) return@onPreviewKeyEvent false
        when (ev.key) {
          Key.MediaNext, Key.PageDown -> { onNextPhoto(); true }
          Key.MediaPrevious, Key.PageUp -> { onPrevPhoto(); true }
          Key.MediaPlayPause -> { onTogglePhotoPause(); true }
          Key.Menu, Key.Info, Key.I -> {
            detailTarget = DashboardDetailTarget.PHOTO
            true
          }
          Key.G -> {
            showPhotoGridWall = true
            true
          }
          Key.F -> {
            onToggleFavoritePhoto()
            true
          }
          Key.M -> {
            onToggleVideoMute()
            true
          }
          else -> false
        }
      }
  ) {
    val isFloatingLayout = state.config.layoutMode == DashboardLayoutMode.FLOATING || state.pureFrameMode
    AnimatedContent(
      targetState = if (state.nightClockMode) 2 else if (isFloatingLayout) 1 else 0,
      transitionSpec = {
        (fadeIn(tween(260)) + scaleIn(initialScale = 0.98f, animationSpec = tween(260))) togetherWith fadeOut(tween(200))
      },
      label = "pure_frame_transition"
    ) { mode ->
      when (mode) {
        2 -> NightStandbyScreen(
          state = state,
          onWakeUp = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onSetNightClockMode(false)
          }
        )
        1 -> {
          var floatingDockVisible by remember { mutableStateOf(false) }
          LaunchedEffect(floatingDockVisible) {
            if (floatingDockVisible) {
              delay(5000L)
              floatingDockVisible = false
            }
          }
          Box(modifier = Modifier.fillMaxSize()) {
            PhotoFramePanel(
              state = state,
              isFloatingCanvas = true,
              modifier = Modifier.fillMaxSize(),
              onDoubleTap = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onTogglePureFrame()
              },
              onFloatingCanvasTap = { floatingDockVisible = !floatingDockVisible },
              onNextPhoto = onNextPhoto,
              onPrevPhoto = onPrevPhoto,
              onStepPhoto = onStepPhoto,
              onClearPhotoFilter = { onSetPhotoFilter("") },
              onFilterByLocation = { loc -> onSetPhotoFilter("loc:$loc") },
              onPhotoLoadSuccess = onPhotoLoadSuccess,
              onPhotoLoadError = onPhotoLoadError,
              onTogglePause = onTogglePhotoPause,
              onToggleVideoMute = onToggleVideoMute,
              onToggleFavorite = onToggleFavoritePhoto,
              onShowPhotoInfo = { detailTarget = DashboardDetailTarget.PHOTO },
              onOpenPhotoWall = { showPhotoGridWall = true },
              onCycleTransition = onCyclePhotoTransition,
              onCycleFrameStyle = onCyclePhotoFrameStyle,
              onToggleBgm = onTogglePhotoBgm,
              onClearPinnedPhoto = onClearPinnedPhoto,
              onOpenPhotoSettings = { if (!state.config.guestLockEnabled) showSettingsTab = 2 },
              onTogglePlayMotion = onTogglePlayMotion
            )
            AnimatedVisibility(
              visible = !state.floatingHudHidden,
              enter = fadeIn(tween(220)),
              exit = fadeOut(tween(180))
            ) {
              FloatingOverlayLayer(
                state = state,
                callbacks = widgetCallbacks
              )
            }
            AnimatedVisibility(
              visible = floatingDockVisible,
              enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.94f, animationSpec = tween(180)),
              exit = fadeOut(tween(180)),
              modifier = Modifier.align(Alignment.Center)
            ) {
              FloatingCenterControlDock(
                state = state,
                onPrevPhoto = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onPrevPhoto()
                },
                onTogglePause = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onTogglePhotoPause()
                },
                onToggleVideoMute = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onToggleVideoMute()
                },
                onToggleFavorite = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onToggleFavoritePhoto()
                },
                onToggleFavFilter = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  val isFavOnly = state.config.photoFilterText == "★" || state.config.photoFilterText == "收藏"
                  onSetPhotoFilter(if (isFavOnly) "" else "★")
                },
                onNextPhoto = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onNextPhoto()
                },
                onShowPhotoInfo = {
                  floatingDockVisible = false
                  detailTarget = DashboardDetailTarget.PHOTO
                },
                onOpenPhotoWall = {
                  floatingDockVisible = false
                  showPhotoGridWall = true
                },
                onToggleBgm = onTogglePhotoBgm,
                onToggleHudHidden = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onToggleFloatingHudHidden()
                },
                onOpenLayoutSettings = {
                  floatingDockVisible = false
                  showSettingsTab = 4
                },
                onOpenFloorplanLights = {
                  floatingDockVisible = false
                  detailTarget = DashboardDetailTarget.FLOORPLAN_LIGHTS
                },
                onOpenAppliances = {
                  floatingDockVisible = false
                  selectedApplianceCategory = "climate"
                  detailTarget = DashboardDetailTarget.APPLIANCES
                },
                onStartCleanLock = {
                  floatingDockVisible = false
                  onStartCleanLock(15)
                },
                onOpenSettings = {
                  floatingDockVisible = false
                  if (state.config.guestLockEnabled) detailTarget = DashboardDetailTarget.BRIGHTNESS
                  else showSettingsTab = 0
                },
                onApplyPreset = { preset ->
                  floatingDockVisible = false
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onApplyLayoutPreset(preset)
                },
                onSwitchToStacked = {
                  floatingDockVisible = false
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  onTogglePureFrame()
                }
              )
            }
          }
        }
        else -> {
        Column(
          modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          val frameOnRight = state.config.stackedFramePosition == StackedFramePosition.RIGHT
          val committedSplit = state.config.frameSplitRatio.coerceIn(0.38f, 0.78f)
          val latestConfig by rememberUpdatedState(state.config)
          val latestFrameOnRight by rememberUpdatedState(frameOnRight)
          val latestCommittedSplit by rememberUpdatedState(committedSplit)
          var draggingSplit by remember { mutableStateOf(false) }
          var dragPreviewSplit by remember { mutableFloatStateOf(committedSplit) }
          BoxWithConstraints(
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth()
          ) {
            val totalWidthPx = with(LocalDensity.current) { maxWidth.toPx() }.coerceAtLeast(1f)
            val splitLeft = committedSplit
            val splitRight = (1f - splitLeft).coerceAtLeast(0.22f)
            val splitterHandle: @Composable () -> Unit = {
              Box(
                modifier = Modifier
                  .width(18.dp)
                  .fillMaxHeight()
                  .pointerInput(totalWidthPx, state.config.guestLockEnabled) {
                    if (state.config.guestLockEnabled) return@pointerInput
                    detectHorizontalDragGestures(
                      onDragStart = {
                        dragPreviewSplit = latestCommittedSplit
                        draggingSplit = true
                      },
                      onDragEnd = {
                        val saved = dragPreviewSplit.coerceIn(0.38f, 0.78f)
                        draggingSplit = false
                        onSaveConfig(latestConfig.copy(frameSplitRatio = saved))
                      },
                      onDragCancel = {
                        draggingSplit = false
                        dragPreviewSplit = latestCommittedSplit
                      },
                      onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val delta = (if (latestFrameOnRight) -dragAmount else dragAmount) / totalWidthPx
                        dragPreviewSplit = (dragPreviewSplit + delta).coerceIn(0.38f, 0.78f)
                      }
                    )
                  }
                  .pointerInput(state.config.guestLockEnabled) {
                    if (state.config.guestLockEnabled) return@pointerInput
                    detectTapGestures(
                      onDoubleTap = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        dragPreviewSplit = 0.57f
                        onSaveConfig(latestConfig.copy(frameSplitRatio = 0.57f))
                      }
                    )
                  },
                contentAlignment = Alignment.Center
              ) {
                Box(
                  modifier = Modifier
                    .width(if (draggingSplit) 4.dp else 3.dp)
                    .height(if (draggingSplit) 84.dp else 48.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(
                      if (draggingSplit) AccentBlue else Color.White.copy(alpha = 0.24f)
                    )
                )
              }
            }
            Row(
              modifier = Modifier.fillMaxSize(),
              horizontalArrangement = Arrangement.spacedBy(0.dp)
            ) {
              if (frameOnRight) {
                StackedWidgetColumn(
                  state = state,
                  callbacks = widgetCallbacks,
                  modifier = Modifier
                    .weight(splitRight)
                    .fillMaxHeight()
                )
                splitterHandle()
                PhotoFramePanel(
                  state = state,
                  isFloatingCanvas = false,
                  modifier = Modifier
                    .weight(splitLeft)
                    .fillMaxHeight(),
                  onDoubleTap = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onTogglePureFrame()
                  },
                  onFloatingCanvasTap = null,
                  onNextPhoto = onNextPhoto,
                  onPrevPhoto = onPrevPhoto,
                  onStepPhoto = onStepPhoto,
                  onClearPhotoFilter = { onSetPhotoFilter("") },
                  onFilterByLocation = { loc -> onSetPhotoFilter("loc:$loc") },
                  onPhotoLoadSuccess = onPhotoLoadSuccess,
                  onPhotoLoadError = onPhotoLoadError,
                  onTogglePause = onTogglePhotoPause,
                  onToggleVideoMute = onToggleVideoMute,
                  onToggleFavorite = onToggleFavoritePhoto,
                  onShowPhotoInfo = { detailTarget = DashboardDetailTarget.PHOTO },
                  onOpenPhotoWall = { showPhotoGridWall = true },
                  onCycleTransition = onCyclePhotoTransition,
                  onCycleFrameStyle = onCyclePhotoFrameStyle,
                  onToggleBgm = onTogglePhotoBgm,
                  onClearPinnedPhoto = onClearPinnedPhoto,
                  onOpenPhotoSettings = { if (!state.config.guestLockEnabled) showSettingsTab = 2 },
                  onTogglePlayMotion = onTogglePlayMotion
                )
              } else {
                PhotoFramePanel(
                  state = state,
                  isFloatingCanvas = false,
                  modifier = Modifier
                    .weight(splitLeft)
                    .fillMaxHeight(),
                  onDoubleTap = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onTogglePureFrame()
                  },
                  onFloatingCanvasTap = null,
                  onNextPhoto = onNextPhoto,
                  onPrevPhoto = onPrevPhoto,
                  onStepPhoto = onStepPhoto,
                  onClearPhotoFilter = { onSetPhotoFilter("") },
                  onFilterByLocation = { loc -> onSetPhotoFilter("loc:$loc") },
                  onPhotoLoadSuccess = onPhotoLoadSuccess,
                  onPhotoLoadError = onPhotoLoadError,
                  onTogglePause = onTogglePhotoPause,
                  onToggleVideoMute = onToggleVideoMute,
                  onToggleFavorite = onToggleFavoritePhoto,
                  onShowPhotoInfo = { detailTarget = DashboardDetailTarget.PHOTO },
                  onOpenPhotoWall = { showPhotoGridWall = true },
                  onCycleTransition = onCyclePhotoTransition,
                  onCycleFrameStyle = onCyclePhotoFrameStyle,
                  onToggleBgm = onTogglePhotoBgm,
                  onClearPinnedPhoto = onClearPinnedPhoto,
                  onOpenPhotoSettings = { if (!state.config.guestLockEnabled) showSettingsTab = 2 },
                  onTogglePlayMotion = onTogglePlayMotion
                )
                splitterHandle()
                StackedWidgetColumn(
                  state = state,
                  callbacks = widgetCallbacks,
                  modifier = Modifier
                    .weight(splitRight)
                    .fillMaxHeight()
                )
              }
            }
            if (draggingSplit) {
              val guideX = if (frameOnRight) {
                (1f - dragPreviewSplit) * totalWidthPx
              } else {
                dragPreviewSplit * totalWidthPx
              }
              val pct = (dragPreviewSplit * 100f).toInt()
              Box(
                modifier = Modifier
                  .width(3.dp)
                  .fillMaxHeight()
                  .graphicsLayer { translationX = guideX }
                  .background(AccentBlue)
              )
              Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color(0xE60F172A),
                border = BorderStroke(1.dp, AccentBlue.copy(alpha = 0.65f)),
                modifier = Modifier.align(Alignment.Center)
              ) {
                Text(
                  text = "相册 $pct% · 组件 ${100 - pct}%",
                  color = Color(0xFFE0F2FE),
                  fontSize = 13.sp,
                  fontWeight = FontWeight.SemiBold,
                  modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                )
              }
            }
          }

          BottomSmartControlBar(
            state = state,
            onRefresh = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onRefresh()
            },
            onEnterNightClock = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onSetNightClockMode(true)
            },
            onTogglePureFrame = {
              haptic.performHapticFeedback(HapticFeedbackType.LongPress)
              onTogglePureFrame()
            },
            onWebConfigClick = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              if (state.configServerUrl == null) onToggleWebConfig()
              detailTarget = DashboardDetailTarget.WEB_CONFIG
            },
            onOpenSettings = {
              if (state.config.guestLockEnabled) detailTarget = DashboardDetailTarget.BRIGHTNESS
              else showSettingsTab = 0
            },
            onStartCleanLock = { onStartCleanLock(15) },
            onUnlockGuestLock = { onToggleGuestLock(false) },
            onHaosChipClick = {
              if (state.haosState is SourceState.Unconfigured) {
                if (!state.config.guestLockEnabled) showSettingsTab = 3
              } else {
                detailTarget = DashboardDetailTarget.HAOS
              }
            },
            onOpenFloorplanLights = {
              detailTarget = DashboardDetailTarget.FLOORPLAN_LIGHTS
            },
            onOpenEnergy = {
              detailTarget = DashboardDetailTarget.ENERGY
            },
            onOpenAppliances = { cat ->
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              selectedApplianceCategory = cat
              detailTarget = DashboardDetailTarget.APPLIANCES
            },
            onToggleHaosEntity = { id ->
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onToggleHaosEntity(id)
            }
          )
        }
        }
      }
    }

    SnackbarHost(
      hostState = snackbarHostState,
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .padding(bottom = 66.dp)
    )

    showSettingsTab?.let { tabIdx ->
      SettingsDialog(
        config = state.config,
        initialTab = tabIdx,
        configServerUrl = state.configServerUrl,
        haosOverview = (state.haosState as? SourceState.Online)?.data,
        launcherModeEnabled = state.launcherModeEnabled,
        diagnostics = state.diagnostics,
        isRunningDiagnostics = state.isRunningDiagnostics,
        onRunDiagnostics = onRunDiagnostics,
        onToggleWebConfig = onToggleWebConfig,
        onToggleLauncherMode = onToggleLauncherMode,
        onRescanPhotos = onRescanPhotos,
        onFetchServerProfiles = onFetchServerProfiles,
        onSyncFromServer = onSyncFromServer,
        onUploadToServer = onUploadToServer,
        onSave = {
          onSaveConfig(it)
          showSettingsTab = null
        },
        onDismiss = { showSettingsTab = null }
      )
    }

    when (detailTarget) {
      DashboardDetailTarget.CALENDAR -> CalendarMonthDialog(
        events = state.agendaEvents,
        timerRunning = state.timerRunning,
        timerRemainingSec = state.timerRemainingSec,
        timerLabel = state.timerLabel,
        onStartQuickTimer = onStartQuickTimer,
        onCancelQuickTimer = onCancelQuickTimer,
        onAddEvent = onAddCustomEvent,
        onEditEvent = onEditCustomEvent,
        onDeleteEvent = onDeleteCustomEvent,
        onDismiss = { detailTarget = null }
      )
      DashboardDetailTarget.PC -> PcDetailModal(
        state = state.pcState,
        pcHost = state.config.pcHost,
        pcPort = state.config.pcPort,
        pcMacAddress = state.config.pcMacAddress,
        onSendCommand = { cmd, valInt ->
          haptic.performHapticFeedback(HapticFeedbackType.LongPress)
          onSendPcCommand(cmd, valInt)
        },
        onSendWol = onSendWol,
        onEditConfig = {
          detailTarget = null
          if (!state.config.guestLockEnabled) showSettingsTab = 0
        },
        onDismiss = { detailTarget = null }
      )
      DashboardDetailTarget.PVE -> PveDetailModal(
        state = state.pveState,
        config = state.config,
        history = state.pveCpuHistory,
        onRetry = onRefresh,
        onEditConfig = {
          detailTarget = null
          if (!state.config.guestLockEnabled) showSettingsTab = 1
        },
        onDismiss = { detailTarget = null }
      )
      DashboardDetailTarget.OMV -> OmvDetailModal(
        state = state.omvState,
        config = state.config,
        history = state.omvCpuHistory,
        initialSection = selectedOmvSection,
        onRetry = onRefresh,
        onEditConfig = {
          detailTarget = null
          if (!state.config.guestLockEnabled) showSettingsTab = 0
        },
        onDismiss = { detailTarget = null }
      )
      DashboardDetailTarget.HAOS -> HaosDetailModal(
        state = state.haosState,
        haosBaseUrl = state.config.haosBaseUrl,
        haosToken = state.config.haosToken,
        pinnedIds = state.config.haosEntityIds.split(',', '，', ';').map { it.trim() }.filter { it.isNotEmpty() }.toSet(),
        battery = state.battery,
        onToggleEntity = { id ->
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onToggleHaosEntity(id)
        },
        onSetLightBrightness = onSetHaosLightBrightness,
        onSetClimateTemp = onSetHaosClimateTemp,
        onSetClimateMode = onSetHaosClimateMode,
        onSetFanPercentage = onSetHaosFanPercentage,
        onBroadcastXiaoAi = onBroadcastXiaoAi,
        onTurnOffEntities = onTurnOffHaosEntities,
        hasFloorplan = state.config.haosFloorplanYaml.isNotBlank(),
        onOpenFloorplan = { detailTarget = DashboardDetailTarget.FLOORPLAN_LIGHTS },
        onOpenEnergy = { detailTarget = DashboardDetailTarget.ENERGY },
        onOpenAppliances = { cat ->
          selectedApplianceCategory = cat
          detailTarget = DashboardDetailTarget.APPLIANCES
        },
        onTogglePin = onTogglePinHaosEntity,
        onEditConfig = {
          detailTarget = null
          if (!state.config.guestLockEnabled) showSettingsTab = 3
        },
        onDismiss = { detailTarget = null }
      )
      DashboardDetailTarget.FLOORPLAN_LIGHTS -> FloorplanLightsModal(
        floorplanYaml = state.config.haosFloorplanYaml,
        haosState = state.haosState,
        onToggleEntity = { id ->
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onToggleHaosEntity(id)
        },
        onTurnOffEntities = onTurnOffHaosEntities,
        onEditConfig = {
          detailTarget = null
          if (!state.config.guestLockEnabled) showSettingsTab = 3
        },
        onDismiss = { detailTarget = null }
      )
      DashboardDetailTarget.WEATHER -> WeatherDetailModal(
        detail = (state.haosState as? SourceState.Online)?.data?.weatherDetail,
        weatherWarnings = (state.haosState as? SourceState.Online)?.data?.weatherWarnings.orEmpty(),
        onRefreshForecast = onRefreshWeatherForecasts,
        onEditConfig = {
          detailTarget = null
          if (!state.config.guestLockEnabled) showSettingsTab = 3
        },
        onDismiss = { detailTarget = null }
      )
      DashboardDetailTarget.TEMP_HISTORY -> TempHistoryModal(
        history = state.tempHistory,
        isLoading = state.isLoadingTempHistory,
        haosData = (state.haosState as? SourceState.Online)?.data,
        onLoadRange = onLoadTempHistory,
        onEditConfig = {
          detailTarget = null
          if (!state.config.guestLockEnabled) showSettingsTab = 3
        },
        onDismiss = { detailTarget = null }
      )
      DashboardDetailTarget.ENERGY -> {
        val energyHaos = (state.haosState as? SourceState.Online)?.data
          ?: (state.haosState as? SourceState.Offline)?.lastData
        EnergyDetailModal(
          energy = energyHaos?.energySummary,
          allControllable = energyHaos?.allControllable.orEmpty(),
          powerTopologyJson = state.config.powerTopologyJson,
          onUpdatePowerTopology = onUpdatePowerTopology,
          onToggleEntity = onToggleHaosEntity,
          onEditConfig = {
            detailTarget = null
            if (!state.config.guestLockEnabled) showSettingsTab = 3
          },
          onDismiss = { detailTarget = null }
        )
      }
      DashboardDetailTarget.APPLIANCES -> AppliancesDetailModal(
        initialCategory = selectedApplianceCategory,
        haosData = (state.haosState as? SourceState.Online)?.data,
        rules = state.applianceRules,
        haosAssistReply = state.haosAssistReply,
        isLoadingAssist = state.isLoadingAssist,
        haosLogbook = state.haosLogbook,
        isLoadingLogbook = state.isLoadingLogbook,
        onToggleEntity = onToggleHaosEntity,
        onSetEntitySwitch = onSetHaosEntitySwitch,
        onSetNumberDoubleValue = onSetHaosNumberDoubleValue,
        onSetSelectOption = onSetHaosSelectOption,
        onSetFanPercentage = onSetHaosFanPercentage,
        onSetWaterHeaterTemp = onSetHaosWaterHeaterTemp,
        onSetWaterHeaterMode = onSetHaosWaterHeaterMode,
        onCallDomainService = onCallHaosDomainService,
        onSetMediaVolume = onSetHaosMediaVolume,
        onSendMediaCommand = onSendHaosMediaCommand,
        onSendNotify = onSendHaosNotify,
        onTriggerSceneOrAutomation = onTriggerHaosSceneOrAutomation,
        onAskAssist = onAskHaosAssist,
        onLoadLogbook = onLoadHaosLogbook,
        onSyncHaosSchema = onSyncHaosSchemaNow,
        onTeachDeviceCategory = onTeachHaosDeviceCategory,
        onTeachRoleBinding = onTeachHaosRoleBinding,
        onPressButton = onPressHaosButton,
        onBroadcastXiaoAi = onBroadcastXiaoAi,
        onExecuteXiaoAiDirective = onExecuteXiaoAiDirective,
        onAddRule = onAddApplianceRule,
        onUpdateRule = onUpdateApplianceRule,
        onToggleRule = onToggleApplianceRule,
        onDeleteRule = onDeleteApplianceRule,
        onSetClimateTemp = onSetHaosClimateTemp,
        onSetClimateMode = onSetHaosClimateMode,
        onTurnOffEntities = onTurnOffHaosEntities,
        haosBaseUrl = state.config.haosBaseUrl,
        haosToken = state.config.haosToken,
        onDismiss = { detailTarget = null }
      )
      DashboardDetailTarget.PHOTO -> PhotoDetailModal(
        state = state,
        guestLocked = state.config.guestLockEnabled,
        onRescan = onRescanPhotos,
        onLoadNextBatch = onLoadNextPhotoBatch,
        onToggleFavorite = onToggleFavoritePhoto,
        onSetFilter = onSetPhotoFilter,
        onLoadCities = onLoadCities,
        onToggleAutoCollage = onToggleAutoCollage,
        onTogglePlayMotion = onTogglePlayMotion,
        onCycleTransition = onCyclePhotoTransition,
        onCycleFrameStyle = onCyclePhotoFrameStyle,
        onToggleBgm = onTogglePhotoBgm,
        onSaveCaption = onSavePhotoCaption,
        onPinToFrames = onPinPhotoToFrames,
        onOpenPhotoWall = {
          detailTarget = null
          showPhotoGridWall = true
        },
        onHideCurrent = onHideCurrentPhoto,
        onClearHidden = onClearHiddenPhotos,
        onEditConfig = {
          detailTarget = null
          if (!state.config.guestLockEnabled) showSettingsTab = 2
        },
        onDismiss = { detailTarget = null }
      )
      DashboardDetailTarget.BRIGHTNESS -> BrightnessControlModal(
        state = state,
        onSetManualBrightness = onSetManualBrightness,
        onEnterNightClock = {
          detailTarget = null
          onSetNightClockMode(true)
        },
        onStartCleanLock = {
          detailTarget = null
          onStartCleanLock(15)
        },
        onToggleGuestLock = onToggleGuestLock,
        onUpdateUiScale = onUpdateUiScale,
        onEditPowerSettings = {
          detailTarget = null
          if (!state.config.guestLockEnabled) showSettingsTab = 3
        },
        onDismiss = { detailTarget = null }
      )
      DashboardDetailTarget.WEB_CONFIG -> WebConfigModal(
        serverUrl = state.configServerUrl,
        onStop = {
          if (state.configServerUrl != null) onToggleWebConfig()
          detailTarget = null
        },
        onDismiss = { detailTarget = null }
      )
      null -> Unit
    }

    if (state.cleanLockSecondsLeft > 0) {
      CleanLockOverlay(
        secondsLeft = state.cleanLockSecondsLeft,
        onUnlock = onUnlockCleanLock
      )
    }

    // Proactive home event alerts & family sticky notes stacked cleanly at top-center
    val visibleNotes = remember(state.familyNotes, state.dismissedNoteIds) {
      state.familyNotes.filter { it.id !in state.dismissedNoteIds }
    }
    if (!state.nightClockMode && (state.activeHomeAlert != null || visibleNotes.isNotEmpty())) {
      Column(
        modifier = Modifier
          .align(Alignment.TopCenter)
          .padding(top = 12.dp, start = 18.dp, end = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        state.activeHomeAlert?.let { alert ->
          val bgCol = when (alert.severity) {
            "urgent" -> Color(0xEE7F1D1D)
            "warn" -> Color(0xEE78350F)
            else -> Color(0xEE0F2942)
          }
          val borderCol = when (alert.severity) {
            "urgent" -> AccentRed
            "warn" -> AccentAmber
            else -> AccentBlue
          }
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = bgCol,
            border = BorderStroke(1.2.dp, borderCol)
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              Column {
                Text(alert.title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                if (alert.detail.isNotBlank()) {
                  Text(alert.detail, color = Color(0xFFE2E8F0), fontSize = 11.sp)
                }
              }
              TextButton(onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onDismissHomeAlert()
              }) {
                Text("知道了", color = borderCol, fontWeight = FontWeight.SemiBold)
              }
            }
          }
        }

        visibleNotes.take(2).forEach { note ->
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xD9451A03),
            border = BorderStroke(0.9.dp, AccentAmber.copy(alpha = 0.7f)),
            modifier = Modifier.widthIn(max = 520.dp)
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Text(
                text = "📌 ${note.text} (${note.author.ifBlank { "家人" }})",
                color = Color(0xFFFEF3C7),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
              )
              Text(
                text = "✕",
                color = AccentAmber,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                  .clip(RoundedCornerShape(6.dp))
                  .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onDismissFamilyNote(note.id)
                  }
                  .padding(horizontal = 6.dp, vertical = 2.dp)
              )
            }
          }
        }
      }
    }

    // Doorbell / Entryway trigger 30s live camera snapshot popup
    state.doorbellCameraName?.let { doorName ->
      val cams = (state.haosState as? SourceState.Online)?.data?.cameras.orEmpty()
      val targetCam = cams.firstOrNull { cam -> cam.friendlyName == doorName } ?: cams.firstOrNull()
      if (targetCam != null) {
        val ctx = LocalContext.current
        var camTick by remember(targetCam.entityId) { mutableStateOf(System.currentTimeMillis()) }
        LaunchedEffect(targetCam.entityId) {
          while (true) {
            delay(2_500L)
            camTick = System.currentTimeMillis()
          }
        }
        val cleanBase = remember(state.config.haosBaseUrl) {
          val t = state.config.haosBaseUrl.trim().trimEnd('/')
          if (t.startsWith("http://", true) || t.startsWith("https://", true)) t else "http://$t"
        }
        Dialog(
          onDismissRequest = onDismissDoorbellCamera,
          properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
          DenseModalScope {
            Surface(
              shape = RoundedCornerShape(18.dp),
              color = Color(0xFF0B1120),
              border = BorderStroke(1.2.dp, AccentAmber),
              modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = rememberViewportMaxHeightDp(0.88f))
            ) {
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(14.dp)
                  .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
              ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  Icon(Icons.Outlined.Videocam, contentDescription = null, tint = AccentAmber)
                  Text("门口/玄关来人监测 · ${targetCam.friendlyName}", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = onDismissDoorbellCamera) { Text("关闭") }
              }
              AsyncImage(
                model = ImageRequest.Builder(ctx)
                  .data("$cleanBase/api/camera_proxy/${targetCam.entityId}?_ts=$camTick")
                  .apply { if (state.config.haosToken.isNotBlank()) addHeader("Authorization", "Bearer ${state.config.haosToken}") }
                  .build(),
                contentDescription = targetCam.friendlyName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(280.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .background(Color.Black)
              )
              Text("画面自动刷新中（30 秒后自动收起）", fontSize = 11.sp, color = TextMuted)
            }
            }
          }
        }
      }
    }
  }
  if (showPhotoGridWall) {
    PhotoGridWallDialog(
      state = state,
      onLoadStoriesAndTimeline = onLoadStoriesAndTimeline,
      onJumpToPhoto = { item ->
        onJumpToPhoto(item)
        showPhotoGridWall = false
      },
      onSelectFilter = { expr ->
        onSetPhotoFilter(expr)
        showPhotoGridWall = false
      },
      onToggleFavorite = onToggleFavoritePhoto,
      onUnflagNonScenic = onUnflagNonScenic,
      onClearHidden = onClearHiddenPhotos,
      onDismiss = { showPhotoGridWall = false }
    )
  }
  }
}

@Composable
private fun NightStandbyScreen(
  state: DashboardUiState,
  onWakeUp: () -> Unit
) {
  val haos = (state.haosState as? SourceState.Online)?.data
  var shiftStep by remember { mutableIntStateOf(0) }
  LaunchedEffect(Unit) {
    while (true) {
      delay(60_000L)
      shiftStep = (shiftStep + 1) % 8
    }
  }
  val shiftOffsets = listOf(
    0 to 0, 12 to -6, 18 to 4, 8 to 10,
    -8 to 8, -18 to 0, -12 to -8, 4 to -10
  )
  val (ox, oy) = shiftOffsets[shiftStep]

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color(0xFF030508))
      .clickable(onClick = onWakeUp),
    contentAlignment = Alignment.Center
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.offset(x = ox.dp, y = oy.dp)
    ) {
      Text(
        text = state.clock.timeText,
        color = Color(0xFF64748B),
        fontSize = 112.sp,
        fontWeight = FontWeight.Light,
        letterSpacing = 4.sp
      )
      Text(
        text = listOfNotNull(
          "${state.clock.dateText} ${state.clock.weekdayText}",
          state.clock.lunarText.ifBlank { null },
          state.clock.festivalOrTerm
        ).joinToString(" · "),
        color = Color(0xFF475569),
        fontSize = 18.sp
      )
      val env = listOfNotNull(
        haos?.indoorTempC?.let { "室内 $it" },
        haos?.indoorHumidityPct,
        haos?.outdoorTempC?.let { "室外 $it" },
        if (state.battery.levelPercent >= 0) "电量 ${state.battery.levelPercent}%" else null
      ).joinToString("  ·  ")
      if (env.isNotEmpty()) {
        Text(text = env, color = Color(0xFF334155), fontSize = 14.sp)
      }
      haos?.weatherSummary?.let { w ->
        Text(text = w, color = Color(0xFF334155), fontSize = 13.sp)
      }
      state.agendaEvents.firstOrNull()?.let { nextEv ->
        val dayStr = when (nextEv.daysRemaining) {
          0L -> "今天 ${nextEv.timeLabel}"
          1L -> "明天"
          else -> "${nextEv.daysRemaining}天后"
        }
        Text("近期：${nextEv.title} · $dayStr", color = Color(0xFF334155), fontSize = 13.sp)
      }
      if (haos != null && haos.securityAlerts.isNotEmpty()) {
        Text(
          text = "⚠ ${haos.securityAlerts.joinToString(" · ")}",
          color = AccentAmber.copy(alpha = 0.72f),
          fontSize = 13.sp
        )
      }
      Spacer(Modifier.height(14.dp))
      Text("轻触屏幕任意位置退出夜间待机", color = Color(0xFF1E293B), fontSize = 12.sp)
    }
  }
}

private fun extractAmbientColorFromDrawable(drawable: android.graphics.drawable.Drawable): Color? {
  return runCatching {
    val bmp = drawable.toBitmap(20, 14)
    var rSum = 0f
    var gSum = 0f
    var bSum = 0f
    var cnt = 0
    val hsv = FloatArray(3)
    for (y in 0 until bmp.height) {
      for (x in 0 until bmp.width) {
        val px = bmp.getPixel(x, y)
        android.graphics.Color.colorToHSV(px, hsv)
        if (hsv[1] > 0.25f && hsv[2] in 0.22f..0.92f) {
          rSum += android.graphics.Color.red(px)
          gSum += android.graphics.Color.green(px)
          bSum += android.graphics.Color.blue(px)
          cnt++
        }
      }
    }
    if (cnt <= 0) return@runCatching null
    Color((rSum / cnt).toInt().coerceIn(40, 245), (gSum / cnt).toInt().coerceIn(40, 245), (bSum / cnt).toInt().coerceIn(40, 245))
  }.getOrNull()
}

private fun formatActivePhotoFilterLabel(raw: String): String {
  val norm = raw.trim()
  return when {
    norm == "★" || norm == "⭐" || norm == "收藏" || norm.equals("fav", ignoreCase = true) -> "★ 收藏"
    PhotoSourceClient.isOnThisDayFilter(norm) -> "🕰 那年今日"
    norm.equals("type:video", ignoreCase = true) || norm == "仅视频" -> "🎬 仅视频"
    norm.startsWith("loc:", ignoreCase = true) -> "📍 ${norm.drop(4)}"
    else -> "🔍 $norm"
  }
}

@Composable
private fun PhotoFramePanel(
  state: DashboardUiState,
  isFloatingCanvas: Boolean,
  modifier: Modifier = Modifier,
  onTogglePlayMotion: () -> Unit = {},
  onDoubleTap: () -> Unit,
  onFloatingCanvasTap: (() -> Unit)? = null,
  onNextPhoto: () -> Unit,
  onPrevPhoto: () -> Unit,
  onStepPhoto: (Int) -> Unit = { delta -> if (delta >= 0) onNextPhoto() else onPrevPhoto() },
  onClearPhotoFilter: () -> Unit = {},
  onFilterByLocation: (String) -> Unit = {},
  onPhotoLoadSuccess: () -> Unit,
  onPhotoLoadError: () -> Unit,
  onTogglePause: () -> Unit,
  onToggleVideoMute: () -> Unit,
  onToggleFavorite: () -> Unit,
  onShowPhotoInfo: () -> Unit,
  onOpenPhotoWall: () -> Unit = {},
  onCycleTransition: () -> Unit = {},
  onCycleFrameStyle: () -> Unit = {},
  onToggleBgm: () -> Unit = {},
  onClearPinnedPhoto: () -> Unit = {},
  onOpenPhotoSettings: () -> Unit
) {
  var dragDelta by remember { mutableFloatStateOf(0f) }
  var isDragging by remember { mutableStateOf(false) }
  var crossedThreshold by remember { mutableStateOf(false) }
  var showControls by remember { mutableStateOf(false) }
  var rawAmbientTint by remember { mutableStateOf(AccentBlue) }
  val animatedAmbientTint by animateColorAsState(
    targetValue = if (state.config.photoAmbientPalette) rawAmbientTint else AccentBlue,
    animationSpec = tween(900),
    label = "photo_ambient_tint"
  )
  val haptic = LocalHapticFeedback.current
  val frameInteraction = remember { MutableInteractionSource() }
  val isFrameHovered by frameInteraction.collectIsHoveredAsState()
  val isFrameFocused by frameInteraction.collectIsFocusedAsState()
  var lastWheelStepMs by remember { mutableLongStateOf(0L) }

  val current = state.currentPhoto
  val isCurrentFav = current != null && (current.isFavorite || current.url in state.favoritePhotoUrls)
  val knownPortraitMap = remember { mutableStateMapOf<String, Boolean>() }
  val items = state.photoLibrary.items
  val nextItem = if (items.size > 1) items[(state.photoIndex + 1) % items.size] else null
  val thirdItem = if (items.size > 2) items[(state.photoIndex + 2) % items.size] else null
  val curPortrait = current != null && (current.isPortrait || knownPortraitMap[current.url] == true)
  val nextPortrait = nextItem != null && (nextItem.isPortrait || knownPortraitMap[nextItem.url] == true)
  val thirdPortrait = thirdItem != null && (thirdItem.isPortrait || knownPortraitMap[thirdItem.url] == true)
  val isDualCollage = state.config.photoAutoCollage &&
    current != null && current.mediaType == MediaType.IMAGE &&
    nextItem != null && nextItem.mediaType == MediaType.IMAGE &&
    curPortrait && nextPortrait
  val isTripleCollage = isDualCollage &&
    thirdItem != null && thirdItem.mediaType == MediaType.IMAGE && thirdPortrait &&
    current.capturedAt.length >= 10 && thirdItem.capturedAt.startsWith(current.capturedAt.take(10))
  val collageCount = if (isTripleCollage) 3 else if (isDualCollage) 2 else 1
  val navStep = if (collageCount > 1 && items.size > collageCount) collageCount else 1
  val latestNavStep by rememberUpdatedState(navStep)
  val latestOnStepPhoto by rememberUpdatedState(onStepPhoto)
  val latestOnTogglePause by rememberUpdatedState(onTogglePause)
  val latestOnFloatingCanvasTap by rememberUpdatedState(onFloatingCanvasTap)
  val latestOnDoubleTap by rememberUpdatedState(onDoubleTap)
  val latestOnShowPhotoInfo by rememberUpdatedState(onShowPhotoInfo)
  val latestPlayMotionActive = state.config.photoPlayMotion && current != null && current.motionUrl.isNotBlank() && current.mediaType == MediaType.IMAGE

  val animatedDragX by animateFloatAsState(
    targetValue = if (isDragging) (dragDelta * 0.22f).coerceIn(-65f, 65f) else 0f,
    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
    label = "photo_drag_offset"
  )

  val infinite = rememberInfiniteTransition(label = "ken_burns")
  val kenBurnsProgress by infinite.animateFloat(
    initialValue = 0f,
    targetValue = if (state.isPhotoEffectivelyPaused || latestPlayMotionActive) 0f else 1f,
    animationSpec = infiniteRepeatable(animation = tween(14000, easing = LinearEasing), repeatMode = RepeatMode.Reverse),
    label = "ambient_zoom"
  )
  val useMotionEffect = current?.mediaType != MediaType.VIDEO && !isDualCollage && !latestPlayMotionActive
  val targetScale = when {
    !useMotionEffect -> 1f
    state.config.photoTransitionStyle == PhotoTransitionStyle.KEN_BURNS_PAN -> 1f + kenBurnsProgress * 0.055f
    state.config.photoTransitionStyle == PhotoTransitionStyle.ZOOM_DISSOLVE -> 1f + kenBurnsProgress * 0.045f
    else -> 1f + kenBurnsProgress * 0.025f
  }
  val panOffsetX = if (useMotionEffect && state.config.photoTransitionStyle == PhotoTransitionStyle.KEN_BURNS_PAN && current != null) {
    ((0.5f - current.focusX) * 46f) * kenBurnsProgress
  } else 0f
  val panOffsetY = if (useMotionEffect && state.config.photoTransitionStyle == PhotoTransitionStyle.KEN_BURNS_PAN && current != null) {
    ((0.45f - current.focusY) * 32f) * kenBurnsProgress
  } else 0f

  LaunchedEffect(showControls, isFrameHovered, state.photoIndex, state.photoPaused, state.autoPausedByUnoccupied, state.config.photoVideoMuted, isCurrentFav) {
    if (showControls && !isFrameHovered) {
      delay(5500L)
      showControls = false
    }
  }

  Surface(
    modifier = modifier
      .hoverable(frameInteraction)
      .focusable(interactionSource = frameInteraction)
      .onKeyEvent { ev ->
        if (ev.type != KeyEventType.KeyDown) return@onKeyEvent false
        when (ev.key) {
          Key.DirectionLeft -> {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            latestOnStepPhoto(-latestNavStep)
            true
          }
          Key.DirectionRight -> {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            latestOnStepPhoto(latestNavStep)
            true
          }
          Key.DirectionCenter, Key.Enter, Key.Spacebar -> {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            val canvasTap = latestOnFloatingCanvasTap
            if (canvasTap != null) canvasTap()
            else if (!showControls) showControls = true
            else latestOnTogglePause()
            true
          }
          else -> false
        }
      }
      .pointerInput(Unit) {
        awaitPointerEventScope {
          while (true) {
            val event = awaitPointerEvent()
            if (event.type == PointerEventType.Scroll) {
              val ch = event.changes.firstOrNull() ?: continue
              val delta = ch.scrollDelta.y + ch.scrollDelta.x
              val now = System.currentTimeMillis()
              if (delta != 0f && now - lastWheelStepMs >= 220L) {
                lastWheelStepMs = now
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                latestOnStepPhoto(if (delta > 0f) latestNavStep else -latestNavStep)
                ch.consume()
              }
            }
          }
        }
      }
      .pointerInput(Unit) {
        detectTapGestures(
          onTap = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            val canvasTap = latestOnFloatingCanvasTap
            if (canvasTap != null) canvasTap()
            else showControls = !showControls
          },
          onDoubleTap = { latestOnDoubleTap() },
          onLongPress = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            latestOnShowPhotoInfo()
          }
        )
      }
      .pointerInput(Unit) {
        detectHorizontalDragGestures(
          onDragStart = {
            dragDelta = 0f
            isDragging = true
            crossedThreshold = false
          },
          onHorizontalDrag = { _, dragAmount ->
            dragDelta += dragAmount
            if (!crossedThreshold && abs(dragDelta) >= 75f) {
              crossedThreshold = true
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
          },
          onDragCancel = {
            isDragging = false
            dragDelta = 0f
          },
          onDragEnd = {
            isDragging = false
            if (dragDelta < -75f) latestOnStepPhoto(latestNavStep)
            else if (dragDelta > 75f) latestOnStepPhoto(-latestNavStep)
            dragDelta = 0f
          }
        )
      },
    shape = if (isFloatingCanvas) RoundedCornerShape(0.dp) else RoundedCornerShape(18.dp),
    color = when (state.config.photoFrameStyle) {
      PhotoFrameStyle.GALLERY_MATTE -> Color(0xFFF3EFE6)
      PhotoFrameStyle.FILM_DARK -> Color(0xFF080A0F)
      PhotoFrameStyle.AMBIENT_BLUR -> Color(0xFF0F172A)
    },
    border = if (isFloatingCanvas) {
      if (isFrameFocused) BorderStroke(2.dp, AccentBlue) else null
    } else BorderStroke(
      if (isFrameFocused) 2.2.dp else 1.dp,
      when {
        isFrameFocused -> AccentBlue
        showControls || isFrameHovered -> AccentBlue.copy(alpha = 0.7f)
        state.config.photoAmbientPalette -> animatedAmbientTint.copy(alpha = 0.55f)
        else -> CardBorder
      }
    )
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      var videoProgress by remember(current?.url) { mutableStateOf(0L to 0L) }
      var seekNonce by remember(current?.url) { mutableIntStateOf(0) }
      var seekTargetMs by remember(current?.url) { mutableLongStateOf(0L) }
      var isScrubbingVideo by remember(current?.url) { mutableStateOf(false) }
      var scrubPosMs by remember(current?.url) { mutableLongStateOf(0L) }
      val preloadCtx = LocalContext.current
      LaunchedEffect(state.photoIndex, state.photoLibrary.items, state.config.photoScaleMode) {
        if (items.size > 1) {
          val loader = Coil.imageLoader(preloadCtx)
          val targetScale = if (state.config.photoScaleMode == PhotoScaleMode.CROP) Scale.FILL else Scale.FIT
          listOf(1, 2, 3, items.size - 1).distinct().forEach { offset ->
            val preloadItem = items[(state.photoIndex + offset) % items.size]
            val prefW = if (state.config.photoUseTranscodedVideos) 1280 else 2048
            val rawPreloadUrl = if (preloadItem.mediaType == MediaType.VIDEO) preloadItem.thumbUrl else preloadItem.url
            val sizedPreloadUrl = if (rawPreloadUrl.contains("/thumb/")) {
              rawPreloadUrl + (if (rawPreloadUrl.contains("?")) "&" else "?") + "w=$prefW"
            } else rawPreloadUrl
            if (sizedPreloadUrl.isNotBlank()) {
              val req = ImageRequest.Builder(preloadCtx)
                .data(sizedPreloadUrl)
                .diskCacheKey(sizedPreloadUrl)
                .apply { preloadItem.headers.forEach { (k, v) -> addHeader(k, v) } }
                .size(if (state.config.photoUseTranscodedVideos) 1280 else 1920, if (state.config.photoUseTranscodedVideos) 800 else 1200)
                .scale(targetScale)
                .listener(onSuccess = { _, result ->
                  if (preloadItem.mediaType == MediaType.IMAGE) {
                    val dw = result.drawable.intrinsicWidth
                    val dh = result.drawable.intrinsicHeight
                    if (dw > 0 && dh > 0) knownPortraitMap[preloadItem.url] = dh > dw
                  }
                })
                .build()
              loader.enqueue(req)
            }
          }
        }
      }
      if (current != null) {
        val frameMattePad = when (state.config.photoFrameStyle) {
          PhotoFrameStyle.GALLERY_MATTE -> if (isFloatingCanvas) 26.dp else 18.dp
          PhotoFrameStyle.FILM_DARK -> if (isFloatingCanvas) 16.dp else 10.dp
          PhotoFrameStyle.AMBIENT_BLUR -> 0.dp
        }
        AnimatedContent(
          targetState = current,
          contentKey = { it.url },
          transitionSpec = {
            when (state.config.photoTransitionStyle) {
              PhotoTransitionStyle.ZOOM_DISSOLVE ->
                (fadeIn(tween(520)) + scaleIn(initialScale = 1.06f, animationSpec = tween(540))) togetherWith
                  (fadeOut(tween(400)) + scaleOut(targetScale = 0.96f, animationSpec = tween(400)))
              PhotoTransitionStyle.SLIDE_PUSH ->
                (slideInHorizontally(tween(480)) { it / 3 } + fadeIn(tween(420))) togetherWith
                  (slideOutHorizontally(tween(420)) { -it / 3 } + fadeOut(tween(360)))
              PhotoTransitionStyle.CROSSFADE ->
                fadeIn(tween(550)) togetherWith fadeOut(tween(420))
              PhotoTransitionStyle.KEN_BURNS_PAN ->
                fadeIn(tween(650)) togetherWith fadeOut(tween(450))
            }
          },
          modifier = Modifier
            .fillMaxSize()
            .padding(
              start = frameMattePad,
              end = frameMattePad,
              top = frameMattePad,
              bottom = if (state.config.photoFrameStyle == PhotoFrameStyle.GALLERY_MATTE) 48.dp else frameMattePad
            )
            .clip(if (state.config.photoFrameStyle == PhotoFrameStyle.AMBIENT_BLUR) RoundedCornerShape(0.dp) else RoundedCornerShape(6.dp)),
          label = "photo_crossfade"
        ) { photo ->
          Box(
            modifier = Modifier
              .fillMaxSize()
              .graphicsLayer {
                if (photo.url == current.url) {
                  translationX = animatedDragX + panOffsetX
                  translationY = panOffsetY
                  scaleX = targetScale
                  scaleY = targetScale
                }
              }
          ) {
            if (photo.mediaType == MediaType.VIDEO) {
              val useTx = state.config.photoUseTranscodedVideos && photo.transcodeUrl.isNotBlank() && !failedTranscodeUrls.contains(photo.transcodeUrl)
              val txUrl = if (useTx) {
                val txH = state.config.photoTranscodeMaxHeight.coerceIn(480, 1080)
                val txT = state.config.photoVideoMaxSec.coerceIn(0, 300)
                photo.transcodeUrl
                  .replace(Regex("([?&])h=\\d+"), "$1h=$txH")
                  .replace(Regex("([?&])t=\\d+"), "$1t=$txT")
              } else ""
              val sizedPoster = if (photo.thumbUrl.contains("/thumb/")) {
                val pw = if (state.config.photoUseTranscodedVideos) 1280 else 2048
                photo.thumbUrl + (if (photo.thumbUrl.contains("?")) "&" else "?") + "w=$pw"
              } else photo.thumbUrl
              VideoMediaPlayer(
                url = if (useTx) txUrl else photo.url,
                fallbackUrl = if (useTx) photo.url else "",
                posterUrl = sizedPoster,
                headers = photo.headers,
                scaleMode = state.config.photoScaleMode,
                paused = state.isPhotoEffectivelyPaused || photo.url != current.url,
                muted = state.config.photoVideoMuted || photo.url != current.url,
                loop = items.size <= 1,
                seekRequest = if (seekNonce > 0 && photo.url == current.url) seekNonce to seekTargetMs else null,
                onPrepared = { if (photo.url == current.url) onPhotoLoadSuccess() },
                onProgress = { pos, dur ->
                  if (photo.url == current.url) {
                    if (!isScrubbingVideo) {
                      videoProgress = pos to dur
                    } else if (dur > 0L) {
                      videoProgress = videoProgress.first to dur
                    }
                  }
                },
                onCompleted = { if (photo.url == current.url) onNextPhoto() },
                onError = { if (photo.url == current.url) onPhotoLoadError() },
                modifier = Modifier.fillMaxSize()
              )
            } else if (isDualCollage) {
              val ctx = LocalContext.current
              val collageItems = if (isTripleCollage) listOfNotNull(photo, nextItem, thirdItem) else listOfNotNull(photo, nextItem)
              Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                collageItems.forEach { panelPhoto ->
                  val panelAlign = BiasAlignment(
                    ((panelPhoto.focusX - 0.5f) * 2f).coerceIn(-0.8f, 0.8f),
                    ((panelPhoto.focusY - 0.5f) * 2f).coerceIn(-0.8f, 0.7f)
                  )
                  Box(modifier = Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(10.dp))) {
                    AsyncImage(
                      model = ImageRequest.Builder(ctx)
                        .data(panelPhoto.url)
                        .diskCacheKey(panelPhoto.url)
                        .apply { panelPhoto.headers.forEach { (k, v) -> addHeader(k, v) } }
                        .size(1200, 1600)
                        .crossfade(true)
                        .build(),
                      contentDescription = panelPhoto.title,
                      contentScale = ContentScale.Crop,
                      alignment = panelAlign,
                      onSuccess = { res ->
                        val dw = res.result.drawable.intrinsicWidth
                        val dh = res.result.drawable.intrinsicHeight
                        if (dw > 0 && dh > 0) {
                          if (knownPortraitMap.size > 400) knownPortraitMap.clear()
                          knownPortraitMap[panelPhoto.url] = dh > dw
                        }
                        if (panelPhoto.url == photo.url && photo.url == current.url) {
                          if (state.config.photoAmbientPalette) {
                            extractAmbientColorFromDrawable(res.result.drawable)?.let { rawAmbientTint = it }
                          }
                          onPhotoLoadSuccess()
                        }
                      },
                      onError = { if (panelPhoto.url == photo.url && photo.url == current.url) onPhotoLoadError() },
                      modifier = Modifier.fillMaxSize()
                    )
                    if (panelPhoto.url != photo.url) {
                      val rightMeta = listOfNotNull(
                        panelPhoto.locationName.takeIf { it.isNotBlank() }?.let { "📍 $it" },
                        panelPhoto.capturedAt.takeIf { it.isNotBlank() }?.let { "🕒 $it" }
                      ).joinToString(" · ")
                      if (rightMeta.isNotBlank()) {
                        Surface(
                          shape = RoundedCornerShape(999.dp),
                          color = Color(0x990B1120),
                          border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.2f)),
                          modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                        ) {
                          Text(
                            text = rightMeta,
                            color = Color(0xFFE2E8F0),
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                          )
                        }
                      }
                    }
                  }
                }
              }
            } else {
              val ctx = LocalContext.current
              var imageLoading by remember(photo.url) { mutableStateOf(true) }
              var playMotionNow by remember(photo.url, photo.motionUrl, state.config.photoPlayMotion) {
                mutableStateOf(state.config.photoPlayMotion && photo.motionUrl.isNotBlank())
              }
              val smartAlign = BiasAlignment(
                ((photo.focusX - 0.5f) * 2f).coerceIn(-0.8f, 0.8f),
                ((photo.focusY - 0.5f) * 2f).coerceIn(-0.8f, 0.7f)
              )
              if (state.config.photoFrameStyle == PhotoFrameStyle.AMBIENT_BLUR) {
                val bgModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                  Modifier.fillMaxSize().blur(26.dp).alpha(0.55f)
                } else {
                  Modifier.fillMaxSize().alpha(0.32f)
                }
                AsyncImage(
                  model = ImageRequest.Builder(ctx)
                    .data(photo.url)
                    .diskCacheKey(photo.url)
                    .apply { photo.headers.forEach { (k, v) -> addHeader(k, v) } }
                    .size(160, 100)
                    .scale(Scale.FILL)
                    .build(),
                  contentDescription = null,
                  contentScale = ContentScale.Crop,
                  modifier = bgModifier
                )
              }
              AsyncImage(
                model = ImageRequest.Builder(ctx)
                  .data(photo.url)
                  .diskCacheKey(photo.url)
                  .apply { photo.headers.forEach { (k, v) -> addHeader(k, v) } }
                  .size(1920, 1200)
                  .scale(if (state.config.photoScaleMode == PhotoScaleMode.CROP) Scale.FILL else Scale.FIT)
                  .crossfade(true)
                  .build(),
                contentDescription = photo.title,
                contentScale = if (state.config.photoScaleMode == PhotoScaleMode.CROP) ContentScale.Crop else ContentScale.Fit,
                alignment = if (state.config.photoScaleMode == PhotoScaleMode.CROP) smartAlign else Alignment.Center,
                onSuccess = { res ->
                  imageLoading = false
                  val dw = res.result.drawable.intrinsicWidth
                  val dh = res.result.drawable.intrinsicHeight
                  if (dw > 0 && dh > 0) {
                    if (knownPortraitMap.size > 400) knownPortraitMap.clear()
                    knownPortraitMap[photo.url] = dh > dw
                  }
                  if (photo.url == current.url) {
                    if (state.config.photoAmbientPalette) {
                      extractAmbientColorFromDrawable(res.result.drawable)?.let { rawAmbientTint = it }
                    }
                    onPhotoLoadSuccess()
                  }
                },
                onError = {
                  imageLoading = false
                  if (photo.url == current.url) onPhotoLoadError()
                },
                modifier = Modifier.fillMaxSize()
              )
              if (playMotionNow && photo.motionUrl.isNotBlank()) {
                val txMotionUrl = if (state.config.photoUseTranscodedVideos) {
                  photo.motionUrl + (if (photo.motionUrl.contains("?")) "&" else "?") + "tx=1"
                } else photo.motionUrl
                VideoMediaPlayer(
                  url = txMotionUrl,
                  fallbackUrl = if (state.config.photoUseTranscodedVideos) photo.motionUrl else "",
                  headers = photo.headers,
                  scaleMode = state.config.photoScaleMode,
                  paused = state.isPhotoEffectivelyPaused,
                  muted = true,
                  loop = state.config.photoPlayMotion,
                  isMotionOverlay = true,
                  onPrepared = {},
                  onProgress = { _, _ -> },
                  onCompleted = { if (!state.config.photoPlayMotion) playMotionNow = false },
                  onError = { playMotionNow = false },
                  modifier = Modifier.fillMaxSize()
                )
              }
              if (photo.motionUrl.isNotBlank()) {
                Row(
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(14.dp)
                ) {
                  Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0x990B1120),
                    border = BorderStroke(0.7.dp, if (playMotionNow) AccentAmber else AccentBlue.copy(alpha = 0.6f)),
                    modifier = Modifier
                      .clip(RoundedCornerShape(999.dp))
                      .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        playMotionNow = !playMotionNow
                      }
                  ) {
                    Text(
                      text = if (playMotionNow) "LIVE 播放中" else "LIVE 点击播放",
                      color = if (playMotionNow) AccentAmber else AccentBlue,
                      fontSize = 10.sp,
                      fontWeight = FontWeight.Bold,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                  }
                  Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0x990B1120),
                    border = BorderStroke(0.7.dp, if (state.config.photoPlayMotion) AccentGreen.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.25f)),
                    modifier = Modifier
                      .clip(RoundedCornerShape(999.dp))
                      .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val next = !state.config.photoPlayMotion
                        playMotionNow = next
                        onTogglePlayMotion()
                      }
                  ) {
                    Text(
                      text = if (state.config.photoPlayMotion) "自动播:开" else "自动播:关",
                      color = if (state.config.photoPlayMotion) AccentGreen else Color(0xFF94A3B8),
                      fontSize = 10.sp,
                      fontWeight = FontWeight.SemiBold,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                  }
                }
              }
              if (imageLoading) {
                CircularProgressIndicator(
                  color = AccentBlue.copy(alpha = 0.7f),
                  strokeWidth = 2.dp,
                  modifier = Modifier.align(Alignment.Center).size(26.dp)
                )
              }
            }
          }
        }
      } else {
        AmbientBackdrop(state, animatedDragX, onOpenPhotoSettings)
      }

      // Directional swipe feedback cue while dragging
      if (isDragging && abs(dragDelta) > 30f) {
        val isPrev = dragDelta > 0f
        val ready = abs(dragDelta) >= 75f
        Surface(
          shape = CircleShape,
          color = if (ready) AccentBlue.copy(alpha = 0.85f) else Color(0xAA0F172A),
          modifier = Modifier
            .align(if (isPrev) Alignment.CenterStart else Alignment.CenterEnd)
            .padding(horizontal = 18.dp)
        ) {
          Icon(
            imageVector = if (isPrev) Icons.AutoMirrored.Outlined.KeyboardArrowLeft else Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = if (ready) BgDark else TextPrimary,
            modifier = Modifier.padding(10.dp).size(28.dp)
          )
        }
      }

      val topScrollState = rememberScrollState()
      AnimatedVisibility(
        visible = !isFloatingCanvas && (showControls || isFrameHovered),
        enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.94f, animationSpec = tween(180)),
        exit = fadeOut(tween(180)),
        modifier = Modifier
          .align(Alignment.TopCenter)
          .padding(12.dp)
      ) {
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = Color(0xDD0F172A),
          border = BorderStroke(1.dp, AccentBlue.copy(alpha = 0.4f))
        ) {
          Row(
            modifier = Modifier
              .horizontalScroll(topScrollState)
              .horizontalWheelScroll(topScrollState)
              .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
          ) {
            OverlayActionChip(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, "上一张", TextPrimary) {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onStepPhoto(-navStep)
            }
            val effectivelyPaused = state.isPhotoEffectivelyPaused
            OverlayActionChip(
              icon = if (effectivelyPaused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
              label = if (effectivelyPaused) "继续" else "暂停",
              tint = AccentAmber
            ) {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onTogglePause()
            }
            OverlayActionChip(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "下一张", TextPrimary) {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onStepPhoto(navStep)
            }
            OverlayActionChip(Icons.Outlined.GridView, "照片墙", AccentGreen) {
              showControls = false
              onOpenPhotoWall()
            }
            OverlayActionChip(Icons.Outlined.Layers, state.config.photoFrameStyle.label.take(4), AccentPurple, onCycleFrameStyle)
            OverlayActionChip(
              icon = if (state.config.photoBgmEnabled) Icons.AutoMirrored.Outlined.VolumeUp else Icons.AutoMirrored.Outlined.VolumeOff,
              label = "BGM",
              tint = if (state.config.photoBgmEnabled) AccentGreen else TextMuted,
              onClick = onToggleBgm
            )
            OverlayActionChip(Icons.Outlined.Info, "详情", AccentBlue, onShowPhotoInfo)
            if (current != null) {
              OverlayActionChip(
                icon = if (isCurrentFav) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                label = if (isCurrentFav) "已藏" else "收藏",
                tint = if (isCurrentFav) AccentAmber else TextPrimary
              ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onToggleFavorite()
              }
            }
            if (current?.mediaType == MediaType.VIDEO) {
              if (videoProgress.second > 0L) {
                OverlayActionChip(Icons.Outlined.Replay10, "-10s", TextPrimary) {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  seekTargetMs = (videoProgress.first - 10_000L).coerceAtLeast(0L)
                  seekNonce++
                }
                OverlayActionChip(Icons.Outlined.Forward10, "+10s", TextPrimary) {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  seekTargetMs = (videoProgress.first + 10_000L).coerceIn(0L, videoProgress.second)
                  seekNonce++
                }
              }
              OverlayActionChip(
                icon = if (state.config.photoVideoMuted) Icons.AutoMirrored.Outlined.VolumeOff else Icons.AutoMirrored.Outlined.VolumeUp,
                label = if (state.config.photoVideoMuted) "开声" else "静音",
                tint = AccentGreen,
                onClick = onToggleVideoMute
              )
            }
            OverlayActionChip(
              icon = Icons.Outlined.Fullscreen,
              label = "浮动",
              tint = TextPrimary,
              onClick = onDoubleTap
            )
          }
        }
      }

      AnimatedVisibility(
        visible = (isFrameHovered || isFrameFocused || showControls) && items.size > 1 && !isDragging,
        enter = fadeIn(tween(160)),
        exit = fadeOut(tween(160)),
        modifier = Modifier.align(Alignment.CenterStart).padding(start = 10.dp)
      ) {
        Surface(
          shape = CircleShape,
          color = Color(0x990B1120),
          border = BorderStroke(0.8.dp, AccentBlue.copy(alpha = 0.55f)),
          modifier = Modifier.clip(CircleShape).clickable {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onStepPhoto(-navStep)
          }
        ) {
          Icon(
            Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
            contentDescription = "上一张",
            tint = TextPrimary,
            modifier = Modifier.padding(8.dp).size(26.dp)
          )
        }
      }

      AnimatedVisibility(
        visible = (isFrameHovered || isFrameFocused || showControls) && items.size > 1 && !isDragging,
        enter = fadeIn(tween(160)),
        exit = fadeOut(tween(160)),
        modifier = Modifier.align(Alignment.CenterEnd).padding(end = 10.dp)
      ) {
        Surface(
          shape = CircleShape,
          color = Color(0x990B1120),
          border = BorderStroke(0.8.dp, AccentBlue.copy(alpha = 0.55f)),
          modifier = Modifier.clip(CircleShape).clickable {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onStepPhoto(navStep)
          }
        ) {
          Icon(
            Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = "下一张",
            tint = TextPrimary,
            modifier = Modifier.padding(8.dp).size(26.dp)
          )
        }
      }

      if (isFrameFocused && !isFloatingCanvas && !showControls) {
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = Color(0xBB0B1120),
          border = BorderStroke(0.7.dp, AccentBlue.copy(alpha = 0.7f)),
          modifier = Modifier.align(Alignment.TopStart).padding(12.dp)
        ) {
          Text(
            text = "遥控器：←/→ 切图 · OK 控制 · ↑↓ 切换焦点",
            color = AccentBlue,
            fontSize = 10.sp,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
          )
        }
      }

      val hasActiveFilterPill = state.config.photoFilterText.isNotBlank() && (!isFloatingCanvas || !state.floatingHudHidden) && !showControls
      val hasVideoBadge = !isFloatingCanvas && current?.mediaType == MediaType.VIDEO && !showControls
      val hasPausedBadge = state.isPhotoEffectivelyPaused && !showControls
      val hasPinnedBadge = state.pinnedPhotoNotice != null && !showControls
      if (hasActiveFilterPill || hasVideoBadge || hasPausedBadge || hasPinnedBadge) {
        Row(
          modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(14.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          if (hasPinnedBadge) {
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = Color(0xCC1E1B4B),
              border = BorderStroke(0.7.dp, AccentPurple.copy(alpha = 0.7f)),
              modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable { onClearPinnedPhoto() }
            ) {
              Text(
                text = "📌 家人推送置顶 · 解除",
                color = AccentPurple,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
              )
            }
          }
          if (hasActiveFilterPill) {
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = Color(0xBB0B1120),
              border = BorderStroke(0.7.dp, AccentBlue.copy(alpha = 0.65f)),
              modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .clickable {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onClearPhotoFilter()
                }
            ) {
              Text(
                text = "${formatActivePhotoFilterLabel(state.config.photoFilterText)}  ✕",
                color = AccentBlue,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
              )
            }
          }
          if (hasVideoBadge) {
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = Color(0xAA0F172A),
              modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .clickable {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onToggleVideoMute()
                }
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
              ) {
                Icon(
                  imageVector = if (state.config.photoVideoMuted) Icons.AutoMirrored.Outlined.VolumeOff else Icons.AutoMirrored.Outlined.VolumeUp,
                  contentDescription = null,
                  tint = AccentBlue,
                  modifier = Modifier.size(16.dp)
                )
                val timeTag = if (videoProgress.second > 0L) {
                  " · ${formatDurationMs(videoProgress.first)}/${formatDurationMs(videoProgress.second)}"
                } else ""
                Text(
                  text = (if (state.config.photoVideoMuted) "视频·静音" else "视频·有声") + timeTag,
                  color = TextPrimary,
                  fontSize = 11.sp
                )
              }
            }
          }
          if (hasPausedBadge) {
            val pauseText = if (state.autoPausedByUnoccupied && !state.photoPaused) "无人暂停 · 继续" else "已暂停 · 继续"
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = Color(0xCC0F172A),
              border = BorderStroke(0.7.dp, AccentAmber.copy(alpha = 0.7f)),
              modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .clickable {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onTogglePause()
                }
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
              ) {
                Icon(Icons.Outlined.PauseCircle, contentDescription = null, tint = AccentAmber, modifier = Modifier.size(16.dp))
                Text(pauseText, color = AccentAmber, fontSize = 12.sp, fontWeight = FontWeight.Medium)
              }
            }
          }
        }
      }

      val hasBottomLeftHud = isFloatingCanvas &&
        !state.floatingHudHidden &&
        LayoutConfigHelper.anchorWidgets(state.config, FloatingAnchor.BOTTOM_LEFT).isNotEmpty()
      val showCaptionMeta = !isFloatingCanvas || (state.config.floatingShowPhotoMeta && !state.floatingHudHidden && !hasBottomLeftHud)

      if (showCaptionMeta) {
        Box(
          modifier = Modifier
            .align(Alignment.BottomStart)
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
            .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.Bottom
            ) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (current != null) {
                  if (current.caption.isNotBlank()) {
                    Surface(
                      shape = RoundedCornerShape(8.dp),
                      color = Color(0xAA172554),
                      border = BorderStroke(0.6.dp, AccentAmber.copy(alpha = 0.6f))
                    ) {
                      Text(
                        text = "📝 ${current.caption}",
                        color = AccentAmber,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                      )
                    }
                  }
                  val hasGeoOrTime = current.locationName.isNotBlank() || current.capturedAt.isNotBlank()
                  if (hasGeoOrTime) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(6.dp),
                      modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                      if (current.locationName.isNotBlank()) {
                        Surface(
                          shape = RoundedCornerShape(999.dp),
                          color = Color(0x880F172A),
                          border = BorderStroke(0.6.dp, AccentGreen.copy(alpha = 0.55f)),
                          modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                              onFilterByLocation(current.locationName)
                            }
                        ) {
                          Text(
                            text = "📍 ${current.locationName}",
                            color = Color(0xFFA7F3D0),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                          )
                        }
                      }
                      if (current.capturedAt.isNotBlank()) {
                        Surface(
                          shape = RoundedCornerShape(999.dp),
                          color = Color(0x880F172A),
                          border = BorderStroke(0.6.dp, AccentBlue.copy(alpha = 0.55f)),
                          modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                              onShowPhotoInfo()
                            }
                        ) {
                          Text(
                            text = "🕒 ${current.capturedAt}",
                            color = Color(0xFFBAE6FD),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                          )
                        }
                      }
                      if (current.cameraModel.isNotBlank()) {
                        Surface(
                          shape = RoundedCornerShape(999.dp),
                          color = Color(0x770F172A),
                          border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.16f)),
                          modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                              onShowPhotoInfo()
                            }
                        ) {
                          Text(
                            text = "📷 ${current.cameraModel}",
                            color = Color(0xFFCBD5E1),
                            fontSize = 10.sp,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                          )
                        }
                      }
                    }
                  }
                  val favMark = if (isCurrentFav) "★ " else ""
                  Text(
                    text = listOfNotNull(
                      current.subtitle.ifBlank { state.photoLibrary.sourceLabel },
                      "$favMark${current.title} (${state.photoIndex + 1}/${state.photoLibrary.items.size})"
                    ).joinToString(" · "),
                    color = if (hasGeoOrTime) Color(0xFFE2E8F0) else TextPrimary,
                    fontSize = if (hasGeoOrTime) 12.sp else 14.sp,
                    fontWeight = if (hasGeoOrTime) FontWeight.Normal else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                      .clip(RoundedCornerShape(6.dp))
                      .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onShowPhotoInfo()
                      }
                  )
                } else {
                  Text(
                    text = "${state.clock.dateText} · ${state.clock.weekdayText}" +
                      (state.clock.festivalOrTerm?.let { " · $it" } ?: ""),
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                  )
                  Text(
                    text = "${state.clock.lunarText} · ${state.photoLibrary.statusMessage}",
                    color = Color(0xFFCBD5E1),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
              }
            }

            val isVideoWithDuration = current?.mediaType == MediaType.VIDEO && videoProgress.second > 0L
            if (current != null && isVideoWithDuration) {
              val dispPos = if (isScrubbingVideo) scrubPosMs else videoProgress.first
              val durMs = videoProgress.second.coerceAtLeast(1L)
              val maxCapMs = if (state.config.photoVideoMaxSec > 0) state.config.photoVideoMaxSec.coerceIn(10, 300) * 1000L else durMs
              val effectiveSwitchMs = minOf(durMs, maxCapMs).coerceAtLeast(1L)
              val remainSec = ((effectiveSwitchMs - dispPos + 999L) / 1000L).coerceAtLeast(0L)
              val sliderVal = (dispPos.toFloat() / durMs.toFloat()).coerceIn(0f, 1f)
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
              ) {
                Text(
                  text = formatDurationMs(dispPos),
                  color = AccentGreen,
                  fontSize = 10.sp,
                  fontWeight = FontWeight.SemiBold
                )
                Slider(
                  value = sliderVal,
                  onValueChange = { f ->
                    isScrubbingVideo = true
                    scrubPosMs = (f * durMs).toLong().coerceIn(0L, durMs)
                  },
                  onValueChangeFinished = {
                    val finalMs = scrubPosMs
                    isScrubbingVideo = false
                    videoProgress = finalMs to durMs
                    seekTargetMs = finalMs
                    seekNonce++
                  },
                  modifier = Modifier.weight(1f).height(22.dp)
                )
                Text(
                  text = "${formatDurationMs(durMs)} · 切换 ${remainSec}s",
                  color = Color(0xFFCBD5E1),
                  fontSize = 10.sp,
                  maxLines = 1,
                  softWrap = false
                )
              }
            } else if (current != null && state.photoLibrary.items.size > 1) {
              SlideCountdownBar(
                itemKey = "${current.url}|${state.photoIndex}",
                intervalSec = state.config.photoIntervalSec,
                paused = state.isPhotoEffectivelyPaused
              )
            }
          }
        }
      } else {
        Column(
          modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          if (current != null && isFloatingCanvas && state.config.floatingShowPhotoMeta && !state.floatingHudHidden) {
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = Color(0x770A101F),
              border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.14f)),
              modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .clickable {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onShowPhotoInfo()
                }
            ) {
              val favMark = if (isCurrentFav) "★ " else ""
              val vidTime = if (current.mediaType == MediaType.VIDEO && videoProgress.second > 0L) {
                " · ${formatDurationMs(videoProgress.first)}/${formatDurationMs(videoProgress.second)}"
              } else ""
              val metaSegments = buildList {
                if (current.locationName.isNotBlank()) add("📍 ${current.locationName}")
                if (current.capturedAt.isNotBlank()) add("🕒 ${current.capturedAt}")
                if (current.locationName.isBlank() && current.capturedAt.isBlank()) {
                  add(current.subtitle.ifBlank { state.photoLibrary.sourceLabel })
                }
              }
              Text(
                text = "$favMark${metaSegments.joinToString(" · ")} · ${current.title}$vidTime",
                color = Color(0xFFE2E8F0),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp)
              )
            }
          }
          val isVideoWithDuration = current?.mediaType == MediaType.VIDEO && videoProgress.second > 0L
          if (current != null && isVideoWithDuration) {
            val dispPos = if (isScrubbingVideo) scrubPosMs else videoProgress.first
            val durMs = videoProgress.second.coerceAtLeast(1L)
            val maxCapMs = if (state.config.photoVideoMaxSec > 0) state.config.photoVideoMaxSec.coerceIn(10, 300) * 1000L else durMs
            val effectiveSwitchMs = minOf(durMs, maxCapMs).coerceAtLeast(1L)
            val remainSec = ((effectiveSwitchMs - dispPos + 999L) / 1000L).coerceAtLeast(0L)
            val sliderVal = (dispPos.toFloat() / durMs.toFloat()).coerceIn(0f, 1f)
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              modifier = Modifier.fillMaxWidth()
            ) {
              Text(formatDurationMs(dispPos), color = AccentGreen, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
              Slider(
                value = sliderVal,
                onValueChange = { f ->
                  isScrubbingVideo = true
                  scrubPosMs = (f * durMs).toLong().coerceIn(0L, durMs)
                },
                onValueChangeFinished = {
                  val finalMs = scrubPosMs
                  isScrubbingVideo = false
                  videoProgress = finalMs to durMs
                  seekTargetMs = finalMs
                  seekNonce++
                },
                modifier = Modifier.weight(1f).height(22.dp)
              )
              Text("${formatDurationMs(durMs)} · 切换 ${remainSec}s", color = Color(0xFFCBD5E1), fontSize = 10.sp, maxLines = 1, softWrap = false)
            }
          } else if (current != null && state.photoLibrary.items.size > 1) {
            SlideCountdownBar(
              itemKey = "${current.url}|${state.photoIndex}",
              intervalSec = state.config.photoIntervalSec,
              paused = state.isPhotoEffectivelyPaused
            )
          }
        }
      }
    }
  }
}

private val failedTranscodeUrls = java.util.Collections.synchronizedSet(mutableSetOf<String>())

@Composable
private fun SlideCountdownBar(
  itemKey: String,
  intervalSec: Int,
  paused: Boolean,
  modifier: Modifier = Modifier
) {
  val totalMs = intervalSec.coerceIn(5, 300) * 1000L
  var elapsedMs by remember(itemKey, totalMs) { mutableLongStateOf(0L) }
  LaunchedEffect(itemKey, totalMs, paused) {
    if (paused) return@LaunchedEffect
    var lastTick = android.os.SystemClock.elapsedRealtime()
    while (elapsedMs < totalMs) {
      delay(200L)
      val now = android.os.SystemClock.elapsedRealtime()
      elapsedMs = (elapsedMs + (now - lastTick)).coerceAtMost(totalMs)
      lastTick = now
    }
  }
  val progress = (elapsedMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
  val remainSec = ((totalMs - elapsedMs + 999L) / 1000L).coerceAtLeast(0L)
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    modifier = modifier.fillMaxWidth()
  ) {
    LinearProgressIndicator(
      progress = { progress },
      color = if (paused) AccentAmber else AccentBlue,
      trackColor = Color(0x38FFFFFF),
      modifier = Modifier.weight(1f).height(3.5.dp).clip(RoundedCornerShape(2.dp))
    )
    Text(
      text = if (paused) "已暂停" else "下一张 ${remainSec}s",
      color = if (paused) AccentAmber else Color(0xFFE2E8F0),
      fontSize = 10.sp,
      fontWeight = FontWeight.SemiBold,
      maxLines = 1,
      softWrap = false
    )
  }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun VideoMediaPlayer(
  url: String,
  headers: Map<String, String>,
  scaleMode: PhotoScaleMode,
  paused: Boolean,
  muted: Boolean,
  loop: Boolean = false,
  isMotionOverlay: Boolean = false,
  fallbackUrl: String = "",
  posterUrl: String = "",
  seekRequest: Pair<Int, Long>? = null,
  onPrepared: () -> Unit,
  onProgress: (Long, Long) -> Unit,
  onCompleted: () -> Unit,
  onError: () -> Unit,
  modifier: Modifier = Modifier
) {
  val ctx = LocalContext.current
  val latestOnPrepared by rememberUpdatedState(onPrepared)
  val latestOnProgress by rememberUpdatedState(onProgress)
  val latestOnCompleted by rememberUpdatedState(onCompleted)
  val latestOnError by rememberUpdatedState(onError)
  val latestPaused by rememberUpdatedState(paused)
  val latestMuted by rememberUpdatedState(muted)
  val latestLoop by rememberUpdatedState(loop)
  val latestScale by rememberUpdatedState(scaleMode)
  val latestFallbackUrl by rememberUpdatedState(fallbackUrl)

  var activeUrl by remember(url, fallbackUrl) { mutableStateOf(url) }
  var usedFallback by remember(url, fallbackUrl) { mutableStateOf(false) }
  var buffering by remember(activeUrl) { mutableStateOf(true) }
  var textureRef by remember(activeUrl) { mutableStateOf<TextureView?>(null) }
  var videoSize by remember(activeUrl) { mutableStateOf(0 to 0) }
  var isPrepared by remember(activeUrl) { mutableStateOf(false) }
  var slotABitmap by remember(activeUrl) { mutableStateOf<ImageBitmap?>(null) }
  var slotBBitmap by remember(activeUrl) { mutableStateOf<ImageBitmap?>(null) }
  var showSlotA by remember(activeUrl) { mutableStateOf(true) }
  val blendAlpha by animateFloatAsState(
    targetValue = if (showSlotA) 1f else 0f,
    animationSpec = tween(durationMillis = 420),
    label = "video_ambient_blend"
  )

  fun updateTransform(tv: TextureView, vw: Int, vh: Int, mode: PhotoScaleMode) {
    val viewW = tv.width.toFloat()
    val viewH = tv.height.toFloat()
    if (viewW <= 0f || viewH <= 0f || vw <= 0 || vh <= 0) return
    if (mode == PhotoScaleMode.FIT) {
      tv.setTransform(Matrix())
      return
    }
    val videoRatio = vw.toFloat() / vh.toFloat()
    val viewRatio = viewW / viewH
    val scaleX: Float
    val scaleY: Float
    if (videoRatio > viewRatio) {
      scaleX = videoRatio / viewRatio
      scaleY = 1f
    } else {
      scaleX = 1f
      scaleY = viewRatio / videoRatio
    }
    val matrix = Matrix()
    matrix.setScale(scaleX, scaleY, viewW / 2f, viewH / 2f)
    tv.setTransform(matrix)
  }

  val exoPlayer = remember(activeUrl, headers) {
    val httpFactory = DefaultHttpDataSource.Factory()
      .setAllowCrossProtocolRedirects(true)
      .apply {
        if (headers.isNotEmpty()) setDefaultRequestProperties(headers)
      }
    ExoPlayer.Builder(ctx)
      .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
      .build()
      .apply {
        repeatMode = if (latestLoop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        volume = if (latestMuted) 0f else 1f
        playWhenReady = !latestPaused
        setMediaItem(ExoMediaItem.fromUri(Uri.parse(activeUrl)))
        prepare()
      }
  }

  DisposableEffect(activeUrl, exoPlayer) {
    val listener = object : Player.Listener {
      override fun onPlaybackStateChanged(playbackState: Int) {
        when (playbackState) {
          Player.STATE_READY -> {
            if (!isPrepared) {
              isPrepared = true
              buffering = false
              latestOnPrepared()
            }
          }
          Player.STATE_ENDED -> latestOnCompleted()
        }
      }

      override fun onVideoSizeChanged(vs: VideoSize) {
        if (vs.width > 0 && vs.height > 0) {
          videoSize = vs.width to vs.height
          textureRef?.let { updateTransform(it, vs.width, vs.height, latestScale) }
        }
      }

      override fun onPlayerError(error: PlaybackException) {
        if (!usedFallback && latestFallbackUrl.isNotBlank() && activeUrl != latestFallbackUrl) {
          if (failedTranscodeUrls.size > 120) failedTranscodeUrls.clear()
          failedTranscodeUrls.add(activeUrl.substringBefore("?").ifBlank { activeUrl })
          failedTranscodeUrls.add(url)
          usedFallback = true
          activeUrl = latestFallbackUrl
        } else {
          buffering = false
          latestOnError()
        }
      }
    }
    exoPlayer.addListener(listener)
    onDispose {
      isPrepared = false
      slotABitmap = null
      slotBBitmap = null
      runCatching { exoPlayer.removeListener(listener) }
      runCatching { exoPlayer.clearVideoTextureView(textureRef) }
      runCatching { exoPlayer.stop() }
      runCatching { exoPlayer.release() }
    }
  }

  LaunchedEffect(muted, exoPlayer) {
    exoPlayer.volume = if (muted) 0f else 1f
  }

  LaunchedEffect(paused, exoPlayer) {
    exoPlayer.playWhenReady = !paused
  }

  LaunchedEffect(loop, exoPlayer) {
    exoPlayer.repeatMode = if (loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
  }

  LaunchedEffect(isPrepared, paused, exoPlayer, textureRef) {
    if (!isPrepared) return@LaunchedEffect
    var lastAmbientMs = 0L
    while (true) {
      val pos = runCatching { exoPlayer.currentPosition }.getOrDefault(0L)
      val dur = runCatching { exoPlayer.duration }.getOrDefault(0L)
      if (dur > 0L) latestOnProgress(pos, dur)
      val now = System.currentTimeMillis()
      val tv = textureRef
      if (!isMotionOverlay && !paused && tv != null && tv.isAvailable && tv.width > 0 && tv.height > 0 && (now - lastAmbientMs >= 200L)) {
        lastAmbientMs = now
        val fresh = runCatching { tv.getBitmap(48, 28) }.getOrNull()
        if (fresh != null) {
          val img = fresh.asImageBitmap()
          if (showSlotA) {
            slotBBitmap = img
            showSlotA = false
          } else {
            slotABitmap = img
            showSlotA = true
          }
        }
      }
      delay(220L)
    }
  }

  LaunchedEffect(seekRequest, isPrepared, exoPlayer) {
    val req = seekRequest ?: return@LaunchedEffect
    if (!isPrepared || req.first <= 0) return@LaunchedEffect
    val targetMs = req.second.coerceAtLeast(0L)
    exoPlayer.seekTo(targetMs)
    val dur = exoPlayer.duration
    if (dur > 0L) latestOnProgress(targetMs, dur)
  }

  LaunchedEffect(activeUrl, buffering) {
    if (buffering) {
      delay(16_000L)
      if (buffering && !isPrepared) {
        if (!usedFallback && latestFallbackUrl.isNotBlank() && activeUrl != latestFallbackUrl) {
          usedFallback = true
          activeUrl = latestFallbackUrl
        } else {
          buffering = false
          latestOnError()
        }
      }
    }
  }

  LaunchedEffect(scaleMode, videoSize, textureRef) {
    val tv = textureRef ?: return@LaunchedEffect
    if (videoSize.first > 0 && videoSize.second > 0) {
      updateTransform(tv, videoSize.first, videoSize.second, scaleMode)
    }
  }

  Box(
    modifier = if (isMotionOverlay) modifier else modifier.background(
      Brush.linearGradient(listOf(Color(0xFF0A1426), Color(0xFF0F1B33), Color(0xFF080D1A)))
    ),
    contentAlignment = Alignment.Center
  ) {
    if (!isMotionOverlay) {
      val blurBase = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.fillMaxSize().blur(32.dp)
      } else {
        Modifier.fillMaxSize()
      }
      val maxAmbientAlpha = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.58f else 0.36f
      slotBBitmap?.let { bmpB ->
        Image(
          bitmap = bmpB,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = blurBase.graphicsLayer {
            scaleX = 1.15f
            scaleY = 1.15f
            alpha = (1f - blendAlpha) * maxAmbientAlpha
          }
        )
      }
      slotABitmap?.let { bmpA ->
        Image(
          bitmap = bmpA,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = blurBase.graphicsLayer {
            scaleX = 1.15f
            scaleY = 1.15f
            alpha = blendAlpha * maxAmbientAlpha
          }
        )
      }
      if (slotABitmap != null || slotBBitmap != null) {
        Box(modifier = Modifier.fillMaxSize().background(Color(0x2E000000)))
      }
    }

    val aspect = if (videoSize.first > 0 && videoSize.second > 0) {
      (videoSize.first.toFloat() / videoSize.second.toFloat()).coerceIn(0.25f, 4f)
    } else {
      null
    }
    val videoModifier = if (scaleMode == PhotoScaleMode.FIT && aspect != null) {
      Modifier.aspectRatio(aspect)
    } else {
      Modifier.fillMaxSize()
    }

    key(activeUrl) {
      AndroidView(
        factory = { context ->
          TextureView(context).apply {
            isOpaque = !isMotionOverlay
            textureRef = this
            exoPlayer.setVideoTextureView(this)
          }
        },
        update = { tv ->
          textureRef = tv
          if (videoSize.first > 0 && videoSize.second > 0) {
            updateTransform(tv, videoSize.first, videoSize.second, scaleMode)
          }
        },
        modifier = videoModifier
      )
    }

    if (buffering && !isMotionOverlay) {
      if (posterUrl.isNotBlank()) {
        val posterReq = remember(posterUrl, headers) {
          ImageRequest.Builder(ctx)
            .data(posterUrl)
            .apply { headers.forEach { (k, v) -> addHeader(k, v) } }
            .crossfade(true)
            .build()
        }
        AsyncImage(
          model = posterReq,
          contentDescription = null,
          contentScale = if (scaleMode == PhotoScaleMode.CROP) ContentScale.Crop else ContentScale.Fit,
          modifier = Modifier.fillMaxSize().graphicsLayer { alpha = 0.85f }
        )
      }
      Column(
        modifier = Modifier
          .align(Alignment.Center)
          .background(Color(0x66000000), RoundedCornerShape(12.dp))
          .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        CircularProgressIndicator(
          color = AccentBlue,
          strokeWidth = 2.dp,
          modifier = Modifier.size(28.dp)
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          Icon(Icons.Outlined.Videocam, contentDescription = null, tint = AccentBlue, modifier = Modifier.size(14.dp))
          Text(
            if (fallbackUrl.isNotBlank() && !usedFallback) "VAAPI 转码缓冲中..." else "视频缓冲中...",
            color = TextPrimary,
            fontSize = 11.sp
          )
        }
      }
    }
  }
}

@Composable
private fun OverlayActionChip(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
  TextButton(
    onClick = onClick,
    contentPadding = PaddingValues(horizontal = 7.dp, vertical = 2.dp)
  ) {
    Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(16.dp))
    Spacer(Modifier.width(3.dp))
    Text(label, color = tint, fontSize = 11.sp, maxLines = 1, softWrap = false)
  }
}

@Composable
private fun FloatingCenterControlDock(
  state: DashboardUiState,
  onPrevPhoto: () -> Unit,
  onTogglePause: () -> Unit,
  onToggleVideoMute: () -> Unit,
  onToggleFavorite: () -> Unit,
  onToggleFavFilter: () -> Unit,
  onNextPhoto: () -> Unit,
  onShowPhotoInfo: () -> Unit,
  onOpenPhotoWall: () -> Unit = {},
  onToggleBgm: () -> Unit = {},
  onToggleHudHidden: () -> Unit,
  onOpenLayoutSettings: () -> Unit,
  onOpenFloorplanLights: () -> Unit = {},
  onOpenAppliances: () -> Unit = {},
  onStartCleanLock: () -> Unit,
  onOpenSettings: () -> Unit,
  onApplyPreset: (LayoutPreset) -> Unit = {},
  onSwitchToStacked: () -> Unit
) {
  val isCurrentFav = state.currentPhoto?.let { it.isFavorite || it.url in state.favoritePhotoUrls } ?: false
  val normPhotoFilter = state.config.photoFilterText.trim()
  val isFavFilter = normPhotoFilter == "★" || normPhotoFilter == "⭐" || normPhotoFilter == "收藏" || normPhotoFilter.equals("fav", ignoreCase = true)
  Surface(
    shape = RoundedCornerShape(22.dp),
    color = Color(0xEC0B1120),
    border = BorderStroke(1.dp, AccentBlue.copy(alpha = 0.55f))
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        OverlayActionChip(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, "上一张", TextPrimary, onPrevPhoto)
        val effectivelyPaused = state.isPhotoEffectivelyPaused
        OverlayActionChip(
          icon = if (effectivelyPaused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
          label = if (effectivelyPaused) "继续" else "暂停",
          tint = AccentAmber,
          onClick = onTogglePause
        )
        OverlayActionChip(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "下一张", TextPrimary, onNextPhoto)
        if (state.currentPhoto != null) {
          OverlayActionChip(
            icon = if (isCurrentFav) Icons.Outlined.Star else Icons.Outlined.StarBorder,
            label = if (isCurrentFav) "已藏" else "收藏",
            tint = if (isCurrentFav) AccentAmber else TextPrimary,
            onClick = onToggleFavorite
          )
        }
        OverlayActionChip(
          icon = Icons.Outlined.PhotoLibrary,
          label = if (isFavFilter) "切全库" else "看收藏",
          tint = if (isFavFilter) AccentAmber else AccentBlue,
          onClick = onToggleFavFilter
        )
        if (state.currentPhoto?.mediaType == MediaType.VIDEO) {
          OverlayActionChip(
            icon = if (state.config.photoVideoMuted) Icons.AutoMirrored.Outlined.VolumeOff else Icons.AutoMirrored.Outlined.VolumeUp,
            label = if (state.config.photoVideoMuted) "开声" else "静音",
            tint = AccentGreen,
            onClick = onToggleVideoMute
          )
        }
      }
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        OverlayActionChip(
          icon = if (state.floatingHudHidden) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
          label = if (state.floatingHudHidden) "显示浮层" else "纯净赏图",
          tint = AccentGreen,
          onClick = onToggleHudHidden
        )
        OverlayActionChip(Icons.Outlined.GridView, "照片墙", AccentGreen, onOpenPhotoWall)
        OverlayActionChip(
          icon = if (state.config.photoBgmEnabled) Icons.AutoMirrored.Outlined.VolumeUp else Icons.AutoMirrored.Outlined.VolumeOff,
          label = "BGM",
          tint = if (state.config.photoBgmEnabled) AccentGreen else TextMuted,
          onClick = onToggleBgm
        )
        OverlayActionChip(Icons.Outlined.Info, "详情", AccentBlue, onShowPhotoInfo)
        if (state.config.haosFloorplanYaml.isNotBlank()) {
          OverlayActionChip(Icons.Outlined.Lightbulb, "灯光", AccentAmber, onOpenFloorplanLights)
        }
        if (state.haosState is SourceState.Online) {
          OverlayActionChip(Icons.Outlined.Home, "家电", AccentBlue, onOpenAppliances)
        }
        OverlayActionChip(Icons.Outlined.CleaningServices, "擦屏锁", TextPrimary, onStartCleanLock)
        if (!state.config.guestLockEnabled) {
          OverlayActionChip(Icons.Outlined.Layers, "布局", AccentPurple, onOpenLayoutSettings)
          OverlayActionChip(Icons.Outlined.Settings, "设置", TextMuted, onOpenSettings)
        }
        OverlayActionChip(Icons.Outlined.FullscreenExit, "退出全屏", AccentBlue, onSwitchToStacked)
      }
      if (!state.config.guestLockEnabled) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.padding(top = 2.dp)
        ) {
          Text("浮层情景:", color = TextMuted, fontSize = 10.sp)
          listOf(
            LayoutPreset.BALANCED to "日常均衡",
            LayoutPreset.SMART_HOME to "家居中控",
            LayoutPreset.OPS_WALL to "运维监控"
          ).forEach { (preset, lbl) ->
            FilterChip(
              selected = false,
              onClick = { onApplyPreset(preset) },
              label = { Text(lbl, fontSize = 10.sp) }
            )
          }
        }
      }
    }
  }
}

@Composable
private fun AmbientBackdrop(
  state: DashboardUiState,
  dragOffsetX: Float,
  onOpenPhotoSettings: () -> Unit
) {
  val themes = listOf(
    Triple("深海极光", listOf(Color(0xFF0A1628), Color(0xFF13263E), Color(0xFF0E3A5D)), AccentBlue),
    Triple("落日暖沙", listOf(Color(0xFF231320), Color(0xFF3E1E2B), Color(0xFF5A2B26)), AccentAmber),
    Triple("森系暮色", listOf(Color(0xFF0B1F1C), Color(0xFF123630), Color(0xFF194B40)), AccentGreen),
    Triple("星夜紫岚", listOf(Color(0xFF141129), Color(0xFF231B45), Color(0xFF32235F)), AccentPurple)
  )

  AnimatedContent(
    targetState = state.ambientThemeIndex,
    transitionSpec = { fadeIn(tween(320)) togetherWith fadeOut(tween(240)) },
    label = "ambient_theme_fade"
  ) { themeIdx ->
    val (themeName, gradientColors, accent) = themes[themeIdx % themes.size]
    Box(
      modifier = Modifier
        .fillMaxSize()
        .graphicsLayer { translationX = dragOffsetX }
        .background(Brush.linearGradient(gradientColors)),
      contentAlignment = Alignment.Center
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.padding(28.dp)
      ) {
        Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, tint = accent, modifier = Modifier.size(44.dp))
        Text("FramePad 相框画布 · $themeName", color = TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
        Text(
          text = "左右滑动切换内置主题画布；轻触调出控制条；双击进入全屏时钟模式",
          color = TextMuted,
          fontSize = 12.sp,
          textAlign = TextAlign.Center
        )
        OutlinedButton(onClick = onOpenPhotoSettings) {
          Text("配置照片源 / 平板本机相册", color = accent)
        }
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BottomSmartControlBar(
  state: DashboardUiState,
  onRefresh: () -> Unit,
  onEnterNightClock: () -> Unit,
  onTogglePureFrame: () -> Unit,
  onWebConfigClick: () -> Unit,
  onOpenSettings: () -> Unit,
  onStartCleanLock: () -> Unit,
  onUnlockGuestLock: () -> Unit,
  onHaosChipClick: () -> Unit,
  onOpenFloorplanLights: () -> Unit,
  onOpenEnergy: () -> Unit,
  onOpenAppliances: (String) -> Unit = {},
  onToggleHaosEntity: (String) -> Unit
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = CardBg,
    border = BorderStroke(1.dp, CardBorder),
    modifier = Modifier.fillMaxWidth()
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 5.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      val dockScroll = rememberScrollState()
      Row(
        modifier = Modifier
          .weight(1f)
          .horizontalScroll(dockScroll)
          .horizontalWheelScroll(dockScroll),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = Color(0xFF1E293B),
          modifier = Modifier.clickable(onClick = onHaosChipClick)
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Icon(Icons.Outlined.Home, contentDescription = null, tint = AccentBlue, modifier = Modifier.size(16.dp))
            val label = when (val h = state.haosState) {
              is SourceState.Online -> "米家 (${h.data.controls.size})"
              is SourceState.Connecting -> "HAOS 连接中"
              is SourceState.Offline -> "HAOS 离线"
              is SourceState.Unconfigured -> "接入米家"
            }
            Text(label, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
          }
        }

        if (state.config.haosFloorplanYaml.isNotBlank()) {
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = AccentAmber.copy(alpha = 0.16f),
            border = BorderStroke(0.5.dp, AccentAmber.copy(alpha = 0.45f)),
            modifier = Modifier.clickable(onClick = onOpenFloorplanLights)
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              Icon(Icons.Outlined.Lightbulb, contentDescription = null, tint = AccentAmber, modifier = Modifier.size(15.dp))
              Text("3D灯光", color = AccentAmber, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
          }
        }

        val barOnline = state.haosState is SourceState.Online
        if (barOnline) {
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = AccentGreen.copy(alpha = 0.14f),
            border = BorderStroke(0.6.dp, AccentGreen.copy(alpha = 0.48f)),
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .clickable { onOpenAppliances("spaces") }
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              Icon(Icons.Outlined.GridView, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(15.dp))
              Text("空间", color = AccentGreen, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
          }
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = AccentBlue.copy(alpha = 0.16f),
            border = BorderStroke(0.6.dp, AccentBlue.copy(alpha = 0.5f)),
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .clickable { onOpenAppliances("climate") }
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              Icon(Icons.Outlined.Thermostat, contentDescription = null, tint = AccentBlue, modifier = Modifier.size(15.dp))
              Text("家电", color = AccentBlue, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
          }
        }

        val barEnergy = (state.haosState as? SourceState.Online)?.data?.energySummary
        if (barEnergy != null) {
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = AccentGreen.copy(alpha = 0.14f),
            border = BorderStroke(0.5.dp, AccentGreen.copy(alpha = 0.42f)),
            modifier = Modifier.clickable(onClick = onOpenEnergy)
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
              Icon(Icons.Outlined.Bolt, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(15.dp))
              Text("${barEnergy.totalPowerWatts.toInt()}W", color = AccentGreen, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
          }
        }

        val controls = (state.haosState as? SourceState.Online)?.data?.controls.orEmpty()
        if (controls.isNotEmpty()) {
          controls.forEach { entity ->
            val activeAccent = when (entity.domain) {
              "climate" -> AccentBlue
              "light" -> AccentAmber
              else -> AccentGreen
            }
            val icon = when (entity.domain) {
              "climate" -> Icons.Outlined.AcUnit
              "light" -> Icons.Outlined.Lightbulb
              else -> Icons.Outlined.PowerSettingsNew
            }
            val shortName = entity.friendlyName
              .replace("客厅左开关 ", "").replace("客厅右开关 ", "").replace("走廊右开关 ", "")
              .replace(" 开关 按键", "").replace(" 开关 开关", "").replace(" 开关", "")
              .replace(" 灯", "").replace(" 空调", "").replace(" 中键", "")
              .trim().ifBlank { entity.friendlyName }.take(8)
            val suffix = entity.extraLabel ?: if (entity.isActive) "开" else "关"
            Surface(
              shape = RoundedCornerShape(9.dp),
              color = if (entity.isActive) activeAccent.copy(alpha = 0.22f) else Color(0xFF151E32),
              border = BorderStroke(0.75.dp, if (entity.isActive) activeAccent.copy(alpha = 0.85f) else CardBorder),
              modifier = Modifier
                .clip(RoundedCornerShape(9.dp))
                .combinedClickable(
                  onClick = { onToggleHaosEntity(entity.entityId) },
                  onLongClick = {
                    val eid = entity.entityId.lowercase()
                    when {
                      entity.domain == "climate" -> onOpenAppliances("climate")
                      entity.domain == "fan" || "cuco_v3" in eid || "zncz01" in eid -> onOpenAppliances("printer_env")
                      "haier_" in eid -> onOpenAppliances("heater")
                      "zinguo_" in eid -> onOpenAppliances("yuba")
                      "cykj_" in eid -> onOpenAppliances("kitchen_stove")
                      entity.domain == "light" && state.config.haosFloorplanYaml.isNotBlank() -> onOpenFloorplanLights()
                      else -> onHaosChipClick()
                    }
                  }
                )
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                Icon(icon, contentDescription = null, tint = if (entity.isActive) activeAccent else TextMuted, modifier = Modifier.size(14.dp))
                Text(
                  text = "$shortName·$suffix",
                  color = if (entity.isActive) activeAccent else TextPrimary,
                  fontSize = 11.sp,
                  fontWeight = if (entity.isActive) FontWeight.SemiBold else FontWeight.Normal,
                  maxLines = 1
                )
              }
            }
          }
        } else {
          val hint = state.configServerUrl?.let { "网页配参运行中：$it" }
            ?: "防鼓包保护：${state.battery.guardNote}"
          Text(hint, color = TextMuted, fontSize = 12.sp, maxLines = 1)
        }
      }

      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        if (!state.config.guestLockEnabled) {
          TextButton(onClick = onWebConfigClick) {
            Icon(Icons.Outlined.Wifi, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(if (state.configServerUrl == null) "网页配参" else "配参二维码", fontSize = 12.sp)
          }
        } else {
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = AccentAmber.copy(alpha = 0.16f),
            border = BorderStroke(0.5.dp, AccentAmber.copy(alpha = 0.5f)),
            modifier = Modifier.combinedClickable(
              onClick = onOpenSettings,
              onLongClick = onUnlockGuestLock
            )
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
              Icon(Icons.Outlined.Lock, contentDescription = "只读锁", tint = AccentAmber, modifier = Modifier.size(13.dp))
              Text("只读", color = AccentAmber, fontSize = 11.sp)
            }
          }
        }
        IconButton(onClick = onStartCleanLock) {
          Icon(Icons.Outlined.CleaningServices, contentDescription = "擦屏锁定15秒", tint = TextMuted)
        }
        if (state.isRefreshing) {
          CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = AccentBlue)
        } else {
          IconButton(onClick = onRefresh) {
            Icon(Icons.Outlined.Refresh, contentDescription = "刷新", tint = TextPrimary)
          }
        }
        IconButton(onClick = onEnterNightClock) {
          Icon(Icons.Outlined.Bedtime, contentDescription = "夜间纯时钟", tint = AccentAmber)
        }
        IconButton(onClick = onTogglePureFrame) {
          Icon(Icons.Outlined.Layers, contentDescription = "浮动排布", tint = AccentBlue)
        }
        if (!state.config.guestLockEnabled) {
          IconButton(onClick = onOpenSettings) {
            Icon(Icons.Outlined.Settings, contentDescription = "设置", tint = TextPrimary)
          }
        }
      }
    }
  }
}

@Composable
private fun CalendarMonthDialog(
  events: List<AgendaEvent>,
  timerRunning: Boolean,
  timerRemainingSec: Int,
  timerLabel: String,
  onStartQuickTimer: (Int, String) -> Unit,
  onCancelQuickTimer: () -> Unit,
  onAddEvent: (String, String, String, EventRepeatRule) -> Unit,
  onEditEvent: (String, String, String, String, EventRepeatRule) -> Unit,
  onDeleteEvent: (String) -> Unit,
  onDismiss: () -> Unit
) {
  var currentMonth by remember { mutableStateOf(YearMonth.now()) }
  var selectedDate by remember { mutableStateOf(LocalDate.now()) }
  var showAddForm by remember { mutableStateOf(false) }
  var editingEventId by remember { mutableStateOf<String?>(null) }
  var newTitle by remember { mutableStateOf("") }
  var newDate by remember { mutableStateOf(LocalDate.now().toString()) }
  var newTime by remember { mutableStateOf("全天") }
  var newRepeatRule by remember { mutableStateOf(EventRepeatRule.NONE) }
  val haptic = LocalHapticFeedback.current
  val frameInteraction = remember { MutableInteractionSource() }
  val isFrameHovered by frameInteraction.collectIsHoveredAsState()
  val isFrameFocused by frameInteraction.collectIsFocusedAsState()
  var lastWheelStepMs by remember { mutableLongStateOf(0L) }
  val cells = remember(currentMonth, events) { CalendarSummary.buildMonthGrid(currentMonth, events) }
  val headers = listOf("一", "二", "三", "四", "五", "六", "日")
  val selectedDateEvents = remember(selectedDate, events) { events.filter { it.date == selectedDate } }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    DenseModalScope {
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = Color(0xFF0B1120),
      border = BorderStroke(1.dp, AccentBlue.copy(alpha = 0.42f)),
      modifier = Modifier
        .fillMaxWidth(0.96f)
        .fillMaxHeight(0.93f)
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        // 顶部栏
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = AccentBlue, modifier = Modifier.size(22.dp))
            Text("${currentMonth.year} 年 ${currentMonth.monthValue} 月 · 家庭日程与计时", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
          }
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            OutlinedButton(onClick = { currentMonth = currentMonth.minusMonths(1) }) {
              Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "上月", modifier = Modifier.size(16.dp))
              Text("上月", fontSize = 11.sp)
            }
            OutlinedButton(onClick = {
              val today = LocalDate.now()
              selectedDate = today
              currentMonth = YearMonth.from(today)
              newDate = today.toString()
            }) { Text("今天", fontSize = 11.sp) }
            OutlinedButton(onClick = { currentMonth = currentMonth.plusMonths(1) }) {
              Text("下月", fontSize = 11.sp)
              Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "下月", modifier = Modifier.size(16.dp))
            }
            FilterChip(
              selected = showAddForm,
              onClick = {
                if (showAddForm) {
                  editingEventId = null
                  newTitle = ""
                  newTime = "全天"
                  newRepeatRule = EventRepeatRule.NONE
                }
                newDate = selectedDate.toString()
                showAddForm = !showAddForm
              },
              leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null, tint = AccentBlue, modifier = Modifier.size(15.dp)) },
              label = { Text(if (showAddForm) "收起新建" else "新建日程", fontSize = 11.sp) }
            )
            TextButton(onClick = onDismiss) { Text("关闭", fontSize = 12.sp) }
          }
        }

        // 双栏主区：左月历网格 | 右日程与快捷计时
        Row(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFF0F172A),
            border = BorderStroke(0.8.dp, CardBorder),
            modifier = Modifier
              .weight(0.56f)
              .fillMaxHeight()
          ) {
            Column(
              modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
                .verticalScroll(rememberScrollState()),
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Row(modifier = Modifier.fillMaxWidth()) {
                headers.forEach { d ->
                  Text(d, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
              }
              cells.chunked(7).forEach { week ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                  week.forEach { cell ->
                    val isSelected = cell.date == selectedDate
                    val bg = when {
                      isSelected -> AccentBlue.copy(alpha = 0.34f)
                      cell.isToday -> AccentBlue.copy(alpha = 0.14f)
                      cell.hasEvent -> AccentPurple.copy(alpha = 0.16f)
                      else -> Color(0xFF141E33).copy(alpha = 0.45f)
                    }
                    Column(
                      modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(bg)
                        .then(if (isSelected) Modifier.border(1.2.dp, AccentBlue, RoundedCornerShape(10.dp)) else Modifier)
                        .clickable {
                          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                          selectedDate = cell.date
                          newDate = cell.date.toString()
                        }
                        .padding(vertical = 8.dp),
                      horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                      Text(
                        text = cell.date.dayOfMonth.toString(),
                        color = if (cell.inCurrentMonth) TextPrimary else TextMuted.copy(alpha = 0.4f),
                        fontSize = 14.sp,
                        fontWeight = if (cell.isToday || isSelected) FontWeight.Bold else FontWeight.Medium
                      )
                      Text(
                        text = cell.lunarLabel,
                        color = when {
                          cell.badgeLabel != null -> AccentAmber
                          cell.inCurrentMonth -> TextMuted
                          else -> TextMuted.copy(alpha = 0.35f)
                        },
                        fontSize = 10.sp,
                        maxLines = 1
                      )
                    }
                  }
                }
              }
            }
          }

          Column(
            modifier = Modifier
              .weight(0.44f)
              .fillMaxHeight()
              .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            if (showAddForm) {
              Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF17223B), border = BorderStroke(0.8.dp, AccentBlue.copy(alpha = 0.5f)), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(
                    value = newTitle,
                    onValueChange = { newTitle = it },
                    label = { Text(if (editingEventId != null) "修改日程名称" else "日程/倒计时名称（如：过生日）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                  )
                  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = newDate, onValueChange = { newDate = it }, label = { Text("日期 YYYY-MM-DD") }, singleLine = true, modifier = Modifier.weight(1.3f))
                    OutlinedTextField(value = newTime, onValueChange = { newTime = it }, label = { Text("时间") }, singleLine = true, modifier = Modifier.weight(0.7f))
                  }
                  Row(
                    modifier = Modifier.fillMaxWidth().horizontalWheelScrollRow(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                  ) {
                    EventRepeatRule.entries.forEach { rule ->
                      FilterChip(
                        selected = newRepeatRule == rule,
                        onClick = { newRepeatRule = rule },
                        label = { Text(rule.label, fontSize = 11.sp) }
                      )
                    }
                  }
                  Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = {
                      editingEventId = null
                      showAddForm = false
                    }) { Text("收起") }
                    Button(onClick = {
                      val cleanTitle = newTitle.trim()
                      val validDate = runCatching { LocalDate.parse(newDate.trim()) }.getOrNull()
                      val targetId = editingEventId
                      if (cleanTitle.isEmpty() || validDate == null) {
                        if (targetId != null) {
                          onEditEvent(targetId, newTitle, newDate, newTime.ifBlank { "全天" }, newRepeatRule)
                        } else {
                          onAddEvent(newTitle, newDate, newTime.ifBlank { "全天" }, newRepeatRule)
                        }
                        return@Button
                      }
                      haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                      if (targetId != null) {
                        onEditEvent(targetId, cleanTitle, validDate.toString(), newTime.ifBlank { "全天" }, newRepeatRule)
                      } else {
                        onAddEvent(cleanTitle, validDate.toString(), newTime.ifBlank { "全天" }, newRepeatRule)
                      }
                      editingEventId = null
                      newTitle = ""
                      newTime = "全天"
                      newRepeatRule = EventRepeatRule.NONE
                      showAddForm = false
                    }) { Text(if (editingEventId != null) "更新日程" else "保存日程") }
                  }
                }
              }
            }

            Surface(
              shape = RoundedCornerShape(14.dp),
              color = Color(0xFF131D33),
              border = BorderStroke(0.7.dp, CardBorder),
              modifier = Modifier.fillMaxWidth()
            ) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(CalendarSummary.describeDateDetail(selectedDate), color = AccentBlue, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                if (selectedDateEvents.isEmpty()) {
                  Text("当日无日程，点击右上角「新建日程」即可添加", color = TextMuted, fontSize = 11.sp)
                } else {
                  selectedDateEvents.forEach { ev ->
                    Text("• ${ev.title} (${ev.timeLabel})", color = TextPrimary, fontSize = 12.sp)
                  }
                }
              }
            }

            Surface(
              shape = RoundedCornerShape(14.dp),
              color = Color(0xFF131D33),
              border = BorderStroke(0.7.dp, CardBorder),
              modifier = Modifier.fillMaxWidth()
            ) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text("⏱ 桌面快捷计时器", color = AccentAmber, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                  if (timerRunning && timerRemainingSec > 0) {
                    TextButton(onClick = onCancelQuickTimer) {
                      Text(
                        text = String.format(Locale.US, "结束 %s (%02d:%02d)", timerLabel, timerRemainingSec / 60, timerRemainingSec % 60),
                        color = AccentRed,
                        fontSize = 11.sp
                      )
                    }
                  }
                }
                Row(
                  modifier = Modifier.horizontalWheelScrollRow(),
                  horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                  listOf(5 to "休息", 15 to "日常", 25 to "番茄专注", 45 to "事务").forEach { (mins, lbl) ->
                    FilterChip(
                      selected = timerRunning && timerLabel == lbl,
                      onClick = { onStartQuickTimer(mins, lbl); onDismiss() },
                      label = { Text("${mins}m $lbl", fontSize = 11.sp) }
                    )
                  }
                }
              }
            }

            if (events.isNotEmpty()) {
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF121C30),
                border = BorderStroke(0.7.dp, CardBorder),
                modifier = Modifier.fillMaxWidth()
              ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                  Text("近期日程与倒计时", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                  events.take(10).forEach { ev ->
                    Row(
                      modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .clickable {
                          currentMonth = YearMonth.from(ev.date)
                          selectedDate = ev.date
                          newDate = ev.date.toString()
                          if (ev.isCustom) {
                            editingEventId = ev.id
                            newTitle = ev.baseTitle
                            newTime = ev.timeLabel
                            newRepeatRule = ev.repeatRule
                            showAddForm = true
                          }
                        }
                        .padding(vertical = 3.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                      Text(
                        text = "• ${ev.date}  ${ev.title} (${ev.daysRemaining}天)",
                        fontSize = 12.sp,
                        color = if (ev.daysRemaining <= 3) AccentAmber else TextMuted,
                        modifier = Modifier.weight(1f)
                      )
                      if (ev.isCustom) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                          IconButton(
                            onClick = {
                              editingEventId = ev.id
                              newTitle = ev.baseTitle
                              newDate = ev.date.toString()
                              newTime = ev.timeLabel
                              newRepeatRule = ev.repeatRule
                              showAddForm = true
                            },
                            modifier = Modifier.size(26.dp)
                          ) {
                            Icon(Icons.Outlined.Edit, contentDescription = "编辑", tint = AccentBlue, modifier = Modifier.size(15.dp))
                          }
                          IconButton(onClick = { onDeleteEvent(ev.id) }, modifier = Modifier.size(26.dp)) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "删除", tint = AccentRed, modifier = Modifier.size(16.dp))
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
}

@Composable
private fun PcDetailModal(
  state: SourceState<PcMetrics>,
  pcHost: String,
  pcPort: Int,
  pcMacAddress: String,
  onSendCommand: (String, Int?) -> Unit,
  onSendWol: () -> Unit,
  onEditConfig: () -> Unit,
  onDismiss: () -> Unit
) {
  val fmt = remember { SimpleDateFormat("HH:mm:ss", Locale.CHINA) }
  var pcVolume by remember { mutableFloatStateOf(40f) }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    DenseModalScope {
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = Color(0xFF0B1120),
      border = BorderStroke(1.dp, AccentBlue.copy(alpha = 0.4f)),
      modifier = Modifier
        .fillMaxWidth(0.88f)
        .heightIn(max = rememberViewportMaxHeightDp(0.90f))
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(12.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.Computer, contentDescription = null, tint = AccentBlue, modifier = Modifier.size(22.dp))
            Text("Win PC 实时遥测与远程媒体控制", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
          }
          Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = onEditConfig) { Text("设置") }
            TextButton(onClick = onDismiss) { Text("关闭") }
          }
        }

        when (state) {
          is SourceState.Online -> {
            val d = state.data
            val validCpuTemp = d.cpu.tempCelsius?.takeIf { it > 0.0 }
            val validGpuTemp = d.gpu?.tempCelsius?.takeIf { it > 0.0 }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              EnergyStatTile(
                label = "主机与 CPU",
                value = "${d.cpu.usagePercent}%",
                sub = "${d.hostname} · ${validCpuTemp?.let { "${it}°C" } ?: "--"} · ${d.cpu.powerWatts ?: "--"}W",
                accent = AccentBlue,
                modifier = Modifier.weight(1f)
              )
              EnergyStatTile(
                label = "系统内存",
                value = "${d.memory.usagePercent}%",
                sub = "${d.memory.usedGb} / ${d.memory.totalGb} GB",
                accent = AccentPurple,
                modifier = Modifier.weight(1f)
              )
              EnergyStatTile(
                label = d.gpu?.name?.take(14) ?: "网络吞吐",
                value = d.gpu?.let { "${it.usagePercent}%" } ?: "↓${d.network.downloadMbps}M",
                sub = d.gpu?.let { "${validGpuTemp?.let { t -> "${t}°C" } ?: "--"} · ↑${d.network.uploadMbps}M" } ?: "↑${d.network.uploadMbps} Mbps",
                accent = AccentGreen,
                modifier = Modifier.weight(1f)
              )
            }

            Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF121C30), border = BorderStroke(0.7.dp, CardBorder), modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${d.cpu.name} · 更新时间 ${fmt.format(Date(state.updatedAtMs))}", fontSize = 11.sp, color = TextMuted)
                LinearProgressIndicator(progress = { (d.cpu.usagePercent / 100.0).toFloat().coerceIn(0f, 1f) }, color = AccentBlue, modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)))
                LinearProgressIndicator(progress = { (d.memory.usagePercent / 100.0).toFloat().coerceIn(0f, 1f) }, color = AccentPurple, modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)))
              }
            }

            Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF121C30), border = BorderStroke(0.7.dp, CardBorder), modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("媒体播放与电脑操作", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AccentBlue)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                  OutlinedButton(onClick = { onSendCommand("media_prev", null) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.SkipPrevious, contentDescription = "上一曲", modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("上一曲", fontSize = 11.sp)
                  }
                  OutlinedButton(onClick = { onSendCommand("media_play_pause", null) }, modifier = Modifier.weight(1.1f)) {
                    Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("播放/暂停", fontSize = 11.sp)
                  }
                  OutlinedButton(onClick = { onSendCommand("media_next", null) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.SkipNext, contentDescription = "下一曲", modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("下一曲", fontSize = 11.sp)
                  }
                  OutlinedButton(onClick = { onSendCommand("volume_mute", null) }, modifier = Modifier.weight(0.9f)) {
                    Icon(Icons.AutoMirrored.Outlined.VolumeOff, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("静音", fontSize = 11.sp)
                  }
                  OutlinedButton(onClick = { onSendCommand("lock_screen", null) }, modifier = Modifier.weight(0.9f)) {
                    Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("锁屏", fontSize = 11.sp)
                  }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = null, tint = AccentBlue, modifier = Modifier.size(18.dp))
                  Text("主音量 ${pcVolume.toInt()}%", fontSize = 12.sp, color = TextPrimary, modifier = Modifier.width(74.dp))
                  Slider(
                    value = pcVolume,
                    onValueChange = { pcVolume = it },
                    onValueChangeFinished = { onSendCommand("volume_set", pcVolume.toInt()) },
                    valueRange = 0f..100f,
                    modifier = Modifier.weight(1f)
                  )
                }
              }
            }
          }
          is SourceState.Offline -> {
            Text("连接断开：${state.reason}\n请确认 PC 端已启动代理，USB 调试请确认 adb reverse tcp:19800 已建立。", color = AccentAmber, fontSize = 13.sp)
            if (pcMacAddress.isNotBlank()) {
              Text("已配置网卡 MAC：$pcMacAddress", fontSize = 12.sp, color = TextMuted)
            }
            Button(onClick = onSendWol, modifier = Modifier.fillMaxWidth()) {
              Icon(Icons.Outlined.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text(if (pcMacAddress.isNotBlank()) "发送 WOL 魔术包远程开机" else "WOL 远程开机（需先配置 MAC）")
            }
          }
          else -> {
            Text("正在连接 $pcHost:$pcPort", color = TextMuted, fontSize = 13.sp)
            if (pcMacAddress.isNotBlank()) {
              Button(onClick = onSendWol, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("发送 WOL 开机 ($pcMacAddress)")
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
private fun PveDetailModal(
  state: SourceState<PveOverview>,
  config: com.framepad.data.settings.FramePadConfig,
  history: List<Float>,
  onRetry: () -> Unit,
  onEditConfig: () -> Unit,
  onDismiss: () -> Unit
) {
  var selectedNodeIdx by remember { mutableIntStateOf(0) }
  var runningOnly by remember { mutableStateOf(false) }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    DenseModalScope {
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = Color(0xFF0B1120),
      border = BorderStroke(1.dp, AccentBlue.copy(alpha = 0.42f)),
      modifier = Modifier
        .fillMaxWidth(0.95f)
        .fillMaxHeight(0.92f)
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.Dns, contentDescription = null, tint = AccentBlue, modifier = Modifier.size(22.dp))
            Text("Proxmox VE 集群运维详情", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
          }
          Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = onEditConfig) { Text("设置") }
            TextButton(onClick = onDismiss) { Text("关闭") }
          }
        }

        when (state) {
          is SourceState.Online -> {
            val nodes = state.data.nodes
            if (nodes.size > 1) {
              Row(
                modifier = Modifier.horizontalWheelScrollRow(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                nodes.forEachIndexed { idx, nodeItem ->
                  FilterChip(
                    selected = selectedNodeIdx == idx,
                    onClick = { selectedNodeIdx = idx },
                    label = { Text("${nodeItem.node} (${nodeItem.cpuPercent}%)", fontSize = 11.sp) }
                  )
                }
              }
            }
            val n = nodes.getOrNull(selectedNodeIdx.coerceIn(0, (nodes.size - 1).coerceAtLeast(0)))
            if (n != null) {
              Row(
                modifier = Modifier
                  .weight(1f)
                  .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
              ) {
                // 左栏：节点性能与存储池
                Column(
                  modifier = Modifier
                    .weight(0.42f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                  verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  val cpuColor = if (n.cpuPercent >= config.cpuAlertThresholdPct) AccentRed else AccentBlue
                  val memPct = if (n.memoryTotalGb > 0) (n.memoryUsedGb / n.memoryTotalGb * 100.0) else 0.0
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EnergyStatTile("节点 ${n.node}", "${n.cpuPercent}%", "Load ${n.load1m} · ${formatUptime(n.uptimeSec)}", cpuColor, Modifier.weight(1f))
                    EnergyStatTile("内存使用", "${round(memPct).toInt()}%", "${n.memoryUsedGb}/${n.memoryTotalGb} GB", AccentPurple, Modifier.weight(1f))
                  }
                  if (history.size >= 2) {
                    Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFF131C31), border = BorderStroke(0.6.dp, CardBorder), modifier = Modifier.fillMaxWidth()) {
                      Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("集群平均 CPU 趋势", fontSize = 11.sp, color = TextMuted)
                        SparklineChart(values = history, lineColor = AccentBlue, height = 34.dp)
                      }
                    }
                  }
                  if (n.storages.isNotEmpty()) {
                    Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFF121C30), border = BorderStroke(0.6.dp, CardBorder), modifier = Modifier.fillMaxWidth()) {
                      Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("存储池容量 (${n.storages.size})", color = AccentBlue, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        n.storages.forEach { st ->
                          val pct = if (st.totalGb > 0) (st.usedGb / st.totalGb * 100.0) else 0.0
                          val diskColor = if (pct >= config.diskAlertThresholdPct) AccentAmber else AccentGreen
                          Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                              Text("${st.storage} (${st.type})", fontSize = 11.sp, color = TextPrimary)
                              Text("${st.usedGb}/${st.totalGb} GB (${round(pct).toInt()}%)", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = diskColor)
                            }
                            LinearProgressIndicator(
                              progress = { (pct / 100.0).toFloat().coerceIn(0f, 1f) },
                              color = diskColor,
                              trackColor = Color(0xFF1E293B),
                              modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
                            )
                          }
                        }
                      }
                    }
                  }
                }

                // 右栏：虚拟机与容器网格
                Column(
                  modifier = Modifier
                    .weight(0.58f)
                    .fillMaxHeight(),
                  verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                  ) {
                    Text("虚拟机与容器 (${n.guests.count { it.status == "running" }}/${n.guests.size} 运行)", color = AccentBlue, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    FilterChip(
                      selected = runningOnly,
                      onClick = { runningOnly = !runningOnly },
                      label = { Text(if (runningOnly) "仅运行中" else "显示全部", fontSize = 11.sp) }
                    )
                  }
                  val filtered = if (runningOnly) n.guests.filter { it.status == "running" } else n.guests
                  LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 220.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                  ) {
                    items(filtered, key = { "${it.type}_${it.vmid}" }) { g ->
                      val isRun = g.status == "running"
                      Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isRun) Color(0xFF112238) else Color(0xFF111827),
                        border = BorderStroke(0.7.dp, if (isRun) AccentGreen.copy(alpha = 0.45f) else CardBorder),
                        modifier = Modifier.fillMaxWidth()
                      ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(g.name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text(if (isRun) "运行" else g.status, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (isRun) AccentGreen else TextMuted)
                          }
                          Text("${g.type.uppercase()} ${g.vmid} · CPU ${g.cpuPercent}% · ${g.memUsedGb}/${g.memMaxGb}G", fontSize = 10.sp, color = TextMuted)
                        }
                      }
                    }
                  }
                }
              }
            }
          }
          is SourceState.Offline -> {
            Text("PVE 连接异常：${state.reason}", color = AccentRed)
            OutlinedButton(onClick = onRetry) { Text("立即重连") }
          }
          else -> Text("尚未配置 PVE 地址或只读 Token。", color = TextMuted)
        }
      }
    }
    }
  }
}

private fun formatUptime(sec: Long): String {
  if (sec <= 0) return "--"
  val days = sec / 86400
  val hours = (sec % 86400) / 3600
  val mins = (sec % 3600) / 60
  return when {
    days > 0 -> "${days}天 ${hours}小时"
    hours > 0 -> "${hours}小时 ${mins}分"
    else -> "${mins}分钟"
  }
}

@Composable
private fun OmvDetailModal(
  state: SourceState<OmvOverview>,
  config: com.framepad.data.settings.FramePadConfig,
  history: List<Float>,
  initialSection: String = "all",
  onRetry: () -> Unit,
  onEditConfig: () -> Unit,
  onDismiss: () -> Unit
) {
  var selectedSection by remember(initialSection) { mutableStateOf(initialSection) }
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    DenseModalScope {
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = Color(0xFF0B1120),
      border = BorderStroke(1.dp, CardBorder),
      modifier = Modifier
        .fillMaxWidth(0.94f)
        .heightIn(max = rememberViewportMaxHeightDp(0.92f))
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.Storage, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(22.dp))
            Text("存储 NAS 运维详情", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
          }
          Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = onEditConfig) { Text("设置") }
            TextButton(onClick = onDismiss) { Text("关闭") }
          }
        }

        when (state) {
          is SourceState.Online -> if (!state.data.probeReady) {
            Text("NAS 管理页网络已连通，但探针端口（61208）尚未响应。", color = AccentAmber, fontSize = 13.sp)
            Text("请在目标节点确认 Glances 或 SNMP 聚合探针已启动（:61208），即可展示完整 CPU、硬盘温度与存储卷空间信息。", color = TextMuted, fontSize = 13.sp)
            OutlinedButton(onClick = onRetry) { Text("重新探测 :61208") }
          } else {
            val d = state.data
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
              listOf("all" to "全部视图", "temps" to "温度墙 (${d.sensors.size})", "volumes" to "存储卷 (${d.filesystems.size})").forEach { (key, lbl) ->
                FilterChip(
                  selected = selectedSection == key,
                  onClick = { selectedSection = key },
                  label = { Text(lbl, fontSize = 11.sp) }
                )
              }
            }
            if (selectedSection == "all") {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val cpuAlert = d.cpuPercent >= config.cpuAlertThresholdPct
                EnergyStatTile("NAS CPU", "${d.cpuPercent}%", "阈值 ${config.cpuAlertThresholdPct}%", if (cpuAlert) AccentRed else AccentGreen, Modifier.weight(1f))
                EnergyStatTile("系统内存", "${d.memPercent}%", "运行稳定", AccentBlue, Modifier.weight(1f))
                EnergyStatTile("网络吞吐", "↓${d.rxMbps}M", "↑${d.txMbps} Mbps", AccentPurple, Modifier.weight(1f))
              }
              if (history.size >= 2) {
                Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFF131C31), modifier = Modifier.fillMaxWidth()) {
                  Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("CPU 近期趋势曲线", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextMuted)
                    SparklineChart(values = history, lineColor = AccentGreen, height = 34.dp)
                  }
                }
              }
            }
            if ((selectedSection == "all" || selectedSection == "temps") && d.sensors.isNotEmpty()) {
              Text("硬盘与主板传感器温度墙", color = AccentBlue, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
              d.sensors.take(24).chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                  pair.forEach { s ->
                    val tColor = when {
                      s.valueC >= config.tempAlertThresholdC -> AccentRed
                      s.valueC >= config.tempAlertThresholdC - 10 -> AccentAmber
                      else -> AccentGreen
                    }
                    Surface(
                      shape = RoundedCornerShape(10.dp),
                      color = tColor.copy(alpha = 0.12f),
                      border = BorderStroke(0.6.dp, tColor.copy(alpha = 0.45f)),
                      modifier = Modifier.weight(1f)
                    ) {
                      Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                      ) {
                        Text(s.label, fontSize = 12.sp, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text("${s.valueC} °C", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = tColor)
                      }
                    }
                  }
                  if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
              }
            }
            if ((selectedSection == "all" || selectedSection == "volumes") && d.filesystems.isNotEmpty()) {
              Text("存储池与磁盘挂载容量", color = AccentBlue, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
              d.filesystems.forEach { fs ->
                val dColor = if (fs.percent >= config.diskAlertThresholdPct) AccentAmber else AccentGreen
                Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFF131C31), border = BorderStroke(0.6.dp, CardBorder), modifier = Modifier.fillMaxWidth()) {
                  Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                      Text(fs.mountPoint, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = TextPrimary, modifier = Modifier.weight(1f))
                      Text("${fs.usedTbOrGb} / ${fs.totalTbOrGb} (${fs.percent}%)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = dColor)
                    }
                    LinearProgressIndicator(
                      progress = { (fs.percent / 100.0).toFloat().coerceIn(0f, 1f) },
                      color = dColor,
                      trackColor = Color(0xFF1E293B),
                      modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(2.dp))
                    )
                  }
                }
              }
            }
          }
          is SourceState.Offline -> {
            Text("NAS 探针连接异常：${state.reason}", color = AccentRed)
            OutlinedButton(onClick = onRetry) { Text("立即重连") }
          }
          else -> Text("尚未配置 NAS 探针地址。", color = TextMuted)
        }
      }
    }
    }
  }
}

@Composable
private fun HaosDetailModal(
  state: SourceState<HaosOverview>,
  haosBaseUrl: String,
  haosToken: String,
  pinnedIds: Set<String>,
  battery: com.framepad.service.BatteryStatus,
  onToggleEntity: (String) -> Unit,
  onSetLightBrightness: (String, Int) -> Unit,
  onSetClimateTemp: (String, Double) -> Unit,
  onSetClimateMode: (String, String) -> Unit,
  onSetFanPercentage: (String, Int) -> Unit,
  onBroadcastXiaoAi: (List<String>, String) -> Unit,
  onTurnOffEntities: (List<String>, String) -> Unit,
  hasFloorplan: Boolean,
  onOpenFloorplan: () -> Unit,
  onOpenEnergy: () -> Unit,
  onOpenAppliances: (String) -> Unit = {},
  onTogglePin: (String) -> Unit,
  onEditConfig: () -> Unit,
  onDismiss: () -> Unit
) {
  var searchQuery by remember { mutableStateOf("") }
  var domainFilter by remember { mutableStateOf("ALL") }
  var selectedArea by remember { mutableStateOf<String?>(null) }
  var showBroadcast by remember { mutableStateOf(false) }
  var broadcastText by remember { mutableStateOf("") }
  var showCameras by remember { mutableStateOf(false) }
  var showEntityIds by remember { mutableStateOf(false) }
  var camRefreshTick by remember { mutableIntStateOf(0) }
  val haptic = LocalHapticFeedback.current

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    DenseModalScope {
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = Color(0xFF0B1120),
      border = BorderStroke(1.dp, AccentBlue.copy(alpha = 0.42f)),
      modifier = Modifier
        .fillMaxWidth(0.96f)
        .fillMaxHeight(0.94f)
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
      ) {
        // 顶部固定状态与工具栏
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f).horizontalWheelScrollRow()
          ) {
            Icon(Icons.Outlined.Home, contentDescription = null, tint = AccentBlue, modifier = Modifier.size(22.dp))
            Text("HAOS / 米家全屋控制台", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary, maxLines = 1, softWrap = false)
            if (state is SourceState.Online) {
              val d = state.data
              val activeAll = d.allControllable.count { it.isActive }
              BreathingStatusPill(
                text = "在线 ${d.allControllable.size} · 运行 $activeAll",
                color = if (activeAll > 0) AccentAmber else AccentGreen,
                pulse = activeAll > 0
              )
              if (d.indoorTempC != null || d.outdoorTempC != null) {
                Surface(shape = RoundedCornerShape(999.dp), color = Color(0xFF131D33), border = BorderStroke(0.6.dp, CardBorder)) {
                  Text(
                    text = listOfNotNull(
                      d.indoorTempC?.let { "室内 $it" },
                      d.indoorHumidityPct,
                      d.outdoorTempC?.let { "室外 $it" }
                    ).joinToString(" · "),
                    fontSize = 11.sp,
                    color = AccentBlue,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                  )
                }
              }
              if (d.energySummary != null) {
                Surface(
                  shape = RoundedCornerShape(999.dp),
                  color = AccentGreen.copy(alpha = 0.14f),
                  border = BorderStroke(0.6.dp, AccentGreen.copy(alpha = 0.45f)),
                  modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable(onClick = onOpenEnergy)
                ) {
                  Text(
                    text = "⚡ ${d.energySummary.totalPowerWatts.toInt()}W ›",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AccentGreen,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                  )
                }
              }
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onEditConfig) { Text("设置", fontSize = 12.sp) }
            TextButton(onClick = onDismiss) { Text("关闭", fontSize = 12.sp) }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth().horizontalWheelScrollRow(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          if (hasFloorplan) {
            FilterChip(
              selected = false,
              onClick = onOpenFloorplan,
              leadingIcon = { Icon(Icons.Outlined.Lightbulb, contentDescription = null, tint = AccentAmber, modifier = Modifier.size(14.dp)) },
              label = { Text("3D灯光户型图", fontSize = 11.sp) }
            )
          }
          if (state is SourceState.Online) {
            FilterChip(
              selected = false,
              onClick = { onOpenAppliances("spaces") },
              leadingIcon = { Icon(Icons.Outlined.Settings, contentDescription = null, tint = AccentBlue, modifier = Modifier.size(14.dp)) },
              label = { Text("家电精控中心", fontSize = 11.sp) }
            )
            if (state.data.speakers.isNotEmpty()) {
              FilterChip(
                selected = showBroadcast,
                onClick = { showBroadcast = !showBroadcast },
                leadingIcon = { Icon(Icons.Outlined.Campaign, contentDescription = null, modifier = Modifier.size(14.dp)) },
                label = { Text("小爱广播 (${state.data.speakers.size})", fontSize = 11.sp) }
              )
            }
            if (state.data.cameras.isNotEmpty()) {
              FilterChip(
                selected = showCameras,
                onClick = { showCameras = !showCameras },
                leadingIcon = { Icon(Icons.Outlined.Videocam, contentDescription = null, modifier = Modifier.size(14.dp)) },
                label = { Text("监控快照 (${state.data.cameras.size})", fontSize = 11.sp) }
              )
            }
          }
          FilterChip(
            selected = showEntityIds,
            onClick = { showEntityIds = !showEntityIds },
            label = { Text(if (showEntityIds) "隐藏实体ID" else "显示实体ID", fontSize = 11.sp) }
          )
        }

        when (state) {
          is SourceState.Online -> {
            val d = state.data
            if (d.securityAlerts.isNotEmpty()) {
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = AccentAmber.copy(alpha = 0.16f),
                border = BorderStroke(0.8.dp, AccentAmber.copy(alpha = 0.55f)),
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(10.dp))
                  .clickable { onOpenAppliances("spaces") }
              ) {
                Text(
                  text = "⚠ 安防/门窗状态提醒：${d.securityAlerts.joinToString(" · ")}（点击进入空间详情）›",
                  color = AccentAmber,
                  fontSize = 12.sp,
                  fontWeight = FontWeight.Medium,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
              }
            }

            val typeItems = remember(d.allControllable, pinnedIds) {
              listOf(
                Triple("ALL", "全部", d.allControllable.size),
                Triple("ACTIVE", "已开启", d.allControllable.count { it.isActive }),
                Triple("PINNED", "已固定", d.allControllable.count { it.entityId in pinnedIds }),
                Triple("light", "灯具", d.allControllable.count { it.domain == "light" }),
                Triple("switch", "开关插座", d.allControllable.count { it.domain == "switch" }),
                Triple("climate", "空调/风扇", d.allControllable.count { it.domain == "climate" || it.domain == "fan" })
              )
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("搜房间 / 设备...", fontSize = 11.sp) },
                singleLine = true,
                trailingIcon = if (searchQuery.isNotEmpty()) {
                  { TextButton(onClick = { searchQuery = "" }) { Text("✕", fontSize = 11.sp) } }
                } else null,
                modifier = Modifier.width(210.dp)
              )
              Row(
                modifier = Modifier.weight(1f).horizontalWheelScrollRow(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
              ) {
                typeItems.forEach { (key, label, cnt) ->
                  FilterChip(
                    selected = domainFilter == key,
                    onClick = { domainFilter = key },
                    label = { Text("$label ($cnt)", fontSize = 11.sp, maxLines = 1) }
                  )
                }
              }
            }

            Row(
              modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              // 左侧纯房间导航栏（顶部搜索与筛选移出后可同时显示更多房间）
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF0F172A),
                border = BorderStroke(0.8.dp, CardBorder),
                modifier = Modifier
                  .weight(0.20f)
                  .fillMaxHeight()
              ) {
                Column(
                  modifier = Modifier
                    .fillMaxSize()
                    .padding(7.dp),
                  verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                  Text("房间分区", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = AccentBlue)

                  val areaStats = remember(d.allControllable, d.areas) {
                    val grouped = d.allControllable.groupBy { it.areaName?.takeIf { a -> a.isNotBlank() } ?: "未分区" }
                    val orderedAreas = buildList {
                      d.areas.forEach { if (grouped.containsKey(it)) add(it) }
                      grouped.keys.filter { it !in d.areas && it != "未分区" }.sorted().forEach { add(it) }
                      if (grouped.containsKey("未分区")) add("未分区")
                    }
                    orderedAreas.map { a ->
                      val list = grouped[a].orEmpty()
                      Triple(a, list.count { it.isActive }, list.size)
                    }
                  }

                  Column(
                    modifier = Modifier
                      .weight(1f)
                      .fillMaxWidth()
                      .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                  ) {
                    val totalActive = d.allControllable.count { it.isActive }
                    Surface(
                      shape = RoundedCornerShape(8.dp),
                      color = if (selectedArea == null) AccentBlue.copy(alpha = 0.22f) else Color(0xFF141E33),
                      border = BorderStroke(
                        if (selectedArea == null) 1.dp else 0.5.dp,
                        if (selectedArea == null) AccentBlue else CardBorder
                      ),
                      modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { selectedArea = null }
                    ) {
                      Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                      ) {
                        Text("全部房间", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                        Text(
                          text = if (totalActive > 0) "亮$totalActive/${d.allControllable.size}" else "${d.allControllable.size}",
                          fontSize = 10.sp,
                          color = if (totalActive > 0) AccentAmber else TextMuted
                        )
                      }
                    }

                    areaStats.forEach { (area, activeCnt, totalCnt) ->
                      val isSel = selectedArea == area
                      Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isSel) AccentBlue.copy(alpha = 0.22f) else Color(0xFF141E33),
                        border = BorderStroke(
                          if (isSel) 1.dp else 0.5.dp,
                          if (isSel) AccentBlue else if (activeCnt > 0) AccentAmber.copy(alpha = 0.45f) else CardBorder
                        ),
                        modifier = Modifier
                          .fillMaxWidth()
                          .clip(RoundedCornerShape(8.dp))
                          .clickable { selectedArea = if (isSel) null else area }
                      ) {
                        Row(
                          modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                          horizontalArrangement = Arrangement.SpaceBetween,
                          verticalAlignment = Alignment.CenterVertically
                        ) {
                          Text(area, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                          Text(
                            text = if (activeCnt > 0) "亮$activeCnt/$totalCnt" else "$totalCnt",
                            fontSize = 10.sp,
                            fontWeight = if (activeCnt > 0) FontWeight.Bold else FontWeight.Normal,
                            color = if (activeCnt > 0) AccentAmber else TextMuted
                          )
                        }
                      }
                    }
                  }

                  val areaTarget = selectedArea
                  val activeLightAndSwitchIds = d.allControllable
                    .filter { ent ->
                      val entArea = ent.areaName?.takeIf { it.isNotBlank() } ?: "未分区"
                      (areaTarget == null || entArea == areaTarget) &&
                        ent.domain in setOf("light", "switch") &&
                        ent.isActive
                    }
                    .map { it.entityId }
                  OutlinedButton(
                    enabled = activeLightAndSwitchIds.isNotEmpty(),
                    onClick = {
                      onTurnOffEntities(
                        activeLightAndSwitchIds,
                        areaTarget?.let { "$it 已开设备" } ?: "全屋已开灯/开关"
                      )
                    },
                    modifier = Modifier.fillMaxWidth()
                  ) {
                    Icon(Icons.Outlined.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                      text = if (areaTarget != null) "关闭$areaTarget (${activeLightAndSwitchIds.size})" else "全屋关灯/开关 (${activeLightAndSwitchIds.size})",
                      fontSize = 11.sp,
                      maxLines = 1
                    )
                  }
                  val battLine = if (battery.hasBattery && battery.levelPercent >= 0) {
                    "平板电量 ${battery.levelPercent}% · 存在：${d.isOccupied?.let { if (it) "有人" else "无人" } ?: "未设"}"
                  } else {
                    "常供电 · 存在：${d.isOccupied?.let { if (it) "有人" else "无人" } ?: "未设"}"
                  }
                  Text(battLine, fontSize = 10.sp, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
              }

              // 右侧主控面板
              Column(
                modifier = Modifier
                  .weight(0.76f)
                  .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                if (showBroadcast && d.speakers.isNotEmpty()) {
                  Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFF13203A), border = BorderStroke(0.7.dp, AccentBlue.copy(alpha = 0.4f)), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                      Text("小爱全屋语音广播（${d.speakers.size} 台音箱）", fontSize = 12.sp, color = AccentBlue, fontWeight = FontWeight.SemiBold)
                      Row(
                        modifier = Modifier.horizontalWheelScrollRow(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                      ) {
                        listOf("开饭啦！", "准备休息关灯啦", "出门记得带钥匙", "有快递/门铃请留意").forEach { phrase ->
                          FilterChip(
                            selected = false,
                            onClick = { onBroadcastXiaoAi(d.speakers.map { it.entityId }, phrase) },
                            label = { Text(phrase, fontSize = 11.sp) }
                          )
                        }
                      }
                      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                          value = broadcastText,
                          onValueChange = { broadcastText = it },
                          placeholder = { Text("输入自定义广播内容...", fontSize = 11.sp) },
                          singleLine = true,
                          modifier = Modifier.weight(1f)
                        )
                        Button(
                          enabled = broadcastText.isNotBlank(),
                          onClick = {
                            onBroadcastXiaoAi(d.speakers.map { it.entityId }, broadcastText)
                            broadcastText = ""
                          }
                        ) { Text("全屋播报", fontSize = 11.sp) }
                      }
                    }
                  }
                }

                if (showCameras && d.cameras.isNotEmpty()) {
                  val ctx = LocalContext.current
                  val cleanBase = remember(haosBaseUrl) {
                    val t = haosBaseUrl.trim().trimEnd('/')
                    if (t.startsWith("http://", true) || t.startsWith("https://", true)) t else "http://$t"
                  }
                  Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFF13203A), border = BorderStroke(0.7.dp, CardBorder), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("实时监控快照 (${d.cameras.size})", fontSize = 12.sp, color = AccentBlue, fontWeight = FontWeight.SemiBold)
                        TextButton(onClick = { camRefreshTick++ }) { Text("刷新画面", fontSize = 11.sp) }
                      }
                      Row(modifier = Modifier.horizontalWheelScrollRow(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        d.cameras.take(4).forEach { cam ->
                          Column(modifier = Modifier.width(240.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("${cam.friendlyName} (${cam.state})", fontSize = 11.sp, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val snapUrl = "$cleanBase/api/camera_proxy/${cam.entityId}?_ts=$camRefreshTick"
                            AsyncImage(
                              model = ImageRequest.Builder(ctx)
                                .data(snapUrl)
                                .apply { if (haosToken.isNotBlank()) addHeader("Authorization", "Bearer $haosToken") }
                                .build(),
                              contentDescription = cam.friendlyName,
                              contentScale = ContentScale.Crop,
                              modifier = Modifier
                                .fillMaxWidth()
                                .height(128.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF0B1120))
                            )
                          }
                        }
                      }
                    }
                  }
                }

                // 大家电实时速览胶囊条（仅全屋概览时显示一行紧凑胶囊，点击直达精细操控页）
                if (selectedArea == null && domainFilter == "ALL" && searchQuery.isBlank()) {
                  d.appliances?.items?.takeIf { it.isNotEmpty() }?.let { apList ->
                    Row(
                      modifier = Modifier.horizontalWheelScrollRow(),
                      horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                      apList.forEach { ap ->
                        val targetTab = when (ap.category) {
                          "heater", "washer", "yuba", "kitchen_stove" -> ap.category
                          "printer" -> "printer_env"
                          "ups" -> "spaces"
                          else -> null
                        }
                        Surface(
                          shape = RoundedCornerShape(10.dp),
                          color = if (ap.isActive) Color(0xFF1A2B45) else Color(0xFF111A2E),
                          border = BorderStroke(0.7.dp, if (ap.isActive) AccentAmber.copy(alpha = 0.6f) else CardBorder),
                          modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = targetTab != null) {
                              if (targetTab != null) onOpenAppliances(targetTab)
                            }
                        ) {
                          Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                          ) {
                            Text(ap.title, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                            Text(ap.statusText, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (ap.isActive) AccentAmber else AccentGreen)
                          }
                        }
                      }
                    }
                  }
                }

                val q = searchQuery.trim()
                val filtered = remember(d.allControllable, selectedArea, domainFilter, q, pinnedIds) {
                  d.allControllable.filter { ent ->
                    val entArea = ent.areaName?.takeIf { it.isNotBlank() } ?: "未分区"
                    val matchArea = selectedArea == null || entArea == selectedArea
                    val matchDomain = when (domainFilter) {
                      "PINNED" -> ent.entityId in pinnedIds
                      "ACTIVE" -> ent.isActive
                      "climate" -> ent.domain == "climate" || ent.domain == "fan"
                      "ALL" -> true
                      else -> ent.domain == domainFilter
                    }
                    val matchText = q.isEmpty() ||
                      ent.friendlyName.contains(q, ignoreCase = true) ||
                      ent.entityId.contains(q, ignoreCase = true) ||
                      entArea.contains(q, ignoreCase = true)
                    matchArea && matchDomain && matchText
                  }.sortedWith(
                    compareByDescending<com.framepad.data.haos.HaosControlEntity> { it.isActive }
                      .thenByDescending { it.entityId in pinnedIds }
                      .thenBy {
                        when (it.domain) {
                          "climate" -> 0
                          "light" -> 1
                          "fan" -> 2
                          else -> 3
                        }
                      }
                      .thenBy { it.friendlyName }
                  )
                }

                val groupedSections = remember(filtered, d.areas) {
                  val byArea = filtered.groupBy { it.areaName?.takeIf { a -> a.isNotBlank() } ?: "未分区" }
                  byArea.entries.sortedWith(
                    compareByDescending<Map.Entry<String, List<com.framepad.data.haos.HaosControlEntity>>> { entry ->
                      entry.value.count { it.isActive }
                    }.thenBy { entry ->
                      val idx = d.areas.indexOf(entry.key)
                      if (idx >= 0) idx else 999
                    }.thenBy { it.key }
                  )
                }

                if (filtered.isEmpty()) {
                  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("没有符合当前房间或搜索条件的设备", color = TextMuted, fontSize = 13.sp)
                  }
                } else {
                  LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 195.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxSize()
                  ) {
                    groupedSections.forEach { (areaName, areaList) ->
                      if (selectedArea == null) {
                        item(
                          key = "hdr_$areaName",
                          span = { GridItemSpan(maxLineSpan) }
                        ) {
                          val areaActiveIds = areaList.filter { it.isActive && it.domain in setOf("light", "switch") }.map { it.entityId }
                          Row(
                            modifier = Modifier
                              .fillMaxWidth()
                              .padding(top = 4.dp, bottom = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                          ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                              Text("📍 $areaName", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AccentBlue)
                              val activeInRoom = areaList.count { it.isActive }
                              Text(
                                text = if (activeInRoom > 0) "开启 $activeInRoom / ${areaList.size}" else "${areaList.size} 台设备",
                                fontSize = 11.sp,
                                color = if (activeInRoom > 0) AccentAmber else TextMuted
                              )
                            }
                            if (areaActiveIds.isNotEmpty()) {
                              TextButton(
                                onClick = { onTurnOffEntities(areaActiveIds, "$areaName 已开开关") },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                              ) {
                                Text("一键全关 (${areaActiveIds.size})", fontSize = 11.sp, color = AccentAmber)
                              }
                            }
                          }
                        }
                      }

                      items(areaList, key = { it.entityId }) { ent ->
                        HaosGridDeviceCard(
                          ent = ent,
                          areaLabel = areaName,
                          isPinned = ent.entityId in pinnedIds,
                          showEntityId = showEntityIds,
                          onToggle = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleEntity(ent.entityId)
                          },
                          onTogglePin = { onTogglePin(ent.entityId) },
                          onSetBrightness = { pct -> onSetLightBrightness(ent.entityId, pct) },
                          onSetClimateTemp = { t -> onSetClimateTemp(ent.entityId, t) },
                          onSetClimateMode = { m -> onSetClimateMode(ent.entityId, m) },
                          onSetFanPct = { pct -> onSetFanPercentage(ent.entityId, pct) }
                        )
                      }
                    }
                  }
                }
              }
            }
          }
          is SourceState.Offline -> Text("HAOS 连接异常：${state.reason}", color = AccentAmber, fontSize = 13.sp)
          else -> Text("请配置 HAOS 地址与 Long-Lived Access Token。", color = TextMuted, fontSize = 13.sp)
        }
      }
    }
    }
  }
}

@Composable
private fun HaosGridDeviceCard(
  ent: com.framepad.data.haos.HaosControlEntity,
  areaLabel: String,
  isPinned: Boolean,
  showEntityId: Boolean,
  onToggle: () -> Unit,
  onTogglePin: () -> Unit,
  onSetBrightness: (Int) -> Unit,
  onSetClimateTemp: (Double) -> Unit,
  onSetClimateMode: (String) -> Unit,
  onSetFanPct: (Int) -> Unit
) {
  val cleanName = remember(ent.friendlyName, areaLabel) {
    var s = ent.friendlyName.trim()
    if (areaLabel != "未分区" && s.startsWith(areaLabel) && s.length > areaLabel.length + 1) {
      val rest = s.removePrefix(areaLabel).trim()
      if (rest.length >= 2) s = rest
    }
    s = s.replace(Regex("""\s+开关\s+开关状态$"""), " 开关")
      .replace(Regex("""\s+开关状态$"""), "")
      .replace(Regex("""\s+开关$"""), "")
      .replace("空调空调", "空调")
      .trim()
    s.ifBlank { ent.friendlyName }
  }
  val activeTint = when (ent.domain) {
    "light" -> AccentAmber
    "climate" -> AccentBlue
    "fan" -> AccentGreen
    else -> AccentGreen
  }
  val domainIcon = when (ent.domain) {
    "light" -> Icons.Outlined.Lightbulb
    "climate" -> Icons.Outlined.AcUnit
    "fan" -> Icons.Outlined.Air
    else -> Icons.Outlined.Bolt
  }

  Surface(
    shape = RoundedCornerShape(11.dp),
    color = if (ent.isActive) activeTint.copy(alpha = 0.11f) else Color(0xFF121C30),
    border = BorderStroke(
      if (ent.isActive) 1.dp else 0.7.dp,
      if (ent.isActive) activeTint.copy(alpha = 0.6f) else CardBorder
    ),
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(11.dp))
      .clickable(onClick = onToggle)
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
          modifier = Modifier.weight(1f)
        ) {
          Icon(
            domainIcon,
            contentDescription = null,
            tint = if (ent.isActive) activeTint else TextMuted,
            modifier = Modifier.size(15.dp)
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = cleanName,
              fontSize = 12.sp,
              fontWeight = FontWeight.SemiBold,
              color = TextPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            val subTxt = buildList {
              if (ent.isActive) add("运行中") else add("已关闭")
              ent.brightnessPct?.takeIf { ent.isActive && ent.domain == "light" }?.let { add("${it}%") }
              ent.extraLabel?.takeIf { it.isNotBlank() }?.let { add(it) }
              if (showEntityId) add(ent.entityId)
            }.joinToString(" · ")
            Text(
              text = subTxt,
              fontSize = 10.sp,
              color = if (ent.isActive) activeTint else TextMuted,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(onClick = onTogglePin, modifier = Modifier.size(30.dp)) {
            Icon(
              Icons.Outlined.PushPin,
              contentDescription = "固定到底部栏",
              tint = if (isPinned) AccentBlue else TextMuted.copy(alpha = 0.7f),
              modifier = Modifier.size(15.dp)
            )
          }
          Switch(
            checked = ent.isActive,
            onCheckedChange = { onToggle() }
          )
        }
      }

      if (ent.domain == "light") {
        var sliderPct by remember(ent.entityId, ent.brightnessPct, ent.state) {
          mutableFloatStateOf((ent.brightnessPct ?: if (ent.isActive) 100 else 0).toFloat())
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Slider(
            value = sliderPct,
            onValueChange = { sliderPct = it },
            onValueChangeFinished = { onSetBrightness(sliderPct.toInt()) },
            valueRange = 0f..100f,
            modifier = Modifier.weight(1f).height(24.dp)
          )
          listOf(20, 60, 100).forEach { p ->
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = if (ent.isActive && kotlin.math.abs(sliderPct - p) <= 8f) AccentAmber.copy(alpha = 0.25f) else Color(0xFF1A253B),
              modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable {
                sliderPct = p.toFloat()
                onSetBrightness(p)
              }
            ) {
              Text("${p}%", fontSize = 10.sp, color = TextPrimary, modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
            }
          }
        }
      } else if (ent.domain == "climate") {
        val curTarget = ent.targetTempC ?: 24.0
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          val roomTxt = ent.currentTempC?.let { "室温${String.format(Locale.US, "%.1f", it)}° → " }.orEmpty()
          Text(roomTxt, fontSize = 11.sp, color = TextMuted)
          OutlinedButton(
            onClick = { onSetClimateTemp(curTarget - 1.0) },
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
            modifier = Modifier.height(26.dp)
          ) { Text("-", fontSize = 13.sp) }
          Text("${String.format(Locale.US, "%.1f", curTarget)}°C", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AccentBlue)
          OutlinedButton(
            onClick = { onSetClimateTemp(curTarget + 1.0) },
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
            modifier = Modifier.height(26.dp)
          ) { Text("+", fontSize = 13.sp) }
        }
        if (ent.hvacModes.isNotEmpty()) {
          Row(
            modifier = Modifier.horizontalWheelScrollRow(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            ent.hvacModes.forEach { m ->
              val lbl = when (m.lowercase()) {
                "off" -> "关机"
                "cool" -> "制冷"
                "heat" -> "制热"
                "auto" -> "自动"
                "dry" -> "除湿"
                "fan_only" -> "送风"
                "heat_cool" -> "冷暖"
                else -> m
              }
              FilterChip(
                selected = ent.state.equals(m, ignoreCase = true),
                onClick = { onSetClimateMode(m) },
                label = { Text(lbl, fontSize = 10.sp) }
              )
            }
          }
        }
      } else if (ent.domain == "fan" && ent.fanPercentage != null) {
        var fanPct by remember(ent.entityId, ent.fanPercentage, ent.state) {
          mutableFloatStateOf((if (ent.isActive) ent.fanPercentage else 0).toFloat())
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Text("风速 ${fanPct.toInt()}%", fontSize = 11.sp, color = AccentGreen, modifier = Modifier.width(56.dp))
          Slider(
            value = fanPct,
            onValueChange = { fanPct = it },
            onValueChangeFinished = { onSetFanPct(fanPct.toInt()) },
            valueRange = 0f..100f,
            modifier = Modifier.weight(1f).height(24.dp)
          )
        }
      }
    }
  }
}

@Composable
private fun FloorplanLightsModal(
  floorplanYaml: String,
  haosState: SourceState<HaosOverview>,
  onToggleEntity: (String) -> Unit,
  onTurnOffEntities: (List<String>, String) -> Unit,
  onEditConfig: () -> Unit,
  onDismiss: () -> Unit
) {
  val parsed = remember(floorplanYaml) { FloorplanParser.parse(floorplanYaml) }
  val isCustomFloorplan = remember(parsed) {
    val bg = parsed?.backgroundImageUrl?.lowercase().orEmpty()
    parsed != null && bg.isNotBlank() && "pmt_bright" !in bg && "pmt_dark" !in bg
  }
  var custom3DModel by remember(parsed?.backgroundImageUrl) { mutableStateOf<Floorplan3DModel?>(null) }
  val has3DModel = !isCustomFloorplan || custom3DModel != null
  val active3DModel = if (isCustomFloorplan) (custom3DModel ?: Floorplan3DScene.defaultModel) else Floorplan3DScene.defaultModel
  val haosData = (haosState as? SourceState.Online)?.data ?: (haosState as? SourceState.Offline)?.lastData
  val entityStates = haosData?.entityStates.orEmpty()
  var showLabels by remember { mutableStateOf(true) }
  var mode3d by remember(isCustomFloorplan) { mutableStateOf(!isCustomFloorplan) }
  LaunchedEffect(parsed?.backgroundImageUrl, isCustomFloorplan) {
    if (!isCustomFloorplan) {
      custom3DModel = null
      return@LaunchedEffect
    }
    val bgUrl = parsed?.backgroundImageUrl.orEmpty()
    if (!bgUrl.startsWith("http://", true) && !bgUrl.startsWith("https://", true)) return@LaunchedEffect
    val sceneUrl = bgUrl.substringBeforeLast('/') + "/scene-3d.json"
    val loaded = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
      runCatching {
        val req = okhttp3.Request.Builder().url(sceneUrl).build()
        com.framepad.data.network.HttpClientFactory.shared.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) null else resp.body?.string()?.let(Floorplan3DScene::fromJson)
        }
      }.getOrNull()
    }
    custom3DModel = loaded
    if (loaded != null) {
      mode3d = true
    }
  }
  var yawDeg by remember { mutableFloatStateOf(-28f) }
  var pitchDeg by remember { mutableFloatStateOf(38f) }
  var zoom3d by remember { mutableFloatStateOf(1.05f) }
  var filterThemeIdx by remember { mutableIntStateOf(0) } // 0: 原图精修, 1: 蓝调星夜, 2: 暖金护眼
  var bgRatio by remember { mutableFloatStateOf(0.9695f) }
  val ctx = LocalContext.current

  val animZoom by animateFloatAsState(
    targetValue = zoom3d,
    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
    label = "fp_zoom"
  )

  val colorFilter = remember(filterThemeIdx) {
    when (filterThemeIdx) {
      1 -> ColorFilter.colorMatrix(
        ColorMatrix(
          floatArrayOf(
            0.78f, 0f, 0f, 0f, 0f,
            0f, 0.96f, 0f, 0f, 4f,
            0f, 0f, 1.25f, 0f, 14f,
            0f, 0f, 0f, 1f, 0f
          )
        )
      )
      2 -> ColorFilter.colorMatrix(
        ColorMatrix(
          floatArrayOf(
            1.15f, 0f, 0f, 0f, 8f,
            0f, 1.02f, 0f, 0f, 4f,
            0f, 0f, 0.82f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
          )
        )
      )
      else -> null
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    DenseModalScope {
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = Color(0xFF070B15),
      border = BorderStroke(1.dp, AccentBlue.copy(alpha = 0.28f)),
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
        if (parsed == null) {
          Text("全屋 3D 灯光户型图", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
          Text("尚未配置或无法解析 picture-elements YAML，请在设置 → HAOS/调光 中粘贴。", color = TextMuted, fontSize = 13.sp)
          Spacer(Modifier.weight(1f))
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onEditConfig) { Text("去配置") }
            TextButton(onClick = onDismiss) { Text("关闭") }
          }
        } else {
          val resolvedElements = remember(parsed, entityStates) {
            parsed.elements.map { el ->
              val resolvedId = FloorplanParser.resolveEntityId(el.entityId, entityStates)
              val stateStr = entityStates[resolvedId] ?: "off"
              val isOn = stateStr.equals("on", ignoreCase = true)
              Triple(el, resolvedId, isOn)
            }
          }
          val onIds = resolvedElements.filter { it.third }.map { it.second }

          // Top toolbar
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Outlined.Lightbulb, contentDescription = null, tint = AccentAmber, modifier = Modifier.size(20.dp))
              Text(if (mode3d) "全屋 3D 立体控灯" else "全屋 2D 灯光平面", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
              BreathingStatusPill(
                text = if (onIds.isNotEmpty()) "亮灯 ${onIds.size}/${resolvedElements.size}" else "全灭 (${resolvedElements.size})",
                color = if (onIds.isNotEmpty()) AccentAmber else AccentBlue,
                pulse = onIds.isNotEmpty()
              )
              haosData?.energySummary?.let { eng ->
                BreathingStatusPill("⚡ ${eng.totalPowerWatts.toInt()}W", AccentGreen, pulse = false)
              }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
              if (has3DModel) {
                FilterChip(
                  selected = mode3d,
                  onClick = { mode3d = !mode3d },
                  label = { Text(if (mode3d) "真 3D 立体" else "2D 俯视", fontSize = 11.sp) }
                )
              }
              if (mode3d) {
                FilterChip(
                  selected = false,
                  onClick = { zoom3d = (zoom3d - 0.15f).coerceIn(0.65f, 1.85f) },
                  label = { Text("缩小", fontSize = 11.sp) }
                )
                FilterChip(
                  selected = false,
                  onClick = { zoom3d = (zoom3d + 0.15f).coerceIn(0.65f, 1.85f) },
                  label = { Text("放大", fontSize = 11.sp) }
                )
                FilterChip(
                  selected = false,
                  onClick = { yawDeg = -28f; pitchDeg = 38f; zoom3d = 1.05f },
                  label = { Text("回正", fontSize = 11.sp) }
                )
              } else {
                FilterChip(
                  selected = filterThemeIdx != 0,
                  onClick = { filterThemeIdx = (filterThemeIdx + 1) % 3 },
                  label = {
                    Text(when (filterThemeIdx) { 1 -> "深海蓝图"; 2 -> "暖金护眼"; else -> "高清原彩" }, fontSize = 11.sp)
                  }
                )
              }
              FilterChip(
                selected = showLabels,
                onClick = { showLabels = !showLabels },
                label = { Text("标签", fontSize = 11.sp) }
              )
              TextButton(onClick = onDismiss) { Text("关闭") }
            }
          }

          // Main 2-column stage: Left 68% Interactive 3D Floorplan | Right 32% Glass Scene & Bulb Sidebar
          Row(
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            if (mode3d) {
              True3DFloorplanStage(
                lamps = resolvedElements,
                yawDeg = yawDeg,
                pitchDeg = pitchDeg,
                zoom = animZoom,
                showLabels = showLabels,
                onOrbitDrag = { dx, dy ->
                  yawDeg -= dx * 0.35f
                  pitchDeg = (pitchDeg + dy * 0.25f).coerceIn(16f, 82f)
                },
                onWheelZoom = { dZoom ->
                  zoom3d = (zoom3d + dZoom).coerceIn(0.65f, 1.85f)
                },
                onToggleEntity = onToggleEntity,
                sceneModel = active3DModel,
                modifier = Modifier
                  .weight(0.68f)
                  .fillMaxHeight()
              )
            } else {
              // Left 2D interactive floorplan canvas
              Box(
                modifier = Modifier
                  .weight(0.68f)
                  .fillMaxHeight()
                  .clip(RoundedCornerShape(16.dp))
                  .background(
                    Brush.radialGradient(
                      listOf(Color(0xFF0E182E), Color(0xFF060A14), Color(0xFF03050A))
                    )
                  )
                  .border(0.8.dp, CardBorder, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
              ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                  val step = 34.dp.toPx()
                  var x = step
                  while (x < size.width) {
                    var y = step
                    while (y < size.height) {
                      drawCircle(
                        color = Color(0xFF38BDF8).copy(alpha = 0.08f),
                        radius = 1.1f,
                        center = Offset(x, y)
                      )
                      y += step
                    }
                    x += step
                  }
                }

                BoxWithConstraints(
                  modifier = Modifier
                    .fillMaxHeight(0.96f)
                    .aspectRatio(bgRatio, matchHeightConstraintsFirst = true)
                ) {
                  val wPx = constraints.maxWidth.toFloat()
                  val hPx = constraints.maxHeight.toFloat()

                  if (parsed.backgroundImageUrl.isNotBlank()) {
                    AsyncImage(
                      model = ImageRequest.Builder(ctx)
                        .data(parsed.backgroundImageUrl)
                        .build(),
                      contentDescription = "全屋2D户型图",
                      contentScale = ContentScale.Fit,
                      colorFilter = colorFilter,
                      onSuccess = { result ->
                        val dw = result.result.drawable.intrinsicWidth
                        val dh = result.result.drawable.intrinsicHeight
                        if (dw > 0 && dh > 0) bgRatio = dw.toFloat() / dh.toFloat()
                      },
                      modifier = Modifier.fillMaxSize()
                    )
                  }

                  resolvedElements.filter { it.third }.forEach { (el, _, _) ->
                    val spillSizeDp = (maxWidth * 0.28f)
                    val spillPx = wPx * 0.28f
                    val cx = (el.leftPct / 100f) * wPx
                    val cy = (el.topPct / 100f) * hPx
                    Box(
                      modifier = Modifier
                        .offset {
                          IntOffset(
                            x = (cx - spillPx / 2f).roundToInt(),
                            y = (cy - spillPx / 2f).roundToInt()
                          )
                        }
                        .size(spillSizeDp)
                        .background(
                          Brush.radialGradient(
                            listOf(
                              Color(0x66FBBF24),
                              Color(0x28F59E0B),
                              Color(0x0CF59E0B),
                              Color.Transparent
                            )
                          ),
                          shape = CircleShape
                        )
                    )
                  }

                  resolvedElements.forEach { (el, resolvedId, isOn) ->
                    val iconSizeDp = ((el.widthPct / 100f) * maxWidth.value).coerceIn(28f, 52f).dp
                    val iconPx = ((el.widthPct / 100f) * wPx).coerceIn(48f, 115f)
                    val cx = (el.leftPct / 100f) * wPx
                    val cy = (el.topPct / 100f) * hPx
                    val imgUrl = if (isOn && el.onImageUrl.isNotBlank()) el.onImageUrl else el.offImageUrl
                    val labelAbove = el.topPct > 84f

                    Column(
                      horizontalAlignment = Alignment.CenterHorizontally,
                      modifier = Modifier
                        .offset {
                          IntOffset(
                            x = (cx - iconPx / 2f).roundToInt(),
                            y = (cy - iconPx / 2f - (if (labelAbove && showLabels) 18.dp.roundToPx() else 0)).roundToInt()
                          )
                        }
                        .requiredWidth(iconSizeDp)
                        .clickable { onToggleEntity(resolvedId) }
                    ) {
                      if (showLabels && labelAbove) {
                        Box(modifier = Modifier.wrapContentWidth(Alignment.CenterHorizontally, unbounded = true)) {
                          FloorplanGlassLabel(name = el.name, isOn = isOn)
                        }
                      }
                      Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                          .size(iconSizeDp)
                          .clip(CircleShape)
                          .background(
                            if (isOn) {
                              Brush.radialGradient(
                                listOf(Color(0xCCFBBF24), Color(0x44F59E0B), Color.Transparent)
                              )
                            } else {
                              Brush.radialGradient(listOf(Color(0x660B1120), Color.Transparent))
                            }
                          )
                          .then(
                            if (isOn) Modifier.border(1.dp, AccentAmber.copy(alpha = 0.75f), CircleShape)
                            else Modifier
                          )
                      ) {
                        if (imgUrl.isNotBlank()) {
                          AsyncImage(
                            model = ImageRequest.Builder(ctx).data(imgUrl).build(),
                            contentDescription = el.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                              .size(iconSizeDp * 0.76f)
                              .alpha(if (isOn) 1f else 0.78f)
                          )
                        } else {
                          Icon(
                            imageVector = Icons.Outlined.Lightbulb,
                            contentDescription = el.name,
                            tint = if (isOn) AccentAmber else TextMuted,
                            modifier = Modifier.size(iconSizeDp * 0.65f)
                          )
                        }
                      }
                      if (showLabels && !labelAbove) {
                        Box(modifier = Modifier.wrapContentWidth(Alignment.CenterHorizontally, unbounded = true)) {
                          FloorplanGlassLabel(name = el.name, isOn = isOn)
                        }
                      }
                    }
                  }
                }
              }
            }

            // Right 32% Quick Scenes & Room Lamps Sidebar
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = Color(0xFF0E1629),
              border = BorderStroke(0.8.dp, CardBorder),
              modifier = Modifier
                .weight(0.32f)
                .fillMaxHeight()
            ) {
              Column(
                modifier = Modifier
                  .fillMaxSize()
                  .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Text("快速情景与一键操作", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AccentBlue)

                // Quick Scenes matched to user's actual lights
                val livingStripId = remember(resolvedElements) {
                  resolvedElements.firstOrNull { "灯带" in it.first.name }?.second
                }
                val nightPathIds = remember(resolvedElements) {
                  resolvedElements.filter { it.first.name in setOf("玄关灯", "走廊灯", "厕所灯") }.map { it.second }.distinct()
                }
                val allOffIds = resolvedElements.filter { !it.third }.map { it.second }.distinct()

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                  OutlinedButton(
                    enabled = onIds.isNotEmpty(),
                    onClick = { onTurnOffEntities(onIds, "全屋亮灯") },
                    modifier = Modifier.weight(1f)
                  ) {
                    Text("全关 (${onIds.size})", fontSize = 11.sp, color = if (onIds.isNotEmpty()) AccentAmber else TextMuted)
                  }
                  OutlinedButton(
                    enabled = livingStripId != null,
                    onClick = {
                      val others = onIds.filter { it != livingStripId }
                      if (others.isNotEmpty()) onTurnOffEntities(others, "客厅主灯")
                      if (livingStripId != null && livingStripId !in onIds) onToggleEntity(livingStripId)
                    },
                    modifier = Modifier.weight(1f)
                  ) {
                    Text("影院灯带", fontSize = 11.sp)
                  }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                  OutlinedButton(
                    enabled = nightPathIds.isNotEmpty(),
                    onClick = {
                      nightPathIds.forEach { id -> if (id !in onIds) onToggleEntity(id) }
                    },
                    modifier = Modifier.weight(1f)
                  ) {
                    Text("起夜通道", fontSize = 11.sp)
                  }
                  OutlinedButton(
                    enabled = allOffIds.isNotEmpty(),
                    onClick = { allOffIds.forEach { onToggleEntity(it) } },
                    modifier = Modifier.weight(1f)
                  ) {
                    Text("全开 (${allOffIds.size})", fontSize = 11.sp)
                  }
                }

                // Live Room Environment Badges
                if (haosData != null) {
                  val envSummary = listOfNotNull(
                    haosData.indoorTempC?.let { "室内 $it" },
                    haosData.indoorHumidityPct,
                    haosData.outdoorTempC?.let { "室外 $it" }
                  ).joinToString(" · ")
                  if (envSummary.isNotBlank()) {
                    Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFF15223B), modifier = Modifier.fillMaxWidth()) {
                      Text(envSummary, fontSize = 11.sp, color = TextPrimary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                    }
                  }
                }

                Text("全部灯具开关 (${resolvedElements.size})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextMuted)
                Column(
                  modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                  verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                  val sortedSide = remember(resolvedElements) {
                    resolvedElements.sortedWith(compareByDescending<Triple<com.framepad.data.haos.FloorplanLightElement, String, Boolean>> { it.third }.thenBy { it.first.name })
                  }
                  sortedSide.forEach { (el, resolvedId, isOn) ->
                    Surface(
                      shape = RoundedCornerShape(10.dp),
                      color = if (isOn) AccentAmber.copy(alpha = 0.16f) else Color(0xFF131C31),
                      border = BorderStroke(0.6.dp, if (isOn) AccentAmber.copy(alpha = 0.55f) else CardBorder),
                      modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleEntity(resolvedId) }
                    ) {
                      Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                      ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                          Icon(
                            Icons.Outlined.Lightbulb,
                            contentDescription = null,
                            tint = if (isOn) AccentAmber else TextMuted,
                            modifier = Modifier.size(15.dp)
                          )
                          Text(
                            text = el.name,
                            color = if (isOn) Color(0xFFFEF3C7) else TextPrimary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                          )
                        }
                        Text(
                          text = if (isOn) "已开启" else "关闭",
                          color = if (isOn) AccentAmber else TextMuted,
                          fontSize = 11.sp,
                          fontWeight = if (isOn) FontWeight.SemiBold else FontWeight.Normal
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

@Composable
private fun FloorplanGlassLabel(name: String, isOn: Boolean) {
  Surface(
    shape = RoundedCornerShape(999.dp),
    color = if (isOn) Color(0xDD92400E) else Color(0xB80A101F),
    border = BorderStroke(0.5.dp, if (isOn) AccentAmber.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.16f))
  ) {
    Text(
      text = name,
      color = if (isOn) Color(0xFFFEF3C7) else Color(0xFFE2E8F0),
      fontSize = 9.sp,
      fontWeight = if (isOn) FontWeight.SemiBold else FontWeight.Normal,
      maxLines = 1,
      modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
    )
  }
}

@Composable
private fun EnergyDetailModal(
  energy: HaosEnergySummary?,
  allControllable: List<com.framepad.data.haos.HaosControlEntity> = emptyList(),
  powerTopologyJson: String = "{}",
  onUpdatePowerTopology: (PowerTopologyConfig) -> Unit = {},
  onToggleEntity: (String) -> Unit = {},
  onEditConfig: () -> Unit,
  onDismiss: () -> Unit
) {
  val topoJsonParser = remember { kotlinx.serialization.json.Json { ignoreUnknownKeys = true; isLenient = true } }
  val topology = remember(powerTopologyJson) {
    runCatching { topoJsonParser.decodeFromString<PowerTopologyConfig>(powerTopologyJson.ifBlank { "{}" }) }
      .getOrDefault(PowerTopologyConfig())
  }
  var editingTopologyEntityId by remember { mutableStateOf<String?>(null) }
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    DenseModalScope {
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = Color(0xFF0B1120),
      border = BorderStroke(1.dp, AccentAmber.copy(alpha = 0.35f)),
      modifier = Modifier
        .fillMaxWidth(0.96f)
        .fillMaxHeight(0.94f)
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        if (energy == null) {
          Text("全屋用电与实时功率", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
          Text("当前 HAOS 未检测到国家电网或智能插座功率实体。", color = TextMuted, fontSize = 13.sp)
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onEditConfig) { Text("检查 HAOS 设置") }
            TextButton(onClick = onDismiss) { Text("关闭") }
          }
        } else {
          var activeOnly by remember { mutableStateOf(false) }
          val shownDevices = remember(energy.powerDevices, activeOnly) {
            if (activeOnly) energy.powerDevices.filter { it.powerWatts > 0.0 } else energy.powerDevices
          }
          // Header
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Outlined.Bolt, contentDescription = null, tint = AccentAmber, modifier = Modifier.size(22.dp))
              Text("全屋用电统计与实时功率", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
              energy.currentTier?.let { tier ->
                BreathingStatusPill(tier, AccentBlue, pulse = false)
              }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
              if (topology.parents.isNotEmpty() || topology.excluded.isNotEmpty()) {
                TextButton(onClick = {
                  editingTopologyEntityId = null
                  onUpdatePowerTopology(PowerTopologyConfig())
                }) { Text("清空拓扑", fontSize = 11.sp, color = AccentAmber) }
              }
              FilterChip(
                selected = activeOnly,
                onClick = { activeOnly = !activeOnly },
                label = { Text(if (activeOnly) "仅带载" else "全部回路 (${energy.powerDevices.size})", fontSize = 11.sp) }
              )
              TextButton(onClick = onEditConfig) { Text("设置", fontSize = 12.sp) }
              TextButton(onClick = onDismiss) { Text("关闭", fontSize = 12.sp) }
            }
          }

          // Top Hero Cards: Live Power | Last Day | Month | Year
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val activeCnt = energy.powerDevices.count { it.powerWatts > 0.0 && !it.isExcluded }
            val subPower = if (energy.deduplicatedWatts > 0.0) {
              "已去重 ${energy.deduplicatedWatts.toInt()}W · 原合计 ${energy.rawSumPowerWatts.toInt()}W"
            } else {
              "$activeCnt 路带载运行"
            }
            EnergyStatTile(
              label = "全屋净实时功率",
              value = "${energy.totalPowerWatts} W",
              sub = subPower,
              accent = AccentGreen,
              modifier = Modifier.weight(1f)
            )
            EnergyStatTile(
              label = "昨日用电量",
              value = energy.lastDayKwh?.let { "$it kWh" } ?: "--",
              sub = energy.balanceCny?.let { "余额 ¥${String.format(Locale.US, "%.2f", it)}" } ?: "国家电网",
              accent = AccentBlue,
              modifier = Modifier.weight(1f)
            )
            EnergyStatTile(
              label = "本月用电 / 电费",
              value = energy.monthKwh?.let { "${it.toInt()} kWh" } ?: "--",
              sub = energy.monthChargeCny?.let { "账单 ¥${it.toInt()}" }
                ?: energy.monthEstimateCny?.let { "累计预计 ¥$it" } ?: "--",
              accent = AccentAmber,
              modifier = Modifier.weight(1f)
            )
            EnergyStatTile(
              label = "年度累计用电",
              value = energy.yearKwh?.let { "${it.toInt()} kWh" } ?: "--",
              sub = energy.yearChargeCny?.let { "年费 ¥${it.toInt()}" } ?: "--",
              accent = AccentPurple,
              modifier = Modifier.weight(1f)
            )
          }

          // 2-column body: Left Grid Details & Top Loads | Right Power Devices & Topology
          Row(
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Column(
              modifier = Modifier
                .weight(0.34f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
              verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              if (energy.peakCostCny != null || energy.valleyCostCny != null || energy.tier1RemainKwh != null) {
                Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF121C30), border = BorderStroke(0.7.dp, CardBorder), modifier = Modifier.fillMaxWidth()) {
                  Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("国家电网峰谷与阶梯", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AccentBlue)
                    val peakP = energy.peakPrice?.let { " (${it}元/度)" }.orEmpty()
                    val valleyP = energy.valleyPrice?.let { " (${it}元/度)" }.orEmpty()
                    Text("峰电费用：${energy.peakCostCny?.let { "¥$it" } ?: "--"}$peakP", fontSize = 12.sp, color = TextPrimary)
                    Text("谷电费用：${energy.valleyCostCny?.let { "¥$it" } ?: "--"}$valleyP", fontSize = 12.sp, color = AccentGreen)
                    Text("一档余量：${energy.tier1RemainKwh ?: "--"}", fontSize = 12.sp, color = TextPrimary)
                    Text("二档余量：${energy.tier2RemainKwh ?: "--"}", fontSize = 12.sp, color = TextMuted)
                    energy.monthEstimateCny?.let { est ->
                      Text("本月阶梯电价累计预计：¥$est", fontSize = 11.sp, color = AccentAmber)
                    }
                  }
                }
              }

              val topActive = remember(energy.powerDevices) {
                energy.powerDevices.filter { it.powerWatts > 0.0 && !it.isExcluded }.sortedByDescending { it.powerWatts }.take(6)
              }
              Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF121C30), border = BorderStroke(0.7.dp, CardBorder), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Text("🔥 当前主要耗电设备 Top ${topActive.size}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AccentAmber)
                  if (topActive.isEmpty()) {
                    Text("暂无大功率运行设备", fontSize = 12.sp, color = TextMuted)
                  } else {
                    val totW = energy.totalPowerWatts.coerceAtLeast(1.0)
                    topActive.forEach { d ->
                      val pct = ((d.powerWatts / totW) * 100.0).toInt().coerceIn(0, 100)
                      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(d.name, fontSize = 11.sp, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text("${d.powerWatts.toInt()}W ($pct%)", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = AccentAmber)
                      }
                    }
                  }
                }
              }
            }

            Column(
              modifier = Modifier
                .weight(0.66f)
                .fillMaxHeight(),
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Text("各设备实时功率与防重复拓扑（${shownDevices.size}/${energy.powerDevices.size} 路）", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
              if (shownDevices.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                  Text("当前没有带载功率 > 0W 的设备", color = TextMuted, fontSize = 13.sp)
                }
              } else {
                val maxW = shownDevices.maxOfOrNull { it.powerWatts }?.coerceAtLeast(10.0) ?: 100.0
                Column(
                  modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                  verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                  shownDevices.chunked(2).forEach { pair ->
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.spacedBy(6.dp),
                      verticalAlignment = Alignment.Top
                    ) {
                      pair.forEach { dev ->
                        val ratio = (dev.powerWatts / maxW).toFloat().coerceIn(0f, 1f)
                        val barColor = when {
                          dev.isExcluded -> TextMuted
                          dev.powerWatts >= 100.0 -> AccentAmber
                          dev.powerWatts > 0.0 -> AccentGreen
                          else -> Color(0xFF334155)
                        }
                        val isEditingTopo = editingTopologyEntityId == dev.entityId
                        val matchedCtrl = remember(dev.entityId, dev.name, dev.areaName, allControllable) {
                          val devPrefix = dev.entityId.substringAfter('.').substringBefore("_electric_power").substringBefore("_power")
                          val exactAreaMatches = allControllable.filter { ctrl ->
                            ctrl.domain in setOf("switch", "light", "fan", "climate") &&
                              (dev.areaName.isNullOrBlank() || ctrl.areaName.isNullOrBlank() || dev.areaName == ctrl.areaName)
                          }
                          exactAreaMatches.firstOrNull { ctrl ->
                            (devPrefix.length >= 8 && (ctrl.entityId.substringAfter('.') == devPrefix || ctrl.entityId.substringAfter('.').startsWith("${devPrefix}_"))) ||
                              (dev.name.length >= 3 && (ctrl.friendlyName == dev.name || ctrl.friendlyName.startsWith("${dev.name} ")))
                          }
                        }
                        Surface(
                          shape = RoundedCornerShape(9.dp),
                          color = if (isEditingTopo) Color(0xFF15233E) else Color(0xFF111A2E),
                          border = BorderStroke(if (isEditingTopo) 1.dp else 0.5.dp, if (isEditingTopo) AccentBlue else CardBorder),
                          modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .clickable { editingTopologyEntityId = if (isEditingTopo) null else dev.entityId }
                        ) {
                          Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                val areaTag = dev.areaName?.let { "[$it] " }.orEmpty()
                                Text("$areaTag${dev.name}", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val topoTag = when {
                                  dev.isExcluded -> "🚫 不计总功率"
                                  dev.parentName != null -> "↳ 归属「${dev.parentName}」"
                                  dev.childrenCount > 0 -> "🧩 总控 · 下挂${dev.childrenCount}路 (${dev.childrenWatts}W) · 余${dev.unaccountedWatts ?: 0.0}W"
                                  else -> listOfNotNull(
                                    dev.todayKwh?.let { "今${it}" },
                                    dev.monthKwh?.let { "月${it}度" }
                                  ).joinToString(" · ").ifBlank { "点击设上级/排除 ›" }
                                }
                                Text(
                                  text = topoTag,
                                  fontSize = 9.sp,
                                  color = when {
                                    dev.isExcluded -> TextMuted
                                    dev.parentName != null -> AccentBlue
                                    dev.childrenCount > 0 -> AccentAmber
                                    else -> TextMuted.copy(alpha = 0.78f)
                                  },
                                  maxLines = 1,
                                  overflow = TextOverflow.Ellipsis
                                )
                              }
                              Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                  text = "${dev.powerWatts}W",
                                  fontSize = 12.sp,
                                  fontWeight = FontWeight.Bold,
                                  color = if (dev.powerWatts > 0.0) barColor else TextMuted
                                )
                                if (matchedCtrl != null) {
                                  Switch(
                                    checked = matchedCtrl.isActive,
                                    onCheckedChange = { onToggleEntity(matchedCtrl.entityId) }
                                  )
                                }
                              }
                            }
                            LinearProgressIndicator(
                              progress = { ratio },
                              color = barColor,
                              trackColor = Color(0xFF1E293B),
                              modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp))
                            )
                            if (isEditingTopo) {
                              Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 3.dp)) {
                                Text("供电统计归属：", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = AccentBlue)
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.horizontalWheelScrollRow()) {
                                  FilterChip(
                                    selected = !dev.isExcluded && dev.parentEntityId == null,
                                    onClick = {
                                      onUpdatePowerTopology(
                                        topology.copy(
                                          parents = topology.parents - dev.entityId,
                                          excluded = topology.excluded - dev.entityId
                                        )
                                      )
                                      editingTopologyEntityId = null
                                    },
                                    label = { Text("🏠 独立计总", fontSize = 10.sp) }
                                  )
                                  FilterChip(
                                    selected = dev.isExcluded,
                                    onClick = {
                                      onUpdatePowerTopology(
                                        topology.copy(
                                          parents = topology.parents - dev.entityId,
                                          excluded = topology.excluded + dev.entityId
                                        )
                                      )
                                      editingTopologyEntityId = null
                                    },
                                    label = { Text("🚫 排除", fontSize = 10.sp) }
                                  )
                                }
                                val parentCandidates = remember(energy.powerDevices, dev.entityId) {
                                  energy.powerDevices
                                    .filter { cand -> cand.entityId != dev.entityId && cand.parentEntityId != dev.entityId }
                                    .sortedWith(
                                      compareBy<com.framepad.data.haos.HaosPowerDevice>(
                                        { if ("供电" in it.name || "总" in it.name || it.childrenCount > 0) 0 else 1 },
                                        { if (dev.areaName != null && it.areaName == dev.areaName) 0 else 1 },
                                        { -it.powerWatts }
                                      )
                                    )
                                }
                                if (parentCandidates.isNotEmpty()) {
                                  Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.horizontalWheelScrollRow()) {
                                    parentCandidates.forEach { cand ->
                                      FilterChip(
                                        selected = dev.parentEntityId == cand.entityId,
                                        onClick = {
                                          onUpdatePowerTopology(
                                            topology.copy(
                                              parents = topology.parents + (dev.entityId to cand.entityId),
                                              excluded = topology.excluded - dev.entityId
                                            )
                                          )
                                          editingTopologyEntityId = null
                                        },
                                        label = { Text("🔗 ${cand.name} (${cand.powerWatts.toInt()}W)", fontSize = 10.sp) }
                                      )
                                    }
                                  }
                                }
                              }
                            }
                          }
                        }
                      }
                      if (pair.size == 1) Spacer(Modifier.weight(1f))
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

@Composable
private fun EnergyStatTile(
  label: String,
  value: String,
  sub: String,
  accent: Color,
  modifier: Modifier = Modifier
) {
  Surface(
    shape = RoundedCornerShape(10.dp),
    color = accent.copy(alpha = 0.10f),
    border = BorderStroke(0.7.dp, accent.copy(alpha = 0.4f)),
    modifier = modifier
  ) {
    Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(label, fontSize = 10.sp, color = TextMuted, maxLines = 1)
      Text(value, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = accent, maxLines = 1)
      Text(sub, fontSize = 9.sp, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
  }
}

@Composable
private fun WeatherDetailModal(
  detail: HaosWeatherDetail?,
  weatherWarnings: List<String> = emptyList(),
  onRefreshForecast: () -> Unit,
  onEditConfig: () -> Unit,
  onDismiss: () -> Unit
) {
  LaunchedEffect(detail?.entityId) {
    if (detail != null) onRefreshForecast()
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    DenseModalScope {
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = Color(0xFF0B1120),
      border = BorderStroke(1.dp, AccentBlue.copy(alpha = 0.4f)),
      modifier = Modifier
        .fillMaxWidth(0.96f)
        .fillMaxHeight(0.93f)
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
      ) {
        if (detail == null) {
          Text("天气详情", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
          Text("当前未获取到 HAOS 天气实体数据，请检查 HAOS 连接或配置天气实体。", color = TextMuted, fontSize = 13.sp)
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onEditConfig) { Text("配置天气源") }
            TextButton(onClick = onDismiss) { Text("关闭") }
          }
        } else {
          // 顶部栏
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Icon(
                imageVector = weatherConditionIcon(detail.condition),
                contentDescription = detail.conditionDesc,
                tint = weatherConditionTint(detail.condition),
                modifier = Modifier.size(32.dp)
              )
              Column {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  Text(detail.conditionDesc, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                  Text(detail.temperatureText, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = AccentAmber)
                  detail.aqi?.takeIf { it.isNotBlank() }?.let { aqi ->
                    BreathingStatusPill("AQI $aqi", AccentGreen, pulse = false)
                  }
                }
                val upd = detail.updatedTime?.let { " · $it 更新" }.orEmpty()
                Text("${detail.title}$upd", fontSize = 11.sp, color = TextMuted)
              }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
              TextButton(onClick = onRefreshForecast) { Text("刷新预报", fontSize = 12.sp) }
              TextButton(onClick = onEditConfig) { Text("切换源", fontSize = 12.sp) }
              TextButton(onClick = onDismiss) { Text("关闭", fontSize = 12.sp) }
            }
          }

          if (weatherWarnings.isNotEmpty()) {
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = AccentAmber.copy(alpha = 0.16f),
              border = BorderStroke(0.8.dp, AccentAmber.copy(alpha = 0.45f)),
              modifier = Modifier.fillMaxWidth()
            ) {
              Text(
                text = "⚠ 气象预警：${weatherWarnings.joinToString(" · ")}",
                color = AccentAmber,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
              )
            }
          }

          // 双栏天气仪表台：左栏 实时指标 + 生活建议 + 日出日落 | 右栏 多日预报 + 逐小时
          Row(
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Column(
              modifier = Modifier
                .weight(0.40f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
              verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
              if (!detail.forecastMinutely.isNullOrBlank() || !detail.forecastHourlyTip.isNullOrBlank() || !detail.forecastKeypoint.isNullOrBlank()) {
                Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF131C31), border = BorderStroke(0.7.dp, CardBorder), modifier = Modifier.fillMaxWidth()) {
                  Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("✨ 智能出行提醒", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AccentBlue)
                    detail.forecastMinutely?.takeIf { it.isNotBlank() }?.let {
                      Text("⏱ $it", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                    detail.forecastHourlyTip?.takeIf { it.isNotBlank() }?.let {
                      Text("🧥 $it", color = TextMuted, fontSize = 11.sp)
                    }
                    detail.forecastKeypoint?.takeIf { it.isNotBlank() && it != detail.forecastHourlyTip }?.let {
                      Text("☂ $it", color = AccentAmber, fontSize = 11.sp)
                    }
                  }
                }
              }

              Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFF121C30), border = BorderStroke(0.7.dp, CardBorder), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                  Text("实况气象指标", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = AccentBlue)
                  WeatherMetricCell(Icons.Outlined.Air, "风向风速", detail.windText ?: "--", AccentGreen, Modifier.fillMaxWidth())
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WeatherMetricCell(Icons.Outlined.WaterDrop, "湿度", detail.humidityPct ?: "--", AccentBlue, Modifier.weight(1f))
                    WeatherMetricCell(Icons.Outlined.Visibility, "能见度", detail.visibilityText ?: "--", TextMuted, Modifier.weight(1f))
                  }
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WeatherMetricCell(Icons.Outlined.Info, "气压", detail.pressureText ?: "--", TextMuted, Modifier.weight(1f))
                    if (detail.sunriseText != null || detail.sunsetText != null) {
                      WeatherMetricCell(Icons.Outlined.WbSunny, "日出", detail.sunriseText?.take(5) ?: "--", AccentAmber, Modifier.weight(1f))
                    } else {
                      Spacer(Modifier.weight(1f))
                    }
                  }
                  if (detail.sunriseText != null || detail.sunsetText != null) {
                    WeatherMetricCell(Icons.Outlined.WbTwilight, "日落时间", detail.sunsetText ?: "--", AccentPurple, Modifier.fillMaxWidth())
                  }
                }
              }

              if (detail.shortIndexes.isNotEmpty()) {
                Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF121C30), border = BorderStroke(0.7.dp, CardBorder), modifier = Modifier.fillMaxWidth()) {
                  Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("生活指数建议", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AccentGreen)
                    detail.shortIndexes.chunked(2).forEach { pair ->
                      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { (k, v) ->
                          Row(
                            modifier = Modifier
                              .weight(1f)
                              .background(Color(0xFF151F35), RoundedCornerShape(8.dp))
                              .padding(horizontal = 8.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                          ) {
                            Text(k, fontSize = 11.sp, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(v, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                          }
                        }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                      }
                    }
                  }
                }
              }
            }

            Column(
              modifier = Modifier
                .weight(0.60f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
              verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
              if (detail.dailyForecasts.isNotEmpty()) {
                var selectedDayIdx by remember(detail.dailyForecasts.size) { mutableIntStateOf(0) }
                val dailyList = detail.dailyForecasts.take(7)
                Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF121C30), border = BorderStroke(0.7.dp, CardBorder), modifier = Modifier.fillMaxWidth()) {
                  Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("未来多日预报（点击日期查看详情）", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                    Row(
                      modifier = Modifier
                        .fillMaxWidth()
                        .then(if (dailyList.size > 7) Modifier.horizontalWheelScrollRow() else Modifier),
                      horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                      val todayStr = remember { LocalDate.now().toString() }
                      dailyList.forEachIndexed { idx, day ->
                        val isToday = day.datetimeIso.startsWith(todayStr)
                        val isSelected = selectedDayIdx == idx
                        val (dayLabel, dateLabel) = remember(day.datetimeIso) { formatForecastDayLabels(day.datetimeIso) }
                        Surface(
                          shape = RoundedCornerShape(12.dp),
                          color = when {
                            isSelected -> AccentBlue.copy(alpha = 0.24f)
                            isToday -> AccentBlue.copy(alpha = 0.12f)
                            else -> Color(0xFF151F35)
                          },
                          border = BorderStroke(if (isSelected) 1.dp else 0.6.dp, if (isSelected || isToday) AccentBlue else CardBorder),
                          modifier = Modifier
                            .then(if (dailyList.size <= 7) Modifier.weight(1f) else Modifier.width(84.dp))
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedDayIdx = idx }
                        ) {
                          Column(
                            modifier = Modifier.padding(vertical = 5.dp, horizontal = 3.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                          ) {
                            Text(dayLabel, fontSize = 12.sp, fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium, color = if (isToday) AccentBlue else TextPrimary, maxLines = 1)
                            Text(dateLabel, fontSize = 10.sp, color = TextMuted, maxLines = 1)
                            Icon(
                              imageVector = weatherConditionIcon(day.condition),
                              contentDescription = day.condition,
                              tint = weatherConditionTint(day.condition),
                              modifier = Modifier.size(22.dp)
                            )
                            Text(
                              text = day.tempHighC?.let { "${it.roundToInt()}°C" } ?: "--",
                              fontSize = 13.sp,
                              fontWeight = FontWeight.Bold,
                              color = AccentAmber,
                              maxLines = 1
                            )
                            Text(
                              text = day.tempLowC?.let { "${it.roundToInt()}°C" } ?: "--",
                              fontSize = 11.sp,
                              color = AccentBlue,
                              maxLines = 1
                            )
                            Text(
                              text = day.precipitationMm?.let {
                                if (it == 0.0) "0mm" else String.format(Locale.US, "%.2gmm", it)
                              } ?: "0mm",
                              fontSize = 10.sp,
                              color = if ((day.precipitationMm ?: 0.0) > 0.0) AccentBlue else TextMuted,
                              maxLines = 1
                            )
                          }
                        }
                      }
                    }
                    detail.dailyForecasts.getOrNull(selectedDayIdx)?.let { selDay ->
                      val (selLbl, selDate) = formatForecastDayLabels(selDay.datetimeIso)
                      val hi = selDay.tempHighC?.let { "${it.roundToInt()}°C" } ?: "--"
                      val lo = selDay.tempLowC?.let { "${it.roundToInt()}°C" } ?: "--"
                      val rain = selDay.precipitationMm?.let { if (it > 0.0) " · 降水量 ${String.format(Locale.US, "%.2g", it)}mm（建议带伞）" else " · 无明显降水" }.orEmpty()
                      Text(
                        text = "📅 $selLbl ($selDate)：${weatherConditionLabel(selDay.condition)} · 最高 $hi / 最低 $lo$rain",
                        fontSize = 12.sp,
                        color = AccentBlue
                      )
                    }
                  }
                }
              }

              if (detail.hourlyForecasts.isNotEmpty()) {
                val hourlyList = detail.hourlyForecasts.take(24)
                Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF121C30), border = BorderStroke(0.7.dp, CardBorder), modifier = Modifier.fillMaxWidth()) {
                  Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("逐小时趋势预报 (${hourlyList.size}h)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                    val hourlyTemps = hourlyList.mapNotNull { it.tempHighC?.toFloat() }
                    if (hourlyTemps.size >= 3) {
                      SparklineChart(values = hourlyTemps, lineColor = AccentAmber, height = 34.dp)
                    }
                    Row(
                      modifier = Modifier
                        .fillMaxWidth()
                        .horizontalWheelScrollRow(),
                      horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                      hourlyList.forEach { hr ->
                        val hourTxt = remember(hr.datetimeIso) { formatForecastHourLabel(hr.datetimeIso) }
                        Surface(
                          shape = RoundedCornerShape(10.dp),
                          color = Color(0xFF151F35),
                          border = BorderStroke(0.5.dp, CardBorder),
                          modifier = Modifier.width(62.dp)
                        ) {
                          Column(
                            modifier = Modifier.padding(vertical = 5.dp, horizontal = 3.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                          ) {
                            Text(hourTxt, fontSize = 10.sp, color = TextMuted)
                            Icon(
                              imageVector = weatherConditionIcon(hr.condition),
                              contentDescription = hr.condition,
                              tint = weatherConditionTint(hr.condition),
                              modifier = Modifier.size(18.dp)
                            )
                            Text(
                              text = hr.tempHighC?.let { "${it.roundToInt()}°C" } ?: "--",
                              fontSize = 12.sp,
                              fontWeight = FontWeight.SemiBold,
                              color = TextPrimary
                            )
                            Text(
                              text = hr.precipitationMm?.let { if (it == 0.0) "0mm" else "${it}mm" } ?: "0mm",
                              fontSize = 9.sp,
                              color = if ((hr.precipitationMm ?: 0.0) > 0.0) AccentBlue else TextMuted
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
}

@Composable
private fun TempHistoryModal(
  history: HaosTempHistoryData?,
  isLoading: Boolean,
  haosData: HaosOverview?,
  onLoadRange: (Int) -> Unit,
  onEditConfig: () -> Unit,
  onDismiss: () -> Unit
) {
  var hours by remember { mutableIntStateOf(24) }
  var showHumidityOverlay by remember { mutableStateOf(false) }
  var scrubFrac by remember { mutableStateOf<Float?>(null) }

  LaunchedEffect(hours) {
    scrubFrac = null
    onLoadRange(hours)
  }

  val inPts = history?.indoorPoints.orEmpty()
  val outPts = history?.outdoorPoints.orEmpty()
  val humPts = history?.humidityPoints.orEmpty()

  val allTempVals = remember(inPts, outPts) {
    (inPts.map { it.value } + outPts.map { it.value })
  }
  val minT = remember(allTempVals) {
    val lo = allTempVals.minOrNull() ?: 0f
    kotlin.math.floor((lo - 1.5f).toDouble()).toFloat()
  }
  val maxT = remember(allTempVals) {
    val hi = allTempVals.maxOrNull() ?: 30f
    kotlin.math.ceil((hi + 1.5f).toDouble()).toFloat().coerceAtLeast(minT + 4f)
  }
  val activeHours = history?.hours ?: hours
  val nowMs = remember(history, inPts, outPts) {
    maxOf(
      inPts.lastOrNull()?.timestampMs ?: 0L,
      outPts.lastOrNull()?.timestampMs ?: 0L,
      System.currentTimeMillis()
    )
  }
  val startMs = remember(nowMs, activeHours) { nowMs - activeHours * 3_600_000L }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    DenseModalScope {
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = Color(0xFF0B1120),
      border = BorderStroke(1.dp, AccentBlue.copy(alpha = 0.4f)),
      modifier = Modifier
        .fillMaxWidth(0.96f)
        .fillMaxHeight(0.93f)
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.Thermostat, contentDescription = null, tint = AccentBlue, modifier = Modifier.size(22.dp))
            Text("室内外温湿度变化曲线 (${activeHours}h)", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            if (isLoading) {
              CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = AccentBlue)
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf(6, 24, 48, 72).forEach { h ->
              FilterChip(
                selected = hours == h,
                onClick = { hours = h },
                label = { Text("${h}h", fontSize = 11.sp) }
              )
            }
            if (humPts.isNotEmpty()) {
              FilterChip(
                selected = showHumidityOverlay,
                onClick = { showHumidityOverlay = !showHumidityOverlay },
                label = { Text("湿度%", fontSize = 11.sp) }
              )
            }
            TextButton(onClick = { onLoadRange(hours) }) { Text("刷新", fontSize = 12.sp) }
            TextButton(onClick = onEditConfig) { Text("配置", fontSize = 12.sp) }
            TextButton(onClick = onDismiss) { Text("关闭", fontSize = 12.sp) }
          }
        }

        // KPI summary strip
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          val indoorColor = Color(0xFFFB923C)
          val outdoorColor = AccentBlue
          val inMin = inPts.minOfOrNull { it.value }
          val inMax = inPts.maxOfOrNull { it.value }
          val outMin = outPts.minOfOrNull { it.value }
          val outMax = outPts.maxOfOrNull { it.value }
          val latestIn = inPts.lastOrNull()?.value
          val latestOut = outPts.lastOrNull()?.value
          val diff = if (latestIn != null && latestOut != null) latestIn - latestOut else null

          TempStatCard(
            title = history?.indoorLabel ?: "室内温度",
            main = haosData?.indoorTempC ?: latestIn?.let { String.format(Locale.US, "%.1f°C", it) } ?: "--",
            sub = if (inMin != null && inMax != null) String.format(Locale.US, "低 %.1f° · 高 %.1f°", inMin, inMax) else "暂无历史",
            accent = indoorColor,
            modifier = Modifier.weight(1f)
          )
          TempStatCard(
            title = history?.outdoorLabel ?: "室外温度",
            main = haosData?.outdoorTempC ?: latestOut?.let { String.format(Locale.US, "%.1f°C", it) } ?: "--",
            sub = if (outMin != null && outMax != null) String.format(Locale.US, "低 %.1f° · 高 %.1f°", outMin, outMax) else "暂无历史",
            accent = outdoorColor,
            modifier = Modifier.weight(1f)
          )
          TempStatCard(
            title = "室内外温差",
            main = diff?.let { String.format(Locale.US, "%+.1f°C", it) } ?: "--",
            sub = when {
              diff == null -> "缺少对比曲线"
              diff >= 0f -> "室内高于室外"
              else -> "室内低于室外"
            },
            accent = AccentGreen,
            modifier = Modifier.weight(1f)
          )
          val humMin = humPts.minOfOrNull { it.value }
          val humMax = humPts.maxOfOrNull { it.value }
          TempStatCard(
            title = history?.humidityLabel ?: "室内湿度",
            main = haosData?.indoorHumidityPct ?: humPts.lastOrNull()?.let { "${it.value.roundToInt()}%" } ?: "--",
            sub = if (humMin != null && humMax != null) "${humMin.roundToInt()}% ~ ${humMax.roundToInt()}%" else "湿度曲线",
            accent = AccentPurple,
            modifier = Modifier.weight(1f)
          )
        }

        val historyErr = history?.errorMessage
        if (!historyErr.isNullOrBlank()) {
          Surface(shape = RoundedCornerShape(10.dp), color = AccentRed.copy(alpha = 0.14f), border = BorderStroke(0.6.dp, AccentRed.copy(alpha = 0.4f))) {
            Text(
              text = "历史曲线查询提示：$historyErr",
              color = AccentRed,
              fontSize = 12.sp,
              modifier = Modifier.padding(10.dp)
            )
          }
        }

        // Dual-series full-height chart
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = Color(0xFF0E172B),
          border = BorderStroke(0.8.dp, CardBorder),
          modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
          Column(modifier = Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Legend & Scrub readout
            val timeFmt = remember { DateTimeFormatter.ofPattern("MM-dd HH:mm", Locale.CHINA) }
            val tickFmt = remember(activeHours) {
              DateTimeFormatter.ofPattern(if (activeHours <= 24) "HH:mm" else "MM/dd HH:mm", Locale.CHINA)
            }
            val scrubTs = scrubFrac?.let { f -> startMs + ((nowMs - startMs) * f).toLong() }
            val scrubIn = scrubTs?.let { nearestTempAt(inPts, it) }
            val scrubOut = scrubTs?.let { nearestTempAt(outPts, it) }
            val scrubHum = scrubTs?.let { nearestTempAt(humPts, it) }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                LegendDot("室内温度", Color(0xFFFB923C))
                LegendDot("室外温度", AccentBlue)
                if (showHumidityOverlay && humPts.isNotEmpty()) LegendDot("湿度 %", AccentPurple)
              }
              val inspectText = if (scrubTs != null) {
                val tsStr = Instant.ofEpochMilli(scrubTs).atZone(ZoneId.systemDefault()).format(timeFmt)
                buildList {
                  add(tsStr)
                  scrubIn?.let { add(String.format(Locale.US, "室内 %.1f°C", it)) }
                  scrubOut?.let { add(String.format(Locale.US, "室外 %.1f°C", it)) }
                  if (showHumidityOverlay) scrubHum?.let { add("湿度 ${it.roundToInt()}%") }
                }.joinToString("  ·  ")
              } else {
                "指尖触摸或拖动曲线可查看任意时刻温度"
              }
              Text(inspectText, fontSize = 11.sp, color = if (scrubTs != null) AccentAmber else TextMuted)
            }

            if (inPts.isEmpty() && outPts.isEmpty()) {
              Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center
              ) {
                Text(
                  text = if (isLoading) "正在从 HAOS 拉取过去 ${hours} 小时曲线..." else "暂无温度历史数据，请确认 HAOS 已记录温湿度历史",
                  color = TextMuted,
                  fontSize = 13.sp
                )
              }
            } else {
              Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                // Y axis labels on left + Canvas chart on right
                Row(modifier = Modifier.fillMaxSize()) {
                  Column(
                    modifier = Modifier.width(42.dp).fillMaxHeight().padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                  ) {
                    val midT = (maxT + minT) * 0.5f
                    Text(String.format(Locale.US, "%.0f°", maxT), fontSize = 10.sp, color = TextMuted)
                    Text(String.format(Locale.US, "%.0f°", (maxT + midT) * 0.5f), fontSize = 10.sp, color = TextMuted)
                    Text(String.format(Locale.US, "%.0f°", midT), fontSize = 10.sp, color = TextMuted)
                    Text(String.format(Locale.US, "%.0f°", (midT + minT) * 0.5f), fontSize = 10.sp, color = TextMuted)
                    Text(String.format(Locale.US, "%.0f°", minT), fontSize = 10.sp, color = TextMuted)
                  }
                  Spacer(Modifier.width(8.dp))
                  Canvas(
                    modifier = Modifier
                      .weight(1f)
                      .fillMaxHeight()
                      .pointerInput(startMs, nowMs) {
                        detectTapGestures { offset ->
                          scrubFrac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        }
                      }
                      .pointerInput(startMs, nowMs) {
                        detectHorizontalDragGestures(
                          onDragStart = { offset -> scrubFrac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f) },
                          onHorizontalDrag = { change, _ ->
                            change.consume()
                            scrubFrac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                          }
                        )
                      }
                  ) {
                    val w = size.width
                    val h = size.height
                    val padY = 10f
                    val chartH = (h - padY * 2f).coerceAtLeast(10f)
                    val spanMs = (nowMs - startMs).coerceAtLeast(1L).toFloat()
                    val tempSpan = (maxT - minT).coerceAtLeast(1f)

                    // Horizontal dashed gridlines
                    val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                    for (i in 0..4) {
                      val y = padY + chartH * (i / 4f)
                      drawLine(
                        color = Color.White.copy(alpha = 0.08f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1f,
                        pathEffect = dash
                      )
                    }

                    fun plotSeries(points: List<TempPoint>, minVal: Float, valSpan: Float, lineColor: Color, fillAlpha: Float) {
                      if (points.isEmpty()) return
                      val mapped = points.map { pt ->
                        val x = (((pt.timestampMs - startMs).toFloat() / spanMs) * w).coerceIn(0f, w)
                        val y = padY + chartH * (1f - ((pt.value - minVal) / valSpan).coerceIn(0f, 1f))
                        Offset(x, y)
                      }
                      if (mapped.size == 1) {
                        drawCircle(lineColor, radius = 5f, center = mapped[0])
                        return
                      }
                      val linePath = Path().apply {
                        moveTo(mapped.first().x, mapped.first().y)
                        for (i in 1 until mapped.size) {
                          val prev = mapped[i - 1]
                          val cur = mapped[i]
                          val cx = (prev.x + cur.x) * 0.5f
                          cubicTo(cx, prev.y, cx, cur.y, cur.x, cur.y)
                        }
                      }
                      if (fillAlpha > 0f) {
                        val fillPath = Path().apply {
                          addPath(linePath)
                          lineTo(mapped.last().x, h - padY)
                          lineTo(mapped.first().x, h - padY)
                          close()
                        }
                        drawPath(
                          path = fillPath,
                          brush = Brush.verticalGradient(
                            colors = listOf(lineColor.copy(alpha = fillAlpha), Color.Transparent),
                            startY = padY,
                            endY = h - padY
                          )
                        )
                      }
                      drawPath(
                        path = linePath,
                        color = lineColor,
                        style = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                      )
                      drawCircle(lineColor, radius = 5f, center = mapped.last())
                      drawCircle(Color(0xFF0B1120), radius = 2.4f, center = mapped.last())
                    }

                    if (showHumidityOverlay && humPts.isNotEmpty()) {
                      plotSeries(humPts, 0f, 100f, AccentPurple, 0f)
                    }
                    plotSeries(outPts, minT, tempSpan, AccentBlue, 0.22f)
                    plotSeries(inPts, minT, tempSpan, Color(0xFFFB923C), 0.24f)

                    // Vertical crosshair for scrubbed timestamp
                    scrubFrac?.let { f ->
                      val cx = f * w
                      drawLine(
                        color = AccentAmber.copy(alpha = 0.78f),
                        start = Offset(cx, padY),
                        end = Offset(cx, h - padY),
                        strokeWidth = 1.6f
                      )
                      scrubIn?.let { v ->
                        val sy = padY + chartH * (1f - ((v - minT) / tempSpan).coerceIn(0f, 1f))
                        drawCircle(Color(0xFFFB923C), radius = 6.5f, center = Offset(cx, sy))
                      }
                      scrubOut?.let { v ->
                        val sy = padY + chartH * (1f - ((v - minT) / tempSpan).coerceIn(0f, 1f))
                        drawCircle(AccentBlue, radius = 6.5f, center = Offset(cx, sy))
                      }
                    }
                  }
                }
              }

              // Bottom X-axis timestamps
              Row(
                modifier = Modifier.fillMaxWidth().padding(start = 50.dp),
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                for (i in 0..4) {
                  val ts = startMs + ((nowMs - startMs) * (i / 4.0)).toLong()
                  val label = Instant.ofEpochMilli(ts).atZone(ZoneId.systemDefault()).format(tickFmt)
                  Text(label, fontSize = 10.sp, color = TextMuted)
                }
              }
            }
          }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Text(
            text = "共 ${inPts.size + outPts.size} 个采样点 · 支持触摸/拖动看任意时刻数值",
            fontSize = 11.sp,
            color = TextMuted
          )
          TextButton(onClick = onEditConfig) { Text("配置温湿度实体", fontSize = 11.sp) }
        }
      }
    }
    }
  }
}

@Composable
private fun TempStatCard(
  title: String,
  main: String,
  sub: String,
  accent: Color,
  modifier: Modifier = Modifier
) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = Color(0xFF131C31),
    border = BorderStroke(0.7.dp, accent.copy(alpha = 0.35f)),
    modifier = modifier
  ) {
    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(title, fontSize = 10.sp, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
      Text(main, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = accent, maxLines = 1)
      Text(sub, fontSize = 10.sp, color = Color(0xFFCBD5E1), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
  }
}

@Composable
private fun LegendDot(label: String, color: Color) {
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
    Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(color))
    Text(label, fontSize = 11.sp, color = TextPrimary)
  }
}

private fun nearestTempAt(points: List<TempPoint>, tsMs: Long): Float? {
  if (points.isEmpty()) return null
  var best = points.first()
  var bestDiff = abs(best.timestampMs - tsMs)
  for (i in 1 until points.size) {
    val diff = abs(points[i].timestampMs - tsMs)
    if (diff < bestDiff) {
      bestDiff = diff
      best = points[i]
    }
  }
  return best.value
}

private val LocalDenseModalApplied = staticCompositionLocalOf { false }

@Composable
internal fun DenseModalScope(
  scale: Float = 0.86f,
  content: @Composable () -> Unit
) {
  if (LocalDenseModalApplied.current) {
    content()
    return
  }
  val cur = LocalDensity.current
  val dense = remember(cur, scale) {
    Density(density = (cur.density * scale).coerceAtLeast(0.48f), fontScale = cur.fontScale)
  }
  CompositionLocalProvider(
    LocalDenseModalApplied provides true,
    LocalDensity provides dense,
    LocalContentColor provides Color(0xFFE2E8F0),
    LocalMinimumInteractiveComponentSize provides 24.dp,
    content = content
  )
}

@Composable
private fun rememberViewportMaxHeightDp(fraction: Float): Dp {
  val density = LocalDensity.current.density.coerceAtLeast(0.5f)
  val heightPx = LocalContext.current.resources.displayMetrics.heightPixels
  return (heightPx * fraction / density).dp
}

@Composable
private fun WeatherMetricCell(
  icon: ImageVector,
  label: String,
  value: String,
  tint: Color,
  modifier: Modifier = Modifier
) {
  Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp)
  ) {
    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
    Text("$label：", fontSize = 11.sp, color = TextMuted, maxLines = 1)
    Text(
      value,
      fontSize = 11.sp,
      color = TextPrimary,
      fontWeight = FontWeight.Medium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
  }
}

private fun weatherConditionLabel(condition: String): String = when (condition.lowercase()) {
  "sunny", "clear-night" -> "晴"
  "partlycloudy" -> "多云"
  "cloudy" -> "阴"
  "rainy" -> "雨"
  "pouring" -> "暴雨"
  "lightning-rainy" -> "雷阵雨"
  "snowy" -> "雪"
  "snowy-rainy" -> "雨夹雪"
  "hail" -> "冰雹"
  "fog" -> "雾"
  "windy" -> "大风"
  else -> condition
}

private fun weatherConditionIcon(condition: String): ImageVector = when (condition.lowercase()) {
  "sunny", "clear-night" -> Icons.Outlined.WbSunny
  "rainy", "pouring", "lightning-rainy" -> Icons.Outlined.Grain
  "snowy", "snowy-rainy", "hail" -> Icons.Outlined.AcUnit
  else -> Icons.Outlined.Cloud
}

private fun weatherConditionTint(condition: String): Color = when (condition.lowercase()) {
  "sunny" -> AccentAmber
  "rainy", "pouring", "lightning-rainy" -> AccentBlue
  "snowy", "snowy-rainy", "hail" -> Color(0xFFBAE6FD)
  else -> TextMuted
}

private fun formatForecastDayLabels(iso: String): Pair<String, String> {
  return runCatching {
    val d = OffsetDateTime.parse(iso).atZoneSameInstant(ZoneId.systemDefault()).toLocalDate()
    val today = LocalDate.now()
    val dayName = when {
      d == today -> "今天"
      d == today.plusDays(1) -> "明天"
      else -> listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")[(d.dayOfWeek.value - 1).coerceIn(0, 6)]
    }
    val dateTxt = d.format(DateTimeFormatter.ofPattern("MM/dd"))
    dayName to dateTxt
  }.getOrElse {
    iso.take(10) to ""
  }
}

private fun formatForecastHourLabel(iso: String): String {
  return runCatching {
    OffsetDateTime.parse(iso)
      .atZoneSameInstant(ZoneId.systemDefault())
      .format(DateTimeFormatter.ofPattern("HH时"))
  }.getOrElse { iso.take(5) }
}

@Composable
private fun PhotoDetailModal(
  state: DashboardUiState,
  guestLocked: Boolean,
  onRescan: () -> Unit,
  onLoadNextBatch: () -> Unit = {},
  onToggleFavorite: () -> Unit,
  onSetFilter: (String) -> Unit,
  onLoadCities: () -> Unit,
  onToggleAutoCollage: () -> Unit,
  onTogglePlayMotion: () -> Unit,
  onCycleTransition: () -> Unit = {},
  onCycleFrameStyle: () -> Unit = {},
  onToggleBgm: () -> Unit = {},
  onSaveCaption: (String, String) -> Unit = { _, _ -> },
  onPinToFrames: (String, String, String) -> Unit = { _, _, _ -> },
  onOpenPhotoWall: () -> Unit = {},
  onHideCurrent: () -> Unit,
  onClearHidden: () -> Unit,
  onEditConfig: () -> Unit,
  onDismiss: () -> Unit
) {
  LaunchedEffect(Unit) { onLoadCities() }
  val cur = state.currentPhoto
  val isCurrentFav = cur != null && (cur.isFavorite || cur.url in state.favoritePhotoUrls)
  var filterDraft by remember(state.config.photoFilterText) { mutableStateOf(state.config.photoFilterText) }
  var captionDraft by remember(cur?.url, cur?.caption) { mutableStateOf(cur?.caption.orEmpty()) }
  val hiddenCount = remember(state.config.photoHiddenUrlsJson) {
    val raw = state.config.photoHiddenUrlsJson
    if (raw.length <= 2) 0 else raw.count { it == ',' } + 1
  }
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    DenseModalScope {
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = Color(0xFF0B1120),
      border = BorderStroke(1.dp, AccentBlue.copy(alpha = 0.4f)),
      modifier = Modifier
        .fillMaxWidth(0.95f)
        .fillMaxHeight(0.92f)
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, tint = AccentBlue, modifier = Modifier.size(22.dp))
            Text("相框详情 · 收藏 · 家庭便签与过滤", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
          }
          Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!guestLocked) {
              TextButton(onClick = onEditConfig) { Text("配置照片源", fontSize = 12.sp) }
            }
            TextButton(onClick = { onLoadNextBatch(); onDismiss() }) { Text("换一批", fontSize = 12.sp, color = AccentBlue) }
            TextButton(onClick = { onRescan(); onDismiss() }) { Text("重扫", fontSize = 12.sp) }
            TextButton(onClick = onDismiss) { Text("关闭", fontSize = 12.sp) }
          }
        }

        Row(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          // 左栏：当前媒体预览 + EXIF 信息 + 手写便签
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFF0F172A),
            border = BorderStroke(0.8.dp, CardBorder),
            modifier = Modifier
              .weight(0.45f)
              .fillMaxHeight()
          ) {
            Column(
              modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
                .verticalScroll(rememberScrollState()),
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              if (cur != null) {
                val ctx = LocalContext.current
                AsyncImage(
                  model = ImageRequest.Builder(ctx)
                    .data(cur.thumbUrl.ifBlank { cur.url })
                    .apply { cur.headers.forEach { (k, v) -> addHeader(k, v) } }
                    .size(720, 480)
                    .build(),
                  contentDescription = cur.title,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(175.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black)
                )
                Text("${if (isCurrentFav) "★ " else ""}${cur.title}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalWheelScrollRow()) {
                  if (cur.capturedAt.isNotBlank()) {
                    BreathingStatusPill("🕒 ${cur.capturedAt}", AccentBlue)
                  }
                  if (cur.locationName.isNotBlank()) {
                    BreathingStatusPill("📍 ${cur.locationName}", AccentGreen)
                  }
                  if (cur.cameraModel.isNotBlank()) {
                    BreathingStatusPill("📷 ${cur.cameraModel}", TextMuted)
                  }
                }
                if (!guestLocked) {
                  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                      value = captionDraft,
                      onValueChange = { captionDraft = it },
                      label = { Text("家庭手写便签字幕") },
                      singleLine = true,
                      modifier = Modifier.weight(1f)
                    )
                    Button(onClick = { onSaveCaption(cur.url, captionDraft) }) { Text("保存") }
                  }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                  OutlinedButton(onClick = onToggleFavorite, modifier = Modifier.weight(1f)) {
                    Text(if (isCurrentFav) "取消收藏" else "★ 收藏", color = AccentAmber, fontSize = 11.sp)
                  }
                  if (!guestLocked) {
                    OutlinedButton(onClick = { onPinToFrames(cur.url, captionDraft.ifBlank { cur.caption }, "all") }, modifier = Modifier.weight(1f)) {
                      Text("📌 全屋置顶", color = AccentPurple, fontSize = 11.sp)
                    }
                    OutlinedButton(onClick = { onHideCurrent(); onDismiss() }, modifier = Modifier.weight(0.9f)) {
                      Text("屏蔽此图", color = AccentRed, fontSize = 11.sp)
                    }
                  }
                }
              }
              Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFF141E33), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                  Text("源：${state.photoLibrary.sourceLabel} · ${state.photoLibrary.statusMessage}", fontSize = 11.sp, color = TextMuted)
                  val playStateLabel = when {
                    state.photoPaused -> "已手动暂停"
                    state.autoPausedByUnoccupied -> "无人自动暂停"
                    else -> "自动轮播"
                  }
                  Text("轮播 ${state.config.photoIntervalSec}s · $playStateLabel · 已藏 ${state.favoritePhotoUrls.size} 项", fontSize = 11.sp, color = AccentAmber)
                  if (hiddenCount > 0 && !guestLocked) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                      Text("已屏蔽 $hiddenCount 项", fontSize = 11.sp, color = AccentRed)
                      TextButton(onClick = { onClearHidden(); onDismiss() }) { Text("清空屏蔽", fontSize = 11.sp) }
                    }
                  }
                }
              }
            }
          }

          // 右栏：外观风格、回忆过滤与足迹城市墙
          Column(
            modifier = Modifier
              .weight(0.55f)
              .fillMaxHeight()
              .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF121C30), border = BorderStroke(0.7.dp, CardBorder), modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("🎨 相框播放风格与沉浸视听", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AccentBlue)
                Row(modifier = Modifier.horizontalWheelScrollRow(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  FilterChip(selected = false, onClick = onOpenPhotoWall, label = { Text("🖼️ 照片墙与回忆专题", fontSize = 11.sp, color = AccentGreen) })
                  FilterChip(selected = false, onClick = onCycleTransition, label = { Text("转场：${state.config.photoTransitionStyle.label}", fontSize = 11.sp) })
                  FilterChip(selected = false, onClick = onCycleFrameStyle, label = { Text("画框：${state.config.photoFrameStyle.label}", fontSize = 11.sp) })
                  FilterChip(selected = state.config.photoAutoCollage, onClick = onToggleAutoCollage, label = { Text("竖图智能拼贴", fontSize = 11.sp) })
                  FilterChip(selected = state.config.photoPlayMotion, onClick = onTogglePlayMotion, label = { Text(if (state.config.photoPlayMotion) "LIVE 自动播:开" else "LIVE 自动播:关", fontSize = 11.sp) })
                  FilterChip(selected = state.config.photoBgmEnabled, onClick = onToggleBgm, label = { Text(if (state.config.photoBgmEnabled) "🎵 BGM 开" else "🎵 BGM 关", fontSize = 11.sp) })
                }
              }
            }

            Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF121C30), border = BorderStroke(0.7.dp, CardBorder), modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("🔍 内容筛选与时空胶囊", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AccentAmber)
                Row(modifier = Modifier.horizontalWheelScrollRow(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  FilterChip(selected = state.config.photoFilterText.isBlank(), onClick = { onSetFilter("") }, label = { Text("全部媒体", fontSize = 11.sp) })
                  FilterChip(
                    selected = state.config.photoFilterText == "★" || state.config.photoFilterText == "收藏",
                    onClick = { onSetFilter("★") },
                    label = { Text("★ 只看收藏 (${state.favoritePhotoUrls.size})", fontSize = 11.sp) }
                  )
                  FilterChip(
                    selected = PhotoSourceClient.isOnThisDayFilter(state.config.photoFilterText),
                    onClick = {
                      if (PhotoSourceClient.isOnThisDayFilter(state.config.photoFilterText)) onSetFilter("")
                      else onSetFilter("on_this_day")
                    },
                    label = { Text("🕰 那年今日", fontSize = 11.sp) }
                  )
                  if (state.videoCount > 0) {
                    FilterChip(
                      selected = state.config.photoFilterText == "type:video" || state.config.photoFilterText == "仅视频",
                      onClick = { onSetFilter("type:video") },
                      label = { Text("仅视频 (${state.videoCount})", fontSize = 11.sp) }
                    )
                  }
                }
                if (state.availablePhotoGroups.isNotEmpty()) {
                  Row(modifier = Modifier.horizontalWheelScrollRow(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.availablePhotoGroups.forEach { grp ->
                      FilterChip(
                        selected = state.config.photoFilterText.equals(grp, ignoreCase = true),
                        onClick = { onSetFilter(grp) },
                        label = { Text(grp, fontSize = 11.sp) }
                      )
                    }
                  }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(
                    value = filterDraft,
                    onValueChange = { filterDraft = it },
                    label = { Text("关键词 / 年份 / 目录过滤") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                  )
                  Button(onClick = { onSetFilter(filterDraft) }) { Text("应用") }
                }
              }
            }

            if (state.cachedCities.isNotEmpty()) {
              Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF121C30), border = BorderStroke(0.7.dp, CardBorder), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Text("📍 足迹城市墙（点击只看该城市回忆）", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AccentGreen)
                  Row(
                    modifier = Modifier.horizontalWheelScrollRow(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                  ) {
                    state.cachedCities.forEach { city ->
                      val tag = "loc:${city.name}"
                      val selected = state.config.photoFilterText.equals(tag, ignoreCase = true)
                      FilterChip(
                        selected = selected,
                        onClick = { onSetFilter(if (selected) "" else tag) },
                        label = { Text("${city.name} (${city.count})", fontSize = 11.sp) }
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

@Composable
private fun PhotoGridWallDialog(
  state: DashboardUiState,
  onLoadStoriesAndTimeline: (String, String, String, Boolean, Int) -> Unit,
  onJumpToPhoto: (PhotoItem) -> Unit,
  onSelectFilter: (String) -> Unit,
  onToggleFavorite: () -> Unit,
  onUnflagNonScenic: (String) -> Unit,
  onClearHidden: () -> Unit,
  onDismiss: () -> Unit
) {
  var activeTab by remember { mutableIntStateOf(0) } // 0: grid, 1: stories, 2: flagged
  var selectedYm by remember { mutableStateOf("") }
  var searchDraft by remember { mutableStateOf("") }
  var favOnly by remember { mutableStateOf(false) }

  LaunchedEffect(Unit) {
    onLoadStoriesAndTimeline("", "", "", false, 0)
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    DenseModalScope {
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = Color(0xFF0B1120),
      border = BorderStroke(1.dp, AccentBlue.copy(alpha = 0.4f)),
      modifier = Modifier
        .fillMaxWidth(0.96f)
        .fillMaxHeight(0.93f)
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.GridView, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(22.dp))
            Text("家庭时光照片墙 · 回忆专题 · 净屏管理", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
          }
          TextButton(onClick = onDismiss) { Text("关闭") }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilterChip(selected = activeTab == 0, onClick = { activeTab = 0 }, label = { Text("🖼️ 时光网格 (${state.timelineTotal})", fontSize = 12.sp) })
          FilterChip(selected = activeTab == 1, onClick = { activeTab = 1 }, label = { Text("✨ 回忆专题 (${state.photoStories.size})", fontSize = 12.sp) })
          FilterChip(selected = activeTab == 2, onClick = { activeTab = 2 }, label = { Text("🛡️ 净屏与隐藏 (${state.flaggedNonScenic.size})", fontSize = 12.sp) })
        }

        when (activeTab) {
          0 -> {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(
                value = searchDraft,
                onValueChange = { searchDraft = it },
                placeholder = { Text("搜城市 / 年份 / 目录关键词...", fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f)
              )
              FilterChip(
                selected = favOnly,
                onClick = {
                  favOnly = !favOnly
                  onLoadStoriesAndTimeline(selectedYm, searchDraft, "", favOnly, 0)
                },
                label = { Text("★ 仅收藏", fontSize = 11.sp) }
              )
              Button(onClick = { onLoadStoriesAndTimeline(selectedYm, searchDraft, "", favOnly, 0) }) {
                Text("筛选")
              }
            }
            if (state.timelineBuckets.isNotEmpty()) {
              Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                FilterChip(
                  selected = selectedYm.isBlank(),
                  onClick = {
                    selectedYm = ""
                    onLoadStoriesAndTimeline("", searchDraft, "", favOnly, 0)
                  },
                  label = { Text("全部年月", fontSize = 11.sp) }
                )
                state.timelineBuckets.take(24).forEach { b ->
                  FilterChip(
                    selected = selectedYm == b.ym,
                    onClick = {
                      selectedYm = b.ym
                      onLoadStoriesAndTimeline(b.ym, searchDraft, "", favOnly, 0)
                    },
                    label = { Text("${b.ym} (${b.count})", fontSize = 11.sp) }
                  )
                }
              }
            }
            if (state.isLoadingTimeline && state.timelineItems.isEmpty()) {
              Box(modifier = Modifier.fillMaxWidth().height(260.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = AccentBlue)
              }
            } else if (state.timelineItems.isEmpty()) {
              Text("当前筛选条件下暂无照片，请确认照片源已连接服务端。", color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(24.dp))
            } else {
              val ctx = LocalContext.current
              LazyVerticalGrid(
                columns = GridCells.Adaptive(148.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().weight(1f)
              ) {
                items(state.timelineItems, key = { it.url }) { item ->
                  Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF121C30),
                    border = BorderStroke(0.7.dp, if (item.isFavorite) AccentAmber.copy(alpha = 0.65f) else CardBorder),
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(145.dp)
                      .clip(RoundedCornerShape(12.dp))
                      .clickable { onJumpToPhoto(item) }
                  ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                      AsyncImage(
                        model = ImageRequest.Builder(ctx).data(item.thumbUrl.ifBlank { item.url }).size(420, 420).crossfade(true).build(),
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                      )
                      Box(
                        modifier = Modifier
                          .align(Alignment.BottomCenter)
                          .fillMaxWidth()
                          .background(Color(0x99000000))
                          .padding(horizontal = 6.dp, vertical = 3.dp)
                      ) {
                        Text(
                          text = item.locationName.ifBlank { item.capturedAt.ifBlank { item.title } },
                          color = TextPrimary,
                          fontSize = 10.sp,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis
                        )
                      }
                      if (item.isFavorite) {
                        Text("★", color = AccentAmber, fontSize = 13.sp, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp))
                      }
                    }
                  }
                }
              }
              if (state.timelineItems.size < state.timelineTotal) {
                OutlinedButton(
                  enabled = !state.isLoadingTimeline,
                  onClick = { onLoadStoriesAndTimeline(selectedYm, searchDraft, "", favOnly, state.timelineItems.size) },
                  modifier = Modifier.fillMaxWidth()
                ) {
                  Text("加载更多 (${state.timelineItems.size}/${state.timelineTotal})", fontSize = 12.sp)
                }
              }
            }
          }
          1 -> {
            val ctx = LocalContext.current
            LazyVerticalGrid(
              columns = GridCells.Adaptive(210.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.fillMaxWidth().weight(1f)
            ) {
              items(state.photoStories, key = { it.id }) { st ->
                Surface(
                  shape = RoundedCornerShape(14.dp),
                  color = Color(0xFF121C30),
                  border = BorderStroke(0.8.dp, AccentBlue.copy(alpha = 0.45f)),
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectFilter(st.filterExpr) }
                ) {
                  Box(modifier = Modifier.fillMaxSize()) {
                    if (st.coverUrl.isNotBlank()) {
                      AsyncImage(
                        model = ImageRequest.Builder(ctx).data(st.coverUrl).size(480, 320).build(),
                        contentDescription = st.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().alpha(0.45f)
                      )
                    }
                    Column(
                      modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
                      verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                      Text(st.title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                      Text(st.subtitle, color = AccentBlue, fontSize = 11.sp, maxLines = 1)
                    }
                  }
                }
              }
            }
          }
          else -> {
            Column(modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("系统自动拦截的非摄影/文档/截屏 (${state.flaggedNonScenic.size})", fontSize = 13.sp, color = AccentAmber)
                OutlinedButton(onClick = onClearHidden) { Text("恢复所有手动屏蔽照片", fontSize = 11.sp) }
              }
              if (state.flaggedNonScenic.isEmpty()) {
                Text("暂未发现被净屏算法拦截的图片，或当前未连接服务端。", color = TextMuted, fontSize = 12.sp)
              } else {
                val ctx = LocalContext.current
                state.flaggedNonScenic.take(24).forEach { f ->
                  Row(
                    modifier = Modifier.fillMaxWidth().background(Color(0xFF121C30), RoundedCornerShape(10.dp)).padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                  ) {
                    AsyncImage(
                      model = ImageRequest.Builder(ctx).data(f.thumbUrl).size(160, 160).build(),
                      contentDescription = f.rel,
                      contentScale = ContentScale.Crop,
                      modifier = Modifier.size(54.dp).clip(RoundedCornerShape(8.dp))
                    )
                    Column(modifier = Modifier.weight(1f)) {
                      Text(f.rel.substringAfterLast('/'), fontSize = 12.sp, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                      Text(f.reason, fontSize = 11.sp, color = AccentAmber)
                    }
                    OutlinedButton(onClick = { onUnflagNonScenic(f.rel) }) { Text("误杀放行", fontSize = 11.sp) }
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

private fun formatDurationMs(ms: Long): String {
  val totalSec = (ms / 1000L).coerceAtLeast(0L)
  val m = totalSec / 60L
  val s = totalSec % 60L
  return String.format(Locale.US, "%02d:%02d", m, s)
}

@Composable
private fun BrightnessControlModal(
  state: DashboardUiState,
  onSetManualBrightness: (Float?) -> Unit,
  onEnterNightClock: () -> Unit,
  onStartCleanLock: () -> Unit,
  onToggleGuestLock: (Boolean) -> Unit,
  onUpdateUiScale: (Float) -> Unit = {},
  onEditPowerSettings: () -> Unit,
  onDismiss: () -> Unit
) {
  val isAuto = state.manualBrightnessOverride == null
  var isDraggingBrightness by remember { mutableStateOf(false) }
  var sliderVal by remember {
    mutableFloatStateOf(
      if (state.effectiveBrightness >= 0f) state.effectiveBrightness.coerceIn(0.05f, 1.0f) else 0.6f
    )
  }
  LaunchedEffect(state.effectiveBrightness, isAuto) {
    if (!isDraggingBrightness && state.effectiveBrightness >= 0f) {
      sliderVal = state.effectiveBrightness.coerceIn(0.05f, 1.0f)
    }
  }
  var isDraggingScale by remember { mutableStateOf(false) }
  var scaleDraft by remember {
    mutableFloatStateOf(state.config.uiScale.coerceIn(0.55f, 1.35f))
  }
  LaunchedEffect(state.config.uiScale) {
    if (!isDraggingScale) {
      scaleDraft = state.config.uiScale.coerceIn(0.55f, 1.35f)
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    DenseModalScope {
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = Color(0xFF0B1120),
      border = BorderStroke(1.dp, AccentAmber.copy(alpha = 0.42f)),
      modifier = Modifier
        .fillMaxWidth(0.92f)
        .heightIn(max = rememberViewportMaxHeightDp(0.93f))
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(12.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.Brightness6, contentDescription = null, tint = AccentAmber, modifier = Modifier.size(20.dp))
            Text("屏幕亮度 · 显示缩放与供电策略", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
          }
          Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (!state.config.guestLockEnabled) {
              TextButton(onClick = onEditPowerSettings) { Text("电源设置") }
            }
            TextButton(onClick = onDismiss) { Text("完成") }
          }
        }

        val battVal = if (state.battery.hasBattery && state.battery.levelPercent >= 0) "${state.battery.levelPercent}%" else "常供电"
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          EnergyStatTile("当前调度", state.brightnessDecision.periodLabel, if (state.brightnessDecision.keepScreenAwake) "常亮开启" else "夜间休眠", AccentAmber, Modifier.weight(1f))
          EnergyStatTile("供电 / 电池", battVal, state.battery.guardNote, if (state.battery.hasBattery) AccentGreen else AccentBlue, Modifier.weight(1f))
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFF121C30), border = BorderStroke(0.7.dp, CardBorder), modifier = Modifier.weight(1f)) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Text("分时段自动亮度", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                Switch(
                  checked = isAuto,
                  onCheckedChange = { checked -> onSetManualBrightness(if (checked) null else sliderVal) }
                )
              }
              Text("手动临时亮度：${(sliderVal * 100).toInt()}%", fontSize = 11.sp, color = AccentAmber)
              Slider(
                value = sliderVal,
                onValueChange = {
                  isDraggingBrightness = true
                  sliderVal = it.coerceIn(0.05f, 1.0f)
                  onSetManualBrightness(sliderVal)
                },
                onValueChangeFinished = { isDraggingBrightness = false },
                valueRange = 0.05f..1.0f
              )
            }
          }

          Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFF121C30), border = BorderStroke(0.7.dp, CardBorder), modifier = Modifier.weight(1.25f)) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text("界面缩放与信息密度：${(scaleDraft * 100).toInt()}%（全局即效）", fontSize = 12.sp, color = AccentBlue, fontWeight = FontWeight.SemiBold)
              Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.horizontalWheelScrollRow()
              ) {
                listOf(0.58f to "58% 超密", 0.68f to "68% 高密", 0.78f to "78% 紧凑", 0.88f to "88%", 1.00f to "100% 标准", 1.15f to "115%", 1.28f to "128%").forEach { (preset, lbl) ->
                  FilterChip(
                    selected = kotlin.math.abs(scaleDraft - preset) < 0.025f,
                    onClick = {
                      scaleDraft = preset
                      onUpdateUiScale(preset)
                    },
                    label = { Text(lbl, fontSize = 10.sp) }
                  )
                }
              }
              Slider(
                value = scaleDraft,
                onValueChange = {
                  isDraggingScale = true
                  scaleDraft = (kotlin.math.round(it * 50f) / 50f).coerceIn(0.55f, 1.35f)
                },
                onValueChangeFinished = {
                  isDraggingScale = false
                  onUpdateUiScale(scaleDraft)
                },
                valueRange = 0.55f..1.35f
              )
            }
          }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          OutlinedButton(onClick = onEnterNightClock, modifier = Modifier.weight(1.2f)) {
            Icon(Icons.Outlined.Bedtime, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("夜间极简待机", fontSize = 12.sp)
          }
          OutlinedButton(onClick = onStartCleanLock, modifier = Modifier.weight(1f)) {
            Icon(Icons.Outlined.CleaningServices, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text("擦屏锁 15s", fontSize = 12.sp)
          }
          if (!state.config.guestLockEnabled) {
            OutlinedButton(
              onClick = { onToggleGuestLock(true) },
              modifier = Modifier.weight(1f)
            ) {
              Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(15.dp))
              Spacer(Modifier.width(4.dp))
              Text("访客只读锁", fontSize = 12.sp)
            }
          }
        }
      }
    }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CleanLockOverlay(
  secondsLeft: Int,
  onUnlock: () -> Unit
) {
  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color(0xDA050811))
      .pointerInput(Unit) {
        detectTapGestures(onTap = {}, onDoubleTap = {}, onLongPress = {})
      },
    contentAlignment = Alignment.Center
  ) {
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = CardBg,
      border = BorderStroke(1.dp, AccentBlue.copy(alpha = 0.6f)),
      modifier = Modifier.combinedClickable(onClick = {}, onLongClick = onUnlock)
    ) {
      Column(
        modifier = Modifier.padding(horizontal = 32.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Icon(Icons.Outlined.CleaningServices, contentDescription = null, tint = AccentBlue, modifier = Modifier.size(42.dp))
        Text("擦屏清洁锁定中", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Text("${secondsLeft} 秒后自动恢复触控", color = AccentAmber, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text("此时擦拭屏幕不会误触相框或家居开关\n（长按此卡片可提前解锁）", color = TextMuted, fontSize = 12.sp, textAlign = TextAlign.Center)
      }
    }
  }
}

@Composable
private fun WebConfigModal(
  serverUrl: String?,
  onStop: () -> Unit,
  onDismiss: () -> Unit
) {
  val qrTarget = serverUrl ?: "http://127.0.0.1:18080"
  val qrBitmap = remember(qrTarget) { QrCodeHelper.generateQrBitmap(qrTarget, 320) }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    DenseModalScope {
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = Color(0xFF0B1120),
      border = BorderStroke(1.dp, AccentBlue.copy(alpha = 0.42f)),
      modifier = Modifier
        .fillMaxWidth(0.78f)
        .heightIn(max = rememberViewportMaxHeightDp(0.84f))
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text("电脑 / 手机扫码远程配参", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TextButton(onClick = onStop) { Text("停止服务", color = AccentRed) }
            Button(onClick = onDismiss) { Text("后台保持运行") }
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(16.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          if (qrBitmap != null) {
            Surface(shape = RoundedCornerShape(12.dp), color = Color.White) {
              Image(
                bitmap = qrBitmap,
                contentDescription = "网页配参二维码",
                modifier = Modifier.padding(10.dp).size(160.dp)
              )
            }
          }
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("无需在平板软键盘输入长 Token：", fontSize = 13.sp, color = TextPrimary)
            Text("• 手机/电脑同局域网扫码或访问：\n$qrTarget", fontWeight = FontWeight.SemiBold, color = AccentBlue, fontSize = 12.sp)
            Text("• USB 连线电脑（adb forward）：\nhttp://127.0.0.1:18080", fontWeight = FontWeight.SemiBold, color = AccentGreen, fontSize = 12.sp)
            Text("保存后平板将自动重载全部数据源。", fontSize = 11.sp, color = TextMuted)
          }
        }
      }
    }
    }
  }
}

@Composable
private fun AppliancesDetailModal(
  initialCategory: String,
  haosData: HaosOverview?,
  rules: List<ApplianceAutomationRule>,
  haosAssistReply: String? = null,
  isLoadingAssist: Boolean = false,
  haosLogbook: List<HaosLogEntry> = emptyList(),
  isLoadingLogbook: Boolean = false,
  onToggleEntity: (String) -> Unit,
  onSetEntitySwitch: (String, Boolean, String) -> Unit,
  onSetNumberDoubleValue: (String, Double, String) -> Unit,
  onSetSelectOption: (String, String, String) -> Unit,
  onSetFanPercentage: (String, Int) -> Unit,
  onSetWaterHeaterTemp: (String, Double) -> Unit,
  onSetWaterHeaterMode: (String, String) -> Unit,
  onCallDomainService: (String, String, String, String) -> Unit = { _, _, _, _ -> },
  onSetMediaVolume: (String, Float) -> Unit = { _, _ -> },
  onSendMediaCommand: (String, String, String?) -> Unit = { _, _, _ -> },
  onSendNotify: (String, String) -> Unit = { _, _ -> },
  onTriggerSceneOrAutomation: (String, String) -> Unit = { _, _ -> },
  onAskAssist: (String) -> Unit = {},
  onLoadLogbook: () -> Unit = {},
  onSyncHaosSchema: () -> Unit = {},
  onTeachDeviceCategory: (String, String?, String) -> Unit = { _, _, _ -> },
  onTeachRoleBinding: (String, String?, String) -> Unit = { _, _, _ -> },
  onPressButton: (String, String) -> Unit,
  onBroadcastXiaoAi: (List<String>, String) -> Unit,
  onExecuteXiaoAiDirective: (List<String>, String) -> Unit = { _, _ -> },
  onAddRule: (ApplianceAutomationRule, Boolean) -> Unit,
  onUpdateRule: (ApplianceAutomationRule, Boolean) -> Unit = { _, _ -> },
  onToggleRule: (String) -> Unit,
  onDeleteRule: (String) -> Unit,
  onSetClimateTemp: (String, Double) -> Unit = { _, _ -> },
  onSetClimateMode: (String, String) -> Unit = { _, _ -> },
  onTurnOffEntities: (List<String>, String) -> Unit = { _, _ -> },
  haosBaseUrl: String = "",
  haosToken: String = "",
  onDismiss: () -> Unit
) {
  var selectedTab by remember(initialCategory) {
    val normalized = if (initialCategory == "security") "spaces" else initialCategory
    mutableStateOf(
      if (normalized in listOf("spaces", "floor_heat", "climate", "heater", "washer", "yuba", "kitchen_stove", "media_tv", "printer_env", "discover", "rules")) normalized else "spaces"
    )
  }
  val haptic = LocalHapticFeedback.current
  val entitiesMap = haosData?.applianceEntities.orEmpty()
  val speakers = haosData?.speakers.orEmpty()

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    DenseModalScope {
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = Color(0xFF0B1120),
      border = BorderStroke(1.dp, AccentBlue.copy(alpha = 0.42f)),
      modifier = Modifier
        .fillMaxWidth(0.96f)
        .fillMaxHeight(0.94f)
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        // 顶部状态栏
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
            Icon(Icons.Outlined.Home, contentDescription = null, tint = AccentBlue, modifier = Modifier.size(22.dp))
            Text("家电精细操控与小爱智能联动", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            haosData?.let { d ->
              val apActive = d.appliances?.items?.count { it.isActive } ?: 0
              BreathingStatusPill(
                text = if (apActive > 0) "$apActive 台大件运行中" else "全屋大件待机",
                color = if (apActive > 0) AccentAmber else AccentGreen,
                pulse = apActive > 0
              )
              d.energySummary?.let { eng ->
                BreathingStatusPill("⚡ ${eng.totalPowerWatts.toInt()}W", AccentBlue)
              }
            }
          }
          TextButton(onClick = onDismiss) { Text("关闭", fontSize = 12.sp) }
        }

        if (haosData == null) {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("HAOS 尚未连接或离线，请先检查 HAOS 配置。", color = TextMuted, fontSize = 13.sp)
          }
        } else {
          val allClimates = remember(haosData.allControllable) {
            haosData.allControllable
              .filter { it.domain == "climate" && it.state != "unavailable" }
              .distinctBy { it.entityId }
          }
          val floorHeatClimates = remember(allClimates) { allClimates.filter(::isFloorHeatingClimate) }
          val acClimates = remember(allClimates) { allClimates.filterNot(::isFloorHeatingClimate) }
          val heaterEnts = entitiesMap["heater"].orEmpty()
          val washerEnts = entitiesMap["washer"].orEmpty()
          val yubaEnts = entitiesMap["yuba"].orEmpty()
          val kitchenEnts = entitiesMap["kitchen_stove"].orEmpty()
          val printerItem = haosData.appliances?.items?.firstOrNull { it.category == "printer" }
          val printerEnvEnts = entitiesMap["printer_env"].orEmpty()
          val plugSwitchesCount = entitiesMap["plugs"].orEmpty().count { it.domain == "switch" }
          val fanEnts = remember(haosData.allControllable) {
            haosData.allControllable.filter { it.domain == "fan" && it.state != "unavailable" }
          }
          val secCamControls = entitiesMap["security_cam"].orEmpty().filter {
            val id = it.entityId.lowercase()
            "camera" in id || "ptz_camera" in id || "c302" in id || "chuangmi" in id || "摄像" in it.friendlyName
          }
          val hasMedia = haosData.mediaPlayers.isNotEmpty() || haosData.speakers.isNotEmpty()
          val hasPrinterEnv = haosData.cameras.isNotEmpty() || secCamControls.isNotEmpty() ||
            printerItem != null || printerEnvEnts.isNotEmpty() || fanEnts.isNotEmpty() || plugSwitchesCount > 0

          val envLabelParts = buildList {
            if (haosData.cameras.isNotEmpty() || secCamControls.isNotEmpty()) add("摄像")
            if (printerItem != null) add("打印")
            if (fanEnts.any { "fresh" in it.entityId.lowercase() || "新风" in it.friendlyName }) add("新风")
            else if (fanEnts.isNotEmpty()) add("净化")
            if (plugSwitchesCount > 0) add("插座")
          }
          val envLabel = if (envLabelParts.isNotEmpty()) "📷 ${envLabelParts.joinToString(" · ")}" else "📷 环境 · 外设"
          val envSubParts = buildList {
            if (haosData.cameras.isNotEmpty()) add("${haosData.cameras.size} 视频流")
            else if (secCamControls.isNotEmpty()) add("摄像控制")
            if (printerItem != null) add(printerItem.statusText.take(6))
            if (fanEnts.isNotEmpty()) add("${fanEnts.count { it.isActive }}/${fanEnts.size} 风机")
            if (plugSwitchesCount > 0) add("$plugSwitchesCount 插座")
          }
          val envSub = envSubParts.joinToString(" · ").ifBlank { "环境与外设" }

          val tabs = buildList {
            add(Triple("spaces", "🏡 空间 · 安防", "${haosData.spaceZones.size} 空间 · 网关流水"))
            if (floorHeatClimates.isNotEmpty()) {
              val activeCnt = floorHeatClimates.count { it.isActive }
              add(Triple("floor_heat", "🔥 地暖 · 温控", "${floorHeatClimates.size} 路 · $activeCnt 运行"))
            }
            if (acClimates.isNotEmpty()) {
              add(Triple("climate", "❄ 全屋空调", "${acClimates.size} 台分房温控"))
            }
            if (heaterEnts.isNotEmpty()) {
              add(Triple("heater", "🔥 燃气热水器", heaterEnts.firstOrNull { it.domain == "water_heater" }?.state ?: "精准水温"))
            }
            if (washerEnts.isNotEmpty()) {
              add(Triple("washer", "🧺 洗衣机", "${washerEnts.size} 实体 · 洗完提醒"))
            }
            if (yubaEnts.isNotEmpty()) {
              add(Triple("yuba", "♨ 卫生间浴霸", "暖风 / 吹风 / 照明"))
            }
            if (kitchenEnts.isNotEmpty()) {
              add(Triple("kitchen_stove", "🍳 净烟机 · 灶具", "风量 / PM2.5 / 定时"))
            }
            if (hasMedia) {
              add(Triple("media_tv", "📺 电视 · 音箱", "${haosData.mediaPlayers.size} 媒体 · 手机推送"))
            }
            if (hasPrinterEnv) {
              add(Triple("printer_env", envLabel, envSub))
            }
            add(Triple("discover", "🧠 插件 · 自学习", "${haosData.discoveredDevices.size} 设备 Schema"))
            add(Triple("rules", "🎙 小爱 · 情景", "${rules.count { it.enabled }} 条启用规则"))
          }
          val activeTab = if (tabs.any { it.first == selectedTab }) selectedTab else (tabs.firstOrNull()?.first ?: "spaces")
          LaunchedEffect(activeTab) {
            if (selectedTab != activeTab) selectedTab = activeTab
          }

          Row(
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            // 左侧分类侧边栏（避免横向裁切，全类别一目了然）
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = Color(0xFF0F172A),
              border = BorderStroke(0.8.dp, CardBorder),
              modifier = Modifier
                .weight(0.21f)
                .fillMaxHeight()
            ) {
              Column(
                modifier = Modifier
                  .fillMaxSize()
                  .padding(6.dp)
                  .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(3.dp)
              ) {
                tabs.forEach { (key, label, sub) ->
                  val isSel = selectedTab == key
                  Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isSel) AccentBlue.copy(alpha = 0.22f) else Color(0xFF141E33),
                    border = BorderStroke(if (isSel) 1.dp else 0.5.dp, if (isSel) AccentBlue else CardBorder),
                    modifier = Modifier
                      .fillMaxWidth()
                      .clip(RoundedCornerShape(8.dp))
                      .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selectedTab = key
                      }
                  ) {
                    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                      Text(label, fontSize = 11.sp, fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium, color = TextPrimary, maxLines = 1)
                      Text(sub, fontSize = 9.sp, color = if (isSel) AccentBlue else TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                  }
                }
              }
            }

            // 右侧操控工作区
            Column(
              modifier = Modifier
                .weight(0.79f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
              verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
            when (activeTab) {
              "spaces", "security" -> SpaceAndSecurityTab(
                haosData = haosData,
                securityEntities = entitiesMap["security_cam"].orEmpty(),
                haosLogbook = haosLogbook,
                isLoadingLogbook = isLoadingLogbook,
                onSetEntitySwitch = onSetEntitySwitch,
                onPressButton = onPressButton,
                onTurnOffEntities = onTurnOffEntities,
                onBroadcastXiaoAi = onBroadcastXiaoAi,
                onLoadLogbook = onLoadLogbook
              )
              "floor_heat" -> FloorHeatDetailTab(
                haosData = haosData,
                thermostats = floorHeatClimates,
                onToggleEntity = onToggleEntity,
                onSetEntitySwitch = onSetEntitySwitch,
                onSetClimateTemp = onSetClimateTemp,
                onSetClimateMode = onSetClimateMode,
                onSetSelectOption = onSetSelectOption,
                onPressButton = onPressButton,
                onTurnOffEntities = onTurnOffEntities
              )
              "climate" -> ClimateGridTab(
                haosData = haosData,
                featureSwitches = entitiesMap["climate_features"].orEmpty(),
                excludeFloorHeating = floorHeatClimates.isNotEmpty(),
                onToggleEntity = onToggleEntity,
                onSetEntitySwitch = onSetEntitySwitch,
                onSetClimateTemp = onSetClimateTemp,
                onSetClimateMode = onSetClimateMode,
                onTurnOffEntities = onTurnOffEntities
              )
              "heater" -> HeaterDetailTab(
                entities = entitiesMap["heater"].orEmpty(),
                speakers = speakers,
                allControllable = haosData.allControllable,
                onToggleEntity = onToggleEntity,
                onSetEntitySwitch = onSetEntitySwitch,
                onSetNumberDoubleValue = onSetNumberDoubleValue,
                onSetSelectOption = onSetSelectOption,
                onSetWaterHeaterTemp = onSetWaterHeaterTemp,
                onSetWaterHeaterMode = onSetWaterHeaterMode,
                onBroadcastXiaoAi = onBroadcastXiaoAi,
                onAddRule = onAddRule
              )
              "washer" -> WasherDetailTab(
                entities = entitiesMap["washer"].orEmpty(),
                resolvedRoles = haosData.resolvedRoles,
                speakers = speakers,
                allControllable = haosData.allControllable,
                onToggleEntity = onToggleEntity,
                onSetEntitySwitch = onSetEntitySwitch,
                onSetNumberDoubleValue = onSetNumberDoubleValue,
                onSetSelectOption = onSetSelectOption,
                onPressButton = onPressButton,
                onBroadcastXiaoAi = onBroadcastXiaoAi,
                onAddRule = onAddRule
              )
              "yuba" -> YubaDetailTab(
                entities = entitiesMap["yuba"].orEmpty(),
                speakers = speakers,
                allControllable = haosData.allControllable,
                onToggleEntity = onToggleEntity,
                onSetEntitySwitch = onSetEntitySwitch,
                onSetSelectOption = onSetSelectOption,
                onBroadcastXiaoAi = onBroadcastXiaoAi,
                onAddRule = onAddRule
              )
              "kitchen_stove" -> KitchenStoveDetailTab(
                entities = entitiesMap["kitchen_stove"].orEmpty(),
                speakers = speakers,
                allControllable = haosData.allControllable,
                onToggleEntity = onToggleEntity,
                onSetEntitySwitch = onSetEntitySwitch,
                onSetNumberDoubleValue = onSetNumberDoubleValue,
                onSetSelectOption = onSetSelectOption,
                onSetFanPercentage = onSetFanPercentage,
                onPressButton = onPressButton,
                onBroadcastXiaoAi = onBroadcastXiaoAi,
                onAddRule = onAddRule
              )
              "media_tv" -> MediaAndTvTab(
                haosData = haosData,
                onSetMediaVolume = onSetMediaVolume,
                onSendMediaCommand = onSendMediaCommand,
                onSendNotify = onSendNotify,
                onPressButton = onPressButton
              )
              "printer_env" -> PrinterEnvDetailTab(
                haosData = haosData,
                entities = entitiesMap["printer_env"].orEmpty(),
                plugEntities = entitiesMap["plugs"].orEmpty(),
                securityEntities = entitiesMap["security_cam"].orEmpty(),
                haosBaseUrl = haosBaseUrl,
                haosToken = haosToken,
                onSetEntitySwitch = onSetEntitySwitch,
                onSetFanPercentage = onSetFanPercentage,
                onTurnOffEntities = onTurnOffEntities
              )
              "discover" -> DiscoverAndLearnTab(
                haosData = haosData,
                onSyncSchema = onSyncHaosSchema,
                onTeachCategory = onTeachDeviceCategory,
                onTeachRole = onTeachRoleBinding,
                onToggleEntity = onToggleEntity,
                onSetEntitySwitch = onSetEntitySwitch,
                onSetNumberDoubleValue = onSetNumberDoubleValue,
                onSetSelectOption = onSetSelectOption,
                onPressButton = onPressButton,
                onCallDomainService = onCallDomainService
              )
              else -> ApplianceRulesTab(
                haosData = haosData,
                rules = rules,
                speakers = speakers,
                xiaoaiCtrlEntities = entitiesMap["xiaoai_ctrl"].orEmpty(),
                haosAssistReply = haosAssistReply,
                isLoadingAssist = isLoadingAssist,
                onSetEntitySwitch = onSetEntitySwitch,
                onSetWaterHeaterTemp = onSetWaterHeaterTemp,
                onPressButton = onPressButton,
                onTurnOffEntities = onTurnOffEntities,
                onBroadcastXiaoAi = onBroadcastXiaoAi,
                onExecuteXiaoAiDirective = onExecuteXiaoAiDirective,
                onTriggerSceneOrAutomation = onTriggerSceneOrAutomation,
                onAskAssist = onAskAssist,
                onAddRule = onAddRule,
                onUpdateRule = onUpdateRule,
                onToggleRule = onToggleRule,
                onDeleteRule = onDeleteRule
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

@Composable
private fun HeaterDetailTab(
  entities: List<HaosRichEntity>,
  speakers: List<com.framepad.data.haos.HaosControlEntity>,
  allControllable: List<com.framepad.data.haos.HaosControlEntity> = emptyList(),
  onToggleEntity: (String) -> Unit,
  onSetEntitySwitch: (String, Boolean, String) -> Unit,
  onSetNumberDoubleValue: (String, Double, String) -> Unit,
  onSetSelectOption: (String, String, String) -> Unit,
  onSetWaterHeaterTemp: (String, Double) -> Unit,
  onSetWaterHeaterMode: (String, String) -> Unit,
  onBroadcastXiaoAi: (List<String>, String) -> Unit,
  onAddRule: (ApplianceAutomationRule, Boolean) -> Unit
) {
  fun findEnd(suffix: String): HaosRichEntity? = entities.firstOrNull { it.entityId.endsWith(suffix, ignoreCase = true) }
  val wh = entities.firstOrNull { it.domain == "water_heater" }
  val targetNum = findEnd("_targettemp")
  val inTemp = findEnd("_inwatertemp")
  val outTemp = findEnd("_outwatertemp")
  val powerPct = findEnd("_realtimepowerpct")
  val gasTotal = findEnd("_totalusegasl")
  val waterTotal = findEnd("_totalwaterl")
  val flameOn = findEnd("_flamestatus")?.state.equals("on", true)
  val flowOn = findEnd("_flowstatus")?.state.equals("on", true)
  val fanOn = findEnd("_fanstatus")?.state.equals("on", true)
  val powerSw = findEnd("_onoffstatus")
  val scourSel = findEnd("_scourstate")
  val pressSel = findEnd("_pressurizemode")
  val curveSel = findEnd("_targetcurveid")
  val tankTempNum = findEnd("_tanktargettemp")
  val tankFluxNum = findEnd("_tanktargetflux")

  val curTargetTemp = targetNum?.state?.toDoubleOrNull() ?: wh?.state?.toDoubleOrNull() ?: 42.0
  var draftTemp by remember(targetNum?.state, wh?.entityId) {
    mutableFloatStateOf(curTargetTemp.toFloat().coerceIn(32f, 60f))
  }

  Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF121C30), border = BorderStroke(0.8.dp, AccentAmber.copy(alpha = 0.35f)), modifier = Modifier.fillMaxWidth()) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
          Text(if (flameOn) "🔥 正在燃烧加热" else if (flowOn) "💧 水流流动" else "燃气热水器待机", color = if (flameOn) AccentAmber else TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
          if (fanOn) Text("风机运行", color = AccentBlue, fontSize = 11.sp)
        }
        powerSw?.let { sw ->
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(if (sw.state == "on") "开机" else "已关机", fontSize = 12.sp, color = if (sw.state == "on") AccentGreen else TextMuted)
            Switch(checked = sw.state == "on", onCheckedChange = { onSetEntitySwitch(sw.entityId, it, "热水器电源") })
          }
        }
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ApplianceStatBadge("出水温度", "${outTemp?.state ?: "--"}°C", AccentAmber, Modifier.weight(1f))
        ApplianceStatBadge("进水温度", "${inTemp?.state ?: "--"}°C", AccentBlue, Modifier.weight(1f))
        ApplianceStatBadge("燃烧火力", "${powerPct?.state ?: "0"}%", AccentRed, Modifier.weight(1f))
        ApplianceStatBadge("累计用气/水", "${gasTotal?.state ?: "--"}L / ${waterTotal?.state ?: "--"}L", AccentGreen, Modifier.weight(1.3f))
      }
    }
  }

  // Exact temperature slider 32..60°C
  val tempEntityId = targetNum?.entityId ?: wh?.entityId
  if (tempEntityId != null) {
    Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF121C30), border = BorderStroke(0.7.dp, CardBorder), modifier = Modifier.fillMaxWidth()) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text("目标水温精确设定（32°C ~ 60°C，步进 1°C）", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AccentAmber)
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = {
              val next = (draftTemp.roundToInt() - 1).coerceIn(32, 60)
              draftTemp = next.toFloat()
              if (tempEntityId.startsWith("water_heater.")) onSetWaterHeaterTemp(tempEntityId, next.toDouble())
              else onSetNumberDoubleValue(tempEntityId, next.toDouble(), "目标水温")
            }) { Text("-1°C", fontSize = 11.sp) }
            Text("${draftTemp.roundToInt()}°C", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = AccentAmber)
            OutlinedButton(onClick = {
              val next = (draftTemp.roundToInt() + 1).coerceIn(32, 60)
              draftTemp = next.toFloat()
              if (tempEntityId.startsWith("water_heater.")) onSetWaterHeaterTemp(tempEntityId, next.toDouble())
              else onSetNumberDoubleValue(tempEntityId, next.toDouble(), "目标水温")
            }) { Text("+1°C", fontSize = 11.sp) }
          }
        }
        Slider(
          value = draftTemp,
          onValueChange = { draftTemp = it },
          onValueChangeFinished = {
            val v = draftTemp.roundToInt().coerceIn(32, 60)
            draftTemp = v.toFloat()
            if (tempEntityId.startsWith("water_heater.")) onSetWaterHeaterTemp(tempEntityId, v.toDouble())
            else onSetNumberDoubleValue(tempEntityId, v.toDouble(), "目标水温")
          },
          valueRange = 32f..60f,
          steps = 27
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
          listOf(36 to "36°C 温凉", 38 to "38°C 夏浴", 40 to "40°C 洗漱", 42 to "42°C 舒适", 45 to "45°C 冬浴", 48 to "48°C 驱寒", 52 to "52°C 厨用").forEach { (deg, lbl) ->
            FilterChip(
              selected = draftTemp.roundToInt() == deg,
              onClick = {
                draftTemp = deg.toFloat()
                if (tempEntityId.startsWith("water_heater.")) onSetWaterHeaterTemp(tempEntityId, deg.toDouble())
                else onSetNumberDoubleValue(tempEntityId, deg.toDouble(), "目标水温")
              },
              label = { Text(lbl, fontSize = 11.sp) }
            )
          }
        }
      }
    }
  }

  // Bath / Pressurize / Curve mode selects
  listOfNotNull(scourSel, pressSel, curveSel).forEach { sel ->
    RichSelectRowCard(entity = sel, onSelect = { opt -> onSetSelectOption(sel.entityId, opt, sel.friendlyName.removePrefix("海尔燃气热水器").trim()) })
  }

  // Bathtub temp + flux numbers + Remaining useful switches/numbers
  val otherControls = entities.filter {
    it.entityId != targetNum?.entityId &&
      it.entityId != powerSw?.entityId &&
      it.entityId != scourSel?.entityId &&
      it.entityId != pressSel?.entityId &&
      it.entityId != curveSel?.entityId &&
      it.domain in setOf("number", "switch")
  }
  if (otherControls.isNotEmpty()) {
    Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF121C30), border = BorderStroke(0.7.dp, CardBorder), modifier = Modifier.fillMaxWidth()) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("高级参数与浴缸注水控制", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AccentBlue)
        otherControls.forEach { ent ->
          if (ent.domain == "number") {
            RichNumberSliderRow(ent, "海尔燃气热水器", onSetNumberDoubleValue)
          } else {
            RichSwitchRow(ent, "海尔燃气热水器", onSetEntitySwitch)
          }
        }
      }
    }
  }
  if (tankTempNum == null && tankFluxNum == null && otherControls.isEmpty()) Unit

  // XiaoAi notification & automation presets for Water Heater
  QuickApplianceRuleCreatorCard(
    category = "heater",
    speakers = speakers,
    presets = listOf(
      ApplianceAutomationRule(
        id = "",
        category = "heater",
        title = "热水达 40°C 洗浴就绪提醒",
        triggerType = "numeric_gte",
        watchEntityId = outTemp?.entityId ?: "",
        triggerValue = "40",
        actionCommand = "notify_only",
        speakText = "热水器出水温度已达到 40 度，可以开始洗漱啦"
      ),
      ApplianceAutomationRule(
        id = "",
        category = "heater",
        title = "连续洗浴超 30 分钟安全提醒",
        triggerType = "state_match",
        watchEntityId = findEnd("_burntimehalfhourremindstatus")?.entityId ?: "",
        triggerValue = "on",
        actionCommand = "notify_only",
        speakText = "燃气热水器已连续燃烧超过三十分钟，请注意浴室通风与用气安全"
      ),
      ApplianceAutomationRule(
        id = "",
        category = "heater",
        title = "热水 50°C 超温防烫警报",
        triggerType = "state_match",
        watchEntityId = findEnd("_hightempremindstatus")?.entityId ?: "",
        triggerValue = "on",
        actionCommand = "notify_only",
        speakText = "注意，当前热水器水温超过 50 度，请小心烫伤"
      )
    ),
    allControllable = allControllable,
    onBroadcastXiaoAi = onBroadcastXiaoAi,
    onAddRule = onAddRule
  )
}

@Composable
private fun WasherDetailTab(
  entities: List<HaosRichEntity>,
  resolvedRoles: Map<String, String> = emptyMap(),
  speakers: List<com.framepad.data.haos.HaosControlEntity>,
  allControllable: List<com.framepad.data.haos.HaosControlEntity> = emptyList(),
  onToggleEntity: (String) -> Unit,
  onSetEntitySwitch: (String, Boolean, String) -> Unit,
  onSetNumberDoubleValue: (String, Double, String) -> Unit,
  onSetSelectOption: (String, String, String) -> Unit,
  onPressButton: (String, String) -> Unit,
  onBroadcastXiaoAi: (List<String>, String) -> Unit,
  onAddRule: (ApplianceAutomationRule, Boolean) -> Unit
) {
  fun findEnd(suffix: String): HaosRichEntity? = entities.firstOrNull { it.entityId.endsWith(suffix, ignoreCase = true) }
  fun findRole(roleKey: String, vararg suffixes: String): HaosRichEntity? {
    val bound = resolvedRoles[roleKey]
    if (!bound.isNullOrBlank()) entities.firstOrNull { it.entityId == bound }?.let { return it }
    return suffixes.firstNotNullOfOrNull { s -> findEnd(s) }
  }
  val runStatus = findRole("washer.run_status", "_run_status", "_washer")
  val leftTime = findRole("washer.left_time", "_left_time", "_remaining_time")
  val doorState = findEnd("_door_state")
  val powerSw = findRole("washer.power", "_switch_status", "_on")
  val startBtn = findRole("washer.start", "_start_wash")
  val pauseBtn = findRole("washer.pause", "_pause")
  val stopBtn = findEnd("_stop_washing")
  val modeSel = findRole("washer.mode", "_mode")

  Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF121C30), border = BorderStroke(0.8.dp, AccentBlue.copy(alpha = 0.35f)), modifier = Modifier.fillMaxWidth()) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("🧺 米家洗烘一体机 · ${runStatus?.state ?: "待机"}", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
        powerSw?.let { sw ->
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(if (sw.state == "on") "开机" else "关机", fontSize = 12.sp, color = if (sw.state == "on") AccentGreen else TextMuted)
            Switch(checked = sw.state == "on", onCheckedChange = { onSetEntitySwitch(sw.entityId, it, "洗衣机电源") })
          }
        }
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ApplianceStatBadge("运行状态", runStatus?.state ?: "--", AccentBlue, Modifier.weight(1f))
        ApplianceStatBadge("剩余时长", "${leftTime?.state ?: "0"} 分钟", AccentAmber, Modifier.weight(1f))
        ApplianceStatBadge("舱门状态", if (doorState?.state == "closed") "已锁紧" else (doorState?.state ?: "--"), AccentGreen, Modifier.weight(1f))
        ApplianceStatBadge("当前模式", modeSel?.state ?: "--", AccentPurple, Modifier.weight(1.2f))
      }
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        startBtn?.let { b ->
          Button(onClick = { onPressButton(b.entityId, "开始洗涤") }, modifier = Modifier.weight(1f)) {
            Text("▶ 开始/继续洗涤", fontSize = 12.sp)
          }
        }
        pauseBtn?.let { b ->
          OutlinedButton(onClick = { onPressButton(b.entityId, "暂停洗衣") }, modifier = Modifier.weight(1f)) {
            Text("⏸ 暂停", fontSize = 12.sp)
          }
        }
        stopBtn?.let { b ->
          OutlinedButton(onClick = { onPressButton(b.entityId, "停止洗涤") }, modifier = Modifier.weight(1f)) {
            Text("⏹ 停止", fontSize = 12.sp, color = AccentRed)
          }
        }
      }
      if (runStatus?.state?.lowercase() in setOf("pause", "paused") && startBtn != null) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = AccentGreen.copy(alpha = 0.16f),
          border = BorderStroke(0.7.dp, AccentGreen.copy(alpha = 0.55f)),
          modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable {
            onPressButton(startBtn.entityId, "继续洗涤")
          }
        ) {
          Text(
            text = "🧴 洗衣机已暂停 · 如已加完消毒液/柔顺剂，点击此处立即「▶ 继续洗涤」",
            color = AccentGreen,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
          )
        }
      }
    }
  }

  val modeLabels = mapOf(
    "Mix" to "混合洗",
    "Quick Wash" to "快洗",
    "Heavy Wash" to "强力洗",
    "Intensive" to "超强洗",
    "Spin" to "单脱水",
    "Drum Clean" to "筒自洁",
    "Delicate Wash" to "轻柔洗",
    "Wool" to "羊毛洗",
    "Rinse Spin" to "漂洗+脱水",
    "Bacteria Mite Removal" to "除菌除螨",
    "Soak" to "浸泡洗",
    "Curtain" to "窗帘洗",
    "Cool Quilt" to "夏凉被",
    "Down" to "羽绒服"
  )
  val dryDegreeLabels = mapOf("0" to "不烘", "1" to "微干", "2" to "标准干", "3" to "超干")
  val dryLevelLabels = mapOf("None" to "关闭烘干", "Smart" to "智能烘干", "Timing" to "定时烘干")
  entities.filter { it.domain == "select" }.forEach { sel ->
    RichSelectRowCard(
      entity = sel,
      optionMapper = { opt ->
        when {
          "drying_degree" in sel.entityId -> dryDegreeLabels[opt] ?: opt
          "drying_level" in sel.entityId -> dryLevelLabels[opt] ?: opt
          "rinsh" in sel.entityId -> "$opt 次"
          else -> modeLabels[opt]?.let { "$it ($opt)" } ?: opt
        }
      },
      onSelect = { opt -> onSetSelectOption(sel.entityId, opt, sel.friendlyName.removePrefix("洗衣机").trim()) }
    )
  }

  val numsAndSwitches = entities.filter { it.domain in setOf("number", "switch") && it.entityId != powerSw?.entityId }
  if (numsAndSwitches.isNotEmpty()) {
    Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF121C30), border = BorderStroke(0.7.dp, CardBorder), modifier = Modifier.fillMaxWidth()) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("水温 / 转速 / 水位 / 烘干精细参数", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AccentBlue)
        numsAndSwitches.forEach { ent ->
          if (ent.domain == "number") RichNumberSliderRow(ent, "洗衣机", onSetNumberDoubleValue)
          else RichSwitchRow(ent, "洗衣机", onSetEntitySwitch)
        }
      }
    }
  }

  QuickApplianceRuleCreatorCard(
    category = "washer",
    speakers = speakers,
    presets = listOf(
      ApplianceAutomationRule(
        id = "",
        category = "washer",
        title = "🧴 剩 18 分钟自动暂停 + 小爱通知加消毒液",
        triggerType = "numeric_lte",
        watchEntityId = leftTime?.entityId ?: "",
        guardEntityId = runStatus?.entityId ?: "",
        triggerValue = "18",
        requirePositive = true,
        oneShot = true,
        actionEntityId = pauseBtn?.entityId ?: "",
        actionCommand = "press",
        speakText = "洗衣机还剩 18 分钟即将进入漂洗，已为您自动暂停，请加入消毒液后点击继续"
      ),
      ApplianceAutomationRule(
        id = "",
        category = "washer",
        title = "🌊 进入漂洗阶段自动暂停 + 提醒加液",
        triggerType = "state_match",
        watchEntityId = runStatus?.entityId ?: "",
        triggerValue = "Rinse",
        oneShot = true,
        actionEntityId = pauseBtn?.entityId ?: "",
        actionCommand = "press",
        speakText = "洗衣机已进入漂洗阶段并自动暂停，请及时添加消毒液或柔顺剂"
      ),
      ApplianceAutomationRule(
        id = "",
        category = "washer",
        title = "🧺 洗衣结束后全屋小爱播报晾晒",
        triggerType = "state_become_idle",
        watchEntityId = runStatus?.entityId ?: "",
        oneShot = false,
        actionCommand = "notify_only",
        speakText = "洗衣机已经洗完啦，请记得及时去晾晒衣物"
      ),
      ApplianceAutomationRule(
        id = "",
        category = "washer",
        title = "⏰ 运行指定分钟后自动暂停 + 加液提醒",
        triggerType = "timer_countdown",
        delayMinutes = 20,
        oneShot = true,
        actionEntityId = pauseBtn?.entityId ?: "",
        actionCommand = "press",
        speakText = "定时时间已到，洗衣机已自动暂停，请去添加消毒液"
      )
    ),
    allControllable = allControllable,
    onBroadcastXiaoAi = onBroadcastXiaoAi,
    onAddRule = onAddRule
  )
}

@Composable
private fun YubaDetailTab(
  entities: List<HaosRichEntity>,
  speakers: List<com.framepad.data.haos.HaosControlEntity>,
  allControllable: List<com.framepad.data.haos.HaosControlEntity> = emptyList(),
  onToggleEntity: (String) -> Unit,
  onSetEntitySwitch: (String, Boolean, String) -> Unit,
  onSetSelectOption: (String, String, String) -> Unit,
  onBroadcastXiaoAi: (List<String>, String) -> Unit,
  onAddRule: (ApplianceAutomationRule, Boolean) -> Unit
) {
  val tempEnt = entities.firstOrNull { "temperature" in it.entityId }
  val lightEnt = entities.firstOrNull { it.domain == "light" }
  val switches = entities.filter { it.domain == "switch" }
    .distinctBy { it.friendlyName.replace("  ", " ").replace("开关 开关", "开关") }
  val selects = entities.filter { it.domain == "select" }

  val heat1Sw = switches.firstOrNull { "heating_2" !in it.entityId && ("heating" in it.entityId || "制热1" in it.friendlyName) }
  val ventSw = switches.firstOrNull { "ventilation" in it.entityId || "换气" in it.friendlyName }
  val mainSw = switches.firstOrNull { "switch_status" in it.entityId || "_on_p_2_1" in it.entityId }

  Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF121C30), border = BorderStroke(0.8.dp, AccentAmber.copy(alpha = 0.35f)), modifier = Modifier.fillMaxWidth()) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("♨ 卫生间浴霸实时面板 · ${tempEnt?.state ?: "--"}°C", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
        val activeSwitches = switches.filter { it.state == "on" }.map { it.entityId } + listOfNotNull(lightEnt?.takeIf { it.state == "on" }?.entityId)
        OutlinedButton(
          enabled = activeSwitches.isNotEmpty(),
          onClick = { activeSwitches.forEach { onSetEntitySwitch(it, false, "浴霸全关") } }
        ) {
          Text("一键全关 (${activeSwitches.size})", fontSize = 11.sp, color = AccentAmber)
        }
      }

      lightEnt?.let { lt ->
        RichSwitchRow(lt, "浴霸", onSetEntitySwitch)
      }
      switches.forEach { sw ->
        RichSwitchRow(sw, "浴霸", onSetEntitySwitch)
      }
    }
  }

  val linkLabels = mapOf("Noset" to "不联动", "Warm1" to "吹风联动暖1", "Warm2" to "吹风联动暖2", "Warm1 Warm2" to "联动双暖")
  selects.forEach { sel ->
    RichSelectRowCard(
      entity = sel,
      optionMapper = { opt -> linkLabels[opt] ?: opt },
      onSelect = { opt -> onSetSelectOption(sel.entityId, opt, sel.friendlyName.removePrefix("浴霸").trim()) }
    )
  }

  QuickApplianceRuleCreatorCard(
    category = "yuba",
    speakers = speakers,
    presets = listOf(
      ApplianceAutomationRule(
        id = "",
        category = "yuba",
        title = "浴霸暖风 15 分钟后自动关闭并小爱提醒",
        triggerType = "timer_countdown",
        delayMinutes = 15,
        actionEntityId = (heat1Sw ?: mainSw)?.entityId ?: "",
        actionCommand = "turn_off",
        speakText = "浴霸暖风十五分钟定时已到，已为您自动关闭"
      ),
      ApplianceAutomationRule(
        id = "",
        category = "yuba",
        title = "卫生间换气 20 分钟后自动停止",
        triggerType = "timer_countdown",
        delayMinutes = 20,
        actionEntityId = ventSw?.entityId ?: "",
        actionCommand = "turn_off",
        speakText = "卫生间浴霸换气二十分钟已完成，已自动关闭"
      )
    ),
    allControllable = allControllable,
    onBroadcastXiaoAi = onBroadcastXiaoAi,
    onAddRule = onAddRule
  )
}

@Composable
private fun KitchenStoveDetailTab(
  entities: List<HaosRichEntity>,
  speakers: List<com.framepad.data.haos.HaosControlEntity>,
  allControllable: List<com.framepad.data.haos.HaosControlEntity> = emptyList(),
  onToggleEntity: (String) -> Unit,
  onSetEntitySwitch: (String, Boolean, String) -> Unit,
  onSetNumberDoubleValue: (String, Double, String) -> Unit,
  onSetSelectOption: (String, String, String) -> Unit,
  onSetFanPercentage: (String, Int) -> Unit,
  onPressButton: (String, String) -> Unit,
  onBroadcastXiaoAi: (List<String>, String) -> Unit,
  onAddRule: (ApplianceAutomationRule, Boolean) -> Unit
) {
  fun findHas(sub: String): HaosRichEntity? = entities.firstOrNull { sub in it.entityId.lowercase() }
  val hoodSw = findHas("_on_p_2_1")
  val fanEnt = entities.firstOrNull { it.domain == "fan" && it.percentage != null } ?: entities.firstOrNull { it.domain == "fan" }
  val lightEnt = entities.firstOrNull { it.domain == "light" }
  val pmSensor = findHas("pm2_5_density") ?: findHas("pm25_density")
  val leftLevel = findHas("left_stove_level")
  val rightLevel = findHas("right_stove_level")
  val leftHeat = findHas("current_heat_level_p_11_2")
  val rightHeat = findHas("current_heat_level_p_12_2")
  val leftTimer = findHas("left_stove_timer")
  val rightTimer = findHas("right_stove_timer")

  Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF121C30), border = BorderStroke(0.8.dp, AccentGreen.copy(alpha = 0.35f)), modifier = Modifier.fillMaxWidth()) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("🍳 米家净烟机 P1 · 燃气灶具监控", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
        hoodSw?.let { sw ->
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(if (sw.state == "on") "烟机已开" else "烟机待机", fontSize = 12.sp, color = if (sw.state == "on") AccentGreen else TextMuted)
            Switch(checked = sw.state == "on", onCheckedChange = { onSetEntitySwitch(sw.entityId, it, "净烟机电源") })
          }
        }
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ApplianceStatBadge("厨房 PM2.5", "${pmSensor?.state ?: "--"} μg/m³", AccentGreen, Modifier.weight(1f))
        ApplianceStatBadge("左灶火力/温", "${leftLevel?.state ?: "--"} (${leftHeat?.state ?: "0"})", AccentAmber, Modifier.weight(1.1f))
        ApplianceStatBadge("右灶火力/温", "${rightLevel?.state ?: "--"} (${rightHeat?.state ?: "0"})", AccentAmber, Modifier.weight(1.1f))
        ApplianceStatBadge("灶具定时(左/右)", "${leftTimer?.state ?: "0"} / ${rightTimer?.state ?: "0"}m", AccentBlue, Modifier.weight(1.1f))
      }

      if (fanEnt != null) {
        val curPct = if (fanEnt.state == "off") 0 else (fanEnt.percentage ?: 0)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text("净烟机风速控制：${curPct}%", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AccentBlue)
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(0 to "关", 25 to "低档", 50 to "中档", 75 to "高档", 100 to "爆炒").forEach { (pct, lbl) ->
              FilterChip(
                selected = curPct == pct,
                onClick = { onSetFanPercentage(fanEnt.entityId, pct) },
                label = { Text(lbl, fontSize = 11.sp) }
              )
            }
          }
        }
      }
      lightEnt?.let { lt -> RichSwitchRow(lt, "米家净烟机P1", onSetEntitySwitch) }
    }
  }

  val btns = entities.filter { it.domain == "button" }
  if (btns.isNotEmpty()) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
      btns.forEach { b ->
        val label = b.friendlyName.removePrefix("米家净烟机P1").trim()
        OutlinedButton(onClick = { onPressButton(b.entityId, label) }) {
          Text(label, fontSize = 11.sp)
        }
      }
    }
  }

  entities.filter { it.domain == "select" }.forEach { sel ->
    RichSelectRowCard(sel) { opt -> onSetSelectOption(sel.entityId, opt, sel.friendlyName.removePrefix("米家净烟机P1").trim()) }
  }

  val detailNumsAndSw = entities.filter {
    it.domain in setOf("number", "switch") && it.entityId != hoodSw?.entityId
  }.distinctBy { it.friendlyName.replace("  ", " ") }
  if (detailNumsAndSw.isNotEmpty()) {
    Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF121C30), border = BorderStroke(0.7.dp, CardBorder), modifier = Modifier.fillMaxWidth()) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("烟灶联动 / 关机延时 / 熄屏与 PM2.5 阈值设置", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AccentBlue)
        detailNumsAndSw.forEach { ent ->
          if (ent.domain == "number") RichNumberSliderRow(ent, "米家净烟机P1", onSetNumberDoubleValue)
          else RichSwitchRow(ent, "米家净烟机P1", onSetEntitySwitch)
        }
      }
    }
  }

  QuickApplianceRuleCreatorCard(
    category = "kitchen_stove",
    speakers = speakers,
    presets = listOf(
      ApplianceAutomationRule(
        id = "",
        category = "kitchen_stove",
        title = "厨房 PM2.5 超 120 小爱提醒通风",
        triggerType = "numeric_gte",
        watchEntityId = pmSensor?.entityId ?: "",
        triggerValue = "120",
        actionCommand = "notify_only",
        speakText = "厨房 PM2.5 超过 120，建议提高净烟机风速或注意油烟排放"
      ),
      ApplianceAutomationRule(
        id = "",
        category = "kitchen_stove",
        title = "炖煮 25 分钟小爱提醒查看灶台",
        triggerType = "timer_countdown",
        delayMinutes = 25,
        actionCommand = "notify_only",
        speakText = "炖煮定时 25 分钟已到，请记得查看燃气灶与锅内汤汁"
      ),
      ApplianceAutomationRule(
        id = "",
        category = "kitchen_stove",
        title = "净烟机 10 分钟后自动关闭",
        triggerType = "timer_countdown",
        delayMinutes = 10,
        actionEntityId = hoodSw?.entityId ?: "",
        actionCommand = "turn_off",
        speakText = "净烟机十分钟倒计时结束，已为您自动关闭"
      )
    ),
    allControllable = allControllable,
    onBroadcastXiaoAi = onBroadcastXiaoAi,
    onAddRule = onAddRule
  )
}

@Composable
private fun SpaceAndSecurityTab(
  haosData: HaosOverview,
  securityEntities: List<HaosRichEntity>,
  haosLogbook: List<HaosLogEntry> = emptyList(),
  isLoadingLogbook: Boolean = false,
  onSetEntitySwitch: (String, Boolean, String) -> Unit,
  onPressButton: (String, String) -> Unit = { _, _ -> },
  onTurnOffEntities: (List<String>, String) -> Unit,
  onBroadcastXiaoAi: (List<String>, String) -> Unit,
  onLoadLogbook: () -> Unit = {}
) {
  val speakers = haosData.speakers.map { it.entityId }
  if (haosData.waterLeakAlerts.isNotEmpty()) {
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = AccentRed.copy(alpha = 0.22f),
      border = BorderStroke(1.2.dp, AccentRed),
      modifier = Modifier.fillMaxWidth()
    ) {
      Row(
        modifier = Modifier.padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text("🚨 漏水 / 浸水告警", color = AccentRed, fontSize = 14.sp, fontWeight = FontWeight.Bold)
          Text(haosData.waterLeakAlerts.joinToString("、"), color = TextPrimary, fontSize = 12.sp)
        }
        if (speakers.isNotEmpty()) {
          OutlinedButton(onClick = {
            onBroadcastXiaoAi(speakers.take(1), "紧急提醒：${haosData.waterLeakAlerts.joinToString("、")}检测到浸水异常，请立即检查")
          }) { Text("小爱广播", fontSize = 11.sp, color = AccentRed) }
        }
      }
    }
  }

  val ap = haosData.appliances
  Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
    ApplianceStatBadge(
      label = "室外雨感",
      value = if (ap?.rainDetected == true) "🌧 有雨" else "无雨干燥",
      accent = if (ap?.rainDetected == true) AccentAmber else AccentGreen,
      modifier = Modifier.weight(1f)
    )
    ApplianceStatBadge(
      label = "未关窗户",
      value = "${ap?.openWindowsCount ?: 0} 扇",
      accent = if ((ap?.openWindowsCount ?: 0) > 0) AccentAmber else AccentGreen,
      modifier = Modifier.weight(1f)
    )
    ApplianceStatBadge(
      label = "家庭网络",
      value = if (ap?.networkHealthy != false) "在线畅通" else "⚠ 异常",
      accent = if (ap?.networkHealthy != false) AccentGreen else AccentRed,
      modifier = Modifier.weight(1f)
    )
  }
  ap?.networkStatusText?.takeIf { it.isNotBlank() }?.let { netDetail ->
    Text(
      text = "🌐 路由实况：$netDetail",
      fontSize = 11.sp,
      color = if (ap.networkHealthy) AccentGreen else AccentAmber,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
  }

  haosData.routerStats?.let { rs ->
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = Color(0xFF101D33),
      border = BorderStroke(0.8.dp, AccentBlue.copy(alpha = 0.45f)),
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Outlined.Wifi, contentDescription = null, tint = AccentBlue, modifier = Modifier.size(16.dp))
            Text(rs.routerName, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
          }
          rs.reconnectButtonId?.let { btnId ->
            OutlinedButton(onClick = { onPressButton(btnId, "重连爱快 WAN") }) {
              Text("重连 WAN", fontSize = 11.sp, color = AccentAmber)
            }
          }
        }
        val wanMeta = listOfNotNull(
          rs.wanIp?.let { "公网 $it" },
          rs.wanUptime?.let { "在线 $it" },
          rs.downloadRate?.let { "⬇ $it" },
          rs.uploadRate?.let { "⬆ $it" }
        ).joinToString(" · ")
        if (wanMeta.isNotBlank()) {
          Text(wanMeta, fontSize = 11.sp, color = TextMuted)
        }
        if (rs.gateways.isNotEmpty()) {
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            rs.gateways.forEach { (gwName, gwState, gwMetric) ->
              val ok = gwState.equals("online", true) || gwState.equals("none", true)
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (ok) Color(0xFF0E2922) else Color(0xFF2B181A),
                border = BorderStroke(0.6.dp, if (ok) AccentGreen.copy(alpha = 0.5f) else AccentRed.copy(alpha = 0.5f))
              ) {
                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                  Text("$gwName · ${if (ok) "在线" else gwState}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = if (ok) AccentGreen else AccentRed)
                  if (gwMetric.isNotBlank()) {
                    Text(gwMetric, fontSize = 10.sp, color = TextMuted)
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  Text("全屋空间人在雷达与房间速览 (${haosData.spaceZones.size} 个空间)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AccentBlue)
  if (haosData.spaceZones.isEmpty()) {
    Text("暂未识别到空间区域传感器。", color = TextMuted, fontSize = 12.sp)
  } else {
    haosData.spaceZones.chunked(2).forEach { rowZones ->
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        rowZones.forEach { zone ->
          val activeRoomIds = haosData.allControllable.filter {
            it.isActive && it.domain in setOf("light", "switch") &&
              (it.areaName == zone.name || it.friendlyName == zone.name || it.friendlyName.startsWith("${zone.name} "))
          }.map { it.entityId }.distinct()
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (zone.occupied == true) Color(0xFF0F2420) else Color(0xFF121C30),
            border = BorderStroke(
              width = if (zone.waterLeak || zone.windowOpen || zone.occupied == true) 1.dp else 0.7.dp,
              color = when {
                zone.waterLeak -> AccentRed
                zone.windowOpen -> AccentAmber.copy(alpha = 0.8f)
                zone.occupied == true -> AccentGreen.copy(alpha = 0.7f)
                else -> CardBorder
              }
            ),
            modifier = Modifier.weight(1f)
          ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(zone.name, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                val occLabel = when (zone.occupied) {
                  true -> "● 有人"
                  false -> "无人"
                  null -> "未绑雷达"
                }
                val occColor = when (zone.occupied) {
                  true -> AccentGreen
                  false -> TextMuted
                  null -> TextMuted.copy(alpha = 0.7f)
                }
                Text(occLabel, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = occColor)
              }
              val envText = listOfNotNull(
                zone.tempC,
                zone.humidityPct,
                if (zone.windowOpen) "🪟 窗未关" else null,
                if (zone.waterLeak) "💧 漏水" else null
              ).joinToString(" · ").ifBlank { "环境正常" }
              Text(envText, fontSize = 11.sp, color = if (zone.waterLeak) AccentRed else if (zone.windowOpen) AccentAmber else TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                  "已开启 ${zone.activeDeviceCount}/${zone.deviceCount}",
                  fontSize = 11.sp,
                  color = if (zone.activeDeviceCount > 0) AccentAmber else TextMuted
                )
                if (activeRoomIds.isNotEmpty()) {
                  OutlinedButton(
                    onClick = { onTurnOffEntities(activeRoomIds, "${zone.name}设备") },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.height(26.dp)
                  ) {
                    Text("关${zone.name}", fontSize = 10.sp, color = AccentAmber)
                  }
                }
              }
            }
          }
        }
        if (rowZones.size == 1) {
          Spacer(modifier = Modifier.weight(1f))
        }
      }
    }
  }

  if (securityEntities.isNotEmpty()) {
    val secSwitches = securityEntities.filter { it.domain == "switch" }
    val secSensors = securityEntities.filter { it.domain != "switch" }.take(12)
    Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF121C30), border = BorderStroke(0.7.dp, CardBorder), modifier = Modifier.fillMaxWidth()) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Icon(Icons.Outlined.Security, contentDescription = null, tint = AccentBlue, modifier = Modifier.size(16.dp))
          Text("门锁 · 门窗 · 摄像头安防状态", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AccentBlue)
        }
        secSwitches.forEach { sw -> RichSwitchRow(sw, "", onSetEntitySwitch) }
        if (secSensors.isNotEmpty()) {
          secSensors.forEach { s ->
            val stText = when (s.state.lowercase()) {
              "on", "open", "unlocked", "detected" -> "⚠ 开启/触发"
              "off", "closed", "locked", "clear" -> "正常 (${s.state})"
              else -> "${s.state}${s.unit}"
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text(s.friendlyName, fontSize = 11.sp, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
              Text(stText, fontSize = 11.sp, color = if (stText.startsWith("⚠")) AccentAmber else TextMuted)
            }
          }
        }
      }
    }
  }

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = Color(0xFF121C30),
    border = BorderStroke(0.7.dp, CardBorder),
    modifier = Modifier.fillMaxWidth()
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text("📜 全屋家居动态流水 (${haosLogbook.size})", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AccentBlue)
        OutlinedButton(enabled = !isLoadingLogbook, onClick = onLoadLogbook) {
          if (isLoadingLogbook) {
            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = AccentBlue)
          } else {
            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text("拉取近 12h 记录", fontSize = 11.sp)
          }
        }
      }
      if (haosLogbook.isEmpty()) {
        Text("点击右上角按钮即可从 HAOS Logbook 读取门锁、开关、传感器最近 12 小时触发历史。", fontSize = 11.sp, color = TextMuted)
      } else {
        haosLogbook.take(18).forEach { entry ->
          val timeText = remember(entry.whenIso) {
            try {
              OffsetDateTime.parse(entry.whenIso)
                .atZoneSameInstant(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("HH:mm:ss"))
            } catch (_: Throwable) {
              entry.whenIso.substringAfter('T', entry.whenIso).take(8)
            }
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(timeText, fontSize = 10.sp, color = AccentBlue)
            Text(entry.name, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text(entry.message, fontSize = 11.sp, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
        }
      }
    }
  }
}

private fun isFloorHeatingClimate(entity: HaosControlEntity): Boolean {
  val corpus = "${entity.entityId} ${entity.friendlyName} ${entity.areaName.orEmpty()}".lowercase()
  return listOf("地暖", "温控器", "thermostat", "floor_heat", "underfloor", "wk168", "wkq20", "suittc", "scdvb").any { it in corpus }
}

@Composable
private fun FloorHeatDetailTab(
  haosData: HaosOverview,
  thermostats: List<HaosControlEntity>,
  onToggleEntity: (String) -> Unit,
  onSetEntitySwitch: (String, Boolean, String) -> Unit = { _, _, _ -> },
  onSetClimateTemp: (String, Double) -> Unit,
  onSetClimateMode: (String, String) -> Unit,
  onSetSelectOption: (String, String, String) -> Unit = { _, _, _ -> },
  onPressButton: (String, String) -> Unit = { _, _ -> },
  onTurnOffEntities: (List<String>, String) -> Unit
) {
  val activeIds = thermostats.filter { it.isActive }.map { it.entityId }
  val modeNames = mapOf(
    "off" to "关机",
    "heat" to "制热",
    "auto" to "自动",
    "heat_cool" to "恒温",
    "cool" to "制冷",
    "dry" to "除湿",
    "fan_only" to "送风"
  )

  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
    Text("地暖与温控器总控 (${thermostats.size} 路)", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = AccentAmber)
    if (activeIds.isNotEmpty()) {
      OutlinedButton(onClick = { onTurnOffEntities(activeIds, "全部地暖温控器") }) {
        Text("全部关闭 (${activeIds.size})", fontSize = 11.sp, color = AccentAmber)
      }
    }
  }
  if (thermostats.isEmpty()) {
    Text("暂未发现地暖或温控器实体。", color = TextMuted, fontSize = 12.sp)
    return
  }
  thermostats.chunked(2).forEach { pair ->
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
      pair.forEach { fh ->
        var draftTemp by remember(fh.entityId, fh.targetTempC) {
          mutableFloatStateOf((fh.targetTempC ?: 20.0).toFloat().coerceIn(5f, 35f))
        }
        val cleanTitle = fh.friendlyName.replace("  ", " ").trim()
        val devToken = fh.entityId.substringAfter('.').split('_').take(4).joinToString("_").lowercase()
        val extraEntities = remember(haosData.discoveredDevices, fh.entityId) {
          haosData.discoveredDevices
            .flatMap { it.entities }
            .filter { ent ->
              val id = ent.entityId.lowercase()
              ent.entityId != fh.entityId &&
                ent.domain in setOf("switch", "button", "select") &&
                devToken.isNotBlank() && devToken in id &&
                !id.endsWith("_indicator_light") &&
                "toggle" !in id && "temperature_up" !in id && "temperature_down" !in id &&
                "calibrat" !in id && "factory" !in id
            }
            .distinctBy { it.entityId }
        }
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = Color(0xFF1A161E),
          border = BorderStroke(1.dp, if (fh.isActive) AccentAmber.copy(alpha = 0.78f) else CardBorder),
          modifier = Modifier.weight(1f)
        ) {
          Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Column(modifier = Modifier.weight(1f)) {
                Text("${fh.areaName?.let { "[$it] " }.orEmpty()}$cleanTitle", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val info = listOfNotNull(
                  fh.currentTempC?.let { "室温 ${it}°C" },
                  fh.targetTempC?.let { "目标 ${it.toInt()}°C" },
                  modeNames[fh.state.lowercase()] ?: fh.state
                ).joinToString(" · ")
                Text(info, fontSize = 11.sp, color = if (fh.isActive) AccentAmber else TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
              Switch(checked = fh.isActive, onCheckedChange = { onToggleEntity(fh.entityId) })
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              OutlinedButton(
                onClick = {
                  val next = (draftTemp.roundToInt() - 1).coerceIn(5, 35)
                  draftTemp = next.toFloat()
                  onSetClimateTemp(fh.entityId, next.toDouble())
                },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
              ) { Text("-1°", fontSize = 10.sp) }
              Slider(
                value = draftTemp,
                onValueChange = { draftTemp = it },
                onValueChangeFinished = { onSetClimateTemp(fh.entityId, draftTemp.roundToInt().coerceIn(5, 35).toDouble()) },
                valueRange = 5f..35f,
                steps = 29,
                modifier = Modifier.weight(1f)
              )
              OutlinedButton(
                onClick = {
                  val next = (draftTemp.roundToInt() + 1).coerceIn(5, 35)
                  draftTemp = next.toFloat()
                  onSetClimateTemp(fh.entityId, next.toDouble())
                },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
              ) { Text("+1°", fontSize = 10.sp) }
              Text("${draftTemp.roundToInt()}°C", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AccentAmber)
            }
            if (fh.hvacModes.isNotEmpty()) {
              Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                fh.hvacModes.forEach { m ->
                  FilterChip(
                    selected = fh.state.equals(m, true),
                    onClick = { onSetClimateMode(fh.entityId, m) },
                    label = { Text(modeNames[m.lowercase()] ?: m, fontSize = 10.sp) }
                  )
                }
              }
            }
            val valveSelects = extraEntities.filter { it.domain == "select" && it.options.isNotEmpty() }
            val extraButtons = extraEntities.filter { it.domain == "button" }
            val extraSwitches = extraEntities.filter { it.domain == "switch" }
            if (valveSelects.isNotEmpty() || extraButtons.isNotEmpty() || extraSwitches.isNotEmpty()) {
              HorizontalDivider(color = CardBorder)
            }
            extraSwitches.forEach { sw ->
              val shortName = sw.friendlyName.substringAfter("*").substringAfterLast("  ").trim().ifBlank { sw.friendlyName }
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(shortName, fontSize = 11.sp, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Switch(checked = sw.state.equals("on", true), onCheckedChange = { onSetEntitySwitch(sw.entityId, it, shortName) })
              }
            }
            if (extraButtons.isNotEmpty()) {
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                extraButtons.forEach { btn ->
                  val shortLbl = btn.friendlyName.substringAfter("其他功能").substringAfter("*").trim().ifBlank { btn.friendlyName }
                  OutlinedButton(onClick = { onPressButton(btn.entityId, shortLbl) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                    Text(shortLbl, fontSize = 10.sp)
                  }
                }
              }
            }
            valveSelects.forEach { sel ->
              val shortLbl = sel.friendlyName.substringAfter("其他功能").substringAfter("*").trim().ifBlank { sel.friendlyName }
              Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("$shortLbl：${sel.state}", fontSize = 10.sp, color = TextMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                  sel.options.forEach { opt ->
                    FilterChip(
                      selected = sel.state == opt,
                      onClick = { onSetSelectOption(sel.entityId, opt, shortLbl) },
                      label = { Text(opt, fontSize = 10.sp) }
                    )
                  }
                }
              }
            }
          }
        }
      }
      if (pair.size == 1) Spacer(Modifier.weight(1f))
    }
  }
}

@Composable
private fun ClimateGridTab(
  haosData: HaosOverview,
  featureSwitches: List<HaosRichEntity> = emptyList(),
  excludeFloorHeating: Boolean = false,
  onToggleEntity: (String) -> Unit,
  onSetEntitySwitch: (String, Boolean, String) -> Unit = { _, _, _ -> },
  onSetClimateTemp: (String, Double) -> Unit,
  onSetClimateMode: (String, String) -> Unit,
  onTurnOffEntities: (List<String>, String) -> Unit
) {
  val climates = remember(haosData.allControllable, excludeFloorHeating) {
    haosData.allControllable
      .filter { it.domain == "climate" && it.state != "unavailable" && (!excludeFloorHeating || !isFloorHeatingClimate(it)) }
      .sortedByDescending { it.hvacModes.size }
      .distinctBy { it.entityId }
  }
  val activeClimates = climates.filter { it.isActive }.map { it.entityId }
  val modeNames = mapOf("off" to "关机", "cool" to "制冷", "heat" to "制热", "dry" to "除湿", "fan_only" to "送风", "auto" to "自动")

  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
    Text("全屋分房间空调总控 (${climates.size} 台)", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
    OutlinedButton(
      enabled = activeClimates.isNotEmpty(),
      onClick = { onTurnOffEntities(activeClimates, "全屋空调") }
    ) {
      Text("全部关闭 (${activeClimates.size})", fontSize = 11.sp, color = if (activeClimates.isNotEmpty()) AccentAmber else TextMuted)
    }
  }
  if (climates.isEmpty()) {
    Text("暂未发现空调实体。", color = TextMuted, fontSize = 12.sp)
  } else {
    climates.chunked(2).forEach { pair ->
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
        pair.forEach { ac ->
          var draftTemp by remember(ac.entityId, ac.targetTempC) {
            mutableFloatStateOf((ac.targetTempC ?: 24.0).toFloat().coerceIn(16f, 30f))
          }
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFF121C30),
            border = BorderStroke(0.9.dp, if (ac.isActive) AccentBlue.copy(alpha = 0.7f) else CardBorder),
            modifier = Modifier.weight(1f)
          ) {
            Column(modifier = Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                  val baseName = ac.friendlyName.replace("  ", " ").trim()
                  val displayTitle = if (isFloorHeatingClimate(ac) || "空调" in baseName || "柜机" in baseName) baseName else "$baseName 空调"
                  Text("${ac.areaName?.let { "[$it] " }.orEmpty()}$displayTitle", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  val roomInfo = listOfNotNull(
                    ac.currentTempC?.let { "室温 ${it}°C" },
                    ac.targetTempC?.let { "目标 ${it.toInt()}°C" },
                    modeNames[ac.state.lowercase()] ?: ac.state
                  ).joinToString(" · ")
                  Text(roomInfo, fontSize = 10.sp, color = if (ac.isActive) AccentBlue else TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Switch(checked = ac.isActive, onCheckedChange = { onToggleEntity(ac.entityId) })
              }
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedButton(
                  onClick = {
                    val next = (draftTemp.roundToInt() - 1).coerceIn(16, 30)
                    draftTemp = next.toFloat()
                    onSetClimateTemp(ac.entityId, next.toDouble())
                  },
                  contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) { Text("-1°", fontSize = 10.sp) }
                Slider(
                  value = draftTemp,
                  onValueChange = { draftTemp = it },
                  onValueChangeFinished = { onSetClimateTemp(ac.entityId, draftTemp.roundToInt().coerceIn(16, 30).toDouble()) },
                  valueRange = 16f..30f,
                  steps = 13,
                  modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                  onClick = {
                    val next = (draftTemp.roundToInt() + 1).coerceIn(16, 30)
                    draftTemp = next.toFloat()
                    onSetClimateTemp(ac.entityId, next.toDouble())
                  },
                  contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) { Text("+1°", fontSize = 10.sp) }
                Text("${draftTemp.roundToInt()}°C", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AccentAmber)
              }
              if (ac.hvacModes.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                  ac.hvacModes.forEach { m ->
                    FilterChip(
                      selected = ac.state.equals(m, true),
                      onClick = { onSetClimateMode(ac.entityId, m) },
                      label = { Text(modeNames[m.lowercase()] ?: m, fontSize = 10.sp) }
                    )
                  }
                }
              }
              val prefixToken = ac.entityId.substringAfter('.').substringBefore("_air_conditioner").lowercase()
              val matchedSwitches = featureSwitches.filter { prefixToken.isNotBlank() && prefixToken in it.entityId.lowercase() }
              if (matchedSwitches.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                  matchedSwitches.forEach { fsw ->
                    val isOn = fsw.state.equals("on", true)
                    val shortLbl = fsw.friendlyName
                      .replace("小米", "").replace("空调", "").replace("客厅", "").replace("主卧", "").replace("小屋", "").replace("奶奶屋", "")
                      .trim().ifBlank { fsw.friendlyName }
                    FilterChip(
                      selected = isOn,
                      onClick = { onSetEntitySwitch(fsw.entityId, !isOn, fsw.friendlyName) },
                      label = { Text(shortLbl, fontSize = 10.sp) }
                    )
                  }
                }
              }
            }
          }
        }
        if (pair.size == 1) Spacer(Modifier.weight(1f))
      }
    }
  }
}

@Composable
private fun PrinterEnvDetailTab(
  haosData: HaosOverview,
  entities: List<HaosRichEntity>,
  plugEntities: List<HaosRichEntity> = emptyList(),
  securityEntities: List<HaosRichEntity> = emptyList(),
  haosBaseUrl: String,
  haosToken: String,
  onSetEntitySwitch: (String, Boolean, String) -> Unit,
  onSetFanPercentage: (String, Int) -> Unit,
  onTurnOffEntities: (List<String>, String) -> Unit = { _, _ -> }
) {
  val printerItem = haosData.appliances?.items?.firstOrNull { it.category == "printer" }
  val cams = haosData.cameras
  var selectedCamIdx by remember(cams.size) { mutableIntStateOf(0) }
  val activeCam = cams.getOrNull(selectedCamIdx)
  val fanControls = remember(haosData.allControllable) {
    haosData.allControllable.filter { it.domain == "fan" && it.state != "unavailable" }
  }
  val purifierPm = entities.firstOrNull { ("zhimi" in it.entityId.lowercase() || "pm25" in it.entityId.lowercase()) && "pm25" in it.entityId.lowercase() }
  val printerLights = entities.filter { it.domain == "light" }
  val camSwitches = securityEntities.filter { it.domain == "switch" }
  val camSensors = securityEntities.filter {
    it.domain == "binary_sensor" && ("camera" in it.entityId.lowercase() || "ptz" in it.entityId.lowercase() || "摄像" in it.friendlyName)
  }

  if (printerItem != null || printerLights.isNotEmpty()) {
    Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF121C30), border = BorderStroke(0.8.dp, AccentPurple.copy(alpha = 0.45f)), modifier = Modifier.fillMaxWidth()) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val printerTitle = printerItem?.title ?: "打印机"
        val printerStatus = printerItem?.statusText ?: "已接入"
        val printerDetail = printerItem?.detailText
        Text("🖨 $printerTitle · $printerStatus", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
        if (!printerDetail.isNullOrBlank()) {
          Text(printerDetail, fontSize = 12.sp, color = TextMuted)
        }
        printerLights.forEach { lt ->
          RichSwitchRow(lt, "", onSetEntitySwitch)
        }
      }
    }
  }

  if (cams.isNotEmpty() || camSwitches.isNotEmpty() || camSensors.isNotEmpty()) {
    Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF121C30), border = BorderStroke(0.8.dp, AccentBlue.copy(alpha = 0.45f)), modifier = Modifier.fillMaxWidth()) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val camTitle = if (cams.isNotEmpty()) "📷 实时监控摄像 (${cams.size} 路视频流)" else "📷 摄像机与安防控制"
        Text(camTitle, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
        if (cams.isNotEmpty() && haosBaseUrl.isNotBlank() && activeCam != null) {
          val ctx = LocalContext.current
          var camTick by remember(activeCam.entityId) { mutableStateOf(System.currentTimeMillis()) }
          LaunchedEffect(activeCam.entityId) {
            while (true) {
              delay(3_000L)
              camTick = System.currentTimeMillis()
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            cams.forEachIndexed { idx, cam ->
              FilterChip(
                selected = selectedCamIdx == idx,
                onClick = { selectedCamIdx = idx },
                label = { Text("📷 ${cam.friendlyName.take(10)}", fontSize = 11.sp) }
              )
            }
            OutlinedButton(onClick = { camTick = System.currentTimeMillis() }) { Text("刷新画面", fontSize = 11.sp) }
          }
          val cleanBase = remember(haosBaseUrl) {
            val t = haosBaseUrl.trim().trimEnd('/')
            if (t.startsWith("http://", true) || t.startsWith("https://", true)) t else "http://$t"
          }
          AsyncImage(
            model = ImageRequest.Builder(ctx)
              .data("$cleanBase/api/camera_proxy/${activeCam.entityId}?_ts=$camTick")
              .apply { if (haosToken.isNotBlank()) addHeader("Authorization", "Bearer $haosToken") }
              .build(),
            contentDescription = activeCam.friendlyName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(10.dp)).background(Color.Black)
          )
        } else {
          Text("已检测到摄像机控制/状态实体，当前 HAOS 暂未暴露实时视频流（camera.*）；如需画面快照请在 HAOS 中添加摄像机流集成。", fontSize = 11.sp, color = TextMuted)
          camSensors.forEach { cs ->
            Text("• ${cs.friendlyName.replace("  ", " ").trim()}：${cs.state}", fontSize = 12.sp, color = TextPrimary)
          }
        }
        camSwitches.forEach { camSw ->
          RichSwitchRow(camSw, "", onSetEntitySwitch)
        }
      }
    }
  }

  fanControls.forEach { fan ->
    val pct = if (!fan.isActive) 0 else (fan.fanPercentage ?: 50)
    val isFresh = "fresh" in fan.entityId.lowercase() || "新风" in fan.friendlyName
    val icon = if (isFresh) "🌬" else "🍃"
    val cleanFanName = fan.friendlyName.replace("  ", " ").trim()
    Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF121C30), border = BorderStroke(0.7.dp, if (fan.isActive) AccentGreen.copy(alpha = 0.6f) else CardBorder), modifier = Modifier.fillMaxWidth()) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          val pmText = if (!isFresh) purifierPm?.state?.let { " · PM2.5 $it" }.orEmpty() else ""
          Text("$icon $cleanFanName · ${if (fan.isActive) "运行中" else "待机"}$pmText", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (fan.isActive) AccentGreen else TextPrimary)
          Switch(checked = fan.isActive, onCheckedChange = { onSetFanPercentage(fan.entityId, if (it) 50 else 0) })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf(0 to "关机", 25 to "低速", 50 to "自动", 75 to "中速", 100 to "高速").forEach { (p, lbl) ->
            FilterChip(selected = pct == p, onClick = { onSetFanPercentage(fan.entityId, p) }, label = { Text(lbl, fontSize = 11.sp) })
          }
        }
      }
    }
  }

  val plugSwitches = plugEntities.filter { it.domain == "switch" }
  val plugPowers = plugEntities.filter { it.domain == "sensor" }
  if (plugSwitches.isNotEmpty()) {
    val activePlugs = plugSwitches.filter { it.state.equals("on", true) }.map { it.entityId }
    Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF121C30), border = BorderStroke(0.7.dp, CardBorder), modifier = Modifier.fillMaxWidth()) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text("🔌 智能计量插座 (${plugSwitches.size})", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = AccentAmber)
          if (activePlugs.isNotEmpty()) {
            OutlinedButton(onClick = { onTurnOffEntities(activePlugs, "全部智能插座") }) {
              Text("全关 (${activePlugs.size})", fontSize = 11.sp, color = AccentAmber)
            }
          }
        }
        plugSwitches.forEach { sw ->
          val prefix = sw.entityId.substringAfter('.').substringBefore("_switch").substringBefore("_on_p_")
          val wattSensor = plugPowers.firstOrNull { prefix.isNotBlank() && prefix in it.entityId }
          val wattStr = wattSensor?.state?.takeIf { it != "unknown" }?.let { " · ${it}W" }.orEmpty()
          val cleanName = sw.friendlyName.replace(" 开关", "").trim() + wattStr
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(cleanName, fontSize = 12.sp, color = TextPrimary, modifier = Modifier.weight(1f))
            Switch(checked = sw.state.equals("on", true), onCheckedChange = { onSetEntitySwitch(sw.entityId, it, sw.friendlyName) })
          }
        }
      }
    }
  }
}

@Composable
private fun MediaAndTvTab(
  haosData: HaosOverview,
  onSetMediaVolume: (String, Float) -> Unit,
  onSendMediaCommand: (String, String, String?) -> Unit,
  onSendNotify: (String, String) -> Unit,
  onPressButton: (String, String) -> Unit
) {
  val mediaPlayers = haosData.mediaPlayers
  val notifyTargets = haosData.notifyTargets
  val remotes = haosData.allControllable.filter { it.domain == "remote" && it.state != "unavailable" }
  var selectedNotifyId by remember {
    mutableStateOf(notifyTargets.firstOrNull()?.entityId.orEmpty())
  }
  LaunchedEffect(notifyTargets) {
    if (notifyTargets.none { it.entityId == selectedNotifyId }) {
      selectedNotifyId = notifyTargets.firstOrNull()?.entityId.orEmpty()
    }
  }
  var notifyText by remember { mutableStateOf("") }

  Text("📺 红外电视 · 机顶盒 · 小爱音箱总控 (${mediaPlayers.size})", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = AccentBlue)
  if (mediaPlayers.isEmpty()) {
    Text("暂未发现媒体播放器或红外电视实体。", fontSize = 12.sp, color = TextMuted)
  } else {
    mediaPlayers.forEach { mp ->
      val isPlaying = mp.state.equals("playing", true) || mp.state.equals("on", true)
      val isIrTv = mp.sourceList.isNotEmpty() || "miir" in mp.entityId || "电视" in mp.name
      var draftVol by remember(mp.entityId) {
        mutableFloatStateOf((mp.volumeLevel ?: 0.3f).coerceIn(0f, 1f))
      }
      LaunchedEffect(mp.entityId, mp.volumeLevel) {
        mp.volumeLevel?.let { draftVol = it.coerceIn(0f, 1f) }
      }
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isPlaying) Color(0xFF10223A) else Color(0xFF121C30),
        border = BorderStroke(0.8.dp, if (isPlaying) AccentBlue.copy(alpha = 0.6f) else CardBorder),
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("${mp.areaName?.let { "[$it] " }.orEmpty()}${mp.name}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
              val sub = listOfNotNull(
                mp.state,
                mp.mediaTitle?.takeIf { it.isNotBlank() },
                mp.source?.takeIf { it.isNotBlank() }?.let { "信源 $it" }
              ).joinToString(" · ")
              Text(sub, fontSize = 11.sp, color = if (isPlaying) AccentGreen else TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              if (isIrTv) {
                OutlinedButton(onClick = { onSendMediaCommand(mp.entityId, "turn_on", null) }) {
                  Icon(Icons.Outlined.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(14.dp))
                  Spacer(Modifier.width(3.dp))
                  Text("电源", fontSize = 11.sp)
                }
              } else {
                IconButton(onClick = { onSendMediaCommand(mp.entityId, "media_previous_track", null) }) {
                  Icon(Icons.Outlined.SkipPrevious, contentDescription = "上一首", tint = TextPrimary)
                }
                IconButton(onClick = { onSendMediaCommand(mp.entityId, "media_play_pause", null) }) {
                  Icon(
                    if (mp.state.equals("playing", true)) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                    contentDescription = "播放暂停",
                    tint = AccentBlue
                  )
                }
                IconButton(onClick = { onSendMediaCommand(mp.entityId, "media_next_track", null) }) {
                  Icon(Icons.Outlined.SkipNext, contentDescription = "下一首", tint = TextPrimary)
                }
              }
            }
          }

          if (mp.volumeLevel != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              IconButton(onClick = {
                val targetMuted = !(mp.isMuted ?: false)
                onSendMediaCommand(mp.entityId, "volume_mute", targetMuted.toString())
              }) {
                Icon(
                  if (mp.isMuted == true) Icons.AutoMirrored.Outlined.VolumeOff else Icons.AutoMirrored.Outlined.VolumeUp,
                  contentDescription = "静音切换",
                  tint = if (mp.isMuted == true) AccentAmber else AccentBlue
                )
              }
              Slider(
                value = draftVol,
                onValueChange = { draftVol = it },
                onValueChangeFinished = { onSetMediaVolume(mp.entityId, draftVol) },
                valueRange = 0f..1f,
                modifier = Modifier.weight(1f)
              )
              Text("${(draftVol * 100).roundToInt()}%", fontSize = 11.sp, color = TextPrimary, modifier = Modifier.width(36.dp))
            }
          } else {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
              OutlinedButton(onClick = { onSendMediaCommand(mp.entityId, "volume_down", null) }) { Text("🔉 音量-", fontSize = 11.sp) }
              OutlinedButton(onClick = { onSendMediaCommand(mp.entityId, "volume_up", null) }) { Text("🔊 音量+", fontSize = 11.sp) }
              OutlinedButton(onClick = { onSendMediaCommand(mp.entityId, "volume_mute", "true") }) { Text("🔇 静音", fontSize = 11.sp) }
              if (isIrTv) {
                OutlinedButton(onClick = { onSendMediaCommand(mp.entityId, "turn_off", null) }) { Text("关机", fontSize = 11.sp, color = AccentAmber) }
              }
            }
          }

          if (mp.sourceList.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
              mp.sourceList.forEach { src ->
                FilterChip(
                  selected = mp.source == src,
                  onClick = { onSendMediaCommand(mp.entityId, "select_source", src) },
                  label = { Text(src, fontSize = 11.sp) }
                )
              }
            }
          }
        }
      }
    }
  }

  if (remotes.isNotEmpty()) {
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = Color(0xFF121C30),
      border = BorderStroke(0.7.dp, CardBorder),
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("📡 红外/蓝牙遥控器 (${remotes.size})", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AccentPurple)
        remotes.forEach { r ->
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("${r.areaName?.let { "[$it] " }.orEmpty()}${r.friendlyName}", fontSize = 12.sp, color = TextPrimary, modifier = Modifier.weight(1f))
            Text(r.state, fontSize = 11.sp, color = if (r.state.equals("on", true)) AccentGreen else TextMuted)
          }
        }
      }
    }
  }

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = Color(0xFF102036),
    border = BorderStroke(0.8.dp, AccentGreen.copy(alpha = 0.45f)),
    modifier = Modifier.fillMaxWidth()
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text("📱 家庭手机通知推送 (${notifyTargets.size})", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AccentGreen)
      if (notifyTargets.isEmpty()) {
        Text("暂未发现可推送的手机 notify 实体（如 Home Assistant Companion App）。", fontSize = 11.sp, color = TextMuted)
      } else {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
          notifyTargets.forEach { tgt ->
            FilterChip(
              selected = selectedNotifyId == tgt.entityId,
              onClick = { selectedNotifyId = tgt.entityId },
              label = { Text(tgt.friendlyName, fontSize = 11.sp) }
            )
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
          listOf("回家啦请开一下门", "快递外卖已放门口", "洗衣机已洗完记得晒衣", "晚餐准备好快来吃").forEach { preset ->
            FilterChip(
              selected = false,
              onClick = {
                if (selectedNotifyId.isNotBlank()) onSendNotify(selectedNotifyId, preset)
              },
              label = { Text(preset, fontSize = 11.sp) }
            )
          }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = notifyText,
            onValueChange = { notifyText = it },
            placeholder = { Text("输入要推送到家庭成员手机的消息...", fontSize = 12.sp) },
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
          Button(
            enabled = selectedNotifyId.isNotBlank() && notifyText.isNotBlank(),
            onClick = {
              onSendNotify(selectedNotifyId, notifyText)
              notifyText = ""
            }
          ) { Text("发送推送") }
        }
      }
    }
  }
}

@Composable
private fun ApplianceRulesTab(
  haosData: HaosOverview,
  rules: List<ApplianceAutomationRule>,
  speakers: List<com.framepad.data.haos.HaosControlEntity>,
  xiaoaiCtrlEntities: List<HaosRichEntity> = emptyList(),
  haosAssistReply: String? = null,
  isLoadingAssist: Boolean = false,
  onSetEntitySwitch: (String, Boolean, String) -> Unit,
  onSetWaterHeaterTemp: (String, Double) -> Unit,
  onPressButton: (String, String) -> Unit = { _, _ -> },
  onTurnOffEntities: (List<String>, String) -> Unit,
  onBroadcastXiaoAi: (List<String>, String) -> Unit,
  onExecuteXiaoAiDirective: (List<String>, String) -> Unit = { _, _ -> },
  onTriggerSceneOrAutomation: (String, String) -> Unit = { _, _ -> },
  onAskAssist: (String) -> Unit = {},
  onAddRule: (ApplianceAutomationRule, Boolean) -> Unit = { _, _ -> },
  onUpdateRule: (ApplianceAutomationRule, Boolean) -> Unit = { _, _ -> },
  onToggleRule: (String) -> Unit,
  onDeleteRule: (String) -> Unit
) {
  var customText by remember { mutableStateOf("") }
  var directiveText by remember { mutableStateOf("") }
  var assistText by remember { mutableStateOf("") }
  var editingRule by remember { mutableStateOf<ApplianceAutomationRule?>(null) }
  val entitiesMap = haosData.applianceEntities
  val speakerIds = speakers.map { it.entityId }

  // Whole-home one-tap lifestyle scenes
  Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF102036), border = BorderStroke(0.8.dp, AccentAmber.copy(alpha = 0.45f)), modifier = Modifier.fillMaxWidth()) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text("✨ 全屋一键生活情景", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AccentAmber)
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
          onClick = {
            entitiesMap["heater"].orEmpty().firstOrNull { it.entityId.endsWith("_onoffstatus") }?.let { onSetEntitySwitch(it.entityId, true, "热水器开机") }
            entitiesMap["heater"].orEmpty().firstOrNull { it.domain == "water_heater" }?.let { onSetWaterHeaterTemp(it.entityId, 42.0) }
            entitiesMap["yuba"].orEmpty().firstOrNull { "heating" in it.entityId && "2" !in it.entityId }?.let { onSetEntitySwitch(it.entityId, true, "浴霸暖风") }
            if (speakerIds.isNotEmpty()) onBroadcastXiaoAi(speakerIds.take(1), "已为您开启热水器四十二度并预热浴室暖风")
          },
          modifier = Modifier.weight(1f)
        ) { Text("🛁 一键备浴", fontSize = 12.sp) }

        OutlinedButton(
          onClick = {
            val allOn = haosData.allControllable.filter { it.isActive && it.domain in setOf("light", "switch") }.map { it.entityId }.distinct()
            if (allOn.isNotEmpty()) onTurnOffEntities(allOn, "全屋灯光插座")
            if (speakerIds.isNotEmpty()) onBroadcastXiaoAi(speakerIds.take(1), "晚安模式已启动，全屋灯光已关闭")
          },
          modifier = Modifier.weight(1f)
        ) { Text("🌙 晚安关灯", fontSize = 12.sp) }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
          onClick = {
            val allTargets = haosData.allControllable.filter { it.isActive && it.domain in setOf("light", "climate", "fan") }.map { it.entityId }.distinct()
            if (allTargets.isNotEmpty()) onTurnOffEntities(allTargets, "离家节能设备")
            val warn = if ((haosData.appliances?.openWindowsCount ?: 0) > 0) "，注意还有 ${haosData.appliances?.openWindowsCount} 扇窗户未关" else ""
            if (speakerIds.isNotEmpty()) onBroadcastXiaoAi(speakerIds.take(1), "离家节能已关闭灯光与空调$warn")
          },
          modifier = Modifier.weight(1f)
        ) { Text("🏃 离家节能", fontSize = 12.sp) }

        OutlinedButton(
          onClick = {
            val livingMain = haosData.allControllable.filter {
              it.isActive && it.areaName == "客厅" && it.domain in setOf("light", "switch") && "灯带" !in it.friendlyName
            }.map { it.entityId }.distinct()
            if (livingMain.isNotEmpty()) onTurnOffEntities(livingMain, "客厅主灯")
            haosData.allControllable.firstOrNull { "灯带" in it.friendlyName }?.let { onSetEntitySwitch(it.entityId, true, "客厅灯带") }
            if (speakerIds.isNotEmpty()) onBroadcastXiaoAi(speakerIds.take(1), "客厅影院氛围灯带已就绪")
          },
          modifier = Modifier.weight(1f)
        ) { Text("🎬 客厅影院", fontSize = 12.sp) }
      }
    }
  }

  if (haosData.hasAssist) {
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = Color(0xFF102036),
      border = BorderStroke(0.8.dp, AccentPurple.copy(alpha = 0.5f)),
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("🤖 HAOS Assist 自然语言控制台", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AccentPurple)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
          listOf("打开客厅灯带", "关闭所有灯光", "打开餐厅灯", "主卧温度是多少").forEach { q ->
            FilterChip(selected = false, onClick = { onAskAssist(q) }, label = { Text(q, fontSize = 11.sp) })
          }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = assistText,
            onValueChange = { assistText = it },
            placeholder = { Text("输入自然语言指令直接交给 HAOS Assist 执行...", fontSize = 12.sp) },
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
          Button(
            enabled = assistText.isNotBlank() && !isLoadingAssist,
            onClick = {
              onAskAssist(assistText)
              assistText = ""
            }
          ) {
            if (isLoadingAssist) {
              CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = Color.White)
            } else {
              Text("发送执行")
            }
          }
        }
        haosAssistReply?.takeIf { it.isNotBlank() }?.let { reply ->
          Text("💬 Assist 回复：$reply", fontSize = 12.sp, color = AccentGreen)
        }
      }
    }
  }

  if (haosData.haosScenesAndAutomations.isNotEmpty()) {
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = Color(0xFF121C30),
      border = BorderStroke(0.7.dp, CardBorder),
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("⚡ HAOS 原生场景 · 脚本 · 自动化 (${haosData.haosScenesAndAutomations.size})", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AccentBlue)
        haosData.haosScenesAndAutomations.forEach { item ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(item.friendlyName, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
              Text(item.entityId, fontSize = 10.sp, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (item.domain == "automation") {
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { onTriggerSceneOrAutomation(item.entityId, "trigger") }) {
                  Text("立即触发", fontSize = 10.sp)
                }
                Switch(
                  checked = item.state.equals("on", true),
                  onCheckedChange = { onTriggerSceneOrAutomation(item.entityId, "toggle") }
                )
              }
            } else {
              OutlinedButton(onClick = { onTriggerSceneOrAutomation(item.entityId, "turn_on") }) {
                Text("运行${if (item.domain == "scene") "场景" else "脚本"}", fontSize = 11.sp, color = AccentAmber)
              }
            }
          }
        }
      }
    }
  }
  Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF121C30), border = BorderStroke(0.7.dp, CardBorder), modifier = Modifier.fillMaxWidth()) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text("小爱音箱即时语音播报 / 一键叫人", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AccentBlue)
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
        listOf("热水放好了，请去洗澡", "洗衣机洗完了记得晾衣服", "饭菜已做好请来餐厅", "厨房记得关火关烟机").forEach { msg ->
          FilterChip(
            selected = false,
            onClick = { onBroadcastXiaoAi(speakers.map { it.entityId }, msg) },
            label = { Text(msg, fontSize = 11.sp) }
          )
        }
      }
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = customText,
          onValueChange = { customText = it },
          placeholder = { Text("输入小爱全屋广播通知文本...", fontSize = 12.sp) },
          singleLine = true,
          modifier = Modifier.weight(1f)
        )
        Button(
          enabled = customText.isNotBlank(),
          onClick = {
            onBroadcastXiaoAi(speakers.map { it.entityId }, customText)
            customText = ""
          }
        ) { Text("全屋播报") }
      }
    }
  }

  Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF121C30), border = BorderStroke(0.7.dp, AccentPurple.copy(alpha = 0.45f)), modifier = Modifier.fillMaxWidth()) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(Icons.Outlined.Mic, contentDescription = null, tint = AccentPurple, modifier = Modifier.size(16.dp))
        Text("小爱静默执行指令（免唤醒直接控制音箱/米家）", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AccentPurple)
      }
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
        listOf("播放音乐", "暂停播放", "今日天气", "停止闹钟", "打开客厅空调", "关闭所有灯").forEach { cmd ->
          FilterChip(
            selected = false,
            onClick = { onExecuteXiaoAiDirective(speakerIds.take(1), cmd) },
            label = { Text(cmd, fontSize = 11.sp) }
          )
        }
      }
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = directiveText,
          onValueChange = { directiveText = it },
          placeholder = { Text("输入静默小爱指令（如：十分钟后提醒我关火）", fontSize = 12.sp) },
          singleLine = true,
          modifier = Modifier.weight(1f)
        )
        Button(
          enabled = directiveText.isNotBlank(),
          onClick = {
            onExecuteXiaoAiDirective(speakerIds.take(1), directiveText)
            directiveText = ""
          }
        ) { Text("静默执行") }
      }
      val xiaoaiButtons = xiaoaiCtrlEntities.filter { it.domain == "button" }
      val xiaoaiSwitches = xiaoaiCtrlEntities.filter { it.domain == "switch" }
      if (xiaoaiButtons.isNotEmpty()) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
          xiaoaiButtons.take(8).forEach { btn ->
            OutlinedButton(onClick = { onPressButton(btn.entityId, btn.friendlyName) }) {
              Text(btn.friendlyName.removePrefix("小米小爱音箱Pro ").trim(), fontSize = 11.sp)
            }
          }
        }
      }
      xiaoaiSwitches.take(4).forEach { sw ->
        RichSwitchRow(sw, "", onSetEntitySwitch)
      }
    }
  }

  CustomApplianceRuleBuilderCard(
    haosData = haosData,
    speakers = speakers,
    onBroadcastXiaoAi = onBroadcastXiaoAi,
    onAddRule = onAddRule
  )

  Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF121C30), border = BorderStroke(0.7.dp, CardBorder), modifier = Modifier.fillMaxWidth()) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text("已创建的家电智能联动与定时提醒 (${rules.size})", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AccentGreen)
      if (rules.isEmpty()) {
        Text("暂无已保存规则，可在上方自定义生成器或各家电详情页一键添加联动。", color = TextMuted, fontSize = 12.sp)
      } else {
        rules.forEach { r ->
          Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFF18243E), border = BorderStroke(0.6.dp, if (r.enabled) AccentGreen.copy(alpha = 0.5f) else CardBorder), modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(r.title, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                val desc = buildString {
                  val condLabel = when (r.triggerType) {
                    "timer_countdown" -> {
                      val remMin = ((r.triggerAtMs - System.currentTimeMillis()) / 60_000L).coerceAtLeast(0)
                      if (r.enabled && r.triggerAtMs > 0) "倒计时：约 ${remMin}m 后执行" else "定时 ${r.delayMinutes} 分钟"
                    }
                    "numeric_lte" -> "${haosData.displayLabel(r.watchEntityId).ifBlank { r.watchEntityId }} ≤ ${r.triggerValue}"
                    "numeric_gte" -> "${haosData.displayLabel(r.watchEntityId).ifBlank { r.watchEntityId }} ≥ ${r.triggerValue}"
                    "state_become_idle" -> "${haosData.displayLabel(r.watchEntityId).ifBlank { r.watchEntityId }} 运行结束转待机"
                    else -> "${haosData.displayLabel(r.watchEntityId).ifBlank { r.watchEntityId }} == ${r.triggerValue}"
                  }
                  append("条件：$condLabel")
                  val actLabel = when (r.actionCommand) {
                    "press" -> if (r.actionEntityId.isNotBlank()) "按下 ${haosData.displayLabel(r.actionEntityId)}" else "按设备按钮"
                    "turn_off" -> "关闭 ${haosData.displayLabel(r.actionEntityId).ifBlank { "设备" }}"
                    "turn_on" -> "开启 ${haosData.displayLabel(r.actionEntityId).ifBlank { "设备" }}"
                    else -> "仅播报通知"
                  }
                  append(" · 动作：$actLabel")
                  if (r.extraActions.isNotEmpty()) {
                    append(" + ${r.extraActions.joinToString(" / ") { it.label.ifBlank { it.value.ifBlank { it.command } } }}")
                  }
                  if (r.oneShot) append(" (单次)")
                  if (r.speakText.isNotBlank()) append(" · 小爱「${r.speakText}」")
                }
                Text(desc, color = TextMuted, fontSize = 11.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
              }
              IconButton(onClick = { editingRule = r }) {
                Icon(Icons.Outlined.Edit, contentDescription = "编辑规则", tint = AccentBlue)
              }
              Switch(checked = r.enabled, onCheckedChange = { onToggleRule(r.id) })
              IconButton(onClick = { onDeleteRule(r.id) }) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "删除", tint = AccentRed)
              }
            }
          }
        }
      }
    }
  }

  editingRule?.let { targetRule ->
    EditApplianceRuleDialog(
      rule = targetRule,
      haosData = haosData,
      speakers = speakers,
      onBroadcastXiaoAi = onBroadcastXiaoAi,
      onSave = { updated, syncHaos ->
        onUpdateRule(updated, syncHaos)
        editingRule = null
      },
      onDismiss = { editingRule = null }
    )
  }
}

@Composable
private fun EditApplianceRuleDialog(
  rule: ApplianceAutomationRule,
  haosData: HaosOverview,
  speakers: List<com.framepad.data.haos.HaosControlEntity>,
  onBroadcastXiaoAi: (List<String>, String) -> Unit,
  onSave: (ApplianceAutomationRule, Boolean) -> Unit,
  onDismiss: () -> Unit
) {
  var titleDraft by remember(rule.id) { mutableStateOf(rule.title) }
  var trigDraft by remember(rule.id) { mutableStateOf(rule.triggerValue) }
  var delayDraft by remember(rule.id) { mutableStateOf(rule.delayMinutes.coerceAtLeast(1).toString()) }
  var execPrimaryAction by remember(rule.id) {
    mutableStateOf(rule.actionEntityId.isNotBlank() && rule.actionCommand != "notify_only")
  }
  val defaultPrimaryCmd = remember(rule.id) {
    if (rule.actionCommand != "notify_only" && rule.actionCommand.isNotBlank()) rule.actionCommand
    else if (rule.actionEntityId.startsWith("button.")) "press" else "turn_off"
  }
  var speakDraft by remember(rule.id) { mutableStateOf(rule.speakText) }
  var extraActions by remember(rule.id) { mutableStateOf(rule.extraActions) }
  var oneShotDraft by remember(rule.id) { mutableStateOf(rule.oneShot) }
  var syncHaos by remember { mutableStateOf(true) }
  val pickedSpeakers = remember(rule.id) {
    mutableStateMapOf<String, Boolean>().apply {
      val init = rule.speakerEntityIds.toSet()
      speakers.forEach { put(it.entityId, init.isEmpty() || it.entityId in init) }
    }
  }
  LaunchedEffect(speakers) {
    val init = rule.speakerEntityIds.toSet()
    speakers.forEach { sp ->
      if (!pickedSpeakers.containsKey(sp.entityId)) {
        pickedSpeakers[sp.entityId] = init.isEmpty() || sp.entityId in init
      }
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    DenseModalScope {
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = Color(0xFF0B1120),
      border = BorderStroke(1.dp, AccentBlue.copy(alpha = 0.42f)),
      modifier = Modifier
        .fillMaxWidth(0.88f)
        .heightIn(max = rememberViewportMaxHeightDp(0.92f))
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        val targetSpeakers = pickedSpeakers.filterValues { it }.keys.toList()
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text("编辑智能联动规则", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (speakDraft.isNotBlank() && targetSpeakers.isNotEmpty()) {
              OutlinedButton(onClick = { onBroadcastXiaoAi(targetSpeakers, speakDraft) }) { Text("试播", fontSize = 11.sp) }
            }
            TextButton(onClick = onDismiss) { Text("取消") }
            Button(onClick = {
              val updated = rule.copy(
                title = titleDraft.trim().ifBlank { rule.title },
                triggerValue = trigDraft.trim(),
                delayMinutes = if (rule.triggerType == "timer_countdown") (delayDraft.toIntOrNull() ?: rule.delayMinutes).coerceIn(1, 360) else 0,
                actionCommand = if (execPrimaryAction && rule.actionEntityId.isNotBlank()) defaultPrimaryCmd else "notify_only",
                speakText = speakDraft.trim(),
                speakerEntityIds = targetSpeakers,
                extraActions = extraActions,
                oneShot = oneShotDraft,
                enabled = true
              )
              onSave(updated, syncHaos)
            }) { Text("保存规则") }
          }
        }
        Column(
          modifier = Modifier
            .weight(1f, fill = false)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          OutlinedTextField(
            value = titleDraft,
            onValueChange = { titleDraft = it },
            label = { Text("规则名称", fontSize = 11.sp) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          if (rule.triggerType == "timer_countdown") {
            NumericThresholdStepperRow(
              label = "倒计时分钟数",
              valueText = delayDraft,
              onValueChange = { delayDraft = it },
              stepMin = 1,
              stepMax = 360
            )
          } else if (rule.triggerType in setOf("numeric_lte", "numeric_gte")) {
            NumericThresholdStepperRow(
              label = if (rule.triggerType == "numeric_lte") "触发阈值 (≤)" else "触发阈值 (≥)",
              valueText = trigDraft,
              onValueChange = { trigDraft = it },
              stepMin = 1,
              stepMax = 500
            )
          } else if (rule.triggerType == "state_match") {
            OutlinedTextField(
              value = trigDraft,
              onValueChange = { trigDraft = it },
              label = { Text("匹配状态", fontSize = 11.sp) },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
          }

          if (rule.actionEntityId.isNotBlank()) {
            val devName = haosData.displayLabel(rule.actionEntityId).ifBlank { rule.actionEntityId }
            val cmdVerb = when (defaultPrimaryCmd) {
              "press" -> "按下暂停/按钮"
              "turn_on" -> "开启设备"
              else -> "关闭设备"
            }
            Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFF152036), modifier = Modifier.fillMaxWidth()) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text("联动控制：$cmdVerb", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AccentAmber)
                  Text(devName, fontSize = 10.sp, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Switch(checked = execPrimaryAction, onCheckedChange = { execPrimaryAction = it })
              }
            }
          }

          if (speakers.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalWheelScrollRow()) {
              speakers.forEach { sp ->
                val checked = pickedSpeakers[sp.entityId] ?: false
                FilterChip(
                  selected = checked,
                  onClick = { pickedSpeakers[sp.entityId] = !checked },
                  label = { Text(sp.friendlyName.removeSuffix("播放文本").trim(), fontSize = 11.sp) }
                )
              }
            }
          }
          OutlinedTextField(
            value = speakDraft,
            onValueChange = { speakDraft = it },
            label = { Text("小爱语音播报内容（留空则不播报）", fontSize = 11.sp) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          ExtraActionsBuilderSection(
            extraActions = extraActions,
            allControllable = haosData.allControllable,
            onChange = { extraActions = it }
          )
          Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = oneShotDraft, onCheckedChange = { oneShotDraft = it })
            Text("单次触发", fontSize = 11.sp)
            Checkbox(checked = syncHaos, onCheckedChange = { syncHaos = it })
            Text("同步 HAOS", fontSize = 11.sp)
          }
        }
      }
    }
    }
  }
}

@Composable
private fun CustomApplianceRuleBuilderCard(
  haosData: HaosOverview,
  speakers: List<com.framepad.data.haos.HaosControlEntity>,
  onBroadcastXiaoAi: (List<String>, String) -> Unit,
  onAddRule: (ApplianceAutomationRule, Boolean) -> Unit
) {
  val entMap = haosData.applianceEntities
  val roles = haosData.resolvedRoles
  val washerLeft = roles["washer.left_time"]?.let { eid -> entMap["washer"].orEmpty().firstOrNull { it.entityId == eid } }
    ?: entMap["washer"].orEmpty().firstOrNull { it.entityId.endsWith("_left_time") }
  val washerStatus = roles["washer.run_status"]?.let { eid -> entMap["washer"].orEmpty().firstOrNull { it.entityId == eid } }
    ?: entMap["washer"].orEmpty().firstOrNull { it.entityId.endsWith("_run_status") }
  val washerPause = roles["washer.pause"]?.let { eid -> entMap["washer"].orEmpty().firstOrNull { it.entityId == eid } }
    ?: entMap["washer"].orEmpty().firstOrNull { it.entityId.endsWith("_pause") }
  val heaterOut = roles["heater.out_temp"]?.let { eid -> entMap["heater"].orEmpty().firstOrNull { it.entityId == eid } }
    ?: entMap["heater"].orEmpty().firstOrNull { it.entityId.endsWith("_outwatertemp") }
  val heaterPower = roles["heater.power"]?.let { eid -> entMap["heater"].orEmpty().firstOrNull { it.entityId == eid } }
    ?: entMap["heater"].orEmpty().firstOrNull { it.entityId.endsWith("_onoffstatus") }
  val yubaHeat = entMap["yuba"].orEmpty().firstOrNull { "heating" in it.entityId && "2" !in it.entityId }
  val kitchenPm = entMap["kitchen_stove"].orEmpty().firstOrNull { "pm2" in it.entityId.lowercase() }
  val hoodSw = entMap["kitchen_stove"].orEmpty().firstOrNull { it.domain == "switch" && ("_on_" in it.entityId || "switch" in it.entityId) }

  val watchCandidates = remember(haosData.applianceEntities, haosData.resolvedRoles, haosData.selectableCatalog) {
    val core = listOfNotNull(
      washerLeft?.let { it.entityId to "🧺 洗衣机剩余时间 (分)" },
      washerStatus?.let { it.entityId to "🧺 洗衣机运行状态" },
      heaterOut?.let { it.entityId to "🔥 热水器出水温度 (°C)" },
      kitchenPm?.let { it.entityId to "🍳 厨房 PM2.5" },
      entMap["yuba"].orEmpty().firstOrNull { "temperature" in it.entityId }?.let { it.entityId to "♨ 浴室温度 (°C)" }
    )
    val dynamicExtra = haosData.discoveredDevices
      .flatMap { it.entities }
      .filter { it.domain in setOf("sensor", "binary_sensor", "number") && it.entityId !in core.map { c -> c.first } }
      .take(15)
      .map { it.entityId to "🔌 ${it.friendlyName.take(14)}" }
    core + dynamicExtra
  }
  val actionCandidates = remember(haosData.applianceEntities) {
    listOfNotNull(
      washerPause?.let { Triple(it.entityId, "press", "⏸ 暂停洗衣机") },
      yubaHeat?.let { Triple(it.entityId, "turn_off", "⏹ 关闭浴霸暖风") },
      heaterPower?.let { Triple(it.entityId, "turn_off", "⏹ 关闭热水器") },
      hoodSw?.let { Triple(it.entityId, "turn_off", "⏹ 关闭净烟机") }
    )
  }

  var expandedBuilder by remember { mutableStateOf(false) }
  var watchIdx by remember(watchCandidates.size) { mutableIntStateOf(0) }
  var triggerType by remember { mutableStateOf("numeric_lte") }
  var triggerVal by remember { mutableStateOf("18") }
  var delayMins by remember { mutableStateOf("15") }
  var actionCmd by remember { mutableStateOf(if (washerPause != null) "press" else "notify_only") }
  var actionIdx by remember(actionCandidates.size) { mutableIntStateOf(0) }
  var titleDraft by remember { mutableStateOf("洗衣剩 18 分钟联动提醒") }
  var speakDraft by remember { mutableStateOf("洗衣机还剩 18 分钟，请注意加消毒液") }
  var extraActions by remember { mutableStateOf<List<ApplianceRuleAction>>(emptyList()) }
  var oneShot by remember { mutableStateOf(true) }
  var syncHaos by remember { mutableStateOf(true) }

  Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF102036), border = BorderStroke(0.8.dp, AccentBlue.copy(alpha = 0.45f)), modifier = Modifier.fillMaxWidth()) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { expandedBuilder = !expandedBuilder },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text("🧩 自定义多动作条件联动规则生成器", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AccentBlue)
        Text(if (expandedBuilder) "收起 ▴" else "展开定制 ▾", fontSize = 11.sp, color = AccentBlue)
      }
      if (expandedBuilder) {
        if (watchCandidates.isNotEmpty()) {
          Text("1. 触发监控条件来源", fontSize = 11.sp, color = TextMuted)
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            watchCandidates.forEachIndexed { idx, (_, lbl) ->
              FilterChip(
                selected = watchIdx == idx,
                onClick = { watchIdx = idx },
                label = { Text(lbl, fontSize = 11.sp) }
              )
            }
          }
        }
        Text("2. 触发比较规则与阈值", fontSize = 11.sp, color = TextMuted)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
          listOf(
            "numeric_lte" to "≤ 小于等于",
            "numeric_gte" to "≥ 大于等于",
            "state_match" to "== 状态匹配",
            "state_become_idle" to "运行转待机",
            "timer_countdown" to "倒计时 N 分"
          ).forEach { (k, lbl) ->
            FilterChip(selected = triggerType == k, onClick = { triggerType = k }, label = { Text(lbl, fontSize = 11.sp) })
          }
        }
        OutlinedTextField(value = titleDraft, onValueChange = { titleDraft = it }, label = { Text("规则名称", fontSize = 11.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        if (triggerType == "timer_countdown") {
          NumericThresholdStepperRow(
            label = "倒计时分钟",
            valueText = delayMins,
            onValueChange = { next ->
              val old = delayMins
              delayMins = next
              if (old.isNotBlank()) {
                titleDraft = replaceExactNumericToken(titleDraft, old, next)
                speakDraft = replaceExactNumericToken(speakDraft, old, next)
              }
            },
            stepMin = 1,
            stepMax = 360
          )
        } else if (triggerType in setOf("numeric_lte", "numeric_gte")) {
          NumericThresholdStepperRow(
            label = if (triggerType == "numeric_lte") "数值低于等于 (≤)" else "数值达到等于 (≥)",
            valueText = triggerVal,
            onValueChange = { next ->
              val old = triggerVal
              triggerVal = next
              if (old.isNotBlank()) {
                titleDraft = replaceExactNumericToken(titleDraft, old, next)
                speakDraft = replaceExactNumericToken(speakDraft, old, next)
              }
            },
            stepMin = 1,
            stepMax = 500
          )
        } else if (triggerType == "state_match") {
          OutlinedTextField(value = triggerVal, onValueChange = { triggerVal = it }, label = { Text("匹配状态", fontSize = 11.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        Text("3. 主动作（可选仅通知或不暂停）", fontSize = 11.sp, color = TextMuted)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
          FilterChip(selected = actionCmd == "notify_only", onClick = { actionCmd = "notify_only" }, label = { Text("🔊 仅小爱通知(不动设备)", fontSize = 11.sp) })
          actionCandidates.forEachIndexed { idx, (_, cmd, lbl) ->
            FilterChip(
              selected = actionCmd == cmd && actionIdx == idx,
              onClick = { actionCmd = cmd; actionIdx = idx },
              label = { Text(lbl, fontSize = 11.sp) }
            )
          }
        }
        OutlinedTextField(value = speakDraft, onValueChange = { speakDraft = it }, label = { Text("小爱语音通知内容（留空可不播报）", fontSize = 11.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        ExtraActionsBuilderSection(
          extraActions = extraActions,
          allControllable = haosData.allControllable,
          onChange = { extraActions = it }
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = oneShot, onCheckedChange = { oneShot = it })
            Text("单次", fontSize = 11.sp, color = TextMuted)
            Checkbox(checked = syncHaos, onCheckedChange = { syncHaos = it })
            Text("同步HAOS", fontSize = 11.sp, color = TextMuted)
          }
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val spIds = speakers.map { it.entityId }
            OutlinedButton(enabled = speakDraft.isNotBlank() && spIds.isNotEmpty(), onClick = { onBroadcastXiaoAi(spIds.take(1), speakDraft) }) {
              Text("试播", fontSize = 11.sp)
            }
            Button(
              enabled = titleDraft.isNotBlank() && (triggerType == "timer_countdown" || watchCandidates.isNotEmpty()),
              onClick = {
                val chosenWatch = watchCandidates.getOrNull(watchIdx)?.first.orEmpty()
                val chosenAct = if (actionCmd == "notify_only") null else actionCandidates.getOrNull(actionIdx)
                val guard = if (chosenWatch == washerLeft?.entityId) washerStatus?.entityId.orEmpty() else ""
                onAddRule(
                  ApplianceAutomationRule(
                    id = "custom_${System.currentTimeMillis()}",
                    category = if (chosenWatch == washerLeft?.entityId || chosenWatch == washerStatus?.entityId) "washer" else "custom",
                    title = titleDraft.trim(),
                    triggerType = triggerType,
                    watchEntityId = if (triggerType == "timer_countdown") "" else chosenWatch,
                    guardEntityId = guard,
                    triggerValue = triggerVal.trim(),
                    requirePositive = true,
                    oneShot = oneShot,
                    delayMinutes = if (triggerType == "timer_countdown") (delayMins.toIntOrNull() ?: 15).coerceIn(1, 360) else 0,
                    actionEntityId = chosenAct?.first.orEmpty(),
                    actionCommand = chosenAct?.second ?: "notify_only",
                    speakText = speakDraft.trim(),
                    speakerEntityIds = spIds,
                    extraActions = extraActions
                  ),
                  syncHaos
                )
              }
            ) { Text("创建联动", fontSize = 11.sp) }
          }
        }
      }
    }
  }
}

@Composable
private fun DiscoverAndLearnTab(
  haosData: HaosOverview,
  onSyncSchema: () -> Unit,
  onTeachCategory: (String, String?, String) -> Unit,
  onTeachRole: (String, String?, String) -> Unit,
  onToggleEntity: (String) -> Unit,
  onSetEntitySwitch: (String, Boolean, String) -> Unit,
  onSetNumberDoubleValue: (String, Double, String) -> Unit,
  onSetSelectOption: (String, String, String) -> Unit,
  onPressButton: (String, String) -> Unit,
  onCallDomainService: (String, String, String, String) -> Unit
) {
  var searchQuery by remember { mutableStateOf("") }
  var selectedCat by remember { mutableStateOf("ALL") }
  var selectedPlatform by remember { mutableStateOf<String?>(null) }
  var expandedDeviceKey by remember { mutableStateOf<String?>(null) }

  val categoryOptions = listOf(
    "heater" to "🔥 热水器",
    "washer" to "🧺 洗衣机",
    "yuba" to "♨ 浴霸",
    "kitchen_stove" to "🍳 净烟/灶具",
    "printer_env" to "🖨 打印/空净",
    "climate" to "🌡 空调",
    "cover_vacuum" to "🤖 扫地/窗帘",
    "plugs" to "🔌 插座",
    "xiaoai_ctrl" to "🎙 小爱",
    "security_cam" to "📷 安防",
    "ups" to "🔋 UPS",
    "other" to "🧩 其他新设备"
  )
  val catLabelMap = remember { categoryOptions.toMap() }

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = Color(0xFF102036),
    border = BorderStroke(0.9.dp, AccentBlue.copy(alpha = 0.45f)),
    modifier = Modifier.fillMaxWidth()
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("🧠 HAOS 插件自发现与跨平台自学习引擎", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = AccentBlue)
          Text(
            "已自动同步 ${haosData.discoveredDevices.size} 台设备 · ${haosData.platformCounts.size} 个 HAOS 插件 · ${haosData.serviceDomains.size} 个服务域",
            fontSize = 11.sp,
            color = TextMuted
          )
        }
        Button(onClick = onSyncSchema) {
          Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
          Spacer(Modifier.width(4.dp))
          Text("同步字段", fontSize = 11.sp)
        }
      }

      if (haosData.platformCounts.isNotEmpty()) {
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
          FilterChip(
            selected = selectedPlatform == null,
            onClick = { selectedPlatform = null },
            label = { Text("全部插件", fontSize = 10.sp) }
          )
          haosData.platformCounts.entries.take(14).forEach { (plat, cnt) ->
            FilterChip(
              selected = selectedPlatform == plat,
              onClick = { selectedPlatform = if (selectedPlatform == plat) null else plat },
              label = { Text("$plat ($cnt)", fontSize = 10.sp) }
            )
          }
        }
      }

      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        placeholder = { Text("搜索设备名、厂商、型号、插件或实体（换插件后点任意设备即可教它归类）", fontSize = 11.sp) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
      )

      Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
        FilterChip(selected = selectedCat == "ALL", onClick = { selectedCat = "ALL" }, label = { Text("全部", fontSize = 11.sp) })
        categoryOptions.forEach { (k, lbl) ->
          val cnt = haosData.discoveredDevices.count { it.inferredCategory == k }
          if (cnt > 0) {
            FilterChip(selected = selectedCat == k, onClick = { selectedCat = k }, label = { Text("$lbl ($cnt)", fontSize = 11.sp) })
          }
        }
      }
    }
  }

  val q = searchQuery.trim().lowercase()
  val filtered = remember(haosData.discoveredDevices, selectedCat, selectedPlatform, q) {
    haosData.discoveredDevices.filter { dev ->
      val catOk = selectedCat == "ALL" || dev.inferredCategory == selectedCat
      val platOk = selectedPlatform == null || selectedPlatform in dev.platforms
      val textOk = q.isEmpty() ||
        q in dev.name.lowercase() ||
        q in dev.manufacturer.lowercase() ||
        q in dev.model.lowercase() ||
        (dev.areaName != null && q in dev.areaName.lowercase()) ||
        dev.platforms.any { q in it.lowercase() } ||
        dev.entities.any { q in it.entityId.lowercase() || q in it.friendlyName.lowercase() }
      catOk && platOk && textOk
    }
  }

  filtered.take(40).forEach { dev ->
    val isExpanded = expandedDeviceKey == dev.deviceKey
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = Color(0xFF121C30),
      border = BorderStroke(if (isExpanded) 1.dp else 0.7.dp, if (dev.isUserTaught) AccentGreen.copy(alpha = 0.7f) else if (isExpanded) AccentBlue else CardBorder),
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .clickable { expandedDeviceKey = if (isExpanded) null else dev.deviceKey }
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val areaTag = dev.areaName?.let { "[$it] " }.orEmpty()
            Text("$areaTag${dev.name}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            val meta = listOfNotNull(
              dev.platforms.joinToString("/").takeIf { it.isNotBlank() },
              dev.manufacturer.takeIf { it.isNotBlank() },
              dev.model.takeIf { it.isNotBlank() },
              "${dev.entities.size} 实体"
            ).joinToString(" · ")
            Text(meta, fontSize = 11.sp, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = if (dev.isUserTaught) AccentGreen.copy(alpha = 0.18f) else AccentBlue.copy(alpha = 0.14f),
            border = BorderStroke(0.6.dp, if (dev.isUserTaught) AccentGreen else AccentBlue.copy(alpha = 0.5f))
          ) {
            val tagTxt = (if (dev.isUserTaught) "✅ " else "") + (catLabelMap[dev.inferredCategory] ?: dev.inferredCategory)
            Text(tagTxt, fontSize = 10.sp, color = if (dev.isUserTaught) AccentGreen else AccentBlue, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
          }
        }

        if (isExpanded) {
          Text("🏷 教它归类到专属面板（免发版本立即生效且同步全屋平板）：", fontSize = 11.sp, color = AccentAmber, fontWeight = FontWeight.SemiBold)
          Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            categoryOptions.filter { it.first != "other" }.forEach { (catKey, catLbl) ->
              FilterChip(
                selected = dev.inferredCategory == catKey,
                onClick = { onTeachCategory(dev.deviceKey, catKey, dev.name) },
                label = { Text(catLbl, fontSize = 10.sp) }
              )
            }
            if (dev.isUserTaught) {
              FilterChip(
                selected = false,
                onClick = { onTeachCategory(dev.deviceKey, null, dev.name) },
                label = { Text("↩ 恢复自动 (${dev.autoCategory})", fontSize = 10.sp) }
              )
            }
            FilterChip(
              selected = false,
              onClick = { onTeachCategory(dev.deviceKey, "ignored", dev.name) },
              label = { Text("🚫 忽略隐藏", fontSize = 10.sp) }
            )
          }

          dev.entities.take(30).forEach { ent ->
            when (ent.domain) {
              "switch", "light" -> RichSwitchRow(ent, dev.name, onSetEntitySwitch)
              "number" -> RichNumberSliderRow(ent, dev.name, onSetNumberDoubleValue)
              "select" -> RichSelectRowCard(entity = ent, onSelect = { opt -> onSetSelectOption(ent.entityId, opt, ent.friendlyName) })
              "button" -> Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(ent.friendlyName, fontSize = 12.sp, color = TextPrimary, modifier = Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                  if (dev.inferredCategory == "washer") {
                    OutlinedButton(onClick = { onTeachRole("washer.pause", ent.entityId, "洗衣机暂停键") }) { Text("📌 设暂停键", fontSize = 10.sp) }
                    OutlinedButton(onClick = { onTeachRole("washer.start", ent.entityId, "洗衣机开始键") }) { Text("📌 设开始键", fontSize = 10.sp) }
                  }
                  OutlinedButton(onClick = { onPressButton(ent.entityId, ent.friendlyName) }) { Text("执行", fontSize = 11.sp) }
                }
              }
              "vacuum" -> Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("🤖 ${ent.friendlyName} (${ent.state})", fontSize = 12.sp, color = AccentGreen, modifier = Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                  OutlinedButton(onClick = { onCallDomainService(ent.entityId, "vacuum", "start", "开始清扫") }) { Text("▶ 清扫", fontSize = 10.sp) }
                  OutlinedButton(onClick = { onCallDomainService(ent.entityId, "vacuum", "pause", "暂停清扫") }) { Text("⏸", fontSize = 10.sp) }
                  OutlinedButton(onClick = { onCallDomainService(ent.entityId, "vacuum", "return_to_base", "回充") }) { Text("🏠 回充", fontSize = 10.sp) }
                }
              }
              "cover" -> Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("🪟 ${ent.friendlyName} (${ent.state})", fontSize = 12.sp, color = AccentBlue, modifier = Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                  OutlinedButton(onClick = { onCallDomainService(ent.entityId, "cover", "open_cover", "打开 ${ent.friendlyName}") }) { Text("开", fontSize = 10.sp) }
                  OutlinedButton(onClick = { onCallDomainService(ent.entityId, "cover", "stop_cover", "暂停 ${ent.friendlyName}") }) { Text("停", fontSize = 10.sp) }
                  OutlinedButton(onClick = { onCallDomainService(ent.entityId, "cover", "close_cover", "关闭 ${ent.friendlyName}") }) { Text("关", fontSize = 10.sp) }
                }
              }
              "lock" -> Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("🔐 ${ent.friendlyName} (${ent.state})", fontSize = 12.sp, color = AccentAmber, modifier = Modifier.weight(1f))
                OutlinedButton(onClick = { onToggleEntity(ent.entityId) }) { Text(if (ent.state.equals("locked", true)) "解锁" else "上锁", fontSize = 10.sp) }
              }
              else -> Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${ent.friendlyName} (${ent.domain})", fontSize = 11.sp, color = TextMuted, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                  Text("${ent.state}${ent.unit}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = AccentBlue)
                  if (dev.inferredCategory == "washer" && ent.domain == "sensor") {
                    OutlinedButton(onClick = { onTeachRole("washer.left_time", ent.entityId, "洗衣剩余时间") }) { Text("📌 剩时", fontSize = 9.sp) }
                    OutlinedButton(onClick = { onTeachRole("washer.run_status", ent.entityId, "洗衣状态") }) { Text("📌 状态", fontSize = 9.sp) }
                  } else if (dev.inferredCategory == "heater" && ent.domain == "sensor") {
                    OutlinedButton(onClick = { onTeachRole("heater.out_temp", ent.entityId, "热水出水温度") }) { Text("📌 出水温", fontSize = 9.sp) }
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
private fun ApplianceStatBadge(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
  Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFF18233C), border = BorderStroke(0.6.dp, accent.copy(alpha = 0.4f)), modifier = modifier) {
    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(label, fontSize = 10.sp, color = TextMuted, maxLines = 1)
      Text(value, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
  }
}

@Composable
private fun RichNumberSliderRow(
  entity: HaosRichEntity,
  prefixStrip: String,
  onCommit: (String, Double, String) -> Unit
) {
  val label = entity.friendlyName.removePrefix(prefixStrip).trim()
  val lo = (entity.minVal ?: 0.0).toFloat()
  val hi = (entity.maxVal ?: 100.0).toFloat().coerceAtLeast(lo + 1f)
  val step = (entity.stepVal ?: 1.0).toFloat().coerceAtLeast(0.1f)
  val curNum = entity.state.toFloatOrNull() ?: lo
  var draft by remember(entity.entityId, entity.state) { mutableFloatStateOf(curNum.coerceIn(lo, hi)) }
  Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
      Text(label, fontSize = 12.sp, color = TextPrimary)
      val valText = if (step >= 1f) "${draft.roundToInt()}${entity.unit}" else "${String.format(Locale.US, "%.1f", draft)}${entity.unit}"
      Text(valText, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AccentAmber)
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      OutlinedButton(onClick = {
        val next = (draft - step).coerceIn(lo, hi)
        draft = next
        onCommit(entity.entityId, next.toDouble(), label)
      }) { Text("-", fontSize = 12.sp) }
      Slider(
        value = draft,
        onValueChange = { draft = it },
        onValueChangeFinished = {
          val snapped = (kotlin.math.round((draft - lo) / step) * step + lo).coerceIn(lo, hi)
          draft = snapped
          onCommit(entity.entityId, snapped.toDouble(), label)
        },
        valueRange = lo..hi,
        modifier = Modifier.weight(1f)
      )
      OutlinedButton(onClick = {
        val next = (draft + step).coerceIn(lo, hi)
        draft = next
        onCommit(entity.entityId, next.toDouble(), label)
      }) { Text("+", fontSize = 12.sp) }
    }
  }
}

@Composable
private fun RichSelectRowCard(
  entity: HaosRichEntity,
  optionMapper: (String) -> String = { it },
  onSelect: (String) -> Unit
) {
  if (entity.options.isEmpty()) return
  Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF121C30), border = BorderStroke(0.7.dp, CardBorder), modifier = Modifier.fillMaxWidth()) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(entity.friendlyName, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
        Text(optionMapper(entity.state), fontSize = 12.sp, color = AccentBlue, fontWeight = FontWeight.Medium)
      }
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
        entity.options.forEach { opt ->
          FilterChip(
            selected = entity.state == opt,
            onClick = { onSelect(opt) },
            label = { Text(optionMapper(opt), fontSize = 11.sp) }
          )
        }
      }
    }
  }
}

@Composable
private fun RichSwitchRow(
  entity: HaosRichEntity,
  prefixStrip: String,
  onSetSwitch: (String, Boolean, String) -> Unit
) {
  val label = entity.friendlyName.removePrefix(prefixStrip).trim()
  val isOn = entity.state.equals("on", true)
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
    Text(label, fontSize = 12.sp, color = TextPrimary, modifier = Modifier.weight(1f))
    Switch(checked = isOn, onCheckedChange = { onSetSwitch(entity.entityId, it, label) })
  }
}

@Composable
private fun QuickApplianceRuleCreatorCard(
  category: String,
  speakers: List<com.framepad.data.haos.HaosControlEntity>,
  presets: List<ApplianceAutomationRule>,
  allControllable: List<com.framepad.data.haos.HaosControlEntity> = emptyList(),
  onBroadcastXiaoAi: (List<String>, String) -> Unit,
  onAddRule: (ApplianceAutomationRule, Boolean) -> Unit
) {
  if (presets.isEmpty()) return
  var selectedPresetIdx by remember(category) { mutableIntStateOf(0) }
  val safeIdx = selectedPresetIdx.coerceIn(0, presets.lastIndex)
  val chosen = presets[safeIdx]
  var titleDraft by remember(category, safeIdx, chosen.id) { mutableStateOf(chosen.title) }
  var speakDraft by remember(category, safeIdx, chosen.id) { mutableStateOf(chosen.speakText) }
  var delayDraft by remember(category, safeIdx, chosen.id) { mutableStateOf(chosen.delayMinutes.coerceAtLeast(1).toString()) }
  var triggerValDraft by remember(category, safeIdx, chosen.id) { mutableStateOf(chosen.triggerValue) }
  val hasDeviceAction = chosen.actionEntityId.isNotBlank() && chosen.actionCommand != "notify_only"
  var executeDeviceAction by remember(category, safeIdx, chosen.id) { mutableStateOf(hasDeviceAction) }
  var extraActions by remember(category, safeIdx, chosen.id) { mutableStateOf(chosen.extraActions) }
  var oneShotDraft by remember(category, safeIdx, chosen.id) { mutableStateOf(chosen.oneShot) }
  var syncHaos by remember { mutableStateOf(true) }
  val pickedSpeakers = remember {
    mutableStateMapOf<String, Boolean>().apply {
      speakers.forEach { put(it.entityId, true) }
    }
  }
  LaunchedEffect(speakers) {
    speakers.forEach { sp ->
      if (!pickedSpeakers.containsKey(sp.entityId)) {
        pickedSpeakers[sp.entityId] = true
      }
    }
  }

  Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF102036), border = BorderStroke(0.9.dp, AccentBlue.copy(alpha = 0.45f)), modifier = Modifier.fillMaxWidth()) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(Icons.Outlined.Campaign, contentDescription = null, tint = AccentBlue, modifier = Modifier.size(18.dp))
        Text("创建小爱智能语音通知 / 多重联动", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AccentBlue)
      }
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
        presets.forEachIndexed { idx, p ->
          FilterChip(
            selected = selectedPresetIdx == idx,
            onClick = { selectedPresetIdx = idx },
            label = { Text(p.title, fontSize = 11.sp) }
          )
        }
      }

      if (chosen.triggerType == "timer_countdown") {
        NumericThresholdStepperRow(
          label = "倒计时触发分钟数",
          valueText = delayDraft,
          onValueChange = { next ->
            val old = delayDraft
            delayDraft = next
            if (old.isNotBlank()) {
              titleDraft = replaceExactNumericToken(titleDraft, old, next)
              speakDraft = replaceExactNumericToken(speakDraft, old, next)
            }
          },
          stepMin = 1,
          stepMax = 360,
          quickValues = listOf("5", "10", "15", "20", "30")
        )
      } else if (chosen.triggerType in setOf("numeric_lte", "numeric_gte")) {
        val quickVals = if (category == "washer") listOf("12", "15", "17", "18", "20", "25")
        else if (category == "heater") listOf("38", "40", "42", "45")
        else emptyList()
        NumericThresholdStepperRow(
          label = if (category == "washer") "洗衣机剩余时间 (≤ 分)" else if (chosen.triggerType == "numeric_lte") "数值低于等于 (≤)" else "数值达到等于 (≥)",
          valueText = triggerValDraft,
          onValueChange = { next ->
            val old = triggerValDraft
            triggerValDraft = next
            if (old.isNotBlank()) {
              titleDraft = replaceExactNumericToken(titleDraft, old, next)
              speakDraft = replaceExactNumericToken(speakDraft, old, next)
            }
          },
          stepMin = 1,
          stepMax = 500,
          quickValues = quickVals
        )
      } else if (chosen.triggerType == "state_match") {
        OutlinedTextField(
          value = triggerValDraft,
          onValueChange = { triggerValDraft = it },
          label = { Text("目标状态值", fontSize = 11.sp) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
      }

      if (hasDeviceAction) {
        val actionLabel = when (chosen.actionCommand) {
          "press" -> if (category == "washer") "暂停洗衣机" else "按下设备按钮"
          "turn_on" -> "开启当前设备"
          else -> "关闭当前设备"
        }
        Row(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
          FilterChip(
            selected = executeDeviceAction,
            onClick = {
              executeDeviceAction = true
              titleDraft = titleDraft.replace("仅小爱提醒", "自动$actionLabel")
            },
            label = { Text("⏸ 同时$actionLabel", fontSize = 11.sp) }
          )
          FilterChip(
            selected = !executeDeviceAction,
            onClick = {
              executeDeviceAction = false
              titleDraft = titleDraft.replace("自动$actionLabel", "仅小爱提醒")
              speakDraft = speakDraft.replace("，已为您自动暂停", "")
            },
            label = { Text("🔊 仅小爱提醒（不操作设备）", fontSize = 11.sp) }
          )
        }
      }

      if (speakers.isNotEmpty()) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
          speakers.forEach { sp ->
            val checked = pickedSpeakers[sp.entityId] ?: false
            FilterChip(
              selected = checked,
              onClick = { pickedSpeakers[sp.entityId] = !checked },
              label = { Text(sp.friendlyName.removeSuffix("播放文本").trim(), fontSize = 11.sp) }
            )
          }
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
          value = titleDraft,
          onValueChange = { titleDraft = it },
          label = { Text("规则名称", fontSize = 11.sp) },
          singleLine = true,
          modifier = Modifier.weight(0.95f)
        )
        OutlinedTextField(
          value = speakDraft,
          onValueChange = { speakDraft = it },
          label = { Text("小爱播报话术（可留空）", fontSize = 11.sp) },
          singleLine = true,
          modifier = Modifier.weight(1.35f)
        )
      }

      ExtraActionsBuilderSection(
        extraActions = extraActions,
        allControllable = allControllable,
        onChange = { extraActions = it }
      )

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Checkbox(checked = oneShotDraft, onCheckedChange = { oneShotDraft = it })
          Text("单次", fontSize = 11.sp, color = TextMuted)
          Checkbox(checked = syncHaos, onCheckedChange = { syncHaos = it })
          Text("同步HAOS", fontSize = 11.sp, color = TextMuted)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          val targetSpeakers = pickedSpeakers.filterValues { it }.keys.toList()
          OutlinedButton(
            enabled = speakDraft.isNotBlank() && targetSpeakers.isNotEmpty(),
            onClick = { onBroadcastXiaoAi(targetSpeakers, speakDraft) }
          ) { Text("小爱试播", fontSize = 11.sp) }
          Button(
            enabled = speakDraft.isNotBlank() || executeDeviceAction || extraActions.isNotEmpty(),
            onClick = {
              val finalVal = triggerValDraft.trim().ifBlank { chosen.triggerValue }
              val finalRule = chosen.copy(
                id = "${category}_${System.currentTimeMillis()}",
                title = titleDraft.trim().ifBlank { chosen.title },
                triggerValue = finalVal,
                oneShot = oneShotDraft,
                delayMinutes = if (chosen.triggerType == "timer_countdown") (delayDraft.toIntOrNull() ?: 15).coerceIn(1, 360) else 0,
                actionEntityId = if (executeDeviceAction) chosen.actionEntityId else "",
                actionCommand = if (executeDeviceAction && chosen.actionEntityId.isNotBlank()) chosen.actionCommand else "notify_only",
                speakText = speakDraft.trim(),
                speakerEntityIds = targetSpeakers,
                extraActions = extraActions
              )
              onAddRule(finalRule, syncHaos)
            }
          ) { Text("立即创建联动", fontSize = 11.sp) }
        }
      }
    }
  }
}

private fun replaceExactNumericToken(source: String, oldNum: String, newNum: String): String {
  val oldClean = oldNum.trim()
  val newClean = newNum.trim()
  if (oldClean.isEmpty() || newClean.isEmpty() || oldClean == newClean) return source
  return Regex("(?<!\\d)${Regex.escape(oldClean)}(?!\\d)").replace(source, Regex.escapeReplacement(newClean))
}

@Composable
private fun NumericThresholdStepperRow(
  label: String,
  valueText: String,
  onValueChange: (String) -> Unit,
  stepMin: Int = 1,
  stepMax: Int = 500,
  quickValues: List<String> = emptyList()
) {
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier.fillMaxWidth()
    ) {
      Text(label, fontSize = 11.sp, color = AccentAmber, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
      OutlinedButton(
        onClick = {
          val cur = valueText.trim().toIntOrNull() ?: stepMin
          onValueChange((cur - 1).coerceIn(stepMin, stepMax).toString())
        },
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
        modifier = Modifier.height(34.dp)
      ) { Text("-1", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
      OutlinedTextField(
        value = valueText,
        onValueChange = { onValueChange(it) },
        singleLine = true,
        modifier = Modifier.width(76.dp)
      )
      OutlinedButton(
        onClick = {
          val cur = valueText.trim().toIntOrNull() ?: stepMin
          onValueChange((cur + 1).coerceIn(stepMin, stepMax).toString())
        },
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
        modifier = Modifier.height(34.dp)
      ) { Text("+1", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
    }
    if (quickValues.isNotEmpty()) {
      Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
        quickValues.forEach { qv ->
          FilterChip(
            selected = valueText.trim() == qv,
            onClick = { onValueChange(qv) },
            label = { Text(qv, fontSize = 10.sp) }
          )
        }
      }
    }
  }
}

@Composable
private fun ExtraActionsBuilderSection(
  extraActions: List<ApplianceRuleAction>,
  allControllable: List<com.framepad.data.haos.HaosControlEntity>,
  onChange: (List<ApplianceRuleAction>) -> Unit
) {
  var expanded by remember { mutableStateOf(false) }
  var directiveDraft by remember { mutableStateOf("") }
  var deviceSearch by remember { mutableStateOf("") }

  Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(8.dp))
        .clickable { expanded = !expanded }
        .padding(vertical = 2.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = if (extraActions.isEmpty()) "➕ 追加其他设备动作 / 小爱静默指令（可选）" else "➕ 已追加 ${extraActions.size} 条附加指令（点击展开添加）",
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        color = AccentPurple
      )
      Text(if (expanded) "收起 ▴" else "追加指令 ▾", fontSize = 11.sp, color = AccentPurple)
    }

    if (extraActions.isNotEmpty()) {
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
        extraActions.forEachIndexed { idx, act ->
          val tag = act.label.ifBlank {
            when (act.command) {
              "xiaoai_directive" -> "🎙 ${act.value}"
              "turn_on" -> "▶ 开 ${act.entityId}"
              "turn_off" -> "⏹ 关 ${act.entityId}"
              else -> act.command
            }
          }
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = AccentPurple.copy(alpha = 0.16f),
            border = BorderStroke(0.6.dp, AccentPurple.copy(alpha = 0.55f)),
            modifier = Modifier
              .clip(RoundedCornerShape(999.dp))
              .clickable { onChange(extraActions.toMutableList().apply { removeAt(idx) }) }
          ) {
            Text("$tag  ✕", fontSize = 10.sp, color = AccentPurple, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
          }
        }
      }
    }

    if (expanded) {
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFF0E182B),
        border = BorderStroke(0.6.dp, AccentPurple.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("方式 A：追加小爱静默执行口令（免唤醒，如“打开阳台灯”）", fontSize = 10.sp, color = TextMuted)
          Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf("打开大阳台吸顶灯", "关闭所有灯", "播放轻音乐", "十分钟后提醒我").forEach { cmd ->
              FilterChip(
                selected = false,
                onClick = {
                  onChange(extraActions + ApplianceRuleAction(command = "xiaoai_directive", value = cmd, label = "🎙 $cmd"))
                },
                label = { Text("+ $cmd", fontSize = 10.sp) }
              )
            }
          }
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
              value = directiveDraft,
              onValueChange = { directiveDraft = it },
              placeholder = { Text("自定义小爱静默指令...", fontSize = 11.sp) },
              singleLine = true,
              modifier = Modifier.weight(1f)
            )
            OutlinedButton(
              enabled = directiveDraft.isNotBlank(),
              onClick = {
                val clean = directiveDraft.trim()
                onChange(extraActions + ApplianceRuleAction(command = "xiaoai_directive", value = clean, label = "🎙 $clean"))
                directiveDraft = ""
              }
            ) { Text("+ 追加", fontSize = 11.sp) }
          }

          if (allControllable.isNotEmpty()) {
            Text("方式 B：追加联动设备开启/关闭（如开阳台灯、关热水器）", fontSize = 10.sp, color = TextMuted)
            OutlinedTextField(
              value = deviceSearch,
              onValueChange = { deviceSearch = it },
              placeholder = { Text("筛选设备/房间（如：阳台 / 浴霸 / 空调）", fontSize = 11.sp) },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
            val q = deviceSearch.trim()
            val matchedDevs = remember(allControllable, q) {
              allControllable
                .filter { it.domain in setOf("light", "switch", "climate", "fan") }
                .filter { q.isEmpty() || q in it.friendlyName || (it.areaName != null && q in it.areaName) }
                .take(12)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
              matchedDevs.forEach { dev ->
                val shortName = dev.friendlyName.replace(" 开关", "").trim().take(10)
                Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFF16233B), border = BorderStroke(0.5.dp, CardBorder)) {
                  Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                  ) {
                    Text(shortName, fontSize = 10.sp, color = TextPrimary)
                    Text(
                      text = "+开",
                      fontSize = 10.sp,
                      fontWeight = FontWeight.Bold,
                      color = AccentGreen,
                      modifier = Modifier.clip(RoundedCornerShape(4.dp)).clickable {
                        onChange(extraActions + ApplianceRuleAction(entityId = dev.entityId, command = "turn_on", label = "▶ 开$shortName"))
                      }.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                    Text(
                      text = "+关",
                      fontSize = 10.sp,
                      fontWeight = FontWeight.Bold,
                      color = AccentAmber,
                      modifier = Modifier.clip(RoundedCornerShape(4.dp)).clickable {
                        onChange(extraActions + ApplianceRuleAction(entityId = dev.entityId, command = "turn_off", label = "⏹ 关$shortName"))
                      }.padding(horizontal = 4.dp, vertical = 1.dp)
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
