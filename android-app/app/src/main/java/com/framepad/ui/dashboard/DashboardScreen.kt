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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material.icons.outlined.Grain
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
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.WbTwilight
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.Coil
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Scale
import com.framepad.data.calendar.AgendaEvent
import com.framepad.data.calendar.CalendarSummary
import com.framepad.data.calendar.EventRepeatRule
import com.framepad.data.haos.FloorplanParser
import com.framepad.data.haos.HaosEnergySummary
import com.framepad.data.haos.HaosOverview
import com.framepad.data.haos.HaosTempHistoryData
import com.framepad.data.haos.HaosWeatherDetail
import com.framepad.data.haos.HaosWeatherForecastItem
import com.framepad.data.haos.TempPoint
import com.framepad.data.omv.OmvOverview
import com.framepad.data.pc.PcMetrics
import com.framepad.data.pc.SourceState
import com.framepad.data.photo.MediaType
import com.framepad.data.photo.PhotoScaleMode
import com.framepad.data.photo.PhotoSourceClient
import com.framepad.data.pve.PveOverview
import com.framepad.data.settings.DashboardLayoutMode
import com.framepad.data.settings.FloatingAnchor
import com.framepad.data.settings.LayoutConfigHelper
import com.framepad.data.settings.ServerDeviceProfile
import com.framepad.data.settings.StackedFramePosition
import com.framepad.ui.components.BreathingStatusPill
import com.framepad.ui.components.QrCodeHelper
import com.framepad.ui.components.SparklineChart
import com.framepad.ui.components.TactileCard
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
  onPressHaosButton: (String, String) -> Unit,
  onBroadcastXiaoAi: (List<String>, String) -> Unit,
  onTurnOffHaosEntities: (List<String>, String) -> Unit,
  onRefreshWeatherForecasts: () -> Unit,
  onLoadTempHistory: (Int) -> Unit,
  onLoadCities: () -> Unit,
  onToggleAutoCollage: () -> Unit,
  onTogglePlayMotion: () -> Unit,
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
    onSetHaosNumberValue,
    onPressHaosButton,
    onAddCustomEvent,
    onEditCustomEvent,
    onDeleteCustomEvent,
    onAdvanceWidgetRotation
  ) {
    WidgetCallbacks(
      onOpenDetail = { detailTarget = it },
      onOpenSettings = { if (!state.config.guestLockEnabled) showSettingsTab = it },
      onSendPcCommand = onSendPcCommand,
      onSendWol = onSendWol,
      onToggleHaosEntity = onToggleHaosEntity,
      onSetHaosNumberValue = onSetHaosNumberValue,
      onPressHaosButton = onPressHaosButton,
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
              onStepPhoto = onStepPhoto,
              onClearPhotoFilter = { onSetPhotoFilter("") },
              onPhotoLoadSuccess = onPhotoLoadSuccess,
              onPhotoLoadError = onPhotoLoadError,
              onTogglePause = onTogglePhotoPause,
              onToggleVideoMute = onToggleVideoMute,
              onToggleFavorite = onToggleFavoritePhoto,
              onShowPhotoInfo = { detailTarget = DashboardDetailTarget.PHOTO },
              onOpenPhotoSettings = { if (!state.config.guestLockEnabled) showSettingsTab = 2 }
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
                onToggleHudHidden = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onToggleFloatingHudHidden()
                },
                onOpenLayoutSettings = {
                  floatingDockVisible = false
                  showSettingsTab = 4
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
                onStepPhoto = onStepPhoto,
                onClearPhotoFilter = { onSetPhotoFilter("") },
                onPhotoLoadSuccess = onPhotoLoadSuccess,
                onPhotoLoadError = onPhotoLoadError,
                onTogglePause = onTogglePhotoPause,
                onToggleVideoMute = onToggleVideoMute,
                onToggleFavorite = onToggleFavoritePhoto,
                onShowPhotoInfo = { detailTarget = DashboardDetailTarget.PHOTO },
                onOpenPhotoSettings = { if (!state.config.guestLockEnabled) showSettingsTab = 2 }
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
                onPhotoLoadSuccess = onPhotoLoadSuccess,
                onPhotoLoadError = onPhotoLoadError,
                onTogglePause = onTogglePhotoPause,
                onToggleVideoMute = onToggleVideoMute,
                onToggleFavorite = onToggleFavoritePhoto,
                onShowPhotoInfo = { detailTarget = DashboardDetailTarget.PHOTO },
                onOpenPhotoSettings = { if (!state.config.guestLockEnabled) showSettingsTab = 2 }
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
      DashboardDetailTarget.ENERGY -> EnergyDetailModal(
        energy = (state.haosState as? SourceState.Online)?.data?.energySummary,
        onEditConfig = {
          detailTarget = null
          if (!state.config.guestLockEnabled) showSettingsTab = 3
        },
        onDismiss = { detailTarget = null }
      )
      DashboardDetailTarget.PHOTO -> PhotoDetailModal(
        state = state,
        guestLocked = state.config.guestLockEnabled,
        onRescan = onRescanPhotos,
        onToggleFavorite = onToggleFavoritePhoto,
        onSetFilter = onSetPhotoFilter,
        onLoadCities = onLoadCities,
        onToggleAutoCollage = onToggleAutoCollage,
        onTogglePlayMotion = onTogglePlayMotion,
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
        Dialog(onDismissRequest = onDismissDoorbellCamera) {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF0B1120),
            border = BorderStroke(1.2.dp, AccentAmber),
            modifier = Modifier.fillMaxWidth(0.95f)
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
  onDoubleTap: () -> Unit,
  onFloatingCanvasTap: (() -> Unit)? = null,
  onNextPhoto: () -> Unit,
  onPrevPhoto: () -> Unit,
  onStepPhoto: (Int) -> Unit = { delta -> if (delta >= 0) onNextPhoto() else onPrevPhoto() },
  onClearPhotoFilter: () -> Unit = {},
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

  val current = state.currentPhoto
  val isCurrentFav = current != null && current.url in state.favoritePhotoUrls
  val knownPortraitMap = remember { mutableStateMapOf<String, Boolean>() }
  val items = state.photoLibrary.items
  val nextItem = if (items.size > 1) items[(state.photoIndex + 1) % items.size] else null
  val isDualCollage = state.config.photoAutoCollage &&
    current != null && current.mediaType == MediaType.IMAGE &&
    nextItem != null && nextItem.mediaType == MediaType.IMAGE &&
    knownPortraitMap[current.url] == true &&
    knownPortraitMap[nextItem.url] == true
  val navStep = if (isDualCollage && items.size > 2) 2 else 1
  val latestNavStep by rememberUpdatedState(navStep)
  val latestOnStepPhoto by rememberUpdatedState(onStepPhoto)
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
  val ambientScale by infinite.animateFloat(
    initialValue = 1.0f,
    targetValue = if (state.photoPaused || latestPlayMotionActive) 1.0f else 1.035f,
    animationSpec = infiniteRepeatable(animation = tween(14000, easing = LinearEasing), repeatMode = RepeatMode.Reverse),
    label = "ambient_zoom"
  )

  LaunchedEffect(showControls, state.photoIndex, state.photoPaused, state.config.photoVideoMuted, isCurrentFav) {
    if (showControls) {
      delay(5500L)
      showControls = false
    }
  }

  Surface(
    modifier = modifier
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
    color = Color(0xFF0F172A),
    border = if (isFloatingCanvas) null else BorderStroke(1.dp, if (showControls) AccentBlue.copy(alpha = 0.55f) else CardBorder)
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      var videoProgress by remember(current?.url) { mutableStateOf(0L to 0L) }
      val preloadCtx = LocalContext.current
      LaunchedEffect(state.photoIndex, state.photoLibrary.items, state.config.photoScaleMode) {
        if (items.size > 1) {
          val loader = Coil.imageLoader(preloadCtx)
          val targetScale = if (state.config.photoScaleMode == PhotoScaleMode.CROP) Scale.FILL else Scale.FIT
          listOf(1, 2, 3, items.size - 1).distinct().forEach { offset ->
            val preloadItem = items[(state.photoIndex + offset) % items.size]
            if (preloadItem.mediaType == MediaType.IMAGE) {
              val req = ImageRequest.Builder(preloadCtx)
                .data(preloadItem.url)
                .diskCacheKey(preloadItem.url)
                .apply { preloadItem.headers.forEach { (k, v) -> addHeader(k, v) } }
                .size(1920, 1200)
                .scale(targetScale)
                .listener(onSuccess = { _, result ->
                  val dw = result.drawable.intrinsicWidth
                  val dh = result.drawable.intrinsicHeight
                  if (dw > 0 && dh > 0) knownPortraitMap[preloadItem.url] = dh > dw
                })
                .build()
              loader.enqueue(req)
            }
          }
        }
      }
      if (current != null) {
        AnimatedContent(
          targetState = current,
          contentKey = { it.url },
          transitionSpec = { fadeIn(tween(450)) togetherWith fadeOut(tween(350)) },
          label = "photo_crossfade"
        ) { photo ->
          Box(
            modifier = Modifier
              .fillMaxSize()
              .graphicsLayer {
                translationX = animatedDragX
                scaleX = if (photo.mediaType == MediaType.VIDEO || isDualCollage) 1f else ambientScale
                scaleY = if (photo.mediaType == MediaType.VIDEO || isDualCollage) 1f else ambientScale
              }
          ) {
            if (photo.mediaType == MediaType.VIDEO) {
              VideoMediaPlayer(
                url = photo.url,
                headers = photo.headers,
                scaleMode = state.config.photoScaleMode,
                paused = state.photoPaused,
                muted = state.config.photoVideoMuted,
                loop = items.size <= 1,
                onPrepared = { onPhotoLoadSuccess() },
                onProgress = { pos, dur -> videoProgress = pos to dur },
                onCompleted = { onNextPhoto() },
                onError = { onPhotoLoadError() },
                modifier = Modifier.fillMaxSize()
              )
            } else if (isDualCollage) {
              val ctx = LocalContext.current
              Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                listOfNotNull(photo, nextItem).forEach { panelPhoto ->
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
                      onSuccess = { res ->
                        val dw = res.result.drawable.intrinsicWidth
                        val dh = res.result.drawable.intrinsicHeight
                        if (dw > 0 && dh > 0) {
                          if (knownPortraitMap.size > 400) knownPortraitMap.clear()
                          knownPortraitMap[panelPhoto.url] = dh > dw
                        }
                        if (panelPhoto.url == photo.url) onPhotoLoadSuccess()
                      },
                      onError = { if (panelPhoto.url == photo.url) onPhotoLoadError() },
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
                onSuccess = { res ->
                  imageLoading = false
                  val dw = res.result.drawable.intrinsicWidth
                  val dh = res.result.drawable.intrinsicHeight
                  if (dw > 0 && dh > 0) {
                    if (knownPortraitMap.size > 400) knownPortraitMap.clear()
                    knownPortraitMap[photo.url] = dh > dw
                  }
                  onPhotoLoadSuccess()
                },
                onError = {
                  imageLoading = false
                  onPhotoLoadError()
                },
                modifier = Modifier.fillMaxSize()
              )
              if (playMotionNow && photo.motionUrl.isNotBlank()) {
                VideoMediaPlayer(
                  url = photo.motionUrl,
                  headers = photo.headers,
                  scaleMode = state.config.photoScaleMode,
                  paused = state.photoPaused,
                  muted = true,
                  isMotionOverlay = true,
                  onPrepared = {},
                  onProgress = { _, _ -> },
                  onCompleted = { playMotionNow = false },
                  onError = { playMotionNow = false },
                  modifier = Modifier.fillMaxSize()
                )
              }
              if (photo.motionUrl.isNotBlank()) {
                Surface(
                  shape = RoundedCornerShape(999.dp),
                  color = Color(0x990B1120),
                  border = BorderStroke(0.7.dp, if (playMotionNow) AccentAmber else AccentBlue.copy(alpha = 0.6f)),
                  modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(14.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable {
                      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                      playMotionNow = !playMotionNow
                    }
                ) {
                  Text(
                    text = if (playMotionNow) "LIVE 播放中" else "LIVE 实况",
                    color = if (playMotionNow) AccentAmber else AccentBlue,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                  )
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
              onStepPhoto(-navStep)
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
              onStepPhoto(navStep)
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

      val hasActiveFilterPill = state.config.photoFilterText.isNotBlank() && (!isFloatingCanvas || !state.floatingHudHidden) && !showControls
      val hasVideoBadge = !isFloatingCanvas && current?.mediaType == MediaType.VIDEO && !showControls
      val hasPausedBadge = state.photoPaused && !showControls
      if (hasActiveFilterPill || hasVideoBadge || hasPausedBadge) {
        Row(
          modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(14.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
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
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = Color(0xAA0F172A)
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
                          border = BorderStroke(0.6.dp, AccentGreen.copy(alpha = 0.55f))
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
                          border = BorderStroke(0.6.dp, AccentBlue.copy(alpha = 0.55f))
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
                          border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.16f))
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
  loop: Boolean = false,
  isMotionOverlay: Boolean = false,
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

  var buffering by remember(url) { mutableStateOf(true) }
  var playerRef by remember(url) { mutableStateOf<MediaPlayer?>(null) }
  var surfaceRef by remember(url) { mutableStateOf<Surface?>(null) }
  var textureRef by remember(url) { mutableStateOf<TextureView?>(null) }
  var videoSize by remember(url) { mutableStateOf(0 to 0) }
  var isPrepared by remember(url) { mutableStateOf(false) }
  var ambientBitmap by remember(url) { mutableStateOf<ImageBitmap?>(null) }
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

  LaunchedEffect(url, buffering) {
    if (buffering) {
      delay(15_000L)
      if (buffering && !isPrepared) {
        buffering = false
        latestOnError()
      }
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
      val surf = surfaceRef
      surfaceRef = null
      runCatching { mp?.setSurface(null) }
      runCatching { mp?.stop() }
      runCatching { mp?.release() }
      runCatching { surf?.release() }
    }
  }

  Box(
    modifier = if (isMotionOverlay) modifier else modifier.background(
      Brush.linearGradient(listOf(Color(0xFF0A1426), Color(0xFF0F1B33), Color(0xFF080D1A)))
    ),
    contentAlignment = Alignment.Center
  ) {
    if (!isMotionOverlay) {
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
          isOpaque = !isMotionOverlay
          textureRef = this
          surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(surfaceTexture: SurfaceTexture, width: Int, height: Int) {
              val surf = Surface(surfaceTexture)
              val mp = MediaPlayer()
              surfaceRef = surf
              playerRef = mp
              try {
                mp.setSurface(surf)
                mp.setDataSource(ctx, Uri.parse(url), headers)
                mp.setOnVideoSizeChangedListener { _, vw, vh ->
                  if (playerRef === mp) {
                    videoSize = vw to vh
                    updateTransform(this@apply, vw, vh, latestScale)
                  }
                }
                mp.setOnPreparedListener { readyMp ->
                  if (playerRef !== readyMp) {
                    runCatching { readyMp.release() }
                    return@setOnPreparedListener
                  }
                  isPrepared = true
                  buffering = false
                  val v = if (latestMuted) 0f else 1f
                  readyMp.setVolume(v, v)
                  readyMp.isLooping = latestLoop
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
                if (playerRef === mp) playerRef = null
                if (surfaceRef === surf) surfaceRef = null
                runCatching { mp.release() }
                runCatching { surf.release() }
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
              val surf = surfaceRef
              surfaceRef = null
              runCatching { mp?.setSurface(null) }
              runCatching { mp?.stop() }
              runCatching { mp?.release() }
              runCatching { surf?.release() }
              return true
            }

            override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {
              if (isMotionOverlay || !isPrepared || latestPaused || !isAvailable || width <= 0 || height <= 0) return
              val now = System.currentTimeMillis()
              if (lastSampleMs[0] == 0L || now - lastSampleMs[0] >= 800L) {
                lastSampleMs[0] = now
                val fresh = runCatching { getBitmap(72, 45) }.getOrNull()
                if (fresh != null) {
                  ambientBitmap = fresh.asImageBitmap()
                }
              }
            }
          }
        }
      },
      modifier = videoModifier
    )

    if (buffering && !isMotionOverlay) {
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
  onToggleFavFilter: () -> Unit,
  onNextPhoto: () -> Unit,
  onShowPhotoInfo: () -> Unit,
  onToggleHudHidden: () -> Unit,
  onOpenLayoutSettings: () -> Unit,
  onStartCleanLock: () -> Unit,
  onOpenSettings: () -> Unit,
  onSwitchToStacked: () -> Unit
) {
  val isCurrentFav = state.currentPhoto?.url in state.favoritePhotoUrls
  val isFavFilter = state.config.photoFilterText == "★" || state.config.photoFilterText == "收藏"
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
        OverlayActionChip(Icons.Outlined.Info, "详情", AccentBlue, onShowPhotoInfo)
        OverlayActionChip(Icons.Outlined.CleaningServices, "擦屏锁", TextPrimary, onStartCleanLock)
        if (!state.config.guestLockEnabled) {
          OverlayActionChip(Icons.Outlined.Layers, "布局", AccentPurple, onOpenLayoutSettings)
          OverlayActionChip(Icons.Outlined.Settings, "设置", TextMuted, onOpenSettings)
        }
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
          TextButton(onClick = {
            val today = LocalDate.now()
            selectedDate = today
            currentMonth = YearMonth.from(today)
            newDate = today.toString()
          }) {
            Text("今天", fontSize = 12.sp)
          }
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

        Surface(
          shape = RoundedCornerShape(10.dp),
          color = Color(0xFF162036),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text("桌面快捷计时器（在时钟卡显示）", color = AccentAmber, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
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
              modifier = Modifier.horizontalScroll(rememberScrollState()),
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
            val validCpuTemp = d.cpu.tempCelsius?.takeIf { it > 0.0 }
            val validGpuTemp = d.gpu?.tempCelsius?.takeIf { it > 0.0 }
            if (validCpuTemp != null || d.cpu.powerWatts != null) {
              Text("CPU 温度：${validCpuTemp?.let { "$it °C" } ?: "--"}   功耗：${d.cpu.powerWatts ?: "--"} W", fontSize = 13.sp)
            }
            d.gpu?.let { Text("GPU：${it.name} (${it.usagePercent}%, ${validGpuTemp?.let { t -> "$t °C" } ?: "--"})", fontSize = 13.sp) }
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
  var camRefreshTick by remember { mutableIntStateOf(0) }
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
            Text("总实体：${d.totalEntityCount}（可用设备 ${d.allControllable.size}） |  室内：${d.indoorTempC ?: "--"} / ${d.indoorHumidityPct ?: "--"}${d.outdoorTempC?.let { " | 室外：$it" }.orEmpty()}", fontSize = 12.sp)
            Text("存在传感器：${d.isOccupied?.let { if (it) "有人" else "无人" } ?: "未配置"}  |  充电插座：${d.chargerSwitchState ?: "未配置"}", fontSize = 12.sp, color = TextMuted)
            if (d.securityAlerts.isNotEmpty()) {
              Surface(shape = RoundedCornerShape(8.dp), color = AccentAmber.copy(alpha = 0.16f), modifier = Modifier.fillMaxWidth()) {
                Text(
                  text = "⚠ 门窗/安防触发：${d.securityAlerts.joinToString(" · ")}",
                  color = AccentAmber,
                  fontSize = 11.sp,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                )
              }
            }
            d.appliances?.items?.takeIf { it.isNotEmpty() }?.let { apList ->
              Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFF131D33), border = BorderStroke(0.6.dp, CardBorder), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                  Text("全屋家电与 UPS 实况", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = AccentBlue)
                  apList.forEach { ap ->
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically
                    ) {
                      Column(modifier = Modifier.weight(1f)) {
                        Text(ap.title, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
                        if (ap.detailText.isNotBlank()) {
                          Text(ap.detailText, fontSize = 10.sp, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                      }
                      Text(
                        text = ap.statusText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (ap.isActive) AccentAmber else AccentGreen
                      )
                    }
                  }
                }
              }
            }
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
            if (d.areas.isNotEmpty()) {
              Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                FilterChip(
                  selected = selectedArea == null,
                  onClick = { selectedArea = null },
                  label = { Text("全部房间", fontSize = 11.sp) }
                )
                d.areas.forEach { area ->
                  FilterChip(
                    selected = selectedArea == area,
                    onClick = { selectedArea = if (selectedArea == area) null else area },
                    label = { Text(area, fontSize = 11.sp) }
                  )
                }
              }
            }
            Row(
              modifier = Modifier.horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              val areaTarget = selectedArea
              val activeLightAndSwitchIds = d.allControllable
                .filter { ent ->
                  (areaTarget == null || ent.areaName == areaTarget) &&
                    ent.domain in setOf("light", "switch") &&
                    ent.isActive
                }
                .map { it.entityId }
              OutlinedButton(
                enabled = activeLightAndSwitchIds.isNotEmpty(),
                onClick = {
                  onTurnOffEntities(
                    activeLightAndSwitchIds,
                    areaTarget?.let { "$it 已开灯/开关" } ?: "全屋已开灯/开关"
                  )
                }
              ) {
                Icon(Icons.Outlined.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                  text = if (areaTarget != null) "关闭$areaTarget (${activeLightAndSwitchIds.size})" else "全屋一键关灯 (${activeLightAndSwitchIds.size})",
                  fontSize = 11.sp
                )
              }
              if (hasFloorplan) {
                FilterChip(
                  selected = false,
                  onClick = onOpenFloorplan,
                  leadingIcon = { Icon(Icons.Outlined.Lightbulb, contentDescription = null, tint = AccentAmber, modifier = Modifier.size(14.dp)) },
                  label = { Text("3D灯光户型图", fontSize = 11.sp) }
                )
              }
              if (d.energySummary != null) {
                FilterChip(
                  selected = false,
                  onClick = onOpenEnergy,
                  leadingIcon = { Icon(Icons.Outlined.Bolt, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(14.dp)) },
                  label = { Text("用电 ${d.energySummary.totalPowerWatts.toInt()}W", fontSize = 11.sp) }
                )
              }
              if (d.speakers.isNotEmpty()) {
                FilterChip(
                  selected = showBroadcast,
                  onClick = { showBroadcast = !showBroadcast },
                  leadingIcon = { Icon(Icons.Outlined.Campaign, contentDescription = null, modifier = Modifier.size(14.dp)) },
                  label = { Text("小爱广播 (${d.speakers.size})", fontSize = 11.sp) }
                )
              }
              if (d.cameras.isNotEmpty()) {
                FilterChip(
                  selected = showCameras,
                  onClick = { showCameras = !showCameras },
                  leadingIcon = { Icon(Icons.Outlined.Videocam, contentDescription = null, modifier = Modifier.size(14.dp)) },
                  label = { Text("监控快照 (${d.cameras.size})", fontSize = 11.sp) }
                )
              }
            }
            if (showBroadcast && d.speakers.isNotEmpty()) {
              Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFF17223B), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Text("发送文本到所有小爱音箱（或点单个音箱播报）", fontSize = 11.sp, color = AccentBlue, fontWeight = FontWeight.SemiBold)
                  Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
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
                    Button(onClick = {
                      onBroadcastXiaoAi(d.speakers.map { it.entityId }, broadcastText)
                      broadcastText = ""
                    }) {
                      Text("全屋", fontSize = 11.sp)
                    }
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
              Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFF17223B), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Text("实时监控快照", fontSize = 12.sp, color = AccentBlue, fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = { camRefreshTick++ }) { Text("刷新画面", fontSize = 11.sp) }
                  }
                  d.cameras.take(4).forEach { cam ->
                    Text("${cam.friendlyName} (${cam.state})", fontSize = 11.sp, color = TextPrimary)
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
                        .height(140.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF0B1120))
                    )
                  }
                }
              }
            }
            val q = searchQuery.trim()
            val filtered = d.allControllable.filter { ent ->
              val matchArea = selectedArea == null || ent.areaName == selectedArea
              val matchDomain = when (domainFilter) {
                "PINNED" -> ent.entityId in pinnedIds
                "climate" -> ent.domain == "climate" || ent.domain == "fan"
                "ALL" -> true
                else -> ent.domain == domainFilter
              }
              val matchText = q.isEmpty() ||
                ent.friendlyName.contains(q, ignoreCase = true) ||
                ent.entityId.contains(q, ignoreCase = true) ||
                (ent.areaName?.contains(q, ignoreCase = true) == true)
              matchArea && matchDomain && matchText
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
                  val curTarget = ent.targetTempC ?: 24.0
                  Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                      modifier = Modifier.fillMaxWidth()
                    ) {
                      val roomTxt = ent.currentTempC?.let { "室温 ${String.format(Locale.US, "%.1f", it)}°C → " }.orEmpty()
                      Text("${roomTxt}目标：", fontSize = 11.sp, color = TextMuted)
                      OutlinedButton(onClick = { onSetClimateTemp(ent.entityId, curTarget - 1.0) }) {
                        Icon(Icons.Outlined.Remove, contentDescription = "降温", modifier = Modifier.size(14.dp))
                      }
                      Text("${String.format(Locale.US, "%.1f", curTarget)}°C", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AccentBlue)
                      OutlinedButton(onClick = { onSetClimateTemp(ent.entityId, curTarget + 1.0) }) {
                        Icon(Icons.Outlined.Add, contentDescription = "升温", modifier = Modifier.size(14.dp))
                      }
                    }
                    if (ent.hvacModes.isNotEmpty()) {
                      Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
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
                            onClick = { onSetClimateMode(ent.entityId, m) },
                            label = { Text(lbl, fontSize = 11.sp) }
                          )
                        }
                      }
                    }
                  }
                } else if (ent.domain == "fan" && ent.fanPercentage != null) {
                  var fanPct by remember(ent.entityId, ent.fanPercentage, ent.state) {
                    mutableFloatStateOf((if (ent.isActive) ent.fanPercentage else 0).toFloat())
                  }
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().padding(start = 4.dp)
                  ) {
                    Text("风速 ${fanPct.toInt()}%", fontSize = 11.sp, color = TextMuted, modifier = Modifier.width(62.dp))
                    Slider(
                      value = fanPct,
                      onValueChange = { fanPct = it },
                      onValueChangeFinished = { onSetFanPercentage(ent.entityId, fanPct.toInt()) },
                      valueRange = 0f..100f,
                      modifier = Modifier.weight(1f)
                    )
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
private fun FloorplanLightsModal(
  floorplanYaml: String,
  haosState: SourceState<HaosOverview>,
  onToggleEntity: (String) -> Unit,
  onTurnOffEntities: (List<String>, String) -> Unit,
  onEditConfig: () -> Unit,
  onDismiss: () -> Unit
) {
  val parsed = remember(floorplanYaml) { FloorplanParser.parse(floorplanYaml) }
  val haosData = (haosState as? SourceState.Online)?.data
  val entityStates = haosData?.entityStates.orEmpty()
  var showLabels by remember { mutableStateOf(true) }
  var mode3d by remember { mutableStateOf(true) }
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
    Surface(
      shape = RoundedCornerShape(22.dp),
      color = Color(0xFF070B15),
      border = BorderStroke(1.dp, AccentBlue.copy(alpha = 0.28f)),
      modifier = Modifier
        .fillMaxWidth(0.94f)
        .fillMaxHeight(0.92f)
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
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
              FilterChip(
                selected = mode3d,
                onClick = { mode3d = !mode3d },
                label = { Text(if (mode3d) "真 3D 立体" else "2D 俯视", fontSize = 11.sp) }
              )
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
                onToggleEntity = onToggleEntity,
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
                            y = (cy - iconPx / 2f - (if (labelAbove && showLabels) 18 else 0)).roundToInt()
                          )
                        }
                        .clickable { onToggleEntity(resolvedId) }
                    ) {
                      if (showLabels && labelAbove) {
                        FloorplanGlassLabel(name = el.name, isOn = isOn)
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
                        FloorplanGlassLabel(name = el.name, isOn = isOn)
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
  onEditConfig: () -> Unit,
  onDismiss: () -> Unit
) {
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = Color(0xFF0B1120),
      border = BorderStroke(1.dp, CardBorder),
      modifier = Modifier
        .fillMaxWidth(0.84f)
        .heightIn(max = 680.dp)
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        if (energy == null) {
          Text("全屋用电与实时功率", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
          Text("当前 HAOS 未检测到国家电网或智能插座功率实体。", color = TextMuted, fontSize = 13.sp)
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onEditConfig) { Text("检查 HAOS 设置") }
            TextButton(onClick = onDismiss) { Text("关闭") }
          }
        } else {
          // Header
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Outlined.Bolt, contentDescription = null, tint = AccentAmber, modifier = Modifier.size(24.dp))
              Text("全屋用电统计与实时功率", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
              energy.currentTier?.let { tier ->
                BreathingStatusPill(tier, AccentBlue, pulse = false)
              }
            }
            TextButton(onClick = onDismiss) { Text("关闭") }
          }

          // Top Hero Cards: Live Power | Last Day | Month | Year
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EnergyStatTile(
              label = "全屋实时总功率",
              value = "${energy.totalPowerWatts} W",
              sub = "${energy.powerDevices.count { it.powerWatts > 0.0 }} 路带载运行",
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

          // State Grid Peak/Valley & Tier Details
          if (energy.peakCostCny != null || energy.valleyCostCny != null || energy.tier1RemainKwh != null) {
            Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFF131C31), modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("国家电网峰谷与阶梯详情", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AccentBlue)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    val peakP = energy.peakPrice?.let { " (${it}元/度)" }.orEmpty()
                    val valleyP = energy.valleyPrice?.let { " (${it}元/度)" }.orEmpty()
                    Text("峰电预计费用：${energy.peakCostCny?.let { "¥$it" } ?: "--"}$peakP", fontSize = 12.sp, color = TextPrimary)
                    Text("谷电预计费用：${energy.valleyCostCny?.let { "¥$it" } ?: "--"}$valleyP", fontSize = 12.sp, color = AccentGreen)
                  }
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("一档阶梯余量：${energy.tier1RemainKwh ?: "--"}", fontSize = 12.sp, color = TextPrimary)
                    Text("二档阶梯余量：${energy.tier2RemainKwh ?: "--"}", fontSize = 12.sp, color = TextMuted)
                  }
                }
                energy.monthEstimateCny?.let { est ->
                  Text("本月阶梯电价累计预计：¥$est", fontSize = 11.sp, color = AccentAmber)
                }
              }
            }
          }

          // Device Realtime Power & Today/Month Consumption Leaderboard
          if (energy.powerDevices.isNotEmpty()) {
            Text("各设备实时功率与分项电量排行（共 ${energy.powerDevices.size} 路）", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
            val maxW = energy.powerDevices.maxOfOrNull { it.powerWatts }?.coerceAtLeast(10.0) ?: 100.0
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              energy.powerDevices.forEach { dev ->
                val ratio = (dev.powerWatts / maxW).toFloat().coerceIn(0f, 1f)
                val barColor = when {
                  dev.powerWatts >= 100.0 -> AccentAmber
                  dev.powerWatts > 0.0 -> AccentGreen
                  else -> Color(0xFF334155)
                }
                Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFF111A2E), border = BorderStroke(0.5.dp, CardBorder), modifier = Modifier.fillMaxWidth()) {
                  Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                      val areaTag = dev.areaName?.let { "[$it] " }.orEmpty()
                      Text("$areaTag${dev.name}", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = TextPrimary, modifier = Modifier.weight(1f))
                      Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        val kwhTxt = listOfNotNull(
                          dev.todayKwh?.let { "今 ${it}kWh" },
                          dev.monthKwh?.let { "月 ${it}kWh" }
                        ).joinToString(" · ")
                        if (kwhTxt.isNotEmpty()) {
                          Text(kwhTxt, fontSize = 10.sp, color = TextMuted)
                        }
                        Text(
                          text = "${dev.powerWatts} W",
                          fontSize = 13.sp,
                          fontWeight = FontWeight.Bold,
                          color = if (dev.powerWatts > 0.0) barColor else TextMuted
                        )
                      }
                    }
                    LinearProgressIndicator(
                      progress = { ratio },
                      color = barColor,
                      trackColor = Color(0xFF1E293B),
                      modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp))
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

@Composable
private fun EnergyStatTile(
  label: String,
  value: String,
  sub: String,
  accent: Color,
  modifier: Modifier = Modifier
) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = accent.copy(alpha = 0.10f),
    border = BorderStroke(0.7.dp, accent.copy(alpha = 0.4f)),
    modifier = modifier
  ) {
    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
      Text(label, fontSize = 10.sp, color = TextMuted)
      Text(value, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = accent, maxLines = 1)
      Text(sub, fontSize = 10.sp, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = Color(0xFF0B1120),
      border = BorderStroke(1.dp, CardBorder),
      modifier = Modifier
        .fillMaxWidth(0.76f)
        .heightIn(max = 680.dp)
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        if (detail == null) {
          Text("天气详情", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
          Text("当前未获取到 HAOS 天气实体数据，请检查 HAOS 连接或配置天气实体。", color = TextMuted, fontSize = 13.sp)
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onEditConfig) { Text("配置天气源") }
            TextButton(onClick = onDismiss) { Text("关闭") }
          }
        } else {
          // Header: Icon + Condition + Location + Big Temp + Visibility
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              Icon(
                imageVector = weatherConditionIcon(detail.condition),
                contentDescription = detail.conditionDesc,
                tint = weatherConditionTint(detail.condition),
                modifier = Modifier.size(46.dp)
              )
              Column {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  Text(detail.conditionDesc, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                  detail.aqi?.takeIf { it.isNotBlank() }?.let { aqi ->
                    BreathingStatusPill("AQI $aqi", AccentGreen, pulse = false)
                  }
                }
                val upd = detail.updatedTime?.let { " · $it 更新" }.orEmpty()
                Text("${detail.title}$upd", fontSize = 12.sp, color = TextMuted)
              }
            }
            Column(horizontalAlignment = Alignment.End) {
              Text(detail.temperatureText, fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
              detail.visibilityText?.let {
                Text("能见度 $it", fontSize = 12.sp, color = TextMuted)
              }
            }
          }

          // Minutely & Hourly tips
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
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
              )
            }
          }
          if (!detail.forecastMinutely.isNullOrBlank() || !detail.forecastHourlyTip.isNullOrBlank() || !detail.forecastKeypoint.isNullOrBlank()) {
            Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFF131C31), modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                detail.forecastMinutely?.takeIf { it.isNotBlank() }?.let {
                  Text("⏱ $it", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
                detail.forecastHourlyTip?.takeIf { it.isNotBlank() }?.let {
                  Text("🧥 $it", color = TextMuted, fontSize = 12.sp)
                }
                detail.forecastKeypoint?.takeIf { it.isNotBlank() && it != detail.forecastHourlyTip }?.let {
                  Text("☂ $it", color = AccentAmber, fontSize = 12.sp)
                }
              }
            }
          }

          // 2x3 Realtime Metrics Grid (Humidity, Pressure, Wind, Visibility, Sunrise, Sunset)
          Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFF131C31), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(modifier = Modifier.fillMaxWidth()) {
                WeatherMetricCell(Icons.Outlined.WaterDrop, "相对湿度", detail.humidityPct ?: "--", AccentBlue, Modifier.weight(1f))
                WeatherMetricCell(Icons.Outlined.Info, "大气压", detail.pressureText ?: "--", TextMuted, Modifier.weight(1f))
              }
              Row(modifier = Modifier.fillMaxWidth()) {
                WeatherMetricCell(Icons.Outlined.Air, "风向风速", detail.windText ?: "--", AccentGreen, Modifier.weight(1f))
                WeatherMetricCell(Icons.Outlined.Visibility, "能见度", detail.visibilityText ?: "--", TextMuted, Modifier.weight(1f))
              }
              if (detail.sunriseText != null || detail.sunsetText != null) {
                Row(modifier = Modifier.fillMaxWidth()) {
                  WeatherMetricCell(Icons.Outlined.WbSunny, "日出时间", detail.sunriseText ?: "--", AccentAmber, Modifier.weight(1f))
                  WeatherMetricCell(Icons.Outlined.WbTwilight, "日落时间", detail.sunsetText ?: "--", AccentPurple, Modifier.weight(1f))
                }
              }
            }
          }

          // Daily Forecast Strip
          if (detail.dailyForecasts.isNotEmpty()) {
            Text("未来多日预报", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              val todayStr = remember { LocalDate.now().toString() }
              detail.dailyForecasts.take(7).forEach { day ->
                val isToday = day.datetimeIso.startsWith(todayStr)
                val (dayLabel, dateLabel) = remember(day.datetimeIso) { formatForecastDayLabels(day.datetimeIso) }
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = if (isToday) AccentBlue.copy(alpha = 0.16f) else Color(0xFF131C31),
                  border = BorderStroke(0.6.dp, if (isToday) AccentBlue else CardBorder),
                  modifier = Modifier.width(88.dp)
                ) {
                  Column(
                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                  ) {
                    Text(dayLabel, fontSize = 12.sp, fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium, color = if (isToday) AccentBlue else TextPrimary)
                    Text(dateLabel, fontSize = 10.sp, color = TextMuted)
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
                      color = TextPrimary
                    )
                    Text(
                      text = day.tempLowC?.let { "${it.roundToInt()}°C" } ?: "--",
                      fontSize = 11.sp,
                      color = TextMuted
                    )
                    Text(
                      text = day.precipitationMm?.let {
                        if (it == 0.0) "0mm" else String.format(Locale.US, "%.2gmm", it)
                      } ?: "0mm",
                      fontSize = 10.sp,
                      color = if ((day.precipitationMm ?: 0.0) > 0.0) AccentBlue else TextMuted
                    )
                  }
                }
              }
            }
          }

          // Hourly Forecast Strip
          if (detail.hourlyForecasts.isNotEmpty()) {
            Text("逐小时预报", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              detail.hourlyForecasts.take(18).forEach { hr ->
                val hourTxt = remember(hr.datetimeIso) { formatForecastHourLabel(hr.datetimeIso) }
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = Color(0xFF131C31),
                  border = BorderStroke(0.5.dp, CardBorder),
                  modifier = Modifier.width(68.dp)
                ) {
                  Column(
                    modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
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

          // Life indexes
          if (detail.shortIndexes.isNotEmpty()) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              detail.shortIndexes.forEach { (k, v) ->
                Surface(
                  shape = RoundedCornerShape(999.dp),
                  color = Color(0xFF162036),
                  border = BorderStroke(0.5.dp, CardBorder)
                ) {
                  Text(
                    text = "$k：$v",
                    fontSize = 10.sp,
                    color = TextMuted,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                  )
                }
              }
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            TextButton(onClick = onEditConfig) { Text("切换天气源") }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              TextButton(onClick = onRefreshForecast) { Text("刷新预报") }
              TextButton(onClick = onDismiss) { Text("关闭") }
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
  val nowMs = remember(history, inPts, outPts) {
    maxOf(
      inPts.lastOrNull()?.timestampMs ?: 0L,
      outPts.lastOrNull()?.timestampMs ?: 0L,
      System.currentTimeMillis()
    )
  }
  val startMs = remember(nowMs, hours) { nowMs - hours * 3_600_000L }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = Color(0xFF0B1120),
      border = BorderStroke(1.dp, AccentBlue.copy(alpha = 0.28f)),
      modifier = Modifier
        .fillMaxWidth(0.84f)
        .heightIn(max = 660.dp)
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        // Header row
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.Thermostat, contentDescription = null, tint = AccentBlue, modifier = Modifier.size(22.dp))
            Text("室内外温湿度变化曲线", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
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
            TextButton(onClick = { onLoadRange(hours) }) { Text("刷新") }
            TextButton(onClick = onDismiss) { Text("关闭") }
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

        // Dual-series chart
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = Color(0xFF0E172B),
          border = BorderStroke(0.8.dp, CardBorder),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Legend & Scrub readout
            val timeFmt = remember { DateTimeFormatter.ofPattern("MM-dd HH:mm", Locale.CHINA) }
            val tickFmt = remember(hours) {
              DateTimeFormatter.ofPattern(if (hours <= 24) "HH:mm" else "MM-dd HH", Locale.CHINA)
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
                modifier = Modifier.fillMaxWidth().height(230.dp),
                contentAlignment = Alignment.Center
              ) {
                Text(
                  text = if (isLoading) "正在从 HAOS 拉取过去 ${hours} 小时曲线..." else "暂无温度历史数据，请确认 HAOS 已记录温湿度历史",
                  color = TextMuted,
                  fontSize = 13.sp
                )
              }
            } else {
              Box(modifier = Modifier.fillMaxWidth()) {
                // Y axis labels on left + Canvas chart on right
                Row(modifier = Modifier.fillMaxWidth().height(240.dp)) {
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
          TextButton(onClick = onEditConfig) { Text("配置温湿度实体") }
          TextButton(onClick = onDismiss) { Text("关闭") }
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
    horizontalArrangement = Arrangement.spacedBy(6.dp)
  ) {
    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
    Text("$label：", fontSize = 12.sp, color = TextMuted)
    Text(value, fontSize = 12.sp, color = TextPrimary, fontWeight = FontWeight.Medium)
  }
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
  onToggleFavorite: () -> Unit,
  onSetFilter: (String) -> Unit,
  onLoadCities: () -> Unit,
  onToggleAutoCollage: () -> Unit,
  onTogglePlayMotion: () -> Unit,
  onHideCurrent: () -> Unit,
  onClearHidden: () -> Unit,
  onEditConfig: () -> Unit,
  onDismiss: () -> Unit
) {
  LaunchedEffect(Unit) { onLoadCities() }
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
          if (cur.capturedAt.isNotBlank()) {
            Text("拍摄时间：🕒 ${cur.capturedAt}", fontSize = 13.sp, color = AccentBlue)
          }
          if (cur.locationName.isNotBlank()) {
            Text("拍摄地点：📍 ${cur.locationName}", fontSize = 13.sp, color = AccentGreen)
          }
          if (cur.cameraModel.isNotBlank()) {
            Text("拍摄设备：📷 ${cur.cameraModel}", fontSize = 12.sp, color = TextMuted)
          }
          Text("分组/日期：${cur.subtitle}", fontSize = 13.sp, color = TextMuted)
          Text("地址：${cur.url}", fontSize = 11.sp, color = TextMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Row(
          modifier = Modifier.horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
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
          FilterChip(
            selected = PhotoSourceClient.isOnThisDayFilter(state.config.photoFilterText),
            onClick = {
              if (PhotoSourceClient.isOnThisDayFilter(state.config.photoFilterText)) onSetFilter("")
              else onSetFilter("on_this_day")
            },
            label = { Text("🕰 那年今日", fontSize = 11.sp) }
          )
          FilterChip(
            selected = state.config.photoAutoCollage,
            onClick = onToggleAutoCollage,
            label = { Text("竖图双拼", fontSize = 11.sp) }
          )
          FilterChip(
            selected = state.config.photoPlayMotion,
            onClick = onTogglePlayMotion,
            label = { Text("LIVE 微动", fontSize = 11.sp) }
          )
          if (state.videoCount > 0) {
            FilterChip(
              selected = state.config.photoFilterText == "type:video" || state.config.photoFilterText == "仅视频",
              onClick = { onSetFilter("type:video") },
              label = { Text("仅视频 (${state.videoCount})", fontSize = 11.sp) }
            )
          }
          state.availablePhotoGroups.forEach { grp ->
            FilterChip(
              selected = state.config.photoFilterText.equals(grp, ignoreCase = true),
              onClick = { onSetFilter(grp) },
              label = { Text(grp, fontSize = 11.sp) }
            )
          }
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
        if (state.cachedCities.isNotEmpty()) {
          Text("📍 足迹城市墙（点击只看该城市回忆）", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AccentGreen)
          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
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
    },
    confirmButton = {
      Row {
        if (cur != null) {
          TextButton(onClick = onToggleFavorite) {
            Text(if (isCurrentFav) "取消收藏" else "★ 收藏", color = AccentAmber)
          }
          if (!guestLocked) {
            TextButton(onClick = { onHideCurrent(); onDismiss() }) { Text("屏蔽此图", color = AccentRed) }
          }
        }
        if (!guestLocked && hiddenCount > 0) {
          TextButton(onClick = { onClearHidden(); onDismiss() }) { Text("清空屏蔽") }
        }
        TextButton(onClick = { onRescan(); onDismiss() }) { Text("重扫") }
        TextButton(onClick = onDismiss) { Text("关闭") }
      }
    },
    dismissButton = {
      if (!guestLocked) {
        TextButton(onClick = onEditConfig) { Text("配置照片源") }
      }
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
  onStartCleanLock: () -> Unit,
  onToggleGuestLock: (Boolean) -> Unit,
  onEditPowerSettings: () -> Unit,
  onDismiss: () -> Unit
) {
  val isAuto = state.manualBrightnessOverride == null
  var sliderVal by remember(state.effectiveBrightness) {
    mutableFloatStateOf(
      if (state.effectiveBrightness >= 0f) state.effectiveBrightness.coerceIn(0.05f, 1.0f) else 0.6f
    )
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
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
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text("完成") } },
    dismissButton = {
      if (!state.config.guestLockEnabled) {
        TextButton(onClick = onEditPowerSettings) { Text("电源设置") }
      }
    }
  )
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
