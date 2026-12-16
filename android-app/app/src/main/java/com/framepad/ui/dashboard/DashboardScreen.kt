package com.framepad.ui.dashboard

import android.os.Build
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Brightness6
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Thermostat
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Scale
import com.framepad.data.calendar.AgendaEvent
import com.framepad.data.calendar.CalendarSummary
import com.framepad.data.haos.HaosOverview
import com.framepad.data.omv.OmvOverview
import com.framepad.data.pc.PcMetrics
import com.framepad.data.pc.SourceState
import com.framepad.data.photo.PhotoScaleMode
import com.framepad.data.pve.PveOverview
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

private enum class DetailTarget { PC, PVE, OMV, CALENDAR, HAOS, PHOTO, BRIGHTNESS, WEB_CONFIG }

@Composable
fun DashboardScreen(
  state: DashboardUiState,
  onRefresh: () -> Unit,
  onRescanPhotos: () -> Unit,
  onRunDiagnostics: () -> Unit,
  onSaveConfig: (com.framepad.data.settings.FramePadConfig) -> Unit,
  onTogglePureFrame: () -> Unit,
  onToggleWebConfig: () -> Unit,
  onNextPhoto: () -> Unit,
  onPrevPhoto: () -> Unit,
  onTogglePhotoPause: () -> Unit,
  onSendPcCommand: (String) -> Unit,
  onToggleHaosEntity: (String) -> Unit,
  onTogglePinHaosEntity: (String) -> Unit,
  onAddCustomEvent: (String, String, String) -> Unit,
  onDeleteCustomEvent: (String) -> Unit,
  onSetManualBrightness: (Float?) -> Unit,
  onClearFeedback: () -> Unit
) {
  var showSettingsTab by remember { mutableStateOf<Int?>(null) }
  var detailTarget by remember { mutableStateOf<DetailTarget?>(null) }
  val snackbarHostState = remember { SnackbarHostState() }
  val haptic = LocalHapticFeedback.current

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
    AnimatedContent(
      targetState = state.pureFrameMode,
      transitionSpec = {
        (fadeIn(tween(260)) + scaleIn(initialScale = 0.98f, animationSpec = tween(260))) togetherWith fadeOut(tween(200))
      },
      label = "pure_frame_transition"
    ) { isPure ->
      if (isPure) {
        PhotoFramePanel(
          state = state,
          modifier = Modifier.fillMaxSize(),
          onDoubleTap = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onTogglePureFrame()
          },
          onNextPhoto = onNextPhoto,
          onPrevPhoto = onPrevPhoto,
          onTogglePause = onTogglePhotoPause,
          onShowPhotoInfo = { detailTarget = DetailTarget.PHOTO },
          onOpenPhotoSettings = { showSettingsTab = 2 }
        )
      } else {
        Column(
          modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          val splitLeft = state.config.frameSplitRatio.coerceIn(0.45f, 0.70f)
          val splitRight = (1f - splitLeft).coerceAtLeast(0.30f)
          Row(
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            PhotoFramePanel(
              state = state,
              modifier = Modifier
                .weight(splitLeft)
                .fillMaxHeight(),
              onDoubleTap = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onTogglePureFrame()
              },
              onNextPhoto = onNextPhoto,
              onPrevPhoto = onPrevPhoto,
              onTogglePause = onTogglePhotoPause,
              onShowPhotoInfo = { detailTarget = DetailTarget.PHOTO },
              onOpenPhotoSettings = { showSettingsTab = 2 }
            )

            Column(
              modifier = Modifier
                .weight(splitRight)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              ClockAndEnvironmentCard(state, onClick = { detailTarget = DetailTarget.BRIGHTNESS })
              if (state.config.showCalendarCard) {
                CalendarAgendaCard(state.agendaEvents, onClick = { detailTarget = DetailTarget.CALENDAR })
              }
              if (state.config.showPcCard) {
                PcStatusCard(state) {
                  if (state.pcState is SourceState.Unconfigured) showSettingsTab = 0 else detailTarget = DetailTarget.PC
                }
              }
              if (state.config.showPveCard) {
                PveStatusCard(state) {
                  if (state.pveState is SourceState.Unconfigured) showSettingsTab = 1 else detailTarget = DetailTarget.PVE
                }
              }
              if (state.config.showOmvCard) {
                OmvStatusCard(state) {
                  if (state.omvState is SourceState.Unconfigured) showSettingsTab = 0 else detailTarget = DetailTarget.OMV
                }
              }
            }
          }

          BottomSmartControlBar(
            state = state,
            onRefresh = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onRefresh()
            },
            onTogglePureFrame = {
              haptic.performHapticFeedback(HapticFeedbackType.LongPress)
              onTogglePureFrame()
            },
            onWebConfigClick = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              if (state.configServerUrl == null) onToggleWebConfig()
              detailTarget = DetailTarget.WEB_CONFIG
            },
            onOpenSettings = { showSettingsTab = 0 },
            onHaosChipClick = {
              if (state.haosState is SourceState.Unconfigured) showSettingsTab = 3 else detailTarget = DetailTarget.HAOS
            },
            onToggleHaosEntity = { id ->
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onToggleHaosEntity(id)
            }
          )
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
        diagnostics = state.diagnostics,
        isRunningDiagnostics = state.isRunningDiagnostics,
        onRunDiagnostics = onRunDiagnostics,
        onToggleWebConfig = onToggleWebConfig,
        onRescanPhotos = onRescanPhotos,
        onSave = {
          onSaveConfig(it)
          showSettingsTab = null
        },
        onDismiss = { showSettingsTab = null }
      )
    }

    when (detailTarget) {
      DetailTarget.CALENDAR -> CalendarMonthDialog(
        events = state.agendaEvents,
        onAddEvent = onAddCustomEvent,
        onDeleteEvent = onDeleteCustomEvent,
        onDismiss = { detailTarget = null }
      )
      DetailTarget.PC -> PcDetailModal(
        state = state.pcState,
        pcHost = state.config.pcHost,
        pcPort = state.config.pcPort,
        onSendCommand = { cmd ->
          haptic.performHapticFeedback(HapticFeedbackType.LongPress)
          onSendPcCommand(cmd)
        },
        onEditConfig = {
          detailTarget = null
          showSettingsTab = 0
        },
        onDismiss = { detailTarget = null }
      )
      DetailTarget.PVE -> PveDetailModal(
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
      DetailTarget.OMV -> OmvDetailModal(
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
      DetailTarget.HAOS -> HaosDetailModal(
        state = state.haosState,
        pinnedIds = state.config.haosEntityIds.split(',', '，', ';').map { it.trim() }.filter { it.isNotEmpty() }.toSet(),
        battery = state.battery,
        onToggleEntity = { id ->
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onToggleHaosEntity(id)
        },
        onTogglePin = onTogglePinHaosEntity,
        onEditConfig = {
          detailTarget = null
          showSettingsTab = 3
        },
        onDismiss = { detailTarget = null }
      )
      DetailTarget.PHOTO -> PhotoDetailModal(
        state = state,
        onRescan = onRescanPhotos,
        onEditConfig = {
          detailTarget = null
          showSettingsTab = 2
        },
        onDismiss = { detailTarget = null }
      )
      DetailTarget.BRIGHTNESS -> BrightnessControlModal(
        state = state,
        onSetManualBrightness = onSetManualBrightness,
        onEditPowerSettings = {
          detailTarget = null
          showSettingsTab = 3
        },
        onDismiss = { detailTarget = null }
      )
      DetailTarget.WEB_CONFIG -> WebConfigModal(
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
private fun PhotoFramePanel(
  state: DashboardUiState,
  modifier: Modifier = Modifier,
  onDoubleTap: () -> Unit,
  onNextPhoto: () -> Unit,
  onPrevPhoto: () -> Unit,
  onTogglePause: () -> Unit,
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
            showControls = !showControls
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
    shape = RoundedCornerShape(18.dp),
    color = Color(0xFF0F172A),
    border = BorderStroke(1.dp, if (showControls) AccentBlue.copy(alpha = 0.55f) else CardBorder)
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      val current = state.currentPhoto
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
                scaleX = ambientScale
                scaleY = ambientScale
              }
          ) {
            val ctx = LocalContext.current
            val bgModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
              Modifier.fillMaxSize().blur(26.dp).alpha(0.55f)
            } else {
              Modifier.fillMaxSize().alpha(0.32f)
            }
            AsyncImage(
              model = ImageRequest.Builder(ctx)
                .data(photo.url)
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
                .apply { photo.headers.forEach { (k, v) -> addHeader(k, v) } }
                .size(1920, 1200)
                .scale(if (state.config.photoScaleMode == PhotoScaleMode.CROP) Scale.FILL else Scale.FIT)
                .crossfade(true)
                .build(),
              contentDescription = photo.title,
              contentScale = if (state.config.photoScaleMode == PhotoScaleMode.CROP) ContentScale.Crop else ContentScale.Fit,
              modifier = Modifier.fillMaxSize()
            )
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
        visible = showControls,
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
            OverlayActionChip(
              icon = if (state.pureFrameMode) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
              label = if (state.pureFrameMode) "退出" else "全屏",
              tint = TextPrimary,
              onClick = onDoubleTap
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
                Text(
                  text = "${current.title} (${state.photoIndex + 1}/${state.photoLibrary.items.size})",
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

            if (state.pureFrameMode) {
              val env = (state.haosState as? SourceState.Online)?.data?.let {
                listOfNotNull(it.indoorTempC, it.indoorHumidityPct).joinToString(" ")
              }.orEmpty()
              Column(horizontalAlignment = Alignment.End) {
                if (env.isNotEmpty()) {
                  Text(env, color = AccentBlue, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
                Text(
                  text = state.clock.timeText,
                  color = TextPrimary,
                  fontSize = 32.sp,
                  fontWeight = FontWeight.Bold
                )
              }
            }
          }

          if (current != null && state.photoLibrary.items.size > 1) {
            val progress = (state.photoIndex + 1).toFloat() / state.photoLibrary.items.size.toFloat()
            LinearProgressIndicator(
              progress = { progress },
              color = if (state.photoPaused) AccentAmber else AccentBlue.copy(alpha = 0.7f),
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
private fun OverlayActionChip(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
  TextButton(onClick = onClick) {
    Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(18.dp))
    Spacer(Modifier.width(3.dp))
    Text(label, color = tint, fontSize = 12.sp)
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
          Text("配置 NAS 照片源 / 平板本机相册", color = accent)
        }
      }
    }
  }
}

@Composable
private fun ClockAndEnvironmentCard(state: DashboardUiState, onClick: () -> Unit) {
  val haosData = (state.haosState as? SourceState.Online)?.data
  val brightText = state.manualBrightnessOverride?.let { "手动 ${(it * 100).toInt()}%" }
    ?: state.brightnessDecision.periodLabel

  TactileCard(
    backgroundColor = CardBg,
    borderColor = CardBorder,
    accentBorderColor = AccentBlue,
    onClick = onClick
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 13.dp, vertical = 7.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Column {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = state.clock.timeText,
            color = TextPrimary,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
          )
          state.clock.festivalOrTerm?.let { fest ->
            BreathingStatusPill(fest, AccentAmber)
          }
        }
        Text(
          text = "${state.clock.dateText} ${state.clock.weekdayText} · ${state.clock.lunarText}",
          color = TextMuted,
          fontSize = 11.sp
        )
      }
      Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        if (haosData?.indoorTempC != null || haosData?.indoorHumidityPct != null) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(Icons.Outlined.Thermostat, contentDescription = null, tint = AccentBlue, modifier = Modifier.size(15.dp))
            Text(
              text = listOfNotNull(haosData.indoorTempC, haosData.indoorHumidityPct).joinToString(" · "),
              color = TextPrimary,
              fontSize = 12.sp,
              fontWeight = FontWeight.Medium
            )
          }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          Icon(
            Icons.Outlined.BatteryChargingFull,
            contentDescription = null,
            tint = if (state.battery.levelPercent in 0..20) AccentRed else AccentGreen,
            modifier = Modifier.size(13.dp)
          )
          val pctTxt = if (state.battery.levelPercent >= 0) "${state.battery.levelPercent}% · " else ""
          Text(text = "$pctTxt$brightText", color = TextMuted, fontSize = 11.sp)
        }
      }
    }
  }
}

@Composable
private fun CalendarAgendaCard(events: List<AgendaEvent>, onClick: () -> Unit) {
  val summaryLine = events.take(2).joinToString("  |  ") { ev ->
    val dayTxt = when (ev.daysRemaining) {
      0L -> "今天 ${ev.timeLabel}"
      1L -> "明天"
      else -> "${ev.daysRemaining}天后"
    }
    "${ev.title} $dayTxt"
  }
  TactileCard(
    backgroundColor = CardBg,
    borderColor = CardBorder,
    accentBorderColor = AccentPurple,
    onClick = onClick
  ) {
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
          Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = AccentPurple, modifier = Modifier.size(16.dp))
          Text("日历与日程", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        BreathingStatusPill("月历 / 记事", AccentPurple)
      }
      Text(
        text = summaryLine.ifBlank { "点击添加自定义日程或倒计时" },
        color = TextMuted,
        fontSize = 11.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
private fun PcStatusCard(uiState: DashboardUiState, onClick: () -> Unit) {
  val cfg = uiState.config
  when (val state = uiState.pcState) {
    is SourceState.Online -> {
      val d = state.data
      val tempText = d.cpu.tempCelsius?.let { " · ${it}°C" }.orEmpty()
      val gpuText = d.gpu?.let { "GPU ${it.usagePercent}%${it.tempCelsius?.let { t -> " ${t}°C" }.orEmpty()}" }
        ?: "内存 ${d.memory.usedGb}/${d.memory.totalGb}G"
      val alert = d.cpu.usagePercent >= cfg.cpuAlertThresholdPct ||
        (d.cpu.tempCelsius ?: 0.0) >= cfg.tempAlertThresholdC
      val accent = if (alert) AccentRed else AccentGreen
      MetricCard(
        title = "Win PC (${d.hostname.ifBlank { "主机" }})",
        icon = Icons.Outlined.Computer,
        accent = accent,
        badgeText = if (alert) "负载偏高" else (state.detailNote ?: "在线"),
        primaryLine = "CPU ${d.cpu.usagePercent}%$tempText   |   $gpuText",
        progress = (d.cpu.usagePercent / 100.0).toFloat().coerceIn(0f, 1f),
        subLine = "RAM ${d.memory.usedGb}/${d.memory.totalGb} GB (${d.memory.usagePercent}%)",
        sparklineValues = if (cfg.showSparklines) uiState.pcCpuHistory else emptyList(),
        pulse = true,
        onClick = onClick
      )
    }
    is SourceState.Connecting -> CompactStatusCard("Win PC", Icons.Outlined.Computer, AccentAmber, "连接中", "等待 WebSocket :19800", true, onClick)
    is SourceState.Offline -> CompactStatusCard("Win PC", Icons.Outlined.Computer, TextMuted, "已离线", state.reason, false, onClick)
    is SourceState.Unconfigured -> CompactStatusCard("Win PC", Icons.Outlined.Computer, TextMuted, "去配置", "点击配置 PC IP 或 USB reverse", false, onClick)
  }
}

@Composable
private fun PveStatusCard(uiState: DashboardUiState, onClick: () -> Unit) {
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
      val accent = if (alert) AccentAmber else AccentBlue
      MetricCard(
        title = title,
        icon = Icons.Outlined.Dns,
        accent = accent,
        badgeText = "VM ${d.totalRunningVms}/${d.totalVms} · LXC ${d.totalRunningLxcs}/${d.totalLxcs}",
        primaryLine = primary,
        progress = memPct,
        subLine = "总内存 $memUsed/$memTotal GB",
        sparklineValues = if (cfg.showSparklines) uiState.pveCpuHistory else emptyList(),
        pulse = true,
        onClick = onClick
      )
    }
    is SourceState.Connecting -> CompactStatusCard("PVE 物理机", Icons.Outlined.Dns, AccentAmber, "连接中", "正在轮询 :8006", true, onClick)
    is SourceState.Offline -> CompactStatusCard("PVE 物理机", Icons.Outlined.Dns, AccentRed, "超时", state.reason, false, onClick)
    is SourceState.Unconfigured -> CompactStatusCard("PVE 物理机", Icons.Outlined.Dns, TextMuted, "去配置", "点击填入 PVE 地址与只读 Token", false, onClick)
  }
}

@Composable
private fun OmvStatusCard(uiState: DashboardUiState, onClick: () -> Unit) {
  val cfg = uiState.config
  when (val state = uiState.omvState) {
    is SourceState.Online -> {
      val d = state.data
      if (!d.probeReady) {
        CompactStatusCard(
          title = "OMV NAS (10.1.1.8)",
          icon = Icons.Outlined.Storage,
          accent = AccentAmber,
          badge = "网络已通",
          subtitle = state.detailNote ?: "Workbench 可达，待启 Glances :61208",
          pulse = true,
          onClick = onClick
        )
      } else {
        val tempTxt = d.maxSensorTempC?.let { " · 最高 ${it}°C" }.orEmpty()
        val maxDisk = d.filesystems.maxByOrNull { it.totalTbOrGb }
        val fsSummary = maxDisk?.let {
          "${it.mountPoint} ${it.usedTbOrGb}/${it.totalTbOrGb} (${it.percent}%)"
        } ?: "网络 ↓${d.rxMbps} ↑${d.txMbps} Mbps"
        val alert = d.cpuPercent >= cfg.cpuAlertThresholdPct ||
          (d.maxSensorTempC ?: 0.0) >= cfg.tempAlertThresholdC ||
          (maxDisk?.percent ?: 0.0) >= cfg.diskAlertThresholdPct
        val accent = if (alert) AccentRed else AccentGreen
        MetricCard(
          title = "OMV NAS",
          icon = Icons.Outlined.Storage,
          accent = accent,
          badgeText = if (alert) "资源告警" else "Glances 在线",
          primaryLine = "CPU ${d.cpuPercent}% · MEM ${d.memPercent}%$tempTxt",
          progress = (d.memPercent / 100.0).toFloat().coerceIn(0f, 1f),
          subLine = fsSummary,
          sparklineValues = if (cfg.showSparklines) uiState.omvCpuHistory else emptyList(),
          pulse = true,
          onClick = onClick
        )
      }
    }
    is SourceState.Connecting -> CompactStatusCard("OMV NAS", Icons.Outlined.Storage, AccentAmber, "探测中", cfg.omvBaseUrl, true, onClick)
    is SourceState.Offline -> CompactStatusCard("OMV NAS", Icons.Outlined.Storage, AccentRed, "离线", state.reason, false, onClick)
    is SourceState.Unconfigured -> CompactStatusCard("OMV NAS", Icons.Outlined.Storage, TextMuted, "去配置", "点击配置 OMV 地址", false, onClick)
  }
}

@Composable
private fun MetricCard(
  title: String,
  icon: ImageVector,
  accent: Color,
  badgeText: String,
  primaryLine: String,
  progress: Float,
  subLine: String,
  sparklineValues: List<Float>,
  pulse: Boolean,
  onClick: () -> Unit
) {
  val animatedProgress by animateFloatAsState(
    targetValue = progress,
    animationSpec = tween(durationMillis = 550),
    label = "metric_bar_progress"
  )

  TactileCard(
    backgroundColor = CardBg,
    borderColor = CardBorder,
    accentBorderColor = accent,
    onClick = onClick
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
          Text(title, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        BreathingStatusPill(badgeText, accent, pulse = pulse)
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Text(
          text = primaryLine,
          color = TextPrimary,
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
      Text(subLine, color = TextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
  }
}

@Composable
private fun CompactStatusCard(
  title: String,
  icon: ImageVector,
  accent: Color,
  badge: String,
  subtitle: String,
  pulse: Boolean,
  onClick: () -> Unit
) {
  TactileCard(
    backgroundColor = CardBg,
    borderColor = CardBorder,
    accentBorderColor = accent,
    onClick = onClick
  ) {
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
          Text(title, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        BreathingStatusPill(badge, accent, pulse = pulse)
      }
      Text(subtitle, color = TextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
  }
}

@Composable
private fun BottomSmartControlBar(
  state: DashboardUiState,
  onRefresh: () -> Unit,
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
        IconButton(onClick = onTogglePureFrame) {
          Icon(Icons.Outlined.Fullscreen, contentDescription = "全屏相框", tint = TextPrimary)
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
  onAddEvent: (String, String, String) -> Unit,
  onDeleteEvent: (String) -> Unit,
  onDismiss: () -> Unit
) {
  var currentMonth by remember { mutableStateOf(YearMonth.now()) }
  var selectedDate by remember { mutableStateOf(LocalDate.now()) }
  var showAddForm by remember { mutableStateOf(false) }
  var newTitle by remember { mutableStateOf("") }
  var newDate by remember { mutableStateOf(LocalDate.now().toString()) }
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
              OutlinedTextField(value = newTitle, onValueChange = { newTitle = it }, label = { Text("日程/倒计时名称（如：过生日）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
              OutlinedTextField(value = newDate, onValueChange = { newDate = it }, label = { Text("日期 YYYY-MM-DD") }, singleLine = true, modifier = Modifier.fillMaxWidth())
              Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = { showAddForm = false }) { Text("收起") }
                Button(onClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  onAddEvent(newTitle, newDate, "全天")
                  newTitle = ""
                  showAddForm = false
                }) { Text("保存日程") }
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
                IconButton(onClick = { onDeleteEvent(ev.id) }, modifier = Modifier.size(24.dp)) {
                  Icon(Icons.Outlined.DeleteOutline, contentDescription = "删除", tint = AccentRed, modifier = Modifier.size(16.dp))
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
  onSendCommand: (String) -> Unit,
  onEditConfig: () -> Unit,
  onDismiss: () -> Unit
) {
  val fmt = remember { SimpleDateFormat("HH:mm:ss", Locale.CHINA) }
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

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              OutlinedButton(onClick = { onSendCommand("media_play_pause") }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("媒体播放/暂停", fontSize = 12.sp)
              }
              OutlinedButton(onClick = { onSendCommand("lock_screen") }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("锁屏 PC", fontSize = 12.sp)
              }
            }
          }
          is SourceState.Offline -> Text("连接断开：${state.reason}\n请确认 PC 端已启动代理，USB 调试请确认 adb reverse tcp:19800 已建立。")
          else -> Text("正在连接 $pcHost:$pcPort")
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
    title = { Text("OMV NAS 运维详情") },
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
            Text("10.1.1.8 网络与 OMV Workbench 均已连通，但 Glances 探针端口（61208）尚未启动。")
            Text("请在 OMV 使用仓库内的 server-probes/omv/docker-compose.yml 启动探针容器，即可展示完整磁盘温度、SMART 与空间信息。", color = TextMuted, fontSize = 13.sp)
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
              d.sensors.take(8).forEach { s ->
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
            Text("OMV 连接异常：${state.reason}")
            OutlinedButton(onClick = onRetry) { Text("立即重连") }
          }
          else -> Text("尚未配置 OMV 地址。")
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
  onTogglePin: (String) -> Unit,
  onEditConfig: () -> Unit,
  onDismiss: () -> Unit
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("HAOS / 米家设备控制台") },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 380.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        Text("平板电量：${battery.levelPercent}% (${battery.guardNote})", fontSize = 12.sp, color = TextMuted)
        when (state) {
          is SourceState.Online -> {
            val d = state.data
            Text("总实体数：${d.totalEntityCount}  |  温湿度：${d.indoorTempC ?: "--"} / ${d.indoorHumidityPct ?: "--"}", fontSize = 13.sp)
            Text("存在传感器：${d.isOccupied?.let { if (it) "有人" else "无人" } ?: "未配置"}  |  充电插座：${d.chargerSwitchState ?: "未配置"}", fontSize = 12.sp, color = TextMuted)
            d.allControllable.take(25).forEach { ent ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(ent.friendlyName, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  Text("${ent.entityId} (${ent.state})", fontSize = 11.sp, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
  onEditConfig: () -> Unit,
  onDismiss: () -> Unit
) {
  val cur = state.currentPhoto
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("相框信息与图库状态") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("照片源：${state.photoLibrary.sourceLabel}（${state.photoLibrary.statusMessage}）")
        Text("轮播间隔：${state.config.photoIntervalSec} 秒  |  状态：${if (state.photoPaused) "已暂停" else "自动轮播"}")
        if (cur != null) {
          Text("当前文件：${cur.title}", fontWeight = FontWeight.SemiBold)
          Text("分组/日期：${cur.subtitle}", fontSize = 13.sp, color = TextMuted)
          Text("地址：${cur.url}", fontSize = 11.sp, color = TextMuted, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
      }
    },
    confirmButton = {
      Row {
        TextButton(onClick = { onRescan(); onDismiss() }) { Text("重扫图库") }
        TextButton(onClick = onDismiss) { Text("关闭") }
      }
    },
    dismissButton = {
      TextButton(onClick = onEditConfig) { Text("配置照片源") }
    }
  )
}

@Composable
private fun BrightnessControlModal(
  state: DashboardUiState,
  onSetManualBrightness: (Float?) -> Unit,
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
