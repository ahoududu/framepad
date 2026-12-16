package com.framepad

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
      LaunchedEffect(uiState.brightnessDecision, uiState.manualBrightnessOverride) {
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
      MaterialTheme(colorScheme = darkColorScheme()) {
        DashboardScreen(
          state = uiState,
          onRefresh = viewModel::refreshNow,
          onRescanPhotos = viewModel::refreshPhotosOnly,
          onRunDiagnostics = viewModel::runDiagnostics,
          onSaveConfig = viewModel::updateConfig,
          onTogglePureFrame = viewModel::togglePureFrameMode,
          onToggleWebConfig = viewModel::toggleConfigWebServer,
          onNextPhoto = viewModel::nextPhoto,
          onPrevPhoto = viewModel::prevPhoto,
          onTogglePhotoPause = viewModel::togglePhotoPause,
          onSendPcCommand = viewModel::sendPcCommand,
          onToggleHaosEntity = viewModel::toggleHaosEntity,
          onTogglePinHaosEntity = viewModel::togglePinHaosEntity,
          onAddCustomEvent = viewModel::addCustomEvent,
          onDeleteCustomEvent = viewModel::deleteCustomEvent,
          onSetManualBrightness = viewModel::setManualBrightness,
          onClearFeedback = viewModel::clearFeedback
        )
      }
    }
  }

  private fun configureImmersiveWindow() {
    WindowCompat.setDecorFitsSystemWindows(window, false)
    val controller = WindowInsetsControllerCompat(window, window.decorView)
    controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    controller.hide(WindowInsetsCompat.Type.systemBars())
  }
}
