package com.framepad.ui.dashboard

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Brightness6
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Remove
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
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.Coil
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Scale
import com.framepad.data.calendar.AgendaEvent
import com.framepad.data.calendar.CalendarSummary
import com.framepad.data.calendar.EventRepeatRule
import com.framepad.data.haos.HaosOverview
import com.framepad.data.omv.OmvOverview
import com.framepad.data.pc.PcMetrics
import com.framepad.data.pc.SourceState
import com.framepad.data.photo.MediaType
import com.framepad.data.photo.PhotoScaleMode
import com.framepad.data.pve.PveOverview
import com.framepad.data.settings.DashboardLayoutMode
import com.framepad.data.settings.FloatingAnchor
import com.framepad.data.settings.LayoutConfigHelper
import com.framepad.data.settings.StackedFramePosition
import com.framepad.ui.components.BreathingStatusPill
import com.framepad.ui.components.QrCodeHelper
import com.framepad.ui.components.SparklineChart
import com.framepad.ui.components.TactileCard
import com.framepad.ui.settings.SettingsDialog
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.YearMonth
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round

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
  onRunDiagnostics: () -> Unit,
  onSaveConfig: (com.framepad.data.settings.FramePadConfig) -> Unit,
  onTogglePureFrame: () -> Unit,
  onToggleFloatingHudHidden: () -> Unit,
  onAdvanceWidgetRotation: () -> Unit,
  onToggleWebConfig: () -> Unit,
  onNextPhoto: () -> Unit,
  onPrevPhoto: () -> Unit,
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
  onTogglePinHaosEntity: (String) -> Unit,
  onAddCustomEvent: (String, String, String, EventRepeatRule) -> Unit,
  onEditCustomEvent: (String, String, String, String, EventRepeatRule) -> Unit,
  onDeleteCustomEvent: (String) -> Unit,
  onSetManualBrightness: (Float?) -> Unit,
  onSetNightClockMode: (Boolean?) -> Unit,
  onToggleLauncherMode: (Boolean) -> Unit,
  onClearFeedback: () -> Unit
) {
  var showSettingsTab by remember { mutableStateOf<Int?>(null) }
  var detailTarget by remember { mutableStateOf<DashboardDetailTarget?>(null) }
  val snackbarHostState = remember { SnackbarHostState() }
  val haptic = LocalHapticFeedback.current
  val widgetCallbacks = remember(
    state.config,
    onSendPcCommand,
    onSendWol,
    onToggleHaosEntity,
    onAddCustomEvent,
    onEditCustomEvent,
    onDeleteCustomEvent,
    onAdvanceWidgetRotation
  ) {
    WidgetCallbacks(
      onOpenDetail = { detailTarget = it },
      onOpenSettings = { showSettingsTab = it },
      onSendPcCommand = onSendPcCommand,
      onSendWol = onSendWol,
      onToggleHaosEntity = onToggleHaosEntity,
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

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(BgDark)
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
              onPhotoLoadSuccess = onPhotoLoadSuccess,
              onPhotoLoadError = onPhotoLoadError,
              onTogglePause = onTogglePhotoPause,
              onToggleVideoMute = onToggleVideoMute,
              onToggleFavorite = onToggleFavoritePhoto,
              onShowPhotoInfo = { detailTarget = DashboardDetailTarget.PHOTO },
              onOpenPhotoSettings = { showSettingsTab = 2 }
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
                onNextPhoto = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onNextPhoto()
                },
                onShowPhotoInfo = {
                  floatingDockVisible = false
                  detailTarget = DashboardDetailTarget.PHOTO
                },
                onToggleHudHidden = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onToggleFloatingHudHidden()
                },
                onOpenLayoutSettings = {
                  floatingDockVisible = false
                  showSettingsTab = 4
                },
                onOpenSettings = {
                  floatingDockVisible = false
                  showSettingsTab = 0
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
          val splitLeft = state.config.frameSplitRatio.coerceIn(0.45f, 0.70f)
          val splitRight = (1f - splitLeft).coerceAtLeast(0.30f)
          val frameOnRight = state.config.stackedFramePosition == StackedFramePosition.RIGHT
          Row(
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            if (frameOnRight) {
              StackedWidgetColumn(
                state = state,
                callbacks = widgetCallbacks,
                modifier = Modifier
                  .weight(splitRight)
                  .fillMaxHeight()
              )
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
                onPhotoLoadSuccess = onPhotoLoadSuccess,
                onPhotoLoadError = onPhotoLoadError,
                onTogglePause = onTogglePhotoPause,
                onToggleVideoMute = onToggleVideoMute,
                onToggleFavorite = onToggleFavoritePhoto,
                onShowPhotoInfo = { detailTarget = DashboardDetailTarget.PHOTO },
                onOpenPhotoSettings = { showSettingsTab = 2 }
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
                onPhotoLoadSuccess = onPhotoLoadSuccess,
                onPhotoLoadError = onPhotoLoadError,
                onTogglePause = onTogglePhotoPause,
                onToggleVideoMute = onToggleVideoMute,
                onToggleFavorite = onToggleFavoritePhoto,
                onShowPhotoInfo = { detailTarget = DashboardDetailTarget.PHOTO },
                onOpenPhotoSettings = { showSettingsTab = 2 }
              )
              StackedWidgetColumn(
                state = state,
                callbacks = widgetCallbacks,
                modifier = Modifier
                  .weight(splitRight)
                  .fillMaxHeight()
              )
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
            onOpenSettings = { showSettingsTab = 0 },
            onHaosChipClick = {
              if (state.haosState is SourceState.Unconfigured) showSettingsTab = 3 else detailTarget = DashboardDetailTarget.HAOS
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
        launcherModeEnabled = state.launcherModeEnabled,
        diagnostics = state.diagnostics,
        isRunningDiagnostics = state.isRunningDiagnostics,
        onRunDiagnostics = onRunDiagnostics,
        onToggleWebConfig = onToggleWebConfig,
        onToggleLauncherMode = onToggleLauncherMode,
        onRescanPhotos = onRescanPhotos,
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
          showSettingsTab = 0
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
          showSettingsTab = 1
        },
        onDismiss = { detailTarget = null }
      )
      DashboardDetailTarget.OMV -> OmvDetailModal(
        state = state.omvState,
        config = state.config,
        history = state.omvCpuHistory,
        onRetry = onRefresh,
        onEditConfig = {
          detailTarget = null
          showSettingsTab = 0
        },
        onDismiss = { detailTarget = null }
      )
      DashboardDetailTarget.HAOS -> HaosDetailModal(
        state = state.haosState,
        pinnedIds = state.config.haosEntityIds.split(',', '，', ';').map { it.trim() }.filter { it.isNotEmpty() }.toSet(),
        battery = state.battery,
        onToggleEntity = { id ->
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onToggleHaosEntity(id)
        },
        onSetLightBrightness = onSetHaosLightBrightness,
        onSetClimateTemp = onSetHaosClimateTemp,
        onTogglePin = onTogglePinHaosEntity,
        onEditConfig = {
          detailTarget = null
          showSettingsTab = 3
        },
        onDismiss = { detailTarget = null }
      )
      DashboardDetailTarget.PHOTO -> PhotoDetailModal(
        state = state,
        onRescan = onRescanPhotos,
        onToggleFavorite = onToggleFavoritePhoto,
        onSetFilter = onSetPhotoFilter,
        onHideCurrent = onHideCurrentPhoto,
        onClearHidden = onClearHiddenPhotos,
        onEditConfig = {
          detailTarget = null
          showSettingsTab = 2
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
        onEditPowerSettings = {
          detailTarget = null
          showSettingsTab = 3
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
  }
}

@Composable
private fun NightStandbyScreen(
  state: DashboardUiState,
  onWakeUp: () -> Unit
) {
  val haos = (state.haosState as? SourceState.Online)?.data
  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color(0xFF030508))
      .clickable(onClick = onWakeUp),
    contentAlignment = Alignment.Center
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Text(
        text = state.clock.timeText,
        color = Color(0xFF64748B),
        fontSize = 112.sp,
        fontWeight = FontWeight.Light,
        letterSpacing = 4.sp
      )
      Text(
        text = "${state.clock.dateText} ${state.clock.weekdayText} · ${state.clock.lunarText}",
        color = Color(0xFF475569),
        fontSize = 18.sp
      )
      val env = listOfNotNull(
        haos?.indoorTempC,
        haos?.indoorHumidityPct,
        if (state.battery.levelPercent >= 0) "电量 ${state.battery.levelPercent}%" else null
      ).joinToString("  ·  ")
      if (env.isNotEmpty()) {
        Text(text = env, color = Color(0xFF334155), fontSize = 14.sp)
      }
      Spacer(Modifier.height(16.dp))
      Text("轻触屏幕任意位置退出夜间待机", color = Color(0xFF1E293B), fontSize = 12.sp)
    }
  }
}

@Composable
private fun PhotoFramePanel(
  state: DashboardUiState,
  isFloatingCanvas: Boolean,
  modifier: Modifier = Modifier,
  onDoubleTap: () -> Unit,
  onFloatingCanvasTap: (() -> Unit)? = null,
  onNextPhoto: () -> Unit,
  onPrevPhoto: () -> Unit,
  onPhotoLoadSuccess: () -> Unit,
  onPhotoLoadError: () -> Unit,
  onTogglePause: () -> Unit,
  onToggleVideoMute: () -> Unit,
  onToggleFavorite: () -> Unit,
  onShowPhotoInfo: () -> Unit,
  onOpenPhotoSettings: () -> Unit
) {
  var dragDelta by remember { mutableFloatStateOf(0f) }
  var isDragging by remember { mutableStateOf(false) }
  var crossedThreshold by remember { mutableStateOf(false) }
  var showControls by remember { mutableStateOf(false) }
  val haptic = LocalHapticFeedback.current

  val animatedDragX by animateFloatAsState(
    targetValue = if (isDragging) (dragDelta * 0.22f).coerceIn(-65f, 65f) else 0f,
    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
    label = "photo_drag_offset"
  )

  val infinite = rememberInfiniteTransition(label = "ken_burns")
  val ambientScale by infinite.animateFloat(
    initialValue = 1.0f,
    targetValue = if (state.photoPaused) 1.0f else 1.035f,
    animationSpec = infiniteRepeatable(animation = tween(14000, easing = LinearEasing), repeatMode = RepeatMode.Reverse),
    label = "ambient_zoom"
  )

  LaunchedEffect(showControls) {
    if (showControls) {
      delay(4500L)
      showControls = false
    }
  }

  Surface(
    modifier = modifier
      .pointerInput(Unit) {
        detectTapGestures(
          onTap = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            if (onFloatingCanvasTap != null) onFloatingCanvasTap()
            else showControls = !showControls
          },
          onDoubleTap = { onDoubleTap() },
          onLongPress = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onShowPhotoInfo()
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
            if (dragDelta < -75f) onNextPhoto()
            else if (dragDelta > 75f) onPrevPhoto()
            dragDelta = 0f
          }
        )
      },
    shape = if (isFloatingCanvas) RoundedCornerShape(0.dp) else RoundedCornerShape(18.dp),
    color = Color(0xFF0F172A),
    border = if (isFloatingCanvas) null else BorderStroke(1.dp, if (showControls) AccentBlue.copy(alpha = 0.55f) else CardBorder)
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      val current = state.currentPhoto
      val isCurrentFav = current != null && current.url in state.favoritePhotoUrls
      var videoProgress by remember(current?.url) { mutableStateOf(0L to 0L) }
      val preloadCtx = LocalContext.current
      LaunchedEffect(state.photoIndex, state.photoLibrary.items, state.config.photoScaleMode) {
        val items = state.photoLibrary.items
        if (items.size > 1) {
          val loader = Coil.imageLoader(preloadCtx)
          val targetScale = if (state.config.photoScaleMode == PhotoScaleMode.CROP) Scale.FILL else Scale.FIT
          listOf(1, 2, 3, items.size - 1).distinct().forEach { offset ->
            val nextItem = items[(state.photoIndex + offset) % items.size]
            if (nextItem.mediaType == MediaType.IMAGE) {
              val req = ImageRequest.Builder(preloadCtx)
                .data(nextItem.url)
                .diskCacheKey(nextItem.url)
                .apply { nextItem.headers.forEach { (k, v) -> addHeader(k, v) } }
                .size(1920, 1200)
                .scale(targetScale)
                .build()
              loader.enqueue(req)
            }
          }
        }
      }
      if (current != null) {
        AnimatedContent(
          targetState = current,
          transitionSpec = { fadeIn(tween(450)) togetherWith fadeOut(tween(350)) },
          label = "photo_crossfade"
        ) { photo ->
          Box(
            modifier = Modifier
              .fillMaxSize()
              .graphicsLayer {
                translationX = animatedDragX
                scaleX = if (photo.mediaType == MediaType.VIDEO) 1f else ambientScale
                scaleY = if (photo.mediaType == MediaType.VIDEO) 1f else ambientScale
              }
          ) {
            if (photo.mediaType == MediaType.VIDEO) {
              VideoMediaPlayer(
                url = photo.url,
                headers = photo.headers,
                scaleMode = state.config.photoScaleMode,
                paused = state.photoPaused,
                muted = state.config.photoVideoMuted,
                onPrepared = { onPhotoLoadSuccess() },
                onProgress = { pos, dur -> videoProgress = pos to dur },
                onCompleted = { onNextPhoto() },
                onError = { onPhotoLoadError() },
                modifier = Modifier.fillMaxSize()
              )
            } else {
              val ctx = LocalContext.current
              var imageLoading by remember(photo.url) { mutableStateOf(true) }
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
                onSuccess = {
                  imageLoading = false
                  onPhotoLoadSuccess()
                },
                onError = {
                  imageLoading = false
                  onPhotoLoadError()
                },
                modifier = Modifier.fillMaxSize()
              )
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

      AnimatedVisibility(
        visible = !isFloatingCanvas && showControls,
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
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
          ) {
            OverlayActionChip(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, "上一张", TextPrimary) {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onPrevPhoto()
            }
            OverlayActionChip(
              icon = if (state.photoPaused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
              label = if (state.photoPaused) "继续" else "暂停",
              tint = AccentAmber
            ) {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onTogglePause()
            }
            OverlayActionChip(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "下一张", TextPrimary) {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onNextPhoto()
            }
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

      if (!isFloatingCanvas && current?.mediaType == MediaType.VIDEO && !showControls) {
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = Color(0xAA0F172A),
          modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(14.dp)
            .clickable(onClick = onToggleVideoMute)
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

      if (state.photoPaused && !showControls) {
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = Color(0xAA0F172A),
          modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(14.dp)
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
          ) {
            Icon(Icons.Outlined.PauseCircle, contentDescription = null, tint = AccentAmber, modifier = Modifier.size(16.dp))
            Text("已暂停", color = AccentAmber, fontSize = 12.sp)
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
              Column(modifier = Modifier.weight(1f)) {
                if (current != null) {
                  Text(
                    text = current.subtitle.ifBlank { state.photoLibrary.sourceLabel },
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                  val favMark = if (isCurrentFav) "★ " else ""
                  Text(
                    text = "$favMark${current.title} (${state.photoIndex + 1}/${state.photoLibrary.items.size})",
                    color = Color(0xFFCBD5E1),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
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
            if (current != null && (isVideoWithDuration || state.photoLibrary.items.size > 1)) {
              val progress = if (isVideoWithDuration) {
                (videoProgress.first.toFloat() / videoProgress.second.toFloat()).coerceIn(0f, 1f)
              } else {
                (state.photoIndex + 1).toFloat() / state.photoLibrary.items.size.toFloat()
              }
              LinearProgressIndicator(
                progress = { progress },
                color = if (state.photoPaused) AccentAmber else if (isVideoWithDuration) AccentGreen else AccentBlue.copy(alpha = 0.7f),
                trackColor = Color(0x33FFFFFF),
                modifier = Modifier.fillMaxWidth().height(2.dp).clip(RoundedCornerShape(1.dp))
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
              border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.14f))
            ) {
              val favMark = if (isCurrentFav) "★ " else ""
              val vidTime = if (current.mediaType == MediaType.VIDEO && videoProgress.second > 0L) {
                " · ${formatDurationMs(videoProgress.first)}/${formatDurationMs(videoProgress.second)}"
              } else ""
              Text(
                text = "$favMark${current.subtitle.ifBlank { state.photoLibrary.sourceLabel }} · ${current.title}$vidTime",
                color = Color(0xFFE2E8F0),
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
              )
            }
          }
          val isVideoWithDuration = current?.mediaType == MediaType.VIDEO && videoProgress.second > 0L
          if (current != null && (isVideoWithDuration || state.photoLibrary.items.size > 1)) {
            val progress = if (isVideoWithDuration) {
              (videoProgress.first.toFloat() / videoProgress.second.toFloat()).coerceIn(0f, 1f)
            } else {
              (state.photoIndex + 1).toFloat() / state.photoLibrary.items.size.toFloat()
            }
            LinearProgressIndicator(
              progress = { progress },
              color = if (state.photoPaused) AccentAmber else if (isVideoWithDuration) AccentGreen else AccentBlue.copy(alpha = 0.7f),
              trackColor = Color(0x33FFFFFF),
              modifier = Modifier.fillMaxWidth().height(2.dp).clip(RoundedCornerShape(1.dp))
            )
          }
        }
      }
    }
  }
}

@Composable
private fun VideoMediaPlayer(
  url: String,
  headers: Map<String, String>,
  scaleMode: PhotoScaleMode,
  paused: Boolean,
  muted: Boolean,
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
  val latestScale by rememberUpdatedState(scaleMode)

  var buffering by remember(url) { mutableStateOf(true) }
  var playerRef by remember(url) { mutableStateOf<MediaPlayer?>(null) }
  var textureRef by remember(url) { mutableStateOf<TextureView?>(null) }
  var videoSize by remember(url) { mutableStateOf(0 to 0) }
  var isPrepared by remember(url) { mutableStateOf(false) }
  var ambientBitmap by remember(url) { mutableStateOf<ImageBitmap?>(null) }
  val bufA = remember(url) { Bitmap.createBitmap(72, 45, Bitmap.Config.ARGB_8888) }
  val bufB = remember(url) { Bitmap.createBitmap(72, 45, Bitmap.Config.ARGB_8888) }
  var useBufA by remember(url) { mutableStateOf(true) }
  val lastSampleMs = remember(url) { longArrayOf(0L) }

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

  LaunchedEffect(muted, isPrepared, playerRef) {
    val mp = playerRef ?: return@LaunchedEffect
    if (!isPrepared) return@LaunchedEffect
    val v = if (muted) 0f else 1f
    runCatching { mp.setVolume(v, v) }
  }

  LaunchedEffect(paused, isPrepared, playerRef) {
    val mp = playerRef ?: return@LaunchedEffect
    if (!isPrepared) return@LaunchedEffect
    runCatching {
      if (paused && mp.isPlaying) mp.pause()
      else if (!paused && !mp.isPlaying) mp.start()
    }
  }

  LaunchedEffect(isPrepared, paused, playerRef) {
    val mp = playerRef ?: return@LaunchedEffect
    if (!isPrepared) return@LaunchedEffect
    while (true) {
      val pos = runCatching { mp.currentPosition.toLong() }.getOrDefault(0L)
      val dur = runCatching { mp.duration.toLong() }.getOrDefault(0L)
      if (dur > 0L) latestOnProgress(pos, dur)
      delay(500L)
    }
  }

  LaunchedEffect(scaleMode, videoSize, textureRef) {
    val tv = textureRef ?: return@LaunchedEffect
    if (videoSize.first > 0 && videoSize.second > 0) {
      updateTransform(tv, videoSize.first, videoSize.second, scaleMode)
    }
  }

  DisposableEffect(url) {
    onDispose {
      isPrepared = false
      ambientBitmap = null
      val mp = playerRef
      playerRef = null
      runCatching {
        mp?.setSurface(null)
        mp?.stop()
        mp?.release()
      }
      runCatching {
        if (!bufA.isRecycled) bufA.recycle()
        if (!bufB.isRecycled) bufB.recycle()
      }
    }
  }

  Box(
    modifier = modifier.background(
      Brush.linearGradient(listOf(Color(0xFF0A1426), Color(0xFF0F1B33), Color(0xFF080D1A)))
    ),
    contentAlignment = Alignment.Center
  ) {
    ambientBitmap?.let { bmp ->
      val bgModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.fillMaxSize().blur(28.dp).alpha(0.55f)
      } else {
        Modifier.fillMaxSize().alpha(0.38f)
      }
      Image(
        bitmap = bmp,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = bgModifier
      )
      Box(modifier = Modifier.fillMaxSize().background(Color(0x33000000)))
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

    AndroidView(
      factory = { context ->
        TextureView(context).apply {
          textureRef = this
          surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(surfaceTexture: SurfaceTexture, width: Int, height: Int) {
              val surf = Surface(surfaceTexture)
              val mp = MediaPlayer()
              playerRef = mp
              try {
                mp.setSurface(surf)
                mp.setDataSource(ctx, Uri.parse(url), headers)
                mp.setOnVideoSizeChangedListener { _, vw, vh ->
                  videoSize = vw to vh
                  updateTransform(this@apply, vw, vh, latestScale)
                }
                mp.setOnPreparedListener { readyMp ->
                  isPrepared = true
                  buffering = false
                  val v = if (latestMuted) 0f else 1f
                  readyMp.setVolume(v, v)
                  videoSize = readyMp.videoWidth to readyMp.videoHeight
                  updateTransform(this@apply, readyMp.videoWidth, readyMp.videoHeight, latestScale)
                  latestOnPrepared()
                  if (!latestPaused) readyMp.start()
                }
                mp.setOnCompletionListener {
                  latestOnCompleted()
                }
                mp.setOnErrorListener { _, _, _ ->
                  buffering = false
                  latestOnError()
                  true
                }
                mp.prepareAsync()
              } catch (_: Exception) {
                buffering = false
                runCatching { mp.release() }
                latestOnError()
              }
            }

            override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
              val (vw, vh) = videoSize
              if (vw > 0 && vh > 0) updateTransform(this@apply, vw, vh, latestScale)
            }

            override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
              isPrepared = false
              val mp = playerRef
              playerRef = null
              runCatching {
                mp?.setSurface(null)
                mp?.release()
              }
              return true
            }

            override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {
              if (!isPrepared || latestPaused || !isAvailable || width <= 0 || height <= 0) return
              val now = System.currentTimeMillis()
              if (lastSampleMs[0] == 0L || now - lastSampleMs[0] >= 800L) {
                lastSampleMs[0] = now
                val target = if (useBufA) bufA else bufB
                if (!target.isRecycled) {
                  val captured = runCatching { getBitmap(target) }.getOrNull()
                  if (captured != null) {
                    useBufA = !useBufA
                    ambientBitmap = captured.asImageBitmap()
                  }
                }
              }
            }
          }
        }
      },
      modifier = videoModifier
    )

    if (buffering) {
      Column(
        modifier = Modifier.align(Alignment.Center),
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
          Text("视频缓冲中...", color = TextPrimary, fontSize = 11.sp)
        }
      }
    }
  }
}

@Composable
private fun OverlayActionChip(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
  TextButton(onClick = onClick) {
    Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(18.dp))
    Spacer(Modifier.width(3.dp))
    Text(label, color = tint, fontSize = 12.sp)
  }
}

@Composable
private fun FloatingCenterControlDock(
  state: DashboardUiState,
  onPrevPhoto: () -> Unit,
  onTogglePause: () -> Unit,
  onToggleVideoMute: () -> Unit,
  onToggleFavorite: () -> Unit,
  onNextPhoto: () -> Unit,
  onShowPhotoInfo: () -> Unit,
  onToggleHudHidden: () -> Unit,
  onOpenLayoutSettings: () -> Unit,
  onOpenSettings: () -> Unit,
  onSwitchToStacked: () -> Unit
) {
  val isCurrentFav = state.currentPhoto?.url in state.favoritePhotoUrls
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
        OverlayActionChip(
          icon = if (state.photoPaused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
          label = if (state.photoPaused) "继续" else "暂停",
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
        if (state.currentPhoto?.mediaType == MediaType.VIDEO) {
          OverlayActionChip(
            icon = if (state.config.photoVideoMuted) Icons.AutoMirrored.Outlined.VolumeOff else Icons.AutoMirrored.Outlined.VolumeUp,
            label = if (state.config.photoVideoMuted) "开声" else "静音",
            tint = AccentBlue,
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
        OverlayActionChip(Icons.Outlined.Info, "详情", AccentBlue, onShowPhotoInfo)
        OverlayActionChip(Icons.Outlined.Layers, "布局编排", AccentPurple, onOpenLayoutSettings)
        OverlayActionChip(Icons.Outlined.Settings, "全部设置", TextMuted, onOpenSettings)
        OverlayActionChip(Icons.Outlined.FullscreenExit, "退出全屏", AccentBlue, onSwitchToStacked)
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

@Composable
private fun BottomSmartControlBar(
  state: DashboardUiState,
  onRefresh: () -> Unit,
  onEnterNightClock: () -> Unit,
  onTogglePureFrame: () -> Unit,
  onWebConfigClick: () -> Unit,
  onOpenSettings: () -> Unit,
  onHaosChipClick: () -> Unit,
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
      Row(
        modifier = Modifier
          .weight(1f)
          .horizontalScroll(rememberScrollState()),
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

        val controls = (state.haosState as? SourceState.Online)?.data?.controls.orEmpty()
        if (controls.isNotEmpty()) {
          controls.forEach { entity ->
            val icon = when (entity.domain) {
              "light" -> Icons.Outlined.Lightbulb
              else -> Icons.Outlined.PowerSettingsNew
            }
            FilterChip(
              selected = entity.isActive,
              onClick = { onToggleHaosEntity(entity.entityId) },
              leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp)) },
              label = {
                val suffix = entity.extraLabel ?: if (entity.isActive) "开" else "关"
                Text("${entity.friendlyName} ($suffix)", fontSize = 12.sp, maxLines = 1)
              },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = AccentBlue.copy(alpha = 0.22f),
                selectedLabelColor = AccentBlue,
                selectedLeadingIconColor = AccentBlue
              )
            )
          }
        } else {
          val hint = state.configServerUrl?.let { "网页配参运行中：$it" }
            ?: "防鼓包保护：${state.battery.guardNote}"
          Text(hint, color = TextMuted, fontSize = 12.sp, maxLines = 1)
        }
      }

      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        TextButton(onClick = onWebConfigClick) {
          Icon(Icons.Outlined.Wifi, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text(if (state.configServerUrl == null) "网页配参" else "配参二维码", fontSize = 12.sp)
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
        IconButton(onClick = onOpenSettings) {
          Icon(Icons.Outlined.Settings, contentDescription = "设置", tint = TextPrimary)
        }
      }
    }
  }
}

@Composable
private fun CalendarMonthDialog(
  events: List<AgendaEvent>,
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
  val cells = remember(currentMonth, events) { CalendarSummary.buildMonthGrid(currentMonth, events) }
  val headers = listOf("一", "二", "三", "四", "五", "六", "日")
  val selectedDateEvents = remember(selectedDate, events) { events.filter { it.date == selectedDate } }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        IconButton(onClick = { currentMonth = currentMonth.minusMonths(1) }) {
          Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "上月")
        }
        Text("${currentMonth.year} 年 ${currentMonth.monthValue} 月", fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(onClick = {
            if (showAddForm) {
              editingEventId = null
              newTitle = ""
              newTime = "全天"
              newRepeatRule = EventRepeatRule.NONE
            }
            newDate = selectedDate.toString()
            showAddForm = !showAddForm
          }) {
            Icon(Icons.Outlined.Add, contentDescription = "为选中日期添加日程", tint = AccentBlue)
          }
          IconButton(onClick = { currentMonth = currentMonth.plusMonths(1) }) {
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "下月")
          }
        }
      }
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 440.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        if (showAddForm) {
          Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFF1E293B), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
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
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  val targetId = editingEventId
                  if (targetId != null) {
                    onEditEvent(targetId, newTitle, newDate, newTime.ifBlank { "全天" }, newRepeatRule)
                  } else {
                    onAddEvent(newTitle, newDate, newTime.ifBlank { "全天" }, newRepeatRule)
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

        Row(modifier = Modifier.fillMaxWidth()) {
          headers.forEach { d ->
            Text(d, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, color = TextMuted, fontSize = 12.sp)
          }
        }
        cells.chunked(7).forEach { week ->
          Row(modifier = Modifier.fillMaxWidth()) {
            week.forEach { cell ->
              val isSelected = cell.date == selectedDate
              val bg = when {
                isSelected -> AccentBlue.copy(alpha = 0.34f)
                cell.isToday -> AccentBlue.copy(alpha = 0.14f)
                cell.hasEvent -> AccentPurple.copy(alpha = 0.16f)
                else -> Color.Transparent
              }
              Column(
                modifier = Modifier
                  .weight(1f)
                  .clip(RoundedCornerShape(8.dp))
                  .background(bg)
                  .then(
                    if (isSelected) Modifier.border(1.dp, AccentBlue, RoundedCornerShape(8.dp))
                    else Modifier
                  )
                  .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    selectedDate = cell.date
                    newDate = cell.date.toString()
                  }
                  .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
              ) {
                Text(
                  text = cell.date.dayOfMonth.toString(),
                  color = if (cell.inCurrentMonth) TextPrimary else TextMuted.copy(alpha = 0.4f),
                  fontSize = 13.sp,
                  fontWeight = if (cell.isToday || isSelected) FontWeight.Bold else FontWeight.Normal
                )
                Text(
                  text = cell.lunarLabel,
                  color = when {
                    cell.badgeLabel != null -> AccentAmber
                    cell.inCurrentMonth -> TextMuted
                    else -> TextMuted.copy(alpha = 0.35f)
                  },
                  fontSize = 9.sp,
                  maxLines = 1
                )
              }
            }
          }
        }

        Surface(
          shape = RoundedCornerShape(10.dp),
          color = Color(0xFF1A253D),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(CalendarSummary.describeDateDetail(selectedDate), color = AccentBlue, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            if (selectedDateEvents.isEmpty()) {
              Text("当日无日程，点右上角 + 可为该日添加倒计时", color = TextMuted, fontSize = 11.sp)
            } else {
              selectedDateEvents.forEach { ev ->
                Text("• ${ev.title} (${ev.timeLabel})", color = TextPrimary, fontSize = 12.sp)
              }
            }
          }
        }

        if (events.isNotEmpty()) {
          Text("全部近期日程与倒计时", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
          events.take(8).forEach { ev ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Text(
                text = "• ${ev.date}  ${ev.title} (${ev.daysRemaining}天)",
                fontSize = 12.sp,
                color = TextMuted,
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
                    modifier = Modifier.size(24.dp)
                  ) {
                    Icon(Icons.Outlined.Edit, contentDescription = "编辑", tint = AccentBlue, modifier = Modifier.size(15.dp))
                  }
                  IconButton(onClick = { onDeleteEvent(ev.id) }, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "删除", tint = AccentRed, modifier = Modifier.size(16.dp))
                  }
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("关闭") }
    }
  )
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

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Win PC 详情与远程控制") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (state) {
          is SourceState.Online -> {
            val d = state.data
            Text("主机：${d.hostname}", fontWeight = FontWeight.SemiBold)
            Text("CPU：${d.cpu.name} (${d.cpu.usagePercent}%)")
            LinearProgressIndicator(progress = { (d.cpu.usagePercent / 100.0).toFloat().coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
            d.cpu.tempCelsius?.let { Text("CPU 温度：$it °C   功耗：${d.cpu.powerWatts ?: "--"} W", fontSize = 13.sp) }
            d.gpu?.let { Text("GPU：${it.name} (${it.usagePercent}%, ${it.tempCelsius ?: "--"} °C)", fontSize = 13.sp) }
            Text("内存：${d.memory.usedGb} / ${d.memory.totalGb} GB (${d.memory.usagePercent}%)")
            LinearProgressIndicator(progress = { (d.memory.usagePercent / 100.0).toFloat().coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
            Text("网络：↑${d.network.uploadMbps} Mbps  ↓${d.network.downloadMbps} Mbps   更新：${fmt.format(Date(state.updatedAtMs))}", fontSize = 12.sp, color = TextMuted)

            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
              OutlinedButton(onClick = { onSendCommand("media_prev", null) }, modifier = Modifier.weight(0.9f)) {
                Icon(Icons.Outlined.SkipPrevious, contentDescription = "上一曲", modifier = Modifier.size(16.dp))
              }
              OutlinedButton(onClick = { onSendCommand("media_play_pause", null) }, modifier = Modifier.weight(1.2f)) {
                Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(2.dp))
                Text("播/停", fontSize = 11.sp)
              }
              OutlinedButton(onClick = { onSendCommand("media_next", null) }, modifier = Modifier.weight(0.9f)) {
                Icon(Icons.Outlined.SkipNext, contentDescription = "下一曲", modifier = Modifier.size(16.dp))
              }
              OutlinedButton(onClick = { onSendCommand("volume_mute", null) }, modifier = Modifier.weight(1.1f)) {
                Icon(Icons.AutoMirrored.Outlined.VolumeOff, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(2.dp))
                Text("静音", fontSize = 11.sp)
              }
              OutlinedButton(onClick = { onSendCommand("lock_screen", null) }, modifier = Modifier.weight(1.1f)) {
                Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(2.dp))
                Text("锁屏", fontSize = 11.sp)
              }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = null, tint = AccentBlue, modifier = Modifier.size(18.dp))
              Text("音量 ${pcVolume.toInt()}%", fontSize = 12.sp, modifier = Modifier.width(64.dp))
              Slider(
                value = pcVolume,
                onValueChange = { pcVolume = it },
                onValueChangeFinished = { onSendCommand("volume_set", pcVolume.toInt()) },
                valueRange = 0f..100f,
                modifier = Modifier.weight(1f)
              )
            }
          }
          is SourceState.Offline -> {
            Text("连接断开：${state.reason}\n请确认 PC 端已启动代理，USB 调试请确认 adb reverse tcp:19800 已建立。")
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
            Text("正在连接 $pcHost:$pcPort")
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
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("关闭") }
    },
    dismissButton = {
      TextButton(onClick = onEditConfig) { Text("修改设置") }
    }
  )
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

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Proxmox VE 集群运维详情") },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 400.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        when (state) {
          is SourceState.Online -> {
            val nodes = state.data.nodes
            if (nodes.size > 1) {
              Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                nodes.forEachIndexed { idx, n ->
                  FilterChip(
                    selected = selectedNodeIdx == idx,
                    onClick = { selectedNodeIdx = idx },
                    label = { Text("${n.node} (${n.cpuPercent}%)") }
                  )
                }
              }
            }
            if (history.size >= 2) {
              Text("集群平均 CPU 趋势", fontSize = 11.sp, color = TextMuted)
              SparklineChart(values = history, lineColor = AccentBlue, height = 28.dp)
            }
            val n = nodes.getOrNull(selectedNodeIdx.coerceIn(0, (nodes.size - 1).coerceAtLeast(0)))
            if (n != null) {
              Text("节点 ${n.node} · 运行 ${formatUptime(n.uptimeSec)}", fontWeight = FontWeight.SemiBold)
              val cpuColor = if (n.cpuPercent >= config.cpuAlertThresholdPct) AccentRed else AccentBlue
              Text("CPU ${n.cpuPercent}% · Load ${n.load1m}", fontSize = 13.sp, color = cpuColor)
              LinearProgressIndicator(
                progress = { (n.cpuPercent / 100.0).toFloat().coerceIn(0f, 1f) },
                color = cpuColor,
                modifier = Modifier.fillMaxWidth()
              )
              val memPct = if (n.memoryTotalGb > 0) (n.memoryUsedGb / n.memoryTotalGb).toFloat().coerceIn(0f, 1f) else 0f
              Text("内存：${n.memoryUsedGb} / ${n.memoryTotalGb} GB", fontSize = 13.sp)
              LinearProgressIndicator(progress = { memPct }, modifier = Modifier.fillMaxWidth())

              if (n.storages.isNotEmpty()) {
                Text("存储池", color = AccentBlue, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                n.storages.forEach { st ->
                  val pct = if (st.totalGb > 0) (st.usedGb / st.totalGb * 100.0) else 0.0
                  val diskColor = if (pct >= config.diskAlertThresholdPct) AccentAmber else AccentGreen
                  Text("• ${st.storage} (${st.type}): ${st.usedGb}/${st.totalGb} GB (${round(pct)}%)", fontSize = 12.sp, color = diskColor)
                  LinearProgressIndicator(
                    progress = { (pct / 100.0).toFloat().coerceIn(0f, 1f) },
                    color = diskColor,
                    modifier = Modifier.fillMaxWidth()
                  )
                }
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Text("虚拟机与容器 (${n.guests.size})", color = AccentBlue, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                FilterChip(
                  selected = runningOnly,
                  onClick = { runningOnly = !runningOnly },
                  label = { Text(if (runningOnly) "仅运行中" else "显示全部", fontSize = 11.sp) }
                )
              }
              val filtered = if (runningOnly) n.guests.filter { it.status == "running" } else n.guests
              filtered.forEach { g ->
                val isRun = g.status == "running"
                val badge = if (isRun) "运行中" else g.status
                Text(
                  text = "• [${g.type} ${g.vmid}] ${g.name} — $badge · CPU ${g.cpuPercent}% · ${g.memUsedGb}/${g.memMaxGb}G",
                  fontSize = 12.sp,
                  color = if (isRun) TextPrimary else TextMuted
                )
              }
            }
          }
          is SourceState.Offline -> {
            Text("PVE 连接异常：${state.reason}")
            OutlinedButton(onClick = onRetry) { Text("立即重连") }
          }
          else -> Text("尚未配置 PVE 地址或只读 Token。")
        }
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } },
    dismissButton = { TextButton(onClick = onEditConfig) { Text("修改设置") } }
  )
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
  onRetry: () -> Unit,
  onEditConfig: () -> Unit,
  onDismiss: () -> Unit
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("存储 NAS 运维详情") },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 380.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        when (state) {
          is SourceState.Online -> if (!state.data.probeReady) {
            Text("NAS 管理页网络已连通，但探针端口（61208）尚未响应。")
            Text("请在目标节点确认 Glances 或 SNMP 聚合探针已启动（:61208），即可展示完整 CPU、硬盘温度与存储卷空间信息。", color = TextMuted, fontSize = 13.sp)
            OutlinedButton(onClick = onRetry) { Text("重新探测 :61208") }
          } else {
            val d = state.data
            Text("CPU ${d.cpuPercent}%  |  内存 ${d.memPercent}%", fontWeight = FontWeight.SemiBold)
            if (history.size >= 2) {
              SparklineChart(values = history, lineColor = AccentGreen, height = 26.dp)
            }
            Text("实时速率：↓${d.rxMbps} Mbps  ↑${d.txMbps} Mbps", fontSize = 13.sp)
            if (d.sensors.isNotEmpty()) {
              Text("传感器温度", color = AccentBlue, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
              d.sensors.take(16).forEach { s ->
                val tColor = if (s.valueC >= config.tempAlertThresholdC) AccentRed else TextPrimary
                Text("• ${s.label}: ${s.valueC} °C", fontSize = 12.sp, color = tColor)
              }
            }
            if (d.filesystems.isNotEmpty()) {
              Text("存储挂载", color = AccentBlue, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
              d.filesystems.forEach { fs ->
                val dColor = if (fs.percent >= config.diskAlertThresholdPct) AccentAmber else AccentGreen
                Text("${fs.mountPoint}: ${fs.usedTbOrGb}/${fs.totalTbOrGb} (${fs.percent}%)", fontSize = 12.sp, color = dColor)
                LinearProgressIndicator(
                  progress = { (fs.percent / 100.0).toFloat().coerceIn(0f, 1f) },
                  color = dColor,
                  modifier = Modifier.fillMaxWidth()
                )
              }
            }
          }
          is SourceState.Offline -> {
            Text("NAS 探针连接异常：${state.reason}")
            OutlinedButton(onClick = onRetry) { Text("立即重连") }
          }
          else -> Text("尚未配置 NAS 探针地址。")
        }
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } },
    dismissButton = { TextButton(onClick = onEditConfig) { Text("修改设置") } }
  )
}

@Composable
private fun HaosDetailModal(
  state: SourceState<HaosOverview>,
  pinnedIds: Set<String>,
  battery: com.framepad.service.BatteryStatus,
  onToggleEntity: (String) -> Unit,
  onSetLightBrightness: (String, Int) -> Unit,
  onSetClimateTemp: (String, Double) -> Unit,
  onTogglePin: (String) -> Unit,
  onEditConfig: () -> Unit,
  onDismiss: () -> Unit
) {
  var searchQuery by remember { mutableStateOf("") }
  var domainFilter by remember { mutableStateOf("ALL") }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("HAOS / 米家设备控制台") },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 420.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        Text("平板电量：${battery.levelPercent}% (${battery.guardNote})", fontSize = 12.sp, color = TextMuted)
        when (state) {
          is SourceState.Online -> {
            val d = state.data
            Text("总实体：${d.totalEntityCount}（可用设备 ${d.allControllable.size}） |  温湿度：${d.indoorTempC ?: "--"} / ${d.indoorHumidityPct ?: "--"}", fontSize = 12.sp)
            Text("存在传感器：${d.isOccupied?.let { if (it) "有人" else "无人" } ?: "未配置"}  |  充电插座：${d.chargerSwitchState ?: "未配置"}", fontSize = 12.sp, color = TextMuted)
            OutlinedTextField(
              value = searchQuery,
              onValueChange = { searchQuery = it },
              placeholder = { Text("搜索房间或设备名称（如：小屋 / 客厅 / 台灯 / 空调）", fontSize = 12.sp) },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
            val filters = listOf(
              "ALL" to "全部",
              "PINNED" to "已固定",
              "light" to "灯具",
              "switch" to "开关插座",
              "climate" to "空调/风扇"
            )
            Row(
              modifier = Modifier.horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              filters.forEach { (key, label) ->
                FilterChip(
                  selected = domainFilter == key,
                  onClick = { domainFilter = key },
                  label = { Text(label, fontSize = 11.sp) }
                )
              }
            }
            val q = searchQuery.trim()
            val filtered = d.allControllable.filter { ent ->
              val matchDomain = when (domainFilter) {
                "PINNED" -> ent.entityId in pinnedIds
                "climate" -> ent.domain == "climate" || ent.domain == "fan"
                "ALL" -> true
                else -> ent.domain == domainFilter
              }
              val matchText = q.isEmpty() ||
                ent.friendlyName.contains(q, ignoreCase = true) ||
                ent.entityId.contains(q, ignoreCase = true)
              matchDomain && matchText
            }
            filtered.take(60).forEach { ent ->
              Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(ent.friendlyName, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val extra = ent.extraLabel?.let { " · $it" }.orEmpty()
                    Text("${ent.entityId} (${ent.state}$extra)", fontSize = 11.sp, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  }
                  IconButton(onClick = { onTogglePin(ent.entityId) }) {
                    Icon(
                      Icons.Outlined.PushPin,
                      contentDescription = "固定到底部栏",
                      tint = if (ent.entityId in pinnedIds) AccentBlue else TextMuted,
                      modifier = Modifier.size(18.dp)
                    )
                  }
                  TextButton(onClick = { onToggleEntity(ent.entityId) }) {
                    Text(if (ent.isActive) "关闭" else "开启", fontSize = 12.sp)
                  }
                }
                if (ent.domain == "light") {
                  var sliderPct by remember(ent.entityId, ent.brightnessPct, ent.state) {
                    mutableFloatStateOf((ent.brightnessPct ?: if (ent.isActive) 100 else 0).toFloat())
                  }
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().padding(start = 4.dp)
                  ) {
                    Text("亮度 ${sliderPct.toInt()}%", fontSize = 11.sp, color = TextMuted, modifier = Modifier.width(62.dp))
                    Slider(
                      value = sliderPct,
                      onValueChange = { sliderPct = it },
                      onValueChangeFinished = { onSetLightBrightness(ent.entityId, sliderPct.toInt()) },
                      valueRange = 0f..100f,
                      modifier = Modifier.weight(1f)
                    )
                  }
                } else if (ent.domain == "climate") {
                  val curTemp = ent.targetTempC ?: 24.0
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().padding(start = 4.dp, bottom = 4.dp)
                  ) {
                    Text("目标温度：", fontSize = 11.sp, color = TextMuted)
                    OutlinedButton(onClick = { onSetClimateTemp(ent.entityId, curTemp - 1.0) }) {
                      Icon(Icons.Outlined.Remove, contentDescription = "降温", modifier = Modifier.size(14.dp))
                    }
                    Text("${String.format(Locale.US, "%.1f", curTemp)}°C", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AccentBlue)
                    OutlinedButton(onClick = { onSetClimateTemp(ent.entityId, curTemp + 1.0) }) {
                      Icon(Icons.Outlined.Add, contentDescription = "升温", modifier = Modifier.size(14.dp))
                    }
                  }
                }
              }
            }
          }
          is SourceState.Offline -> Text("HAOS 连接异常：${state.reason}")
          else -> Text("请配置 HAOS 地址与 Long-Lived Access Token。")
        }
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } },
    dismissButton = { TextButton(onClick = onEditConfig) { Text("修改设置") } }
  )
}

@Composable
private fun PhotoDetailModal(
  state: DashboardUiState,
  onRescan: () -> Unit,
  onToggleFavorite: () -> Unit,
  onSetFilter: (String) -> Unit,
  onHideCurrent: () -> Unit,
  onClearHidden: () -> Unit,
  onEditConfig: () -> Unit,
  onDismiss: () -> Unit
) {
  val cur = state.currentPhoto
  val isCurrentFav = cur != null && cur.url in state.favoritePhotoUrls
  var filterDraft by remember(state.config.photoFilterText) { mutableStateOf(state.config.photoFilterText) }
  val hiddenCount = remember(state.config.photoHiddenUrlsJson) {
    val raw = state.config.photoHiddenUrlsJson
    if (raw.length <= 2) 0 else raw.count { it == ',' } + 1
  }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("相框信息、收藏与过滤") },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 380.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        Text("照片源：${state.photoLibrary.sourceLabel}（${state.photoLibrary.statusMessage}）")
        Text("轮播间隔：${state.config.photoIntervalSec} 秒  |  状态：${if (state.photoPaused) "已暂停" else "自动轮播"}")
        Text("已收藏媒体：${state.favoritePhotoUrls.size} 项", fontSize = 12.sp, color = AccentAmber)
        if (hiddenCount > 0) {
          Text("已本地屏蔽：$hiddenCount 项（不再随机出现）", fontSize = 12.sp, color = AccentRed)
        }
        if (cur != null) {
          Text("当前文件：${if (isCurrentFav) "★ " else ""}${cur.title}", fontWeight = FontWeight.SemiBold)
          Text("分组/日期：${cur.subtitle}", fontSize = 13.sp, color = TextMuted)
          Text("地址：${cur.url}", fontSize = 11.sp, color = TextMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          FilterChip(
            selected = state.config.photoFilterText.isBlank(),
            onClick = { onSetFilter("") },
            label = { Text("全部媒体", fontSize = 11.sp) }
          )
          FilterChip(
            selected = state.config.photoFilterText == "★" || state.config.photoFilterText == "收藏",
            onClick = { onSetFilter("★") },
            label = { Text("★ 只看收藏 (${state.favoritePhotoUrls.size})", fontSize = 11.sp) }
          )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          OutlinedTextField(
            value = filterDraft,
            onValueChange = { filterDraft = it },
            label = { Text("关键词/目录过滤") },
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
          TextButton(onClick = { onSetFilter(filterDraft) }) { Text("过滤") }
        }
      }
    },
    confirmButton = {
      Row {
        if (cur != null) {
          TextButton(onClick = onToggleFavorite) {
            Text(if (isCurrentFav) "取消收藏" else "★ 收藏", color = AccentAmber)
          }
          TextButton(onClick = { onHideCurrent(); onDismiss() }) { Text("屏蔽此图", color = AccentRed) }
        }
        if (hiddenCount > 0) {
          TextButton(onClick = { onClearHidden(); onDismiss() }) { Text("清空屏蔽") }
        }
        TextButton(onClick = { onRescan(); onDismiss() }) { Text("重扫") }
        TextButton(onClick = onDismiss) { Text("关闭") }
      }
    },
    dismissButton = {
      TextButton(onClick = onEditConfig) { Text("配置照片源") }
    }
  )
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
  onEditPowerSettings: () -> Unit,
  onDismiss: () -> Unit
) {
  val isAuto = state.manualBrightnessOverride == null
  var sliderVal by remember(state.effectiveBrightness) {
    mutableFloatStateOf(state.effectiveBrightness.takeIf { it > 0f } ?: 0.6f)
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Outlined.Brightness6, contentDescription = null, tint = AccentAmber)
        Text("屏幕亮度与电源状态")
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("当前调度策略：${state.brightnessDecision.periodLabel}（常亮：${if (state.brightnessDecision.keepScreenAwake) "开启" else "夜间休眠"}）")
        Text("电池保护：${state.battery.levelPercent}% · ${state.battery.guardNote}", fontSize = 13.sp, color = TextMuted)
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Text("跟随分时段自动调度")
          Switch(
            checked = isAuto,
            onCheckedChange = { checked ->
              onSetManualBrightness(if (checked) null else sliderVal)
            }
          )
        }
        Text("手动临时亮度：${(sliderVal * 100).toInt()}%", fontSize = 13.sp)
        Slider(
          value = sliderVal,
          onValueChange = {
            sliderVal = it.coerceIn(0.05f, 1.0f)
            onSetManualBrightness(sliderVal)
          },
          valueRange = 0.05f..1.0f
        )
        OutlinedButton(onClick = onEnterNightClock, modifier = Modifier.fillMaxWidth()) {
          Icon(Icons.Outlined.Bedtime, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text("立即进入夜间极简纯时钟待机")
        }
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text("完成") } },
    dismissButton = { TextButton(onClick = onEditPowerSettings) { Text("电源设置") } }
  )
}

@Composable
private fun WebConfigModal(
  serverUrl: String?,
  onStop: () -> Unit,
  onDismiss: () -> Unit
) {
  val qrTarget = serverUrl ?: "http://127.0.0.1:18080"
  val qrBitmap = remember(qrTarget) { QrCodeHelper.generateQrBitmap(qrTarget, 320) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("电脑 / 手机扫码远程配参") },
    text = {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        if (qrBitmap != null) {
          Surface(shape = RoundedCornerShape(12.dp), color = Color.White) {
            Image(
              bitmap = qrBitmap,
              contentDescription = "网页配参二维码",
              modifier = Modifier.padding(8.dp).size(150.dp)
            )
          }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("无需在平板软键盘输入长 Token：", fontSize = 13.sp)
          Text("• 手机/电脑同局域网扫码或访问：\n$qrTarget", fontWeight = FontWeight.SemiBold, color = AccentBlue, fontSize = 12.sp)
          Text("• USB 连线电脑（adb forward）：\nhttp://127.0.0.1:18080", fontWeight = FontWeight.SemiBold, color = AccentGreen, fontSize = 12.sp)
          Text("保存后平板将自动重载全部数据源。", fontSize = 11.sp, color = TextMuted)
        }
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text("后台保持运行") } },
    dismissButton = { TextButton(onClick = onStop) { Text("停止服务") } }
  )
}
