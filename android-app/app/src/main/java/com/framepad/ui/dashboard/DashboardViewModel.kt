package com.framepad.ui.dashboard

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.framepad.data.calendar.AgendaEvent
import com.framepad.data.calendar.CalendarSummary
import com.framepad.data.calendar.ClockCalendarInfo
import com.framepad.data.calendar.CustomEventRecord
import com.framepad.data.haos.HaosClient
import com.framepad.data.haos.HaosOverview
import com.framepad.data.haos.HaosWatchConfig
import com.framepad.data.network.DiagnosticsRunner
import com.framepad.data.network.ProbeDiagnosticResult
import com.framepad.data.omv.OmvClient
import com.framepad.data.omv.OmvOverview
import com.framepad.data.pc.PcMetrics
import com.framepad.data.pc.PcMetricsClient
import com.framepad.data.pc.SourceState
import com.framepad.data.photo.LocalPhotoScanner
import com.framepad.data.photo.PhotoItem
import com.framepad.data.photo.PhotoLibraryState
import com.framepad.data.photo.PhotoSourceClient
import com.framepad.data.pve.PveClient
import com.framepad.data.pve.PveOverview
import com.framepad.data.settings.ConfigWebServer
import com.framepad.data.settings.FramePadConfig
import com.framepad.data.settings.SettingsRepository
import com.framepad.service.BatteryMonitor
import com.framepad.service.BatteryStatus
import com.framepad.service.BrightnessScheduler
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.util.UUID

data class DashboardUiState(
  val config: FramePadConfig = FramePadConfig(),
  val clock: ClockCalendarInfo = CalendarSummary.now(),
  val agendaEvents: List<AgendaEvent> = CalendarSummary.upcomingBuiltInCountdowns(),
  val pcState: SourceState<PcMetrics> = SourceState.Connecting,
  val pveState: SourceState<PveOverview> = SourceState.Unconfigured,
  val omvState: SourceState<OmvOverview> = SourceState.Connecting,
  val haosState: SourceState<HaosOverview> = SourceState.Unconfigured,
  val pcCpuHistory: List<Float> = emptyList(),
  val pveCpuHistory: List<Float> = emptyList(),
  val omvCpuHistory: List<Float> = emptyList(),
  val photoLibrary: PhotoLibraryState = PhotoLibraryState(),
  val photoIndex: Int = 0,
  val ambientThemeIndex: Int = 0,
  val photoPaused: Boolean = false,
  val showPhotoExifOverlay: Boolean = false,
  val battery: BatteryStatus = BatteryStatus(),
  val manualBrightnessOverride: Float? = null,
  val brightnessDecision: BrightnessScheduler.ScheduleDecision = BrightnessScheduler.decide(
    autoScheduleEnabled = true,
    userKeepScreenOn = true,
    haosOccupied = null
  ),
  val pureFrameMode: Boolean = false,
  val isRefreshing: Boolean = false,
  val diagnostics: List<ProbeDiagnosticResult> = emptyList(),
  val isRunningDiagnostics: Boolean = false,
  val configServerUrl: String? = null,
  val feedbackMessage: String? = null
) {
  val currentPhoto: PhotoItem?
    get() = photoLibrary.items.getOrNull(photoIndex.coerceIn(0, (photoLibrary.items.size - 1).coerceAtLeast(0)))

  val effectiveBrightness: Float
    get() = manualBrightnessOverride ?: brightnessDecision.brightnessFraction
}

class DashboardViewModel(application: Application) : AndroidViewModel(application) {
  private val settingsRepo = SettingsRepository(application)
  private val pcClient = PcMetricsClient()
  private val pveClient = PveClient()
  private val omvClient = OmvClient()
  private val haosClient = HaosClient()
  private val photoClient = PhotoSourceClient()
  private val json = Json { ignoreUnknownKeys = true; isLenient = true }

  private val _uiState = MutableStateFlow(DashboardUiState())
  val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

  private val configWebServer = ConfigWebServer(
    getConfig = { _uiState.value.config },
    saveConfig = { newCfg -> settingsRepo.updateConfig { newCfg } }
  )

  private val batteryMonitor = BatteryMonitor(application) { status ->
    _uiState.update { it.copy(battery = status) }
    evaluateBatteryProtection()
  }

  private var pollJob: Job? = null
  private var photoJob: Job? = null
  private var icsJob: Job? = null
  private var lastBatteryActionMs = 0L
  private var cachedIcsEvents: List<AgendaEvent> = emptyList()

  init {
    batteryMonitor.start()
    startClockTicker()
    observePcMetrics()
    observeHaos()
    observeSettings()
  }

  private fun startClockTicker() {
    viewModelScope.launch {
      while (isActive) {
        val st = _uiState.value
        val occ = (st.haosState as? SourceState.Online)?.data?.isOccupied
        val decision = BrightnessScheduler.decide(
          autoScheduleEnabled = st.config.autoBrightnessSchedule,
          userKeepScreenOn = st.config.keepScreenOn,
          haosOccupied = occ,
          config = st.config
        )
        _uiState.update { it.copy(clock = CalendarSummary.now(), brightnessDecision = decision) }
        delay(10_000L)
      }
    }
  }

  private fun observePcMetrics() {
    viewModelScope.launch {
      pcClient.state.collectLatest { st ->
        _uiState.update { cur ->
          val nextHistory = if (st is SourceState.Online) {
            appendHistory(cur.pcCpuHistory, st.data.cpu.usagePercent.toFloat())
          } else {
            cur.pcCpuHistory
          }
          cur.copy(pcState = st, pcCpuHistory = nextHistory)
        }
      }
    }
  }

  private fun observeHaos() {
    viewModelScope.launch {
      haosClient.state.collectLatest { st ->
        val cfg = _uiState.value.config
        val occ = (st as? SourceState.Online)?.data?.isOccupied
        val decision = BrightnessScheduler.decide(
          autoScheduleEnabled = cfg.autoBrightnessSchedule,
          userKeepScreenOn = cfg.keepScreenOn,
          haosOccupied = occ,
          config = cfg
        )
        _uiState.update { it.copy(haosState = st, brightnessDecision = decision) }
        evaluateBatteryProtection()
      }
    }
  }

  private fun observeSettings() {
    viewModelScope.launch {
      settingsRepo.configFlow.collectLatest { cfg ->
        val occ = (_uiState.value.haosState as? SourceState.Online)?.data?.isOccupied
        val decision = BrightnessScheduler.decide(
          autoScheduleEnabled = cfg.autoBrightnessSchedule,
          userKeepScreenOn = cfg.keepScreenOn,
          haosOccupied = occ,
          config = cfg
        )
        _uiState.update { it.copy(config = cfg, brightnessDecision = decision) }
        rebuildAgenda(cfg, cachedIcsEvents)
        pcClient.start(viewModelScope, cfg.pcHost, cfg.pcPort, cfg.pcAutoDiscover)
        haosClient.start(
          viewModelScope,
          HaosWatchConfig(
            baseUrl = cfg.haosBaseUrl,
            token = cfg.haosToken,
            controlEntityIds = cfg.haosEntityIds.split(',', '，', ';').map { it.trim() }.filter { it.isNotEmpty() },
            tempEntityId = cfg.haosTempEntityId,
            humidityEntityId = cfg.haosHumidityEntityId,
            occupancyEntityId = cfg.haosOccupancyEntityId,
            chargerSwitchId = cfg.haosChargerSwitchId
          )
        )
        restartPolling(cfg)
        restartPhotoLoop(cfg)
        restartIcsSync(cfg)
      }
    }
  }

  private fun restartPolling(cfg: FramePadConfig) {
    pollJob?.cancel()
    pollJob = viewModelScope.launch {
      while (isActive) {
        pollOnce(cfg)
        delay(cfg.pollIntervalSec.coerceIn(2, 60) * 1000L)
      }
    }
  }

  private fun restartPhotoLoop(cfg: FramePadConfig) {
    photoJob?.cancel()
    photoJob = viewModelScope.launch {
      val lib = photoClient.loadCatalog(
        protocol = cfg.photoProtocol,
        baseUrl = cfg.photoSourceUrl,
        username = cfg.photoUsername,
        passwordOrApiKey = cfg.photoPassword,
        sortOrder = cfg.photoSortOrder,
        localScanner = { LocalPhotoScanner.scan(getApplication()) }
      )
      _uiState.update { it.copy(photoLibrary = lib, photoIndex = 0) }
      while (isActive) {
        delay(cfg.photoIntervalSec.coerceIn(5, 300) * 1000L)
        val cur = _uiState.value
        if (!cur.photoPaused && cur.photoLibrary.items.size > 1) {
          _uiState.update { it.copy(photoIndex = (it.photoIndex + 1) % it.photoLibrary.items.size) }
        }
      }
    }
  }

  private fun restartIcsSync(cfg: FramePadConfig) {
    icsJob?.cancel()
    icsJob = viewModelScope.launch {
      while (isActive) {
        cachedIcsEvents = CalendarSummary.fetchIcsEvents(cfg.icsUrl)
        rebuildAgenda(cfg, cachedIcsEvents)
        delay(30 * 60 * 1000L)
      }
    }
  }

  private fun rebuildAgenda(cfg: FramePadConfig, icsEvents: List<AgendaEvent>) {
    val customRecords = decodeCustomEvents(cfg.customEventsJson)
    val customAgenda = CalendarSummary.customRecordsToAgenda(customRecords)
    val merged = (customAgenda + icsEvents + CalendarSummary.upcomingBuiltInCountdowns())
      .sortedBy { it.daysRemaining }
    _uiState.update { it.copy(agendaEvents = merged) }
  }

  private fun decodeCustomEvents(rawJson: String): List<CustomEventRecord> {
    return runCatching { json.decodeFromString<List<CustomEventRecord>>(rawJson) }.getOrDefault(emptyList())
  }

  private fun evaluateBatteryProtection() {
    val st = _uiState.value
    val cfg = st.config
    if (!cfg.batteryProtectionEnabled || cfg.haosChargerSwitchId.isBlank()) return
    val haos = (st.haosState as? SourceState.Online)?.data ?: return
    val pct = st.battery.levelPercent
    if (pct !in 0..100) return

    val nowMs = System.currentTimeMillis()
    if (nowMs - lastBatteryActionMs < 60_000L) return

    val switchOn = haos.chargerSwitchState?.equals("on", ignoreCase = true)
    if (pct <= cfg.batteryMinPct && switchOn == false) {
      haosClient.callService(cfg.haosChargerSwitchId, "switch", "turn_on")
      lastBatteryActionMs = nowMs
    } else if (pct >= cfg.batteryMaxPct && switchOn == true) {
      haosClient.callService(cfg.haosChargerSwitchId, "switch", "turn_off")
      lastBatteryActionMs = nowMs
    }
  }

  fun refreshNow() {
    val cfg = _uiState.value.config
    viewModelScope.launch {
      _uiState.update { it.copy(isRefreshing = true) }
      pollOnce(cfg)
      _uiState.update { it.copy(isRefreshing = false, feedbackMessage = "已刷新全部数据源与图库") }
    }
    restartPhotoLoop(cfg)
    restartIcsSync(cfg)
  }

  fun refreshPhotosOnly() {
    restartPhotoLoop(_uiState.value.config)
    showFeedback("正在重新扫描照片库...")
  }

  fun runDiagnostics() {
    val cfg = _uiState.value.config
    viewModelScope.launch {
      _uiState.update { it.copy(isRunningDiagnostics = true) }
      val results = DiagnosticsRunner.runAll(cfg)
      _uiState.update { it.copy(diagnostics = results, isRunningDiagnostics = false) }
    }
  }

  private suspend fun pollOnce(cfg: FramePadConfig) {
    val prevOmv = (_uiState.value.omvState as? SourceState.Online)?.data
      ?: (_uiState.value.omvState as? SourceState.Offline)?.lastData
    val prevOmvAt = (_uiState.value.omvState as? SourceState.Online)?.updatedAtMs
      ?: (_uiState.value.omvState as? SourceState.Offline)?.lastUpdatedAtMs

    val prevPve = (_uiState.value.pveState as? SourceState.Online)?.data
      ?: (_uiState.value.pveState as? SourceState.Offline)?.lastData
    val prevPveAt = (_uiState.value.pveState as? SourceState.Online)?.updatedAtMs
      ?: (_uiState.value.pveState as? SourceState.Offline)?.lastUpdatedAtMs

    val omvRes = omvClient.fetchOnce(cfg.omvBaseUrl, cfg.omvWorkbenchUrl, prevOmv, prevOmvAt)
    val pveRes = pveClient.fetchOnce(
      cfg.pveBaseUrl, cfg.pveNode, cfg.pveToken, cfg.pveTrustSelfSigned, prevPve, prevPveAt
    )

    _uiState.update { cur ->
      val nextOmvHist = if (omvRes is SourceState.Online && omvRes.data.probeReady) {
        appendHistory(cur.omvCpuHistory, omvRes.data.cpuPercent.toFloat())
      } else {
        cur.omvCpuHistory
      }
      val nextPveHist = if (pveRes is SourceState.Online) {
        appendHistory(cur.pveCpuHistory, pveRes.data.avgCpuPercent.toFloat())
      } else {
        cur.pveCpuHistory
      }
      cur.copy(
        omvState = omvRes,
        pveState = pveRes,
        omvCpuHistory = nextOmvHist,
        pveCpuHistory = nextPveHist
      )
    }
  }

  private fun appendHistory(existing: List<Float>, nextVal: Float): List<Float> {
    val updated = existing + nextVal.coerceIn(0f, 100f)
    return if (updated.size > 30) updated.drop(updated.size - 30) else updated
  }

  fun nextPhoto() {
    val size = _uiState.value.photoLibrary.items.size
    if (size > 0) {
      _uiState.update { it.copy(photoIndex = (it.photoIndex + 1) % size) }
    } else {
      _uiState.update { it.copy(ambientThemeIndex = (it.ambientThemeIndex + 1) % 4) }
    }
  }

  fun prevPhoto() {
    val size = _uiState.value.photoLibrary.items.size
    if (size > 0) {
      _uiState.update { it.copy(photoIndex = (it.photoIndex - 1 + size) % size) }
    } else {
      _uiState.update { it.copy(ambientThemeIndex = (it.ambientThemeIndex + 3) % 4) }
    }
  }

  fun togglePhotoPause() {
    _uiState.update { it.copy(photoPaused = !it.photoPaused, showPhotoExifOverlay = !it.photoPaused) }
  }

  fun sendPcCommand(cmd: String) {
    val sent = pcClient.sendCommand(cmd)
    showFeedback(if (sent) "已向 PC 发送指令：$cmd" else "PC 未连接，指令发送失败")
  }

  fun toggleHaosEntity(entityId: String) {
    haosClient.toggleEntity(entityId)
  }

  fun togglePinHaosEntity(entityId: String) {
    val currentIds = _uiState.value.config.haosEntityIds
      .split(',', '，', ';')
      .map { it.trim() }
      .filter { it.isNotEmpty() }
      .toMutableList()
    val added = if (entityId in currentIds) {
      currentIds.remove(entityId)
      false
    } else {
      currentIds.add(entityId)
      true
    }
    updateConfig(_uiState.value.config.copy(haosEntityIds = currentIds.joinToString(",")))
    showFeedback(if (added) "已固定到底部快捷栏：$entityId" else "已从底部快捷栏移除：$entityId")
  }

  fun addCustomEvent(title: String, isoDate: String, timeLabel: String = "全天") {
    val cleanTitle = title.trim()
    val cleanDate = isoDate.trim()
    if (cleanTitle.isEmpty()) {
      showFeedback("请输入日程名称")
      return
    }
    val validDate = runCatching { java.time.LocalDate.parse(cleanDate) }.getOrNull()
    if (validDate == null) {
      showFeedback("日期格式需为 YYYY-MM-DD（如 2026-12-31）")
      return
    }
    val list = decodeCustomEvents(_uiState.value.config.customEventsJson).toMutableList()
    list.add(CustomEventRecord(UUID.randomUUID().toString(), cleanTitle, validDate.toString(), timeLabel.ifBlank { "全天" }))
    val encoded = json.encodeToString(list)
    updateConfig(_uiState.value.config.copy(customEventsJson = encoded))
    showFeedback("已添加日程：$cleanTitle")
  }

  fun deleteCustomEvent(id: String) {
    val list = decodeCustomEvents(_uiState.value.config.customEventsJson).filterNot { it.id == id }
    val encoded = json.encodeToString(list)
    updateConfig(_uiState.value.config.copy(customEventsJson = encoded))
    showFeedback("已删除自定义日程")
  }

  fun setManualBrightness(fraction: Float?) {
    _uiState.update { it.copy(manualBrightnessOverride = fraction) }
  }

  fun updateConfig(updated: FramePadConfig) {
    viewModelScope.launch {
      settingsRepo.updateConfig { updated }
      showFeedback("配置已保存")
    }
  }

  fun togglePureFrameMode() {
    _uiState.update { it.copy(pureFrameMode = !it.pureFrameMode) }
  }

  fun toggleConfigWebServer() {
    if (configWebServer.isRunning) {
      configWebServer.stop()
      _uiState.update { it.copy(configServerUrl = null) }
    } else {
      val url = configWebServer.start(viewModelScope)
      _uiState.update { it.copy(configServerUrl = url) }
    }
  }

  fun clearFeedback() {
    _uiState.update { it.copy(feedbackMessage = null) }
  }

  private fun showFeedback(msg: String) {
    _uiState.update { it.copy(feedbackMessage = msg) }
  }

  override fun onCleared() {
    super.onCleared()
    batteryMonitor.stop()
    pollJob?.cancel()
    photoJob?.cancel()
    icsJob?.cancel()
    pcClient.stop()
    haosClient.stop()
    configWebServer.stop()
  }
}
