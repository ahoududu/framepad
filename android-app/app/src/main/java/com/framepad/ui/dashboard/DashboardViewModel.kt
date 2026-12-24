package com.framepad.ui.dashboard

import android.app.Application
import android.media.MediaPlayer
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.framepad.data.calendar.AgendaEvent
import com.framepad.data.calendar.CalendarSummary
import com.framepad.data.calendar.ClockCalendarInfo
import com.framepad.data.calendar.CustomEventRecord
import com.framepad.data.calendar.EventRepeatRule
import com.framepad.data.haos.ApplianceAutomationRule
import com.framepad.data.haos.HaosClient
import com.framepad.data.haos.HaosLogEntry
import com.framepad.data.haos.HaosOverview
import com.framepad.data.haos.HaosTempHistoryData
import com.framepad.data.haos.HaosWatchConfig
import com.framepad.data.haos.LearnedHaosSchema
import com.framepad.data.haos.PowerTopologyConfig
import com.framepad.data.network.DiagnosticsRunner
import com.framepad.data.network.ProbeDiagnosticResult
import com.framepad.data.network.WolSender
import com.framepad.data.omv.OmvClient
import com.framepad.data.omv.OmvOverview
import com.framepad.data.pc.PcMetrics
import com.framepad.data.pc.PcMetricsClient
import com.framepad.data.pc.SourceState
import com.framepad.data.photo.BgmTrack
import com.framepad.data.photo.CityFootprint
import com.framepad.data.photo.LocalPhotoScanner
import com.framepad.data.photo.MediaType
import com.framepad.data.photo.PhotoFlaggedItem
import com.framepad.data.photo.PhotoFrameStyle
import com.framepad.data.photo.PhotoItem
import com.framepad.data.photo.PhotoLibraryState
import com.framepad.data.photo.PhotoPinNotice
import com.framepad.data.photo.PhotoProtocol
import com.framepad.data.photo.PhotoSortOrder
import com.framepad.data.photo.PhotoSourceClient
import com.framepad.data.photo.PhotoStoryItem
import com.framepad.data.photo.PhotoTimelineBucket
import com.framepad.data.photo.PhotoTransitionStyle
import com.framepad.data.pve.PveClient
import com.framepad.data.pve.PveOverview
import com.framepad.data.settings.LayoutConfigHelper
import com.framepad.data.settings.LayoutPreset
import com.framepad.data.settings.ConfigWebServer
import com.framepad.data.settings.DashboardLayoutMode
import com.framepad.data.settings.FamilyNoteDto
import com.framepad.data.settings.FramePadConfig
import com.framepad.data.settings.HeartbeatPayload
import com.framepad.data.settings.ServerDeviceProfile
import com.framepad.data.settings.ServerSyncClient
import com.framepad.data.settings.SettingsRepository
import com.framepad.service.BatteryMonitor
import com.framepad.service.BatteryStatus
import com.framepad.service.BrightnessScheduler
import com.framepad.service.LauncherModeHelper
import com.framepad.service.PhotoOccupancyPauseTracker
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class HomeEventAlert(
  val id: String,
  val title: String,
  val detail: String,
  val severity: String = "info" // info, warn, urgent
)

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
  val availablePhotoGroups: List<String> = emptyList(),
  val videoCount: Int = 0,
  val favoritePhotoUrls: Set<String> = emptySet(),
  val timerRemainingSec: Int = 0,
  val timerTotalSec: Int = 0,
  val timerLabel: String = "",
  val timerRunning: Boolean = false,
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
  val floatingHudHidden: Boolean = false,
  val widgetRotateTick: Int = 0,
  val nightClockMode: Boolean = false,
  val cleanLockSecondsLeft: Int = 0,
  val launcherModeEnabled: Boolean = false,
  val isRefreshing: Boolean = false,
  val diagnostics: List<ProbeDiagnosticResult> = emptyList(),
  val isRunningDiagnostics: Boolean = false,
  val configServerUrl: String? = null,
  val tempHistory: HaosTempHistoryData? = null,
  val isLoadingTempHistory: Boolean = false,
  val familyNotes: List<FamilyNoteDto> = emptyList(),
  val dismissedNoteIds: Set<String> = emptySet(),
  val cachedCities: List<CityFootprint> = emptyList(),
  val pinnedPhotoNotice: PhotoPinNotice? = null,
  val photoStories: List<PhotoStoryItem> = emptyList(),
  val timelineBuckets: List<PhotoTimelineBucket> = emptyList(),
  val timelineItems: List<PhotoItem> = emptyList(),
  val timelineTotal: Int = 0,
  val isLoadingTimeline: Boolean = false,
  val flaggedNonScenic: List<PhotoFlaggedItem> = emptyList(),
  val bgmTracks: List<BgmTrack> = emptyList(),
  val autoPausedByUnoccupied: Boolean = false,
  val activeHomeAlert: HomeEventAlert? = null,
  val doorbellCameraName: String? = null,
  val applianceRules: List<ApplianceAutomationRule> = emptyList(),
  val haosAssistReply: String? = null,
  val isLoadingAssist: Boolean = false,
  val haosLogbook: List<HaosLogEntry> = emptyList(),
  val isLoadingLogbook: Boolean = false,
  val feedbackMessage: String? = null
) {
  val currentPhoto: PhotoItem?
    get() = photoLibrary.items.getOrNull(photoIndex.coerceIn(0, (photoLibrary.items.size - 1).coerceAtLeast(0)))

  val isPhotoEffectivelyPaused: Boolean
    get() = photoPaused || autoPausedByUnoccupied

  val effectiveBrightness: Float
    get() = if (nightClockMode) (config.nightBrightnessPct.coerceIn(3, 50) / 100f) else (manualBrightnessOverride ?: brightnessDecision.brightnessFraction)
}

class DashboardViewModel(application: Application) : AndroidViewModel(application) {
  private val settingsRepo = SettingsRepository(application)
  private val pcClient = PcMetricsClient()
  private val pveClient = PveClient()
  private val omvClient = OmvClient()
  private val haosClient = HaosClient()
  private val photoClient = PhotoSourceClient()
  private val serverSyncClient = ServerSyncClient()
  private val json = Json { ignoreUnknownKeys = true; isLenient = true }

  private val _uiState = MutableStateFlow(DashboardUiState())
  val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

  private val configWebServer = ConfigWebServer(
    getConfig = { _uiState.value.config },
    saveConfig = { newCfg -> settingsRepo.updateConfig { newCfg } },
    getHaosOverview = { (_uiState.value.haosState as? SourceState.Online)?.data },
    onCommand = { cmd, _ -> viewModelScope.launch { executeRemoteCommand(cmd) } }
  )

  private val batteryMonitor = BatteryMonitor(application) { status ->
    _uiState.update { it.copy(battery = status) }
    evaluateBatteryProtection()
  }

  private var pollJob: Job? = null
  private var photoJob: Job? = null
  private var photoMetaPrefetchJob: Job? = null
  private var icsJob: Job? = null
  private val photoMetaCache = ConcurrentHashMap<String, PhotoSourceClient.PhotoMetaDto>()
  private var widgetRotateJob: Job? = null
  private var timerJob: Job? = null
  private var cleanLockJob: Job? = null
  private var serverSyncJob: Job? = null
  private var lastBatteryActionMs = 0L
  private var cachedIcsEvents: List<AgendaEvent> = emptyList()
  private var consecutivePhotoErrors = 0
  private var lastPhotoErrorToastMs = 0L
  private var manualNightClockOverride: Boolean? = null
  private var manualOverrideNightWindow: Boolean? = null
  private var unoccupiedSinceMs: Long? = null
  private var autoNightByUnoccupied: Boolean = false
  private var lastPcKey: String? = null
  private var lastHaosKey: String? = null
  private var lastPowerTopologyJson: String? = null
  private var lastLearnedSchemaJson: String? = null
  private var lastPollKey: String? = null
  private var lastPhotoKey: String? = null
  private var lastPhotoSourceKey: String? = null
  private val recentPlayedLock = Any()
  private val recentPlayedSet = LinkedHashSet<String>()
  @Volatile
  private var isRollingNextBatch = false
  private var lastIcsKey: String? = null
  private var lastSyncKey: String? = null
  private var prevWasherState: String? = null
  private var prevPrinterState: String? = null
  private var prevUpsState: String? = null
  private var prevDoorbellTriggered: Boolean? = null
  private var lastRainWinAlertMs: Long = 0L
  private var doorbellAutoCloseJob: Job? = null
  private var ruleCountdownJob: Job? = null
  private var timelineJob: Job? = null
  private val prevWatchedEntityStates = ConcurrentHashMap<String, String>()
  private val lastRuleFiredMs = ConcurrentHashMap<String, Long>()
  private var bgmMediaPlayer: MediaPlayer? = null
  private var activeBgmUrl: String = ""
  private var bgmTracksLoadedForSource: String = ""
  private var bgmLastAttemptMs: Long = 0L
  private var failedBgmUrl: String = ""
  private var failedBgmAtMs: Long = 0L
  private var lastServerFavs: Set<String>? = null
  private var lastServerHidden: Set<String>? = null
  private val photoOccupancyTracker = PhotoOccupancyPauseTracker()
  private var lastWelcomeOnThisDayDate: String = ""
  private var lastSeenPinKey: String = ""

  init {
    _uiState.update { it.copy(launcherModeEnabled = LauncherModeHelper.isEnabled(application)) }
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
        val nightActive = evaluateNightMode(st.config, decision, occ)
        evaluatePhotoOccupancyAndWelcome(st.config, occ)
        _uiState.update { it.copy(clock = CalendarSummary.now(), brightnessDecision = decision, nightClockMode = nightActive) }
        evaluateBgmPlayback()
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
        val nightActive = evaluateNightMode(cfg, decision, occ)
        evaluatePhotoOccupancyAndWelcome(cfg, occ)
        _uiState.update { it.copy(haosState = st, brightnessDecision = decision, nightClockMode = nightActive) }
        evaluateBatteryProtection()
        evaluateProactiveAlerts(cfg, st)
        evaluateBgmPlayback()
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
        val nightActive = evaluateNightMode(cfg, decision, occ)
        evaluatePhotoOccupancyAndWelcome(cfg, occ)
        val favSet = decodeUrlSet(cfg.photoFavoritesJson)
        val apRules = decodeApplianceRules(cfg.applianceRulesJson)
        _uiState.update {
          it.copy(
            config = cfg,
            brightnessDecision = decision,
            nightClockMode = nightActive,
            favoritePhotoUrls = favSet,
            applianceRules = apRules
          )
        }
        restartApplianceCountdownLoop(apRules)
        rebuildAgenda(cfg, cachedIcsEvents)

        val pcKey = "${cfg.pcHost}|${cfg.pcPort}|${cfg.pcAutoDiscover}"
        if (pcKey != lastPcKey) {
          lastPcKey = pcKey
          pcClient.start(viewModelScope, cfg.pcHost, cfg.pcPort, cfg.pcAutoDiscover)
        }

        val haosKey = "${cfg.haosBaseUrl}|${cfg.haosToken}|${cfg.haosEntityIds}|${cfg.haosTempEntityId}|${cfg.haosHumidityEntityId}|${cfg.haosOutdoorTempEntityId}|${cfg.haosWeatherEntityId}|${cfg.haosOccupancyEntityId}|${cfg.haosDoorbellEntityId}|${cfg.haosChargerSwitchId}"
        if (haosKey != lastHaosKey) {
          lastHaosKey = haosKey
          haosClient.start(
            viewModelScope,
            HaosWatchConfig(
              baseUrl = cfg.haosBaseUrl,
              token = cfg.haosToken,
              controlEntityIds = cfg.haosEntityIds.split(',', '，', ';').map { it.trim() }.filter { it.isNotEmpty() },
              tempEntityId = cfg.haosTempEntityId,
              humidityEntityId = cfg.haosHumidityEntityId,
              outdoorTempEntityId = cfg.haosOutdoorTempEntityId,
              weatherEntityId = cfg.haosWeatherEntityId,
              occupancyEntityId = cfg.haosOccupancyEntityId,
              chargerSwitchId = cfg.haosChargerSwitchId,
              doorbellEntityId = cfg.haosDoorbellEntityId,
              powerTopologyJson = cfg.powerTopologyJson,
              learnedSchemaJson = cfg.haosLearnedSchemaJson
            )
          )
          lastPowerTopologyJson = cfg.powerTopologyJson
          lastLearnedSchemaJson = cfg.haosLearnedSchemaJson
        } else {
          if (cfg.powerTopologyJson != lastPowerTopologyJson) {
            lastPowerTopologyJson = cfg.powerTopologyJson
            haosClient.updatePowerTopology(cfg.powerTopologyJson)
          }
          if (cfg.haosLearnedSchemaJson != lastLearnedSchemaJson) {
            lastLearnedSchemaJson = cfg.haosLearnedSchemaJson
            haosClient.updateLearnedSchema(cfg.haosLearnedSchemaJson)
          }
        }

        val pollKey = "${cfg.omvBaseUrl}|${cfg.omvWorkbenchUrl}|${cfg.pveBaseUrl}|${cfg.pveNode}|${cfg.pveToken}|${cfg.pveTrustSelfSigned}|${cfg.pollIntervalSec}"
        if (pollKey != lastPollKey) {
          lastPollKey = pollKey
          restartPolling(cfg)
        }

        val filterNorm = resolveEffectivePhotoFilter(cfg)
        val favKey = if (isFavoritesFilter(filterNorm)) cfg.photoFavoritesJson else ""
        val photoKey = "${cfg.photoProtocol}|${cfg.photoSourceUrl}|${cfg.photoUsername}|${cfg.photoPassword}|${cfg.photoSortOrder}|${cfg.photoIntervalSec}|${cfg.photoIncludeVideos}|${cfg.photoVideoMaxSec}|$filterNorm|$favKey|${cfg.photoHiddenUrlsJson}|${cfg.photoFilterNonScenic}|${cfg.photoCollapseBursts}|${cfg.photoOnThisDayWindowDays}|${cfg.photoAutoCollage}"
        if (photoKey != lastPhotoKey) {
          lastPhotoKey = photoKey
          restartPhotoLoop(cfg)
        }
        evaluateBgmPlayback()

        val icsKey = cfg.icsUrl
        if (icsKey != lastIcsKey) {
          lastIcsKey = icsKey
          restartIcsSync(cfg)
        }

        val syncKey = "${cfg.serverSyncEnabled}|${cfg.serverSyncUrl}|${cfg.serverDeviceId}|${cfg.serverSyncToken}"
        if (syncKey != lastSyncKey) {
          lastSyncKey = syncKey
          restartServerSyncLoop(cfg)
        }

        restartWidgetRotation(cfg)
      }
    }
  }

  private fun restartWidgetRotation(cfg: FramePadConfig) {
    widgetRotateJob?.cancel()
    val needsRotate = cfg.stackedAutoRotateEnabled || (cfg.layoutMode == DashboardLayoutMode.FLOATING && cfg.floatingAutoRotate)
    if (!needsRotate) return
    val intervalMs = cfg.widgetRotateIntervalSec.coerceIn(3, 60) * 1000L
    widgetRotateJob = viewModelScope.launch {
      while (isActive) {
        delay(intervalMs)
        _uiState.update { it.copy(widgetRotateTick = it.widgetRotateTick + 1) }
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

  private fun resolvePhotoClientId(cfg: FramePadConfig): String =
    cfg.serverDeviceId.ifBlank { android.os.Build.MODEL.orEmpty() }.ifBlank { "framepad" }

  private fun recordPhotoShown(url: String?) {
    if (url.isNullOrBlank()) return
    synchronized(recentPlayedLock) {
      recentPlayedSet.remove(url)
      recentPlayedSet.add(url)
      while (recentPlayedSet.size > 2500) {
        val it = recentPlayedSet.iterator()
        if (!it.hasNext()) break
        it.next()
        it.remove()
      }
    }
  }

  private fun resolveEffectivePhotoFilter(cfg: FramePadConfig): String {
    val raw = cfg.photoFilterText.trim()
    if (raw.isNotEmpty()) return raw
    if (cfg.guestLockEnabled && cfg.photoGuestSafeMode && decodeUrlSet(cfg.photoFavoritesJson).isNotEmpty()) {
      return "★"
    }
    return ""
  }

  private fun buildPhotoAuthHeaders(cfg: FramePadConfig): Map<String, String> =
    if (cfg.photoUsername.isNotBlank() || cfg.photoPassword.isNotBlank()) {
      mapOf("Authorization" to okhttp3.Credentials.basic(cfg.photoUsername, cfg.photoPassword))
    } else {
      emptyMap()
    }

  private fun pairSameStoryPortraits(items: List<PhotoItem>): List<PhotoItem> {
    if (items.size < 3) return items
    val out = ArrayList<PhotoItem>(items.size)
    val pool = items.toMutableList()
    while (pool.isNotEmpty()) {
      val head = pool.removeAt(0)
      out.add(head)
      if (head.mediaType == MediaType.IMAGE && head.isPortrait && pool.isNotEmpty()) {
        val headDay = head.capturedAt.take(10)
        val matchIdx = pool.indexOfFirst { cand ->
          cand.mediaType == MediaType.IMAGE && cand.isPortrait && (
            (headDay.length == 10 && cand.capturedAt.startsWith(headDay)) ||
              (head.locationName.isNotBlank() && cand.locationName == head.locationName)
            )
        }.let { idx ->
          if (idx >= 0) idx else pool.indexOfFirst { it.mediaType == MediaType.IMAGE && it.isPortrait }
        }
        if (matchIdx >= 0 && matchIdx < 24) {
          out.add(pool.removeAt(matchIdx))
        }
      }
    }
    return out
  }

  private fun applyCatalogFiltersAndEnrich(
    cfg: FramePadConfig,
    lib: PhotoLibraryState,
    preferFresh: Boolean
  ): Triple<PhotoLibraryState, List<String>, Int> {
    val filterText = resolveEffectivePhotoFilter(cfg)
    val hiddenSet = decodeUrlSet(cfg.photoHiddenUrlsJson)
    val favSet = _uiState.value.favoritePhotoUrls + decodeUrlSet(cfg.photoFavoritesJson)
    var items = lib.items
    var emptyMsg = lib.statusMessage
    if (hiddenSet.isNotEmpty() && items.isNotEmpty()) {
      items = items.filterNot { it.url in hiddenSet }
      if (items.isEmpty()) emptyMsg = "媒体均已被屏蔽"
    }
    val groups = items
      .map { it.subtitle.trim() }
      .filter { it.isNotEmpty() }
      .groupingBy { it }
      .eachCount()
      .entries
      .sortedByDescending { it.value }
      .map { it.key }
      .take(12)
    val totalVideoCount = items.count { it.mediaType == MediaType.VIDEO }

    if (items.isNotEmpty() && filterText.isNotEmpty()) {
      items = if (isFavoritesFilter(filterText)) {
        val matched = items.filter { it.isFavorite || it.url in favSet }
        if (matched.isEmpty()) emptyMsg = "收藏夹为空，点击照片上的 ★ 即可收藏"
        matched
      } else if (filterText.equals("type:video", ignoreCase = true) || filterText == "仅视频") {
        val matched = items.filter { it.mediaType == MediaType.VIDEO }
        if (matched.isEmpty()) emptyMsg = "当前媒体库中暂无视频文件"
        matched
      } else if (PhotoSourceClient.isOnThisDayFilter(filterText)) {
        val today = java.time.LocalDate.now()
        val winDays = cfg.photoOnThisDayWindowDays.coerceIn(0, 15)
        val matched = items.filter {
          PhotoSourceClient.isOnThisDayMatch(it.capturedAt, today, winDays) ||
            PhotoSourceClient.isOnThisDayMatch(it.url, today, winDays)
        }
        if (matched.isEmpty()) emptyMsg = "近 $winDays 天窗口内暂无历年同日照片"
        matched
      } else if (filterText.startsWith("ym:", ignoreCase = true)) {
        val body = filterText.substring(3).trim()
        val ym = body.substringBefore("|loc:").trim()
        val loc = if ("|loc:" in body) body.substringAfter("|loc:").trim() else ""
        val matched = items.filter {
          val okYm = ym.isEmpty() || it.capturedAt.startsWith(ym) || it.url.contains(ym.replace("-", "/")) || it.url.contains(ym.replace("-", ""))
          val okLoc = loc.isEmpty() || it.locationName.contains(loc, true) || it.url.contains(loc, true)
          okYm && okLoc
        }
        if (matched.isEmpty()) emptyMsg = "未找到「$body」专题媒体"
        matched
      } else if (filterText.startsWith("loc:", ignoreCase = true)) {
        val city = filterText.drop(4).trim()
        val matched = if (city.isEmpty()) items else items.filter {
          it.locationName.contains(city, ignoreCase = true) ||
            it.subtitle.contains(city, ignoreCase = true) ||
            it.url.contains(city, ignoreCase = true)
        }
        if (matched.isEmpty()) emptyMsg = "未找到拍摄于「$city」的照片"
        matched
      } else {
        val matched = items.filter {
          it.title.contains(filterText, ignoreCase = true) ||
            it.subtitle.contains(filterText, ignoreCase = true) ||
            it.url.contains(filterText, ignoreCase = true) ||
            it.locationName.contains(filterText, ignoreCase = true) ||
            it.capturedAt.contains(filterText, ignoreCase = true) ||
            it.caption.contains(filterText, ignoreCase = true)
        }
        if (matched.isEmpty()) emptyMsg = "未找到匹配「$filterText」的媒体"
        matched
      }
    }

    if (preferFresh && items.size > 20) {
      val unseen = synchronized(recentPlayedLock) {
        items.filterNot { it.url in recentPlayedSet }
      }
      if (unseen.size >= 15) {
        items = unseen
      } else if (unseen.isNotEmpty()) {
        val unseenSet = unseen.map { it.url }.toHashSet()
        items = unseen + items.filterNot { it.url in unseenSet }
      }
    }
    var enriched = enrichFromMetaCache(items).map { item ->
      if (!item.isFavorite && item.url in favSet) item.copy(isFavorite = true) else item
    }
    if (cfg.photoAutoCollage) {
      enriched = pairSameStoryPortraits(enriched)
    }
    val pin = lib.pinned
    if (pin != null && pin.mediaUrl.isNotBlank()) {
      val pinTitle = pin.mediaRel.substringAfterLast('/').ifBlank { "置顶推荐照片" }
      val pinItem = PhotoItem(
        id = pin.mediaUrl,
        url = pin.mediaUrl,
        title = pinTitle,
        subtitle = "📌 ${pin.sender} 推送置顶",
        headers = buildPhotoAuthHeaders(cfg),
        caption = pin.caption,
        isFavorite = true,
        relPath = pin.mediaRel
      )
      enriched = listOf(pinItem) + enriched.filterNot { it.url == pin.mediaUrl }
    }
    return Triple(lib.copy(items = enriched, statusMessage = emptyMsg), groups, totalVideoCount)
  }

  private fun restartPhotoLoop(cfg: FramePadConfig) {
    photoJob?.cancel()
    val filterText = resolveEffectivePhotoFilter(cfg)
    val sourceKey = "${cfg.photoProtocol}|${cfg.photoSourceUrl}|${cfg.photoUsername}|${cfg.photoPassword}|${cfg.photoSortOrder}|${cfg.photoIncludeVideos}|$filterText|${cfg.photoFilterNonScenic}|${cfg.photoCollapseBursts}"
    val clientId = resolvePhotoClientId(cfg)
    photoJob = viewModelScope.launch {
      var lib = photoClient.loadCatalog(
        protocol = cfg.photoProtocol,
        baseUrl = cfg.photoSourceUrl,
        username = cfg.photoUsername,
        passwordOrApiKey = cfg.photoPassword,
        sortOrder = cfg.photoSortOrder,
        includeVideos = cfg.photoIncludeVideos,
        filterText = filterText,
        clientId = clientId,
        preferRichFeed = true,
        filterNonScenic = cfg.photoFilterNonScenic,
        collapseBursts = cfg.photoCollapseBursts,
        onThisDayWindowDays = cfg.photoOnThisDayWindowDays,
        localScanner = { LocalPhotoScanner.scan(getApplication()) }
      )
      if (lib.items.isEmpty() && lib.statusMessage.contains("失败") && cfg.photoSourceUrl.isNotBlank() && cfg.photoProtocol != PhotoProtocol.LOCAL_DEVICE && filterText.isEmpty()) {
        if (_uiState.value.photoLibrary.items.isNotEmpty() && lastPhotoSourceKey == sourceKey) {
          lib = _uiState.value.photoLibrary
        } else {
          _uiState.update { it.copy(photoLibrary = lib, photoIndex = 0) }
          var retryDelayMs = 5_000L
          while (isActive && lib.items.isEmpty()) {
            delay(retryDelayMs)
            if (!isActive) break
            lib = photoClient.loadCatalog(
              protocol = cfg.photoProtocol,
              baseUrl = cfg.photoSourceUrl,
              username = cfg.photoUsername,
              passwordOrApiKey = cfg.photoPassword,
              sortOrder = cfg.photoSortOrder,
              includeVideos = cfg.photoIncludeVideos,
              filterText = filterText,
              clientId = clientId,
              preferRichFeed = true,
              filterNonScenic = cfg.photoFilterNonScenic,
              collapseBursts = cfg.photoCollapseBursts,
              onThisDayWindowDays = cfg.photoOnThisDayWindowDays,
              localScanner = { LocalPhotoScanner.scan(getApplication()) }
            )
            if (lib.items.isEmpty()) {
              _uiState.update { it.copy(photoLibrary = lib) }
              retryDelayMs = (retryDelayMs + 5_000L).coerceAtMost(30_000L)
            }
          }
        }
      }
      if (cfg.photoSyncServerState && cfg.photoProtocol == PhotoProtocol.HTTP_INDEX && cfg.photoSourceUrl.isNotBlank()) {
        syncPhotoSharedStateFromServer(cfg)
      }
      val (enrichedLib, groups, totalVideoCount) = applyCatalogFiltersAndEnrich(cfg, lib, preferFresh = true)
      if (enrichedLib.items.isNotEmpty() || lastPhotoSourceKey != sourceKey) {
        lastPhotoSourceKey = sourceKey
        _uiState.update { cur ->
          val pin = enrichedLib.pinned
          val pinChanged = pin != null && "${pin.mediaUrl}|${pin.expiresAtSec}" != lastSeenPinKey
          if (pinChanged) {
            lastSeenPinKey = "${pin.mediaUrl}|${pin.expiresAtSec}"
          }
          val keepIndex = if (pinChanged) {
            0
          } else if (enrichedLib.items.size == cur.photoLibrary.items.size && cur.photoLibrary.items.isNotEmpty()) {
            cur.photoIndex.coerceIn(0, enrichedLib.items.size - 1)
          } else 0
          cur.copy(
            photoLibrary = enrichedLib,
            photoIndex = keepIndex,
            availablePhotoGroups = groups,
            videoCount = totalVideoCount,
            pinnedPhotoNotice = enrichedLib.pinned
          )
        }
        recordPhotoShown(_uiState.value.currentPhoto?.url)
        scheduleMetaPrefetch()
        evaluateBgmPlayback()
      } else {
        _uiState.update { it.copy(availablePhotoGroups = groups, videoCount = totalVideoCount, pinnedPhotoNotice = enrichedLib.pinned) }
      }
      consecutivePhotoErrors = 0
      var lastObservedIdx = -1
      var elapsedMs = 0L
      while (isActive) {
        delay(1_000L)
        val cur = _uiState.value
        if (cur.photoLibrary.items.size <= 1 || cur.isPhotoEffectivelyPaused || cur.nightClockMode) continue
        if (cur.photoIndex != lastObservedIdx) {
          lastObservedIdx = cur.photoIndex
          elapsedMs = 0L
          recordPhotoShown(cur.currentPhoto?.url)
          scheduleMetaPrefetch()
          evaluateBgmPlayback()
          continue
        }
        elapsedMs += 1_000L
        val isVideo = cur.currentPhoto?.mediaType == MediaType.VIDEO
        val limitMs = if (isVideo) {
          if (cfg.photoVideoMaxSec <= 0) Long.MAX_VALUE else cfg.photoVideoMaxSec.coerceIn(10, 300) * 1000L
        } else {
          cfg.photoIntervalSec.coerceIn(5, 300) * 1000L
        }
        if (elapsedMs >= limitMs) {
          elapsedMs = 0L
          val total = cur.photoLibrary.items.size
          val curItem = cur.currentPhoto
          val next1 = cur.photoLibrary.items.getOrNull((cur.photoIndex + 1) % total)
          val next2 = cur.photoLibrary.items.getOrNull((cur.photoIndex + 2) % total)
          val isDual = cfg.photoAutoCollage && total > 2 &&
            curItem?.mediaType == MediaType.IMAGE && curItem.isPortrait &&
            next1?.mediaType == MediaType.IMAGE && next1.isPortrait
          val isTriple = isDual && total > 3 &&
            next2?.mediaType == MediaType.IMAGE && next2.isPortrait &&
            curItem != null && curItem.capturedAt.length >= 10 && next2.capturedAt.startsWith(curItem.capturedAt.take(10))
          val step = if (isTriple) 3 else if (isDual) 2 else 1
          val nextRaw = cur.photoIndex + step
          val nextIdx = nextRaw % total
          if (nextRaw >= total && total >= 20 && cfg.photoSortOrder == PhotoSortOrder.SHUFFLE &&
            cfg.photoProtocol in setOf(PhotoProtocol.HTTP_INDEX, PhotoProtocol.IMMICH)
          ) {
            loadNextPhotoBatch(silent = true)
          } else {
            _uiState.update { it.copy(photoIndex = nextIdx) }
            recordPhotoShown(_uiState.value.currentPhoto?.url)
            scheduleMetaPrefetch()
            evaluateBgmPlayback()
          }
        }
      }
    }
  }

  fun loadNextPhotoBatch(silent: Boolean = false) {
    if (isRollingNextBatch) return
    val cfg = _uiState.value.config
    if (cfg.photoProtocol == PhotoProtocol.LOCAL_DEVICE) {
      refreshPhotosOnly()
      return
    }
    isRollingNextBatch = true
    viewModelScope.launch {
      try {
        val rawLib = photoClient.loadCatalog(
          protocol = cfg.photoProtocol,
          baseUrl = cfg.photoSourceUrl,
          username = cfg.photoUsername,
          passwordOrApiKey = cfg.photoPassword,
          sortOrder = cfg.photoSortOrder,
          includeVideos = cfg.photoIncludeVideos,
          filterText = resolveEffectivePhotoFilter(cfg),
          clientId = resolvePhotoClientId(cfg),
          preferRichFeed = true,
          filterNonScenic = cfg.photoFilterNonScenic,
          collapseBursts = cfg.photoCollapseBursts,
          onThisDayWindowDays = cfg.photoOnThisDayWindowDays,
          localScanner = null
        )
        val (enrichedLib, groups, totalVideoCount) = applyCatalogFiltersAndEnrich(cfg, rawLib, preferFresh = true)
        if (enrichedLib.items.isNotEmpty()) {
          _uiState.update { cur ->
            cur.copy(
              photoLibrary = enrichedLib,
              photoIndex = 0,
              availablePhotoGroups = groups,
              videoCount = totalVideoCount
            )
          }
          recordPhotoShown(_uiState.value.currentPhoto?.url)
          scheduleMetaPrefetch()
          evaluateBgmPlayback()
          if (!silent) {
            showFeedback("🎲 已切至全新一批媒体（${enrichedLib.items.size} 项）")
          }
        } else {
          if (silent) {
            _uiState.update { cur ->
              if (cur.photoLibrary.items.isEmpty()) cur else cur.copy(photoIndex = 0)
            }
            recordPhotoShown(_uiState.value.currentPhoto?.url)
            evaluateBgmPlayback()
          } else {
            showFeedback("未能获取下一批媒体，将继续当前轮播")
          }
        }
      } finally {
        isRollingNextBatch = false
      }
    }
  }

  private fun restartIcsSync(cfg: FramePadConfig) {
    icsJob?.cancel()
    icsJob = viewModelScope.launch {
      while (isActive) {
        cachedIcsEvents = CalendarSummary.fetchIcsEvents(cfg.icsUrl)
        rebuildAgenda(_uiState.value.config, cachedIcsEvents)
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
    if (!cfg.batteryProtectionEnabled || cfg.haosChargerSwitchId.isBlank() || !st.battery.hasBattery) return
    val haos = (st.haosState as? SourceState.Online)?.data ?: return
    val pct = st.battery.levelPercent
    if (pct !in 0..100) return

    val nowMs = System.currentTimeMillis()
    if (nowMs - lastBatteryActionMs < 60_000L) return

    val rawSw = haos.chargerSwitchState?.trim()?.lowercase() ?: return
    if (rawSw == "unavailable" || rawSw == "unknown") return
    val switchOn = rawSw == "on"
    if (pct <= cfg.batteryMinPct && !switchOn) {
      haosClient.callService(cfg.haosChargerSwitchId, "switch", "turn_on")
      lastBatteryActionMs = nowMs
    } else if (pct >= cfg.batteryMaxPct && switchOn) {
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

    val (omvRes, pveRes) = coroutineScope {
      val omvDeferred = async { omvClient.fetchOnce(cfg.omvBaseUrl, cfg.omvWorkbenchUrl, prevOmv, prevOmvAt) }
      val pveDeferred = async {
        pveClient.fetchOnce(
          cfg.pveBaseUrl, cfg.pveNode, cfg.pveToken, cfg.pveTrustSelfSigned, prevPve, prevPveAt
        )
      }
      omvDeferred.await() to pveDeferred.await()
    }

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

  fun nextPhoto() = stepPhoto(1)

  fun prevPhoto() = stepPhoto(-1)

  fun stepPhoto(delta: Int) {
    if (delta == 0) return
    consecutivePhotoErrors = 0
    val st = _uiState.value
    val cfg = st.config
    val size = st.photoLibrary.items.size
    if (size > 0) {
      val nextRaw = st.photoIndex + delta
      if (delta > 0 && nextRaw >= size && size >= 20 && cfg.photoSortOrder == PhotoSortOrder.SHUFFLE &&
        cfg.photoProtocol in setOf(PhotoProtocol.HTTP_INDEX, PhotoProtocol.IMMICH)
      ) {
        loadNextPhotoBatch(silent = true)
        return
      }
      val shift = ((delta % size) + size) % size
      val clearAutoPause = st.autoPausedByUnoccupied
      if (clearAutoPause) {
        photoOccupancyTracker.onManualResume()
      }
      _uiState.update {
        it.copy(
          photoIndex = (it.photoIndex + shift) % size,
          autoPausedByUnoccupied = if (clearAutoPause) false else it.autoPausedByUnoccupied
        )
      }
      recordPhotoShown(_uiState.value.currentPhoto?.url)
      scheduleMetaPrefetch()
      evaluateBgmPlayback()
    } else {
      val shift = ((delta % 4) + 4) % 4
      _uiState.update { it.copy(ambientThemeIndex = (it.ambientThemeIndex + shift) % 4) }
    }
  }

  private fun enrichFromMetaCache(items: List<PhotoItem>): List<PhotoItem> {
    if (photoMetaCache.isEmpty()) return items
    return items.map { item ->
      val cached = photoMetaCache[item.url] ?: return@map item
      item.copy(
        capturedAt = cached.capturedAt.ifBlank { item.capturedAt },
        locationName = cached.locationName.ifBlank { item.locationName },
        cameraModel = cached.cameraModel.ifBlank { item.cameraModel },
        motionUrl = if (cached.hasMotion) PhotoSourceClient.buildMotionUrl(item.url) else item.motionUrl,
        width = if (cached.width > 0) cached.width else item.width,
        height = if (cached.height > 0) cached.height else item.height,
        isPortrait = cached.isPortrait || item.isPortrait,
        focusX = cached.focusX,
        focusY = cached.focusY,
        caption = cached.caption.ifBlank { item.caption },
        isFavorite = cached.isFavorite || item.isFavorite
      )
    }
  }

  private fun scheduleMetaPrefetch() {
    val st = _uiState.value
    val cfg = st.config
    if (cfg.photoProtocol == PhotoProtocol.LOCAL_DEVICE || cfg.photoProtocol == PhotoProtocol.IMMICH) return
    val items = st.photoLibrary.items
    if (items.isEmpty()) return
    val idx = st.photoIndex.coerceIn(0, items.lastIndex)
    val targets = (0 until minOf(3, items.size))
      .map { offset -> items[(idx + offset) % items.size] }
      .filter { it.url.startsWith("http", ignoreCase = true) && !photoMetaCache.containsKey(it.url) }
    if (targets.isEmpty()) return

    photoMetaPrefetchJob?.cancel()
    photoMetaPrefetchJob = viewModelScope.launch {
      val fetched = coroutineScope {
        targets.map { item ->
          async {
            val dto = photoClient.fetchMediaMeta(cfg.photoSourceUrl, item.url, item.headers)
            item.url to dto
          }
        }.mapNotNull { def ->
          val (url, dto) = def.await()
          if (dto != null) url to dto else null
        }
      }
      if (fetched.isEmpty()) return@launch
      fetched.forEach { (url, dto) -> photoMetaCache[url] = dto }
      val fetchedMap = fetched.toMap()
      _uiState.update { cur ->
        val curItems = cur.photoLibrary.items
        if (curItems.none { it.url in fetchedMap }) return@update cur
        val updated = curItems.map { item ->
          val dto = fetchedMap[item.url] ?: return@map item
          item.copy(
            capturedAt = dto.capturedAt.ifBlank { item.capturedAt },
            locationName = dto.locationName.ifBlank { item.locationName },
            cameraModel = dto.cameraModel.ifBlank { item.cameraModel },
            motionUrl = if (dto.hasMotion) PhotoSourceClient.buildMotionUrl(item.url) else item.motionUrl,
            width = if (dto.width > 0) dto.width else item.width,
            height = if (dto.height > 0) dto.height else item.height,
            isPortrait = dto.isPortrait || item.isPortrait,
            focusX = dto.focusX,
            focusY = dto.focusY,
            caption = dto.caption.ifBlank { item.caption },
            isFavorite = dto.isFavorite || item.isFavorite
          )
        }
        cur.copy(photoLibrary = cur.photoLibrary.copy(items = updated))
      }
    }
  }

  fun onPhotoLoadSuccess() {
    consecutivePhotoErrors = 0
  }

  fun onPhotoLoadError() {
    val size = _uiState.value.photoLibrary.items.size
    if (size <= 1) return
    consecutivePhotoErrors++
    if (consecutivePhotoErrors <= size.coerceAtMost(5)) {
      _uiState.update { it.copy(photoIndex = (it.photoIndex + 1) % size) }
    } else {
      val now = System.currentTimeMillis()
      if (now - lastPhotoErrorToastMs >= 180_000L) {
        lastPhotoErrorToastMs = now
        showFeedback("多张照片加载失败，请检查网络或照片源配置")
      }
    }
  }

  fun togglePhotoPause() {
    val cur = _uiState.value
    if (cur.isPhotoEffectivelyPaused) {
      val wasAutoPaused = cur.autoPausedByUnoccupied
      if (wasAutoPaused) {
        photoOccupancyTracker.onManualResume()
      }
      _uiState.update {
        it.copy(
          photoPaused = false,
          autoPausedByUnoccupied = false,
          showPhotoExifOverlay = false
        )
      }
      evaluateBgmPlayback()
      showFeedback(if (wasAutoPaused && !cur.photoPaused) "已解除无人暂停，恢复轮播" else "已恢复相册轮播")
    } else {
      _uiState.update { it.copy(photoPaused = true, showPhotoExifOverlay = true) }
      evaluateBgmPlayback()
    }
  }

  private fun isFavoritesFilter(raw: String): Boolean {
    val norm = raw.trim()
    return norm == "★" || norm == "⭐" || norm == "收藏" || norm.equals("fav", ignoreCase = true)
  }

  private fun evaluateNightMode(
    cfg: FramePadConfig,
    decision: BrightnessScheduler.ScheduleDecision,
    haosOccupied: Boolean?,
    nowMs: Long = System.currentTimeMillis()
  ): Boolean {
    if (manualNightClockOverride != null && manualOverrideNightWindow != null && decision.isNightWindow != manualOverrideNightWindow) {
      // Clear manual wake/sleep override once we cross out of that night/day window so subsequent nights automate again.
      manualNightClockOverride = null
      manualOverrideNightWindow = null
    }
    val timeoutMin = cfg.autoNightUnoccupiedMinutes.coerceIn(0, 240)
    if (timeoutMin <= 0 || haosOccupied == null) {
      unoccupiedSinceMs = null
      autoNightByUnoccupied = false
    } else if (haosOccupied) {
      unoccupiedSinceMs = null
      if (autoNightByUnoccupied) {
        autoNightByUnoccupied = false
      }
    } else {
      val since = unoccupiedSinceMs ?: nowMs.also { unoccupiedSinceMs = it }
      if (nowMs - since >= timeoutMin * 60_000L) {
        autoNightByUnoccupied = true
      }
    }
    return manualNightClockOverride ?: ((cfg.autoNightClockMode && decision.isNightWindow) || autoNightByUnoccupied)
  }

  private fun decodeUrlSet(rawJson: String): Set<String> {
    return runCatching { json.decodeFromString<List<String>>(rawJson).toSet() }.getOrDefault(emptySet())
  }

  fun hideCurrentPhoto() {
    val st = _uiState.value
    val cur = st.currentPhoto ?: return
    val remaining = st.photoLibrary.items.filterNot { it.url == cur.url }
    val nextIndex = if (remaining.isEmpty()) 0 else st.photoIndex.coerceIn(0, remaining.size - 1)
    _uiState.update {
      it.copy(
        photoLibrary = it.photoLibrary.copy(items = remaining),
        photoIndex = nextIndex
      )
    }
    var count = 0
    viewModelScope.launch {
      settingsRepo.updateConfig { latest ->
        val hidden = decodeUrlSet(latest.photoHiddenUrlsJson).toMutableList()
        if (cur.url !in hidden) hidden.add(cur.url)
        count = hidden.size
        latest.copy(photoHiddenUrlsJson = json.encodeToString(hidden))
      }
      if (st.config.photoSyncServerState && st.config.photoProtocol == PhotoProtocol.HTTP_INDEX) {
        val cid = resolvePhotoClientId(st.config)
        val body = """{"rel":${kotlinx.serialization.json.Json.encodeToString(kotlinx.serialization.serializer<String>(), cur.url)},"hidden":true,"client":${kotlinx.serialization.json.Json.encodeToString(kotlinx.serialization.serializer<String>(), cid)}}"""
        photoClient.postSharedState(st.config.photoSourceUrl, body, buildPhotoAuthHeaders(st.config))
      }
      evaluateBgmPlayback()
      showFeedback("已屏蔽：${cur.title}（共屏蔽 $count 项）")
    }
  }

  fun clearHiddenPhotos() {
    viewModelScope.launch {
      val cfg = _uiState.value.config
      settingsRepo.updateConfig { latest -> latest.copy(photoHiddenUrlsJson = "[]") }
      if (cfg.photoSyncServerState && cfg.photoProtocol == PhotoProtocol.HTTP_INDEX) {
        photoClient.postSharedState(cfg.photoSourceUrl, """{"action":"restore_hidden"}""", buildPhotoAuthHeaders(cfg))
      }
      refreshPhotosOnly()
      showFeedback("已清空照片屏蔽列表，正在重新加载")
    }
  }

  fun toggleFavoritePhoto(targetUrl: String? = null) {
    val st = _uiState.value
    val url = targetUrl ?: st.currentPhoto?.url ?: return
    val curTitle = st.photoLibrary.items.firstOrNull { it.url == url }?.title ?: st.currentPhoto?.title ?: "当前媒体"
    viewModelScope.launch {
      var added = false
      var count = 0
      settingsRepo.updateConfig { latest ->
        val favs = decodeUrlSet(latest.photoFavoritesJson).toMutableList()
        added = if (url in favs) {
          favs.remove(url)
          false
        } else {
          favs.add(url)
          true
        }
        count = favs.size
        _uiState.update { curSt ->
          curSt.copy(
            favoritePhotoUrls = favs.toSet(),
            photoLibrary = curSt.photoLibrary.copy(
              items = curSt.photoLibrary.items.map { if (it.url == url) it.copy(isFavorite = added) else it }
            )
          )
        }
        latest.copy(photoFavoritesJson = json.encodeToString(favs))
      }
      if (st.config.photoSyncServerState && st.config.photoProtocol == PhotoProtocol.HTTP_INDEX) {
        val cid = resolvePhotoClientId(st.config)
        val body = """{"rel":${kotlinx.serialization.json.Json.encodeToString(kotlinx.serialization.serializer<String>(), url)},"favorite":$added,"client":${kotlinx.serialization.json.Json.encodeToString(kotlinx.serialization.serializer<String>(), cid)}}"""
        photoClient.postSharedState(st.config.photoSourceUrl, body, buildPhotoAuthHeaders(st.config))
      }
      showFeedback(if (added) "已云端收藏：$curTitle（共 $count 项）" else "已取消收藏：$curTitle")
    }
  }

  fun setPhotoFilter(filter: String) {
    val trimmed = filter.trim()
    mutateConfig { it.copy(photoFilterText = trimmed) }
    showFeedback(
      when {
        trimmed.isEmpty() -> "已清除相册过滤，显示全部媒体"
        PhotoSourceClient.isOnThisDayFilter(trimmed) -> "🕰 已切换「那年今日」历史回忆模式"
        else -> "相册过滤：$trimmed"
      }
    )
  }

  fun toggleVideoMute() {
    viewModelScope.launch {
      var nextMuted = false
      settingsRepo.updateConfig { latest ->
        nextMuted = !latest.photoVideoMuted
        latest.copy(photoVideoMuted = nextMuted)
      }
      showFeedback(if (nextMuted) "视频已静音播放" else "已开启视频声音")
    }
  }

  fun sendPcCommand(cmd: String, value: Int? = null) {
    val sent = pcClient.sendCommand(cmd, value)
    val label = if (value != null) "$cmd($value%)" else cmd
    showFeedback(if (sent) "已向 PC 发送指令：$label" else "PC 未连接，指令发送失败")
  }

  fun sendWol() {
    val mac = _uiState.value.config.pcMacAddress.trim()
    if (mac.isEmpty()) {
      showFeedback("请先在设置 → PC/NAS 中填写电脑 MAC 地址")
      return
    }
    viewModelScope.launch {
      WolSender.send(mac)
        .onSuccess { msg -> showFeedback(msg) }
        .onFailure { err -> showFeedback("WOL 发送失败：${err.message ?: "请检查 MAC 格式与网络"}") }
    }
  }

  fun setNightClockMode(enabled: Boolean?) {
    val st = _uiState.value
    val inNightAutoWindow = st.config.autoNightClockMode && st.brightnessDecision.isNightWindow
    if (enabled == false) {
      unoccupiedSinceMs = System.currentTimeMillis()
      autoNightByUnoccupied = false
      // Only suppress autoNightClockMode while still in the night clock window; do not block unoccupied auto-sleep.
      manualNightClockOverride = if (inNightAutoWindow) false else null
      manualOverrideNightWindow = if (inNightAutoWindow) st.brightnessDecision.isNightWindow else null
    } else {
      manualNightClockOverride = enabled
      manualOverrideNightWindow = if (enabled == null) null else st.brightnessDecision.isNightWindow
    }
    val active = enabled ?: inNightAutoWindow
    _uiState.update {
      it.copy(
        nightClockMode = active,
        manualBrightnessOverride = if (active) null else it.manualBrightnessOverride
      )
    }
  }

  fun toggleLauncherMode(enabled: Boolean) {
    val ok = LauncherModeHelper.setEnabled(getApplication(), enabled)
    if (ok) {
      _uiState.update { it.copy(launcherModeEnabled = enabled) }
      showFeedback(
        if (enabled) "已开启独立桌面模式，按 Home 键可选择设为默认主屏幕"
        else "已关闭独立桌面模式"
      )
    } else {
      showFeedback("切换桌面模式失败")
    }
  }

  fun toggleHaosEntity(entityId: String) {
    haosClient.toggleEntity(entityId)
  }

  fun setHaosLightBrightness(entityId: String, brightnessPct: Int) {
    haosClient.setLightBrightness(entityId, brightnessPct)
  }

  fun setHaosClimateTemp(entityId: String, targetTempC: Double) {
    haosClient.setClimateTemperature(entityId, targetTempC)
  }

  fun setHaosClimateMode(entityId: String, hvacMode: String) {
    haosClient.setClimateHvacMode(entityId, hvacMode)
  }

  fun setHaosFanPercentage(entityId: String, percentage: Int) {
    haosClient.setFanPercentage(entityId, percentage)
  }

  fun setHaosNumberValue(entityId: String, value: Int) {
    haosClient.setNumberValue(entityId, value)
    showFeedback("已设定目标值：$value")
  }

  fun setHaosNumberDoubleValue(entityId: String, value: Double, label: String = "") {
    haosClient.setNumberDoubleValue(entityId, value)
    val valStr = if (value % 1.0 == 0.0) value.toInt().toString() else String.format(java.util.Locale.US, "%.1f", value)
    showFeedback(if (label.isNotBlank()) "已设置「$label」为 $valStr" else "已设定参数：$valStr")
  }

  fun setHaosSelectOption(entityId: String, option: String, label: String = "") {
    haosClient.setSelectOption(entityId, option)
    showFeedback(if (label.isNotBlank()) "已切换「$label」→ $option" else "已切换模式：$option")
  }

  fun setHaosEntitySwitch(entityId: String, turnOn: Boolean, label: String = "") {
    haosClient.setEntitySwitch(entityId, turnOn)
    val action = if (turnOn) "开启" else "关闭"
    showFeedback(if (label.isNotBlank()) "已${action}：$label" else "已$action $entityId")
  }

  fun setHaosWaterHeaterTemp(entityId: String, tempC: Double) {
    haosClient.setWaterHeaterTemp(entityId, tempC)
    showFeedback("已设定热水器温度：${tempC.toInt()}°C")
  }

  fun setHaosWaterHeaterMode(entityId: String, mode: String) {
    haosClient.setWaterHeaterMode(entityId, mode)
    showFeedback("已切换热水器运行模式：$mode")
  }

  fun callHaosDomainService(entityId: String, domain: String, service: String, label: String = "") {
    haosClient.callService(entityId, domain, service)
    showFeedback(if (label.isNotBlank()) "已执行：$label" else "已调用 $domain.$service")
  }

  fun setHaosMediaVolume(entityId: String, volume01: Float) {
    haosClient.setMediaVolume(entityId, volume01)
  }

  fun sendHaosMediaCommand(entityId: String, command: String, value: String? = null) {
    haosClient.mediaPlayerCommand(entityId, command, value)
    val lbl = when (command) {
      "select_source" -> "切换信号源：${value.orEmpty()}"
      "volume_mute" -> if (value == "true") "静音" else "取消静音"
      else -> command
    }
    showFeedback("媒体控制：$lbl")
  }

  fun sendHaosNotify(notifyEntityId: String, message: String) {
    haosClient.sendNotifyMessage(notifyEntityId, "FramePad 客厅消息", message)
    showFeedback("已推送手机通知：$message")
  }

  fun triggerHaosSceneOrAutomation(entityId: String, actionType: String) {
    val dom = entityId.substringBefore('.', "")
    if (dom.isEmpty()) return
    when (actionType) {
      "trigger" -> haosClient.callService(entityId, dom, "trigger")
      "toggle" -> haosClient.callService(entityId, dom, "toggle")
      else -> haosClient.callService(entityId, dom, "turn_on")
    }
    showFeedback("已执行：$entityId")
  }

  fun askHaosAssist(text: String) {
    val q = text.trim()
    if (q.isEmpty()) return
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingAssist = true) }
      haosClient.processConversation(q)
        .onSuccess { reply ->
          _uiState.update { it.copy(isLoadingAssist = false, haosAssistReply = reply) }
          showFeedback("🤖 Assist：$reply")
        }
        .onFailure { err ->
          _uiState.update { it.copy(isLoadingAssist = false, haosAssistReply = "调用失败：${err.message}") }
        }
    }
  }

  fun loadHaosLogbook() {
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingLogbook = true) }
      haosClient.fetchLogbookEntries(12)
        .onSuccess { entries ->
          _uiState.update { it.copy(isLoadingLogbook = false, haosLogbook = entries) }
        }
        .onFailure { err ->
          _uiState.update { it.copy(isLoadingLogbook = false) }
          showFeedback("读取家居日志失败：${err.message}")
        }
    }
  }

  fun syncHaosSchemaNow() {
    val ok = haosClient.forceSyncSchema()
    showFeedback(if (ok) "正在从 HAOS 同步所有插件字段、设备与服务 Schema..." else "HAOS 未连接，无法同步")
  }

  fun teachHaosDeviceCategory(deviceKey: String, category: String?, deviceName: String) {
    val cur = runCatching {
      json.decodeFromString<LearnedHaosSchema>(_uiState.value.config.haosLearnedSchemaJson.ifBlank { "{}" })
    }.getOrDefault(LearnedHaosSchema())
    val nextOverrides = cur.deviceCategoryOverrides.toMutableMap()
    if (category.isNullOrBlank()) {
      nextOverrides.remove(deviceKey)
    } else {
      nextOverrides[deviceKey] = category
    }
    val encoded = json.encodeToString(cur.copy(deviceCategoryOverrides = nextOverrides))
    lastLearnedSchemaJson = encoded
    haosClient.updateLearnedSchema(encoded)
    mutateConfig { it.copy(haosLearnedSchemaJson = encoded) }
    showFeedback(
      if (category.isNullOrBlank()) "已恢复「$deviceName」为自动识别"
      else "🧠 已记住「$deviceName」归类 → $category（自动同步全屋平板）"
    )
  }

  fun teachHaosRoleBinding(roleKey: String, entityId: String?, label: String) {
    val cur = runCatching {
      json.decodeFromString<LearnedHaosSchema>(_uiState.value.config.haosLearnedSchemaJson.ifBlank { "{}" })
    }.getOrDefault(LearnedHaosSchema())
    val nextRoles = cur.roleBindings.toMutableMap()
    if (entityId.isNullOrBlank()) {
      nextRoles.remove(roleKey)
    } else {
      nextRoles[roleKey] = entityId
    }
    val encoded = json.encodeToString(cur.copy(roleBindings = nextRoles))
    lastLearnedSchemaJson = encoded
    haosClient.updateLearnedSchema(encoded)
    mutateConfig { it.copy(haosLearnedSchemaJson = encoded) }
    showFeedback("🧠 已学习关键字段绑定：$label ($roleKey)")
  }

  private fun decodeApplianceRules(rawJson: String): List<ApplianceAutomationRule> =
    runCatching { json.decodeFromString<List<ApplianceAutomationRule>>(rawJson) }.getOrDefault(emptyList())

  fun addApplianceRule(rule: ApplianceAutomationRule, syncToHaos: Boolean) {
    val withTs = rule.copy(
      id = rule.id.ifBlank { UUID.randomUUID().toString() },
      createdAtMs = if (rule.createdAtMs > 0L) rule.createdAtMs else System.currentTimeMillis(),
      triggerAtMs = if (rule.triggerType == "timer_countdown" && rule.delayMinutes > 0) {
        System.currentTimeMillis() + rule.delayMinutes * 60_000L
      } else rule.triggerAtMs
    )
    mutateConfig { latest ->
      val list = decodeApplianceRules(latest.applianceRulesJson).toMutableList()
      list.add(withTs)
      latest.copy(applianceRulesJson = json.encodeToString(list))
    }
    if (syncToHaos) {
      viewModelScope.launch {
        val syncRes = haosClient.createHaosAutomation(withTs)
        syncRes.onSuccess { msg ->
          showFeedback("已创建「${withTs.title}」· $msg")
        }.onFailure { err ->
          showFeedback("平板智能联动已生效（写入 HAOS 服务端未成功：${err.message}）")
        }
      }
    } else {
      showFeedback("已启用智能联动：${withTs.title}")
    }
  }

  fun updateApplianceRule(rule: ApplianceAutomationRule, syncToHaos: Boolean) {
    val withTs = rule.copy(
      triggerAtMs = if (rule.triggerType == "timer_countdown" && rule.enabled && rule.delayMinutes > 0) {
        System.currentTimeMillis() + rule.delayMinutes * 60_000L
      } else rule.triggerAtMs
    )
    mutateConfig { latest ->
      val updated = decodeApplianceRules(latest.applianceRulesJson).map { r ->
        if (r.id == withTs.id) withTs else r
      }
      latest.copy(applianceRulesJson = json.encodeToString(updated))
    }
    prevWatchedEntityStates.keys.removeAll { it.startsWith("${withTs.id}|") }
    lastRuleFiredMs.remove(withTs.id)
    if (syncToHaos) {
      viewModelScope.launch {
        haosClient.createHaosAutomation(withTs)
          .onSuccess { msg -> showFeedback("已更新「${withTs.title}」· $msg") }
          .onFailure { err -> showFeedback("已更新本地规则（HAOS 同步未成功：${err.message}）") }
      }
    } else {
      showFeedback("已更新联动规则：${withTs.title}")
    }
  }

  fun toggleApplianceRule(id: String) {
    var reEnabled = false
    var ruleTitle = ""
    mutateConfig { latest ->
      val updated = decodeApplianceRules(latest.applianceRulesJson).map { r ->
        if (r.id == id) {
          val nextOn = !r.enabled
          reEnabled = nextOn
          ruleTitle = r.title
          r.copy(
            enabled = nextOn,
            triggerAtMs = if (nextOn && r.triggerType == "timer_countdown" && r.delayMinutes > 0) {
              System.currentTimeMillis() + r.delayMinutes * 60_000L
            } else r.triggerAtMs
          )
        } else r
      }
      latest.copy(applianceRulesJson = json.encodeToString(updated))
    }
    if (reEnabled) {
      prevWatchedEntityStates.keys.removeAll { it.startsWith("${id}|") }
      lastRuleFiredMs.remove(id)
      showFeedback("已启用联动：$ruleTitle")
    }
  }

  fun applyLayoutPreset(preset: LayoutPreset) {
    mutateConfig { latest -> LayoutConfigHelper.applyPreset(latest, preset) }
    showFeedback("已应用「${preset.label}」布局（同步更新堆叠与浮动角落组件）")
  }

  fun deleteApplianceRule(id: String) {
    mutateConfig { latest ->
      val updated = decodeApplianceRules(latest.applianceRulesJson).filterNot { it.id == id }
      latest.copy(applianceRulesJson = json.encodeToString(updated))
    }
    showFeedback("已删除家电智能规则")
  }

  private fun restartApplianceCountdownLoop(rules: List<ApplianceAutomationRule>) {
    ruleCountdownJob?.cancel()
    val hasActiveCountdown = rules.any { it.enabled && it.triggerType == "timer_countdown" && it.triggerAtMs > 0L }
    if (!hasActiveCountdown) return
    ruleCountdownJob = viewModelScope.launch {
      while (isActive) {
        delay(3_000L)
        val now = System.currentTimeMillis()
        val curRules = _uiState.value.applianceRules
        val due = curRules.filter { it.enabled && it.triggerType == "timer_countdown" && it.triggerAtMs in 1L..now }
        if (due.isNotEmpty()) {
          due.forEach { fireApplianceRuleAction(it) }
          val dueIds = due.map { it.id }.toSet()
          mutateConfig { latest ->
            val updated = decodeApplianceRules(latest.applianceRulesJson).map { r ->
              if (r.id in dueIds) r.copy(enabled = false) else r
            }
            latest.copy(applianceRulesJson = json.encodeToString(updated))
          }
        }
      }
    }
  }

  private fun fireApplianceRuleAction(rule: ApplianceAutomationRule) {
    val actionId = rule.actionEntityId.trim()
    if (actionId.isNotEmpty() && rule.actionCommand != "notify_only") {
      when (rule.actionCommand) {
        "turn_off" -> haosClient.setEntitySwitch(actionId, false)
        "turn_on" -> haosClient.setEntitySwitch(actionId, true)
        "press" -> haosClient.pressButton(actionId)
      }
    }
    val d = (_uiState.value.haosState as? SourceState.Online)?.data
    val targetSpeakers = if (rule.speakerEntityIds.isNotEmpty()) {
      rule.speakerEntityIds
    } else {
      d?.speakers?.take(1)?.map { it.entityId }.orEmpty()
    }
    rule.extraActions.forEach { act ->
      val eid = act.entityId.trim()
      when (act.command) {
        "turn_off" -> if (eid.isNotEmpty()) haosClient.setEntitySwitch(eid, false)
        "turn_on" -> if (eid.isNotEmpty()) haosClient.setEntitySwitch(eid, true)
        "press" -> if (eid.isNotEmpty()) haosClient.pressButton(eid)
        "set_temp" -> {
          val deg = act.value.toDoubleOrNull()
          if (eid.isNotEmpty() && deg != null) {
            when {
              eid.startsWith("water_heater.") -> haosClient.setWaterHeaterTemp(eid, deg)
              eid.startsWith("climate.") -> haosClient.setClimateTemperature(eid, deg)
              else -> haosClient.setNumberDoubleValue(eid, deg)
            }
          }
        }
        "xiaoai_directive" -> {
          if (act.value.isNotBlank() && targetSpeakers.isNotEmpty()) {
            haosClient.executeTextDirective(targetSpeakers, act.value)
          }
        }
      }
    }
    val speech = rule.speakText.ifBlank { rule.title }
    if (rule.speakText.isNotBlank() && targetSpeakers.isNotEmpty() && !_uiState.value.nightClockMode) {
      haosClient.speakText(targetSpeakers, rule.speakText)
    }
    haosClient.sendPersistentNotification("FramePad 家电联动 · ${rule.title}", speech)
    _uiState.update {
      it.copy(activeHomeAlert = HomeEventAlert(UUID.randomUUID().toString(), "🤖 ${rule.title}", speech, "warn"))
    }
  }

  fun pressHaosButton(entityId: String, label: String) {
    haosClient.pressButton(entityId)
    showFeedback("已执行：$label")
  }

  fun loadCachedCities() {
    val cfg = _uiState.value.config
    if (cfg.photoProtocol != PhotoProtocol.HTTP_INDEX || cfg.photoSourceUrl.isBlank()) return
    val headers = if (cfg.photoUsername.isNotBlank() || cfg.photoPassword.isNotBlank()) {
      mapOf("Authorization" to okhttp3.Credentials.basic(cfg.photoUsername, cfg.photoPassword))
    } else emptyMap()
    viewModelScope.launch {
      val list = photoClient.fetchCachedCities(cfg.photoSourceUrl, headers)
      if (list.isNotEmpty()) {
        _uiState.update { it.copy(cachedCities = list) }
      }
    }
  }

  fun togglePhotoAutoCollage() {
    viewModelScope.launch {
      var next = false
      settingsRepo.updateConfig { latest ->
        next = !latest.photoAutoCollage
        latest.copy(photoAutoCollage = next)
      }
      showFeedback(if (next) "已开启竖图智能双拼同框" else "已切回单张展示")
    }
  }

  fun togglePhotoPlayMotion() {
    viewModelScope.launch {
      var next = false
      settingsRepo.updateConfig { latest ->
        next = !latest.photoPlayMotion
        latest.copy(photoPlayMotion = next)
      }
      showFeedback(if (next) "已开启动态照片微动播放" else "已关闭动态照片自动播放")
    }
  }

  fun cyclePhotoTransitionStyle() {
    viewModelScope.launch {
      var next = PhotoTransitionStyle.KEN_BURNS_PAN
      settingsRepo.updateConfig { latest ->
        val all = PhotoTransitionStyle.entries
        next = all[(all.indexOf(latest.photoTransitionStyle) + 1) % all.size]
        latest.copy(photoTransitionStyle = next)
      }
      showFeedback("转场风格：${next.label}")
    }
  }

  fun cyclePhotoFrameStyle() {
    viewModelScope.launch {
      var next = PhotoFrameStyle.AMBIENT_BLUR
      settingsRepo.updateConfig { latest ->
        val all = PhotoFrameStyle.entries
        next = all[(all.indexOf(latest.photoFrameStyle) + 1) % all.size]
        latest.copy(photoFrameStyle = next)
      }
      showFeedback("画框风格：${next.label}")
    }
  }

  fun togglePhotoBgm() {
    viewModelScope.launch {
      var next = false
      settingsRepo.updateConfig { latest ->
        next = !latest.photoBgmEnabled
        latest.copy(photoBgmEnabled = next)
      }
      if (next && _uiState.value.bgmTracks.isEmpty() && _uiState.value.config.photoBgmUrl.isBlank()) {
        loadBgmPlaylist()
      }
      showFeedback(if (next) "🎵 已开启相册背景音乐" else "🎵 已关闭相册背景音乐")
    }
  }

  fun loadBgmPlaylist() {
    val cfg = _uiState.value.config
    if (cfg.photoSourceUrl.isBlank()) return
    bgmLastAttemptMs = System.currentTimeMillis()
    viewModelScope.launch {
      val tracks = photoClient.fetchBgmTracks(cfg.photoSourceUrl, buildPhotoAuthHeaders(cfg))
      if (tracks.isNotEmpty()) {
        bgmTracksLoadedForSource = cfg.photoSourceUrl
      }
      _uiState.update { it.copy(bgmTracks = tracks) }
      evaluateBgmPlayback()
    }
  }

  fun loadStoriesAndTimeline(
    ym: String = "",
    q: String = "",
    loc: String = "",
    favOnly: Boolean = false,
    offset: Int = 0
  ) {
    val cfg = _uiState.value.config
    if (cfg.photoSourceUrl.isBlank() || cfg.photoProtocol != PhotoProtocol.HTTP_INDEX) return
    val headers = buildPhotoAuthHeaders(cfg)
    timelineJob?.cancel()
    timelineJob = viewModelScope.launch {
      _uiState.update { it.copy(isLoadingTimeline = true) }
      val storiesDef = async { photoClient.fetchStories(cfg.photoSourceUrl, headers) }
      val tlDef = async { photoClient.fetchTimeline(cfg.photoSourceUrl, ym, q, loc, favOnly, offset, 60, headers) }
      val sharedDef = async { photoClient.fetchSharedState(cfg.photoSourceUrl, resolvePhotoClientId(cfg), headers) }
      val (stories, storyBuckets) = storiesDef.await()
      val (total, tlBuckets, tlItems) = tlDef.await()
      val shared = sharedDef.await()
      _uiState.update { cur ->
        cur.copy(
          photoStories = stories.ifEmpty { cur.photoStories },
          timelineBuckets = tlBuckets.ifEmpty { storyBuckets },
          timelineItems = if (offset > 0) (cur.timelineItems + tlItems).distinctBy { it.url } else tlItems,
          timelineTotal = total,
          isLoadingTimeline = false,
          flaggedNonScenic = shared?.flaggedNonScenic ?: cur.flaggedNonScenic,
          pinnedPhotoNotice = shared?.pinned ?: cur.pinnedPhotoNotice
        )
      }
    }
  }

  fun jumpToPhotoItem(item: PhotoItem) {
    val wasAutoPaused = _uiState.value.autoPausedByUnoccupied
    if (wasAutoPaused) {
      photoOccupancyTracker.onManualResume()
    }
    _uiState.update { cur ->
      val existingIdx = cur.photoLibrary.items.indexOfFirst { it.url == item.url }
      val clearedAuto = if (wasAutoPaused) false else cur.autoPausedByUnoccupied
      if (existingIdx >= 0) {
        cur.copy(photoIndex = existingIdx, autoPausedByUnoccupied = clearedAuto)
      } else {
        val nextList = listOf(item) + cur.photoLibrary.items
        cur.copy(photoLibrary = cur.photoLibrary.copy(items = nextList), photoIndex = 0, autoPausedByUnoccupied = clearedAuto)
      }
    }
    recordPhotoShown(item.url)
    scheduleMetaPrefetch()
    showFeedback("已切换至：${item.title}")
  }

  fun savePhotoCaption(targetUrl: String, caption: String) {
    val cfg = _uiState.value.config
    val cleanCap = caption.trim()
    _uiState.update { cur ->
      cur.copy(
        photoLibrary = cur.photoLibrary.copy(
          items = cur.photoLibrary.items.map { if (it.url == targetUrl) it.copy(caption = cleanCap) else it }
        )
      )
    }
    if (cfg.photoProtocol == PhotoProtocol.HTTP_INDEX && cfg.photoSourceUrl.isNotBlank()) {
      viewModelScope.launch {
        val cid = resolvePhotoClientId(cfg)
        val body = """{"rel":${kotlinx.serialization.json.Json.encodeToString(kotlinx.serialization.serializer<String>(), targetUrl)},"caption":${kotlinx.serialization.json.Json.encodeToString(kotlinx.serialization.serializer<String>(), cleanCap)},"client":${kotlinx.serialization.json.Json.encodeToString(kotlinx.serialization.serializer<String>(), cid)}}"""
        photoClient.postSharedState(cfg.photoSourceUrl, body, buildPhotoAuthHeaders(cfg))
      }
    }
    showFeedback(if (cleanCap.isNotEmpty()) "📝 已保存家庭便签：$cleanCap" else "已清除该照片便签")
  }

  fun pinPhotoToAllFrames(targetUrl: String, caption: String, targetClient: String = "all") {
    val cfg = _uiState.value.config
    if (cfg.photoSourceUrl.isBlank()) return
    viewModelScope.launch {
      val cid = resolvePhotoClientId(cfg)
      val body = """{"action":"pin","rel":${kotlinx.serialization.json.Json.encodeToString(kotlinx.serialization.serializer<String>(), targetUrl)},"caption":${kotlinx.serialization.json.Json.encodeToString(kotlinx.serialization.serializer<String>(), caption)},"target_client":${kotlinx.serialization.json.Json.encodeToString(kotlinx.serialization.serializer<String>(), targetClient)},"sender":${kotlinx.serialization.json.Json.encodeToString(kotlinx.serialization.serializer<String>(), cid)},"duration_min":15}"""
      val ok = photoClient.postSharedState(cfg.photoSourceUrl, body, buildPhotoAuthHeaders(cfg))
      showFeedback(if (ok) "📌 已推送该照片至全屋相框置顶 15 分钟" else "推送置顶失败，请检查网络")
    }
  }

  fun clearPinnedPhoto() {
    val cfg = _uiState.value.config
    _uiState.update { it.copy(pinnedPhotoNotice = null) }
    if (cfg.photoSourceUrl.isNotBlank()) {
      viewModelScope.launch {
        photoClient.postSharedState(cfg.photoSourceUrl, """{"action":"clear_pin","target_client":"all"}""", buildPhotoAuthHeaders(cfg))
      }
    }
    showFeedback("已解除置顶展示")
  }

  fun unflagNonScenicPhoto(rel: String) {
    val cfg = _uiState.value.config
    if (cfg.photoSourceUrl.isBlank()) return
    viewModelScope.launch {
      val body = """{"rel":${kotlinx.serialization.json.Json.encodeToString(kotlinx.serialization.serializer<String>(), rel)},"allow_scenic":1}"""
      if (photoClient.postSharedState(cfg.photoSourceUrl, body, buildPhotoAuthHeaders(cfg))) {
        _uiState.update { cur -> cur.copy(flaggedNonScenic = cur.flaggedNonScenic.filterNot { it.rel == rel }) }
        showFeedback("已放行该图片，后续轮播可见")
      }
    }
  }

  private suspend fun syncPhotoSharedStateFromServer(cfg: FramePadConfig) {
    val shared = photoClient.fetchSharedState(cfg.photoSourceUrl, resolvePhotoClientId(cfg), buildPhotoAuthHeaders(cfg)) ?: return
    val serverFavs = shared.favoriteUrls.toSet()
    val serverHidden = shared.hiddenUrls.toSet()
    val localFavs = decodeUrlSet(cfg.photoFavoritesJson)
    val localHidden = decodeUrlSet(cfg.photoHiddenUrlsJson)
    val prevServerFavs = lastServerFavs
    val prevServerHidden = lastServerHidden
    val mergedFavs = if (prevServerFavs == null) {
      localFavs + serverFavs
    } else {
      (localFavs - (prevServerFavs - serverFavs)) + (serverFavs - prevServerFavs)
    }
    val mergedHidden = if (prevServerHidden == null) {
      localHidden + serverHidden
    } else {
      (localHidden - (prevServerHidden - serverHidden)) + (serverHidden - prevServerHidden)
    }
    lastServerFavs = serverFavs
    lastServerHidden = serverHidden
    if (mergedFavs != localFavs || mergedHidden != localHidden) {
      settingsRepo.updateConfig { latest ->
        val curFavs = decodeUrlSet(latest.photoFavoritesJson)
        val curHidden = decodeUrlSet(latest.photoHiddenUrlsJson)
        val nextFavs = if (prevServerFavs == null) curFavs + serverFavs else (curFavs - (prevServerFavs - serverFavs)) + (serverFavs - prevServerFavs)
        val nextHidden = if (prevServerHidden == null) curHidden + serverHidden else (curHidden - (prevServerHidden - serverHidden)) + (serverHidden - prevServerHidden)
        latest.copy(
          photoFavoritesJson = json.encodeToString(nextFavs.toList()),
          photoHiddenUrlsJson = json.encodeToString(nextHidden.toList())
        )
      }
    }
    _uiState.update { cur ->
      cur.copy(
        favoritePhotoUrls = mergedFavs,
        flaggedNonScenic = shared.flaggedNonScenic,
        pinnedPhotoNotice = shared.pinned ?: cur.pinnedPhotoNotice
      )
    }
  }

  private fun evaluatePhotoOccupancyAndWelcome(cfg: FramePadConfig, haosOccupied: Boolean?) {
    val todayStr = java.time.LocalDate.now().toString()
    val res = photoOccupancyTracker.evaluate(
      pauseWhenUnoccupied = cfg.photoPauseWhenUnoccupied,
      welcomeOnThisDay = cfg.photoWelcomeOnThisDay,
      haosOccupied = haosOccupied,
      currentAutoPaused = _uiState.value.autoPausedByUnoccupied,
      nowMs = System.currentTimeMillis(),
      currentHour = java.time.LocalTime.now().hour,
      todayDateStr = todayStr,
      lastWelcomeDateStr = lastWelcomeOnThisDayDate
    )
    if (res.autoPausedByUnoccupied != _uiState.value.autoPausedByUnoccupied) {
      _uiState.update { it.copy(autoPausedByUnoccupied = res.autoPausedByUnoccupied) }
    }
    if (res.shouldShowMorningWelcome) {
      lastWelcomeOnThisDayDate = todayStr
      showFeedback("🕰 早安！欢迎回到客厅，可点击「那年今日」回顾往年精彩")
    }
  }

  private fun evaluateBgmPlayback() {
    val st = _uiState.value
    val cfg = st.config
    val targetUrl = cfg.photoBgmUrl.trim().ifBlank { st.bgmTracks.firstOrNull()?.url.orEmpty() }
    if (!cfg.photoBgmEnabled) {
      stopBgmPlayer()
      return
    }
    if (targetUrl.isBlank()) {
      val nowMs = System.currentTimeMillis()
      if (cfg.photoSourceUrl.isNotBlank() &&
        (bgmTracksLoadedForSource != cfg.photoSourceUrl && nowMs - bgmLastAttemptMs >= 30_000L)
      ) {
        loadBgmPlaylist()
      }
      return
    }
    val shouldDuckOrPause = st.nightClockMode ||
      st.isPhotoEffectivelyPaused ||
      (st.currentPhoto?.mediaType == MediaType.VIDEO && !cfg.photoVideoMuted)

    val vol = if (shouldDuckOrPause) 0f else (cfg.photoBgmVolumePct.coerceIn(0, 100) / 100f)
    val existing = bgmMediaPlayer
    if (existing != null && activeBgmUrl == targetUrl) {
      runCatching {
        existing.setVolume(vol, vol)
        if (shouldDuckOrPause && existing.isPlaying) existing.pause()
        else if (!shouldDuckOrPause && !existing.isPlaying) existing.start()
      }
      return
    }
    if (shouldDuckOrPause) return
    val nowMs = System.currentTimeMillis()
    if (targetUrl == failedBgmUrl && nowMs - failedBgmAtMs < 60_000L) return
    stopBgmPlayer()
    activeBgmUrl = targetUrl
    runCatching {
      val mp = MediaPlayer().apply {
        isLooping = true
        val headers = st.bgmTracks.firstOrNull { it.url == targetUrl }?.headers
          ?: buildPhotoAuthHeaders(cfg)
        if (headers.isNotEmpty() && targetUrl.startsWith("http", ignoreCase = true)) {
          setDataSource(getApplication(), android.net.Uri.parse(targetUrl), headers)
        } else {
          setDataSource(targetUrl)
        }
        setOnPreparedListener { ready ->
          if (bgmMediaPlayer === ready) {
            val latestSt = _uiState.value
            val latestCfg = latestSt.config
            val latestMuteOrPause = !latestCfg.photoBgmEnabled ||
              latestSt.nightClockMode ||
              latestSt.isPhotoEffectivelyPaused ||
              (latestSt.currentPhoto?.mediaType == MediaType.VIDEO && !latestCfg.photoVideoMuted)
            val latestVol = if (latestMuteOrPause) 0f else (latestCfg.photoBgmVolumePct.coerceIn(0, 100) / 100f)
            ready.setVolume(latestVol, latestVol)
            if (!latestMuteOrPause) {
              ready.start()
            }
          } else {
            runCatching { ready.release() }
          }
        }
        setOnErrorListener { _, _, _ ->
          failedBgmUrl = targetUrl
          failedBgmAtMs = System.currentTimeMillis()
          stopBgmPlayer()
          true
        }
        prepareAsync()
      }
      bgmMediaPlayer = mp
    }.onFailure {
      failedBgmUrl = targetUrl
      failedBgmAtMs = System.currentTimeMillis()
      stopBgmPlayer()
    }
  }

  private fun stopBgmPlayer() {
    val mp = bgmMediaPlayer
    bgmMediaPlayer = null
    activeBgmUrl = ""
    if (mp != null) {
      runCatching { mp.stop() }
      runCatching { mp.release() }
    }
  }

  fun dismissHomeAlert() {
    _uiState.update { it.copy(activeHomeAlert = null) }
  }

  fun dismissFamilyNote(noteId: String) {
    _uiState.update { it.copy(dismissedNoteIds = it.dismissedNoteIds + noteId) }
  }

  fun dismissDoorbellCamera() {
    doorbellAutoCloseJob?.cancel()
    _uiState.update { it.copy(doorbellCameraName = null) }
  }

  private fun evaluateProactiveAlerts(cfg: FramePadConfig, st: SourceState<HaosOverview>) {
    if (st !is SourceState.Online) return
    val d = st.data

    // Doorbell / Entryway trigger -> 30s camera preview popup
    val doorNow = d.doorbellTriggered
    if (doorNow != null) {
      if (prevDoorbellTriggered == false && doorNow && d.cameras.isNotEmpty()) {
        val camName = d.cameras.first().friendlyName
        _uiState.update { it.copy(doorbellCameraName = camName) }
        doorbellAutoCloseJob?.cancel()
        doorbellAutoCloseJob = viewModelScope.launch {
          delay(30_000L)
          _uiState.update { it.copy(doorbellCameraName = null) }
        }
      }
      prevDoorbellTriggered = doorNow
    }

    if (cfg.haosProactiveAlerts) {
      d.appliances?.let { aps ->
        val items = aps.items

        // Washer finished
        val washer = items.firstOrNull { it.category == "washer" }
        if (washer != null) {
          val curW = washer.rawState
          val prevW = prevWasherState
          prevWasherState = curW
          val runningSet = setOf("washing", "rinsing", "spinning", "drying", "busy", "running")
          val doneSet = setOf("idle", "standby", "off", "finish", "finished")
          if (prevW in runningSet && curW in doneSet) {
            triggerHomeAlert(
              title = "🧺 洗衣机已洗涤完成",
              detail = "请及时晾晒衣物",
              severity = "info",
              speakWith = d.speakers.take(1).map { it.entityId }
            )
          }
        }

        // Bambu A1 Printer finished
        val printer = items.firstOrNull { it.category == "printer" }
        if (printer != null) {
          val curP = printer.rawState
          val prevP = prevPrinterState
          prevPrinterState = curP
          if (prevP in setOf("running", "printing") && curP in setOf("finish", "finished", "idle")) {
            triggerHomeAlert(
              title = "🖨 拓竹 A1 3D 打印已完成",
              detail = printer.detailText.ifBlank { "请取下模型件" },
              severity = "info",
              speakWith = d.speakers.take(1).map { it.entityId }
            )
          }
        }

        // UPS switched to battery
        val ups = items.firstOrNull { it.category == "ups" }
        if (ups != null) {
          val curU = ups.rawState
          val prevU = prevUpsState
          prevUpsState = curU
          if (prevU == "online" && curU == "on_battery") {
            triggerHomeAlert(
              title = "⚡ 停电告警：NAS UPS 电池供电中",
              detail = ups.detailText,
              severity = "urgent",
              speakWith = emptyList()
            )
          }
        }

        // Rain + Open Window cross-check (cooldown 10 min)
        if (aps.rainDetected && aps.openWindowsCount > 0) {
          val now = System.currentTimeMillis()
          if (now - lastRainWinAlertMs >= 600_000L) {
            lastRainWinAlertMs = now
            triggerHomeAlert(
              title = "🌧 户外下雨且有 ${aps.openWindowsCount} 扇窗户未关",
              detail = "请及时关闭阳台或房间窗户防止潲雨",
              severity = "warn",
              speakWith = d.speakers.take(1).map { it.entityId }
            )
          }
        }
      }
    }

    if (d.waterLeakAlerts.isEmpty()) {
      prevWatchedEntityStates.remove("_water_leak_hash")
    } else {
      val now = System.currentTimeMillis()
      val prevLeak = prevWatchedEntityStates["_water_leak_hash"]
      val curHash = d.waterLeakAlerts.joinToString(",")
      prevWatchedEntityStates["_water_leak_hash"] = curHash
      if (curHash != prevLeak && (now - (lastRuleFiredMs["_water_leak"] ?: 0L)) >= 120_000L) {
        lastRuleFiredMs["_water_leak"] = now
        triggerHomeAlert(
          title = "🚨 紧急水浸告警：${d.waterLeakAlerts.joinToString("、")}",
          detail = "检测到地面水浸，请立即检查厨房或阳台阀门与排水",
          severity = "urgent",
          speakWith = d.speakers.map { it.entityId }
        )
      }
    }

    evaluateUserApplianceRules(d)
  }

  private fun evaluateUserApplianceRules(d: HaosOverview) {
    val rules = _uiState.value.applianceRules
    if (rules.isEmpty()) return
    val now = System.currentTimeMillis()
    val firedOneShotIds = mutableSetOf<String>()
    rules.filter { it.enabled && it.triggerType != "timer_countdown" && it.watchEntityId.isNotBlank() }.forEach { rule ->
      val curVal = d.entityStates[rule.watchEntityId]?.trim() ?: return@forEach
      if (curVal == "unavailable" || curVal == "unknown") return@forEach
      val stateKey = "${rule.id}|${rule.watchEntityId}"
      val prevVal = prevWatchedEntityStates.put(stateKey, curVal)

      val guardOk = if (rule.guardEntityId.isBlank()) true else {
        val gState = d.entityStates[rule.guardEntityId]?.trim()?.lowercase().orEmpty()
        gState.isNotEmpty() && gState !in setOf("off", "idle", "standby", "finish", "finished", "pause", "paused", "unavailable", "unknown")
      }
      if (!guardOk) return@forEach

      val matched = evaluateRuleCondition(rule, prevVal, curVal)
      if (matched) {
        val lastFired = lastRuleFiredMs[rule.id] ?: 0L
        if (now - lastFired >= 60_000L) {
          lastRuleFiredMs[rule.id] = now
          fireApplianceRuleAction(rule)
          if (rule.oneShot) firedOneShotIds.add(rule.id)
        }
      }
    }
    if (firedOneShotIds.isNotEmpty()) {
      mutateConfig { latest ->
        val updated = decodeApplianceRules(latest.applianceRulesJson).map { r ->
          if (r.id in firedOneShotIds) r.copy(enabled = false) else r
        }
        latest.copy(applianceRulesJson = json.encodeToString(updated))
      }
    }
  }

  internal fun evaluateRuleCondition(rule: ApplianceAutomationRule, prevVal: String?, curVal: String): Boolean {
    if (prevVal == null || curVal == prevVal) return false
    return when (rule.triggerType) {
      "state_match" -> {
        val target = rule.triggerValue.trim()
        val hit = target.isBlank() || curVal.equals(target, ignoreCase = true)
        hit && !prevVal.equals(target, ignoreCase = true)
      }
      "state_become_idle" -> {
        val runSet = setOf("on", "washing", "rinsing", "rinse", "spinning", "spin", "drying", "busy", "running", "cooking")
        val idleSet = setOf("off", "idle", "standby", "finish", "finished", "close")
        prevVal.lowercase() in runSet && curVal.lowercase() in idleSet
      }
      "numeric_gte" -> {
        val thresh = rule.triggerValue.toDoubleOrNull()
        val prevNum = prevVal.toDoubleOrNull()
        val curNum = curVal.toDoubleOrNull()
        thresh != null && curNum != null && curNum >= thresh && (prevNum == null || prevNum < thresh)
      }
      "numeric_lte" -> {
        val thresh = rule.triggerValue.toDoubleOrNull()
        val prevNum = prevVal.toDoubleOrNull()
        val curNum = curVal.toDoubleOrNull()
        val positiveOk = !rule.requirePositive || (curNum != null && curNum > 0.0)
        positiveOk && thresh != null && curNum != null && curNum <= thresh && (prevNum == null || prevNum > thresh)
      }
      else -> false
    }
  }

  private fun triggerHomeAlert(title: String, detail: String, severity: String, speakWith: List<String>) {
    _uiState.update {
      it.copy(activeHomeAlert = HomeEventAlert(UUID.randomUUID().toString(), title, detail, severity))
    }
    if (speakWith.isNotEmpty() && !_uiState.value.nightClockMode) {
      haosClient.speakText(speakWith, "$title，$detail")
    }
  }

  fun broadcastXiaoAiText(entityIds: List<String>, text: String) {
    val clean = text.trim()
    if (clean.isEmpty()) {
      showFeedback("请输入要播报的语音内容")
      return
    }
    val count = haosClient.speakText(entityIds, clean)
    showFeedback(if (count > 0) "已向 $count 台小爱音箱播报：$clean" else "未找到可用的小爱音箱播报实体")
  }

  fun executeXiaoAiDirective(entityIds: List<String>, directive: String) {
    val clean = directive.trim()
    if (clean.isEmpty()) {
      showFeedback("请输入要让小爱执行的指令文本")
      return
    }
    val count = haosClient.executeTextDirective(entityIds, clean)
    showFeedback(if (count > 0) "已下发小爱语音指令：$clean" else "未找到可用小爱音箱")
  }

  fun turnOffHaosEntities(entityIds: List<String>, label: String) {
    val count = haosClient.turnOffEntities(entityIds)
    showFeedback(if (count > 0) "已关闭 $label（$count 个设备）" else "$label 暂无可关闭设备")
  }

  fun refreshHaosWeatherForecasts() {
    haosClient.requestWeatherForecasts(_uiState.value.config.haosWeatherEntityId)
  }

  fun startCleanLock(seconds: Int = 15) {
    cleanLockJob?.cancel()
    val dur = seconds.coerceIn(5, 60)
    _uiState.update { it.copy(cleanLockSecondsLeft = dur) }
    cleanLockJob = viewModelScope.launch {
      var rem = dur
      while (isActive && rem > 0) {
        delay(1_000L)
        rem--
        _uiState.update { it.copy(cleanLockSecondsLeft = rem) }
      }
      _uiState.update { it.copy(cleanLockSecondsLeft = 0) }
    }
  }

  fun unlockCleanLock() {
    cleanLockJob?.cancel()
    cleanLockJob = null
    _uiState.update { it.copy(cleanLockSecondsLeft = 0) }
    showFeedback("已解除擦屏锁定")
  }

  fun toggleGuestLock(enabled: Boolean) {
    mutateConfig { latest -> latest.copy(guestLockEnabled = enabled) }
    showFeedback(if (enabled) "已开启壁挂访客只读锁（隐藏高级设置与删除操作）" else "已解除壁挂访客只读锁")
  }

  fun updateUiScale(scale: Float) {
    val clamped = if (scale.isFinite()) scale.coerceIn(0.55f, 1.35f) else 1.0f
    mutateConfig { latest -> latest.copy(uiScale = clamped) }
  }

  fun startQuickTimer(minutes: Int, label: String) {
    timerJob?.cancel()
    val totalSec = (minutes.coerceIn(1, 240)) * 60
    val cleanLabel = label.ifBlank { "${minutes}分钟" }
    _uiState.update {
      it.copy(
        timerTotalSec = totalSec,
        timerRemainingSec = totalSec,
        timerLabel = cleanLabel,
        timerRunning = true
      )
    }
    showFeedback("已启动桌面计时：$cleanLabel（$minutes 分钟）")
    timerJob = viewModelScope.launch {
      var rem = totalSec
      while (isActive && rem > 0) {
        delay(1_000L)
        rem--
        _uiState.update { it.copy(timerRemainingSec = rem) }
      }
      if (rem == 0) {
        _uiState.update { it.copy(timerRunning = false) }
        showFeedback("⏰ 计时结束：$cleanLabel（$minutes 分钟已到）")
      }
    }
  }

  fun cancelQuickTimer() {
    timerJob?.cancel()
    timerJob = null
    _uiState.update {
      it.copy(timerRunning = false, timerRemainingSec = 0, timerTotalSec = 0, timerLabel = "")
    }
    showFeedback("已结束桌面计时")
  }

  fun togglePinHaosEntity(entityId: String) {
    viewModelScope.launch {
      var added = false
      settingsRepo.updateConfig { latest ->
        val currentIds = latest.haosEntityIds
          .split(',', '，', ';')
          .map { it.trim() }
          .filter { it.isNotEmpty() }
          .toMutableList()
        added = if (entityId in currentIds) {
          currentIds.remove(entityId)
          false
        } else {
          currentIds.add(entityId)
          true
        }
        latest.copy(haosEntityIds = currentIds.joinToString(","))
      }
      showFeedback(if (added) "已固定到底部快捷栏：$entityId" else "已从底部快捷栏移除：$entityId")
    }
  }

  fun addCustomEvent(
    title: String,
    isoDate: String,
    timeLabel: String = "全天",
    repeatRule: EventRepeatRule = EventRepeatRule.NONE
  ) {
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
    mutateConfig { latest ->
      val list = decodeCustomEvents(latest.customEventsJson).toMutableList()
      list.add(
        CustomEventRecord(
          id = UUID.randomUUID().toString(),
          title = cleanTitle,
          isoDate = validDate.toString(),
          timeLabel = timeLabel.ifBlank { "全天" },
          repeatYearly = (repeatRule == EventRepeatRule.YEARLY),
          repeatRule = repeatRule
        )
      )
      latest.copy(customEventsJson = json.encodeToString(list))
    }
    showFeedback("已添加日程：$cleanTitle")
  }

  fun editCustomEvent(
    id: String,
    title: String,
    isoDate: String,
    timeLabel: String = "全天",
    repeatRule: EventRepeatRule = EventRepeatRule.NONE
  ) {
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
    mutateConfig { latest ->
      val list = decodeCustomEvents(latest.customEventsJson).map { rec ->
        if (rec.id == id) {
          rec.copy(
            title = cleanTitle,
            isoDate = validDate.toString(),
            timeLabel = timeLabel.ifBlank { "全天" },
            repeatYearly = (repeatRule == EventRepeatRule.YEARLY),
            repeatRule = repeatRule
          )
        } else rec
      }
      latest.copy(customEventsJson = json.encodeToString(list))
    }
    showFeedback("已更新日程：$cleanTitle")
  }

  fun deleteCustomEvent(id: String) {
    mutateConfig { latest ->
      val list = decodeCustomEvents(latest.customEventsJson).filterNot { it.id == id }
      latest.copy(customEventsJson = json.encodeToString(list))
    }
    showFeedback("已删除自定义日程")
  }

  fun setManualBrightness(fraction: Float?) {
    _uiState.update { it.copy(manualBrightnessOverride = fraction) }
  }

  private fun mutateConfig(transform: (FramePadConfig) -> FramePadConfig) {
    viewModelScope.launch {
      settingsRepo.updateConfig(transform)
    }
  }

  fun updatePowerTopology(topology: PowerTopologyConfig) {
    val cleanParents = topology.parents.filter { (k, v) -> k.isNotBlank() && v.isNotBlank() && k != v }
    val cleanExcluded = topology.excluded.filter { it.isNotBlank() }.toSet()
    val encoded = json.encodeToString(PowerTopologyConfig(parents = cleanParents, excluded = cleanExcluded))
    lastPowerTopologyJson = encoded
    haosClient.updatePowerTopology(encoded)
    mutateConfig { it.copy(powerTopologyJson = encoded) }
    val dedup = (_uiState.value.haosState as? SourceState.Online)?.data?.energySummary?.deduplicatedWatts
    val dedupMsg = if (dedup != null && dedup > 0.0) "（已防重复扣除 ${dedup.toInt()} W）" else ""
    showFeedback("已保存全屋功率拓扑关系$dedupMsg")
  }

  fun updateConfig(updated: FramePadConfig) {
    viewModelScope.launch {
      settingsRepo.updateConfig { latest ->
        updated.copy(
          photoHiddenUrlsJson = latest.photoHiddenUrlsJson,
          photoFavoritesJson = latest.photoFavoritesJson,
          customEventsJson = latest.customEventsJson,
          applianceRulesJson = latest.applianceRulesJson.ifBlank { updated.applianceRulesJson },
          powerTopologyJson = latest.powerTopologyJson.ifBlank { updated.powerTopologyJson },
          haosLearnedSchemaJson = latest.haosLearnedSchemaJson.ifBlank { updated.haosLearnedSchemaJson },
          configRevision = maxOf(latest.configRevision, updated.configRevision)
        )
      }
      showFeedback("配置已保存")
    }
  }

  fun togglePureFrameMode() {
    _uiState.update { it.copy(pureFrameMode = false, floatingHudHidden = false) }
    mutateConfig { latest ->
      val nextMode = if (latest.layoutMode == DashboardLayoutMode.STACKED) {
        DashboardLayoutMode.FLOATING
      } else {
        DashboardLayoutMode.STACKED
      }
      latest.copy(layoutMode = nextMode)
    }
  }

  fun setLayoutMode(mode: DashboardLayoutMode) {
    _uiState.update { it.copy(pureFrameMode = false, floatingHudHidden = false) }
    mutateConfig { it.copy(layoutMode = mode) }
  }

  fun toggleFloatingHudHidden() {
    _uiState.update { it.copy(floatingHudHidden = !it.floatingHudHidden) }
  }

  fun advanceWidgetRotation() {
    _uiState.update { it.copy(widgetRotateTick = it.widgetRotateTick + 1) }
  }

  fun toggleConfigWebServer() {
    if (configWebServer.isRunning) {
      configWebServer.stop()
      _uiState.update { it.copy(configServerUrl = null) }
    } else {
      val url = configWebServer.start(viewModelScope)
      if (url.isNotBlank()) {
        _uiState.update { it.copy(configServerUrl = url) }
      } else {
        showFeedback("启动网页配参服务失败（18080 端口可能被占用）")
      }
    }
  }

  fun loadTempHistory(hours: Int = 24) {
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingTempHistory = true) }
      val res = haosClient.fetchTemperatureHistory(hours)
      _uiState.update { it.copy(tempHistory = res, isLoadingTempHistory = false) }
    }
  }

  suspend fun fetchServerProfiles(serverUrl: String, syncToken: String): Result<List<ServerDeviceProfile>> =
    serverSyncClient.fetchProfiles(serverUrl, syncToken)

  suspend fun syncNowFromServer(serverUrl: String, deviceId: String, syncToken: String): Result<Int> {
    val res = serverSyncClient.pullDeviceConfig(serverUrl, syncToken, deviceId)
    res.onSuccess { pulled ->
      val remote = pulled.config ?: return@onSuccess
      settingsRepo.updateConfig { cur ->
        ServerSyncClient.mergeSyncedConfig(
          local = cur.copy(
            serverSyncEnabled = true,
            serverSyncUrl = serverUrl.trim().trimEnd('/'),
            serverDeviceId = deviceId.trim(),
            serverSyncToken = syncToken.trim()
          ),
          remote = remote,
          serverRevision = pulled.revision
        )
      }
      showFeedback("已同步档案「${pulled.name.ifBlank { deviceId }}」(v${pulled.revision})")
    }
    return res.map { it.revision }
  }

  suspend fun uploadConfigToServer(
    serverUrl: String,
    deviceId: String,
    syncToken: String,
    deviceName: String,
    room: String
  ): Result<Int> {
    val cur = _uiState.value.config
    val res = serverSyncClient.uploadConfig(serverUrl, syncToken, deviceId, deviceName, room, cur)
    res.onSuccess { newRev ->
      settingsRepo.updateConfig {
        it.copy(
          serverSyncEnabled = true,
          serverSyncUrl = serverUrl.trim().trimEnd('/'),
          serverDeviceId = deviceId.trim(),
          serverSyncToken = syncToken.trim(),
          configRevision = newRev
        )
      }
      showFeedback("已将本机配置上传至服务端档案「$deviceId」(v$newRev)")
    }
    return res
  }

  private fun restartServerSyncLoop(cfg: FramePadConfig) {
    serverSyncJob?.cancel()
    if (!cfg.serverSyncEnabled || cfg.serverSyncUrl.isBlank() || cfg.serverDeviceId.isBlank()) return
    serverSyncJob = viewModelScope.launch {
      delay(2_000L)
      while (isActive) {
        val st = _uiState.value
        val curCfg = st.config
        if (!curCfg.serverSyncEnabled || curCfg.serverSyncUrl.isBlank() || curCfg.serverDeviceId.isBlank()) break
        val payload = HeartbeatPayload(
          deviceId = curCfg.serverDeviceId.trim(),
          name = "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}".trim(),
          model = android.os.Build.MODEL.orEmpty(),
          appVersion = resolveAppVersionName(),
          ip = ConfigWebServer.resolveLocalIpv4().orEmpty(),
          httpPort = if (configWebServer.isRunning) 18080 else 0,
          batteryPct = st.battery.levelPercent,
          charging = st.battery.isCharging,
          appliedRevision = curCfg.configRevision,
          currentPhoto = st.currentPhoto?.title.orEmpty()
        )
        val resp = serverSyncClient.sendHeartbeat(curCfg.serverSyncUrl, curCfg.serverSyncToken, payload)
        if (resp != null) {
          withContext(kotlinx.coroutines.NonCancellable) {
            _uiState.update { it.copy(familyNotes = resp.notes) }
            resp.commands.forEach { cmd ->
              executeRemoteCommand(cmd.command)
            }
            resp.configUpdate?.let { remoteCfg ->
              var appliedNew = false
              settingsRepo.updateConfig { latest ->
                if (resp.serverRevision > latest.configRevision) {
                  appliedNew = true
                  ServerSyncClient.mergeSyncedConfig(latest, remoteCfg, resp.serverRevision)
                } else latest
              }
              if (appliedNew) {
                showFeedback("已自动应用服务端下发的新配置 (v${resp.serverRevision})")
              }
            }
          }
        }
        delay(45_000L)
      }
    }
  }

  private suspend fun executeRemoteCommand(command: String) {
    when (command.trim().lowercase()) {
      "refresh" -> refreshNow()
      "next_photo" -> nextPhoto()
      "prev_photo" -> prevPhoto()
      "toggle_pause" -> togglePhotoPause()
      "toggle_night_clock" -> setNightClockMode(!_uiState.value.nightClockMode)
      "night_clock_on" -> setNightClockMode(true)
      "night_clock_off" -> setNightClockMode(false)
      "clean_lock" -> startCleanLock(15)
      "start_web_config" -> if (!configWebServer.isRunning) toggleConfigWebServer()
      "sync_config" -> {
        val cfg = _uiState.value.config
        if (cfg.serverSyncUrl.isNotBlank() && cfg.serverDeviceId.isNotBlank()) {
          syncNowFromServer(cfg.serverSyncUrl, cfg.serverDeviceId, cfg.serverSyncToken)
        }
      }
    }
  }

  private fun resolveAppVersionName(): String = runCatching {
    val ctx = getApplication<Application>()
    @Suppress("DEPRECATION")
    ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName.orEmpty()
  }.getOrDefault("")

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
    photoMetaPrefetchJob?.cancel()
    icsJob?.cancel()
    widgetRotateJob?.cancel()
    serverSyncJob?.cancel()
    doorbellAutoCloseJob?.cancel()
    ruleCountdownJob?.cancel()
    timelineJob?.cancel()
    pcClient.stop()
    haosClient.stop()
    configWebServer.stop()
    stopBgmPlayer()
  }
}
