package com.framepad

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.framepad.ui.dashboard.DashboardScreen
import com.framepad.ui.dashboard.DashboardViewModel

class MainActivity : ComponentActivity() {
  private val viewModel: DashboardViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    configureImmersiveWindow()
    setContent {
      val uiState by viewModel.uiState.collectAsStateWithLifecycle()
      LaunchedEffect(
        uiState.brightnessDecision,
        uiState.manualBrightnessOverride,
        uiState.nightClockMode,
        uiState.effectiveBrightness
      ) {
        val decision = uiState.brightnessDecision
        if (decision.keepScreenAwake) {
          window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
          window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        val targetBrightness = uiState.effectiveBrightness
        val lp = window.attributes
        if (lp.screenBrightness != targetBrightness) {
          lp.screenBrightness = targetBrightness
          window.attributes = lp
        }
      }
      MaterialTheme(
        colorScheme = darkColorScheme(
          background = Color(0xFF0B1120),
          surface = Color(0xFF0B1120),
          onBackground = Color(0xFFE2E8F0),
          onSurface = Color(0xFFE2E8F0),
          onSurfaceVariant = Color(0xFF94A3B8)
        )
      ) {
        CompositionLocalProvider(LocalContentColor provides Color(0xFFE2E8F0)) {
        DashboardScreen(
          state = uiState,
          onRefresh = viewModel::refreshNow,
          onRescanPhotos = viewModel::refreshPhotosOnly,
          onLoadNextPhotoBatch = { viewModel.loadNextPhotoBatch(silent = false) },
          onRunDiagnostics = viewModel::runDiagnostics,
          onSaveConfig = viewModel::updateConfig,
          onTogglePureFrame = viewModel::togglePureFrameMode,
          onToggleFloatingHudHidden = viewModel::toggleFloatingHudHidden,
          onAdvanceWidgetRotation = viewModel::advanceWidgetRotation,
          onToggleWebConfig = viewModel::toggleConfigWebServer,
          onNextPhoto = viewModel::nextPhoto,
          onPrevPhoto = viewModel::prevPhoto,
          onStepPhoto = viewModel::stepPhoto,
          onPhotoLoadSuccess = viewModel::onPhotoLoadSuccess,
          onPhotoLoadError = viewModel::onPhotoLoadError,
          onTogglePhotoPause = viewModel::togglePhotoPause,
          onToggleVideoMute = viewModel::toggleVideoMute,
          onToggleFavoritePhoto = { viewModel.toggleFavoritePhoto() },
          onSetPhotoFilter = viewModel::setPhotoFilter,
          onHideCurrentPhoto = viewModel::hideCurrentPhoto,
          onClearHiddenPhotos = viewModel::clearHiddenPhotos,
          onSendPcCommand = viewModel::sendPcCommand,
          onSendWol = viewModel::sendWol,
          onToggleHaosEntity = viewModel::toggleHaosEntity,
          onSetHaosLightBrightness = viewModel::setHaosLightBrightness,
          onSetHaosClimateTemp = viewModel::setHaosClimateTemp,
          onSetHaosClimateMode = viewModel::setHaosClimateMode,
          onSetHaosFanPercentage = viewModel::setHaosFanPercentage,
          onSetHaosNumberValue = viewModel::setHaosNumberValue,
          onSetHaosNumberDoubleValue = viewModel::setHaosNumberDoubleValue,
          onSetHaosSelectOption = viewModel::setHaosSelectOption,
          onSetHaosEntitySwitch = viewModel::setHaosEntitySwitch,
          onSetHaosWaterHeaterTemp = viewModel::setHaosWaterHeaterTemp,
          onSetHaosWaterHeaterMode = viewModel::setHaosWaterHeaterMode,
          onCallHaosDomainService = viewModel::callHaosDomainService,
          onSetHaosMediaVolume = viewModel::setHaosMediaVolume,
          onSendHaosMediaCommand = viewModel::sendHaosMediaCommand,
          onSendHaosNotify = viewModel::sendHaosNotify,
          onTriggerHaosSceneOrAutomation = viewModel::triggerHaosSceneOrAutomation,
          onAskHaosAssist = viewModel::askHaosAssist,
          onLoadHaosLogbook = viewModel::loadHaosLogbook,
          onSyncHaosSchemaNow = viewModel::syncHaosSchemaNow,
          onTeachHaosDeviceCategory = viewModel::teachHaosDeviceCategory,
          onTeachHaosRoleBinding = viewModel::teachHaosRoleBinding,
          onPressHaosButton = viewModel::pressHaosButton,
          onBroadcastXiaoAi = viewModel::broadcastXiaoAiText,
          onExecuteXiaoAiDirective = viewModel::executeXiaoAiDirective,
          onAddApplianceRule = viewModel::addApplianceRule,
          onUpdateApplianceRule = viewModel::updateApplianceRule,
          onToggleApplianceRule = viewModel::toggleApplianceRule,
          onDeleteApplianceRule = viewModel::deleteApplianceRule,
          onTurnOffHaosEntities = viewModel::turnOffHaosEntities,
          onRefreshWeatherForecasts = viewModel::refreshHaosWeatherForecasts,
          onLoadTempHistory = viewModel::loadTempHistory,
          onLoadCities = viewModel::loadCachedCities,
          onToggleAutoCollage = viewModel::togglePhotoAutoCollage,
          onTogglePlayMotion = viewModel::togglePhotoPlayMotion,
          onCyclePhotoTransition = viewModel::cyclePhotoTransitionStyle,
          onCyclePhotoFrameStyle = viewModel::cyclePhotoFrameStyle,
          onTogglePhotoBgm = viewModel::togglePhotoBgm,
          onLoadStoriesAndTimeline = viewModel::loadStoriesAndTimeline,
          onJumpToPhoto = viewModel::jumpToPhotoItem,
          onSavePhotoCaption = viewModel::savePhotoCaption,
          onPinPhotoToFrames = viewModel::pinPhotoToAllFrames,
          onClearPinnedPhoto = viewModel::clearPinnedPhoto,
          onUnflagNonScenic = viewModel::unflagNonScenicPhoto,
          onDismissHomeAlert = viewModel::dismissHomeAlert,
          onDismissFamilyNote = viewModel::dismissFamilyNote,
          onDismissDoorbellCamera = viewModel::dismissDoorbellCamera,
          onFetchServerProfiles = viewModel::fetchServerProfiles,
          onSyncFromServer = viewModel::syncNowFromServer,
          onUploadToServer = viewModel::uploadConfigToServer,
          onTogglePinHaosEntity = viewModel::togglePinHaosEntity,
          onStartQuickTimer = viewModel::startQuickTimer,
          onCancelQuickTimer = viewModel::cancelQuickTimer,
          onStartCleanLock = viewModel::startCleanLock,
          onUnlockCleanLock = viewModel::unlockCleanLock,
          onToggleGuestLock = viewModel::toggleGuestLock,
          onUpdateUiScale = viewModel::updateUiScale,
          onApplyLayoutPreset = viewModel::applyLayoutPreset,
          onUpdatePowerTopology = viewModel::updatePowerTopology,
          onAddCustomEvent = viewModel::addCustomEvent,
          onEditCustomEvent = viewModel::editCustomEvent,
          onDeleteCustomEvent = viewModel::deleteCustomEvent,
          onSetManualBrightness = viewModel::setManualBrightness,
          onSetNightClockMode = viewModel::setNightClockMode,
          onToggleLauncherMode = viewModel::toggleLauncherMode,
          onClearFeedback = viewModel::clearFeedback
        )
        }
      }
    }
  }

  override fun onResume() {
    super.onResume()
    configureImmersiveWindow()
  }

  override fun onWindowFocusChanged(hasFocus: Boolean) {
    super.onWindowFocusChanged(hasFocus)
    if (hasFocus) {
      configureImmersiveWindow()
    }
  }

  private fun configureImmersiveWindow() {
    WindowCompat.setDecorFitsSystemWindows(window, false)
    val controller = WindowInsetsControllerCompat(window, window.decorView)
    controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    controller.hide(WindowInsetsCompat.Type.systemBars())
  }
}
