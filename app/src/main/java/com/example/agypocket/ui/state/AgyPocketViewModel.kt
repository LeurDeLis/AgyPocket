package com.example.agypocket.ui.state

import android.app.Application
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import coil.ImageLoader
import com.example.agypocket.data.media.ImageHelper
import com.example.agypocket.data.model.BridgeStatus
import com.example.agypocket.data.model.ChatFontSize
import com.example.agypocket.data.model.ChatNotchSide
import com.example.agypocket.data.model.ChatNotchVertical
import com.example.agypocket.data.model.ChatSessionTelemetry
import com.example.agypocket.data.model.ConversationItem
import com.example.agypocket.data.model.DeliveryItem
import com.example.agypocket.data.model.MainTab
import com.example.agypocket.data.model.MediaAttachment
import com.example.agypocket.data.model.MonitorModule
import com.example.agypocket.data.model.ProjectItem
import com.example.agypocket.data.model.TargetMode
import com.example.agypocket.data.model.ThemeMode
import com.example.agypocket.data.model.TranscriptMessage
import com.example.agypocket.data.model.UsageLiveSnapshot
import com.example.agypocket.data.model.UsageOverviewResponse
import com.example.agypocket.data.model.VoiceConfig
import com.example.agypocket.data.model.VoiceConfigTestResult
import com.example.agypocket.data.network.AgyPocketApiClient
import com.example.agypocket.data.network.AgyPocketWsClient
import com.example.agypocket.data.network.ApiResult
import com.example.agypocket.data.network.PairingUrlParser
import com.example.agypocket.data.network.WsEvent
import com.example.agypocket.data.notifications.TaskNotificationHelper
import com.example.agypocket.data.storage.AppPreferences
import com.example.agypocket.data.storage.PairingStorage
import com.example.agypocket.data.voice.VoiceClientManager
import com.example.agypocket.data.voice.VoiceClientUiState
import com.example.agypocket.ui.components.StatusTone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

enum class AppDestination {
    PAIRING,
    HOME,
    PROJECT_DETAIL,
    CHAT,
}

data class ImageViewerState(
    val images: List<MediaAttachment>,
    val initialIndex: Int = 0,
)

data class TaskCompletedBanner(
    val conversationId: String,
    val title: String,
    val projectName: String,
    val preview: String,
    val completedAt: String,
)

data class AgyPocketUiState(
    val preferences: AppPreferences = AppPreferences(),
    val activeTab: MainTab = MainTab.MESSAGES,
    val destination: AppDestination = AppDestination.PAIRING,
    val serverInput: String = "",
    val pinInput: String = "",
    val pairingError: String = "",
    val isPairing: Boolean = false,
    val baseUrl: String = "",
    val wsConnected: Boolean = false,
    val bridgeStatus: BridgeStatus? = null,
    val conversations: List<ConversationItem> = emptyList(),
    val projects: List<ProjectItem> = emptyList(),
    val activeDesktopConvId: String = "",
    val projectSearchQuery: String = "",
    val activeProjectId: String = "",
    val projectConvSearchQuery: String = "",
    val isRefreshingHome: Boolean = false,
    val currentConvId: String = "",
    val currentConvTitle: String = "",
    val currentConvProjectId: String = "",
    val currentConvProjectName: String = "",
    val isLoadingMessages: Boolean = false,
    val messages: List<TranscriptMessage> = emptyList(),
    val deliveryItems: List<DeliveryItem> = emptyList(),
    val targetMode: TargetMode = TargetMode.CONTINUE,
    val composerText: String = "",
    val pendingImageUris: List<Uri> = emptyList(),
    val uploadProgressText: String? = null,
    val isSending: Boolean = false,
    val isSavingImage: Boolean = false,
    val imageViewer: ImageViewerState? = null,
    val toastMessage: String? = null,
    val activeTaskBanner: TaskCompletedBanner? = null,
    val showVoiceSheet: Boolean = false,
    val showQrScanner: Boolean = false,
    // Tab 2: Usage Monitor State
    val usageSnapshot: UsageLiveSnapshot? = null,
    val usageOverview: UsageOverviewResponse? = null,
    val usageRange: String = "7d",
    val isLoadingUsage: Boolean = false,
    val usageError: String? = null,
    // Level 3 Chat Side Notch (per-conversation telemetry)
    val currentChatTelemetry: ChatSessionTelemetry? = null,
    // Tab 3: Desktop-Hosted Voice API Config & Maintenance
    val voiceConfig: VoiceConfig = VoiceConfig(),
    val isSavingVoiceConfig: Boolean = false,
    val isTestingVoiceConfig: Boolean = false,
    val voiceTestResult: VoiceConfigTestResult? = null,
    val imageCacheSizeLabel: String = "计算中…",
) {
    val isDarkTheme: Boolean
        get() = preferences.themeMode == ThemeMode.DARK

    val hasRunningConversation: Boolean
        get() = conversations.any { it.runState == "RUN_STATE_RUNNING" } ||
            (usageSnapshot?.runningCount ?: 0) > 0 ||
            (usageOverview?.runningCount ?: 0) > 0

    val activeProject: ProjectItem?
        get() = projects.find { it.id == activeProjectId }

    val isCurrentConversationActiveOnDesktop: Boolean
        get() = currentConvId.isNotBlank() &&
            activeDesktopConvId.isNotBlank() &&
            currentConvId == activeDesktopConvId

    val statusTone: StatusTone
        get() = if (wsConnected) StatusTone.OK else StatusTone.ERR

    val statusLabel: String
        get() = if (wsConnected) "在线" else "未在线"

    val bridgeBannerText: String?
        get() = null

    val voiceCallReady: Boolean
        get() = wsConnected && (
            voiceConfig.callReady ||
                voiceConfig.computerControlEnabled ||
                (voiceConfig.provider != "ime_dictation" &&
                    voiceConfig.endpoint.isNotBlank() &&
                    (voiceConfig.hasApiKey || voiceConfig.provider == "custom"))
            )

    val isCurrentConversationRunning: Boolean
        get() = currentConvId.isNotBlank() && (
            conversations.any { it.id == currentConvId && it.runState == "RUN_STATE_RUNNING" } ||
                (usageSnapshot?.activeConversation?.cascadeId.equals(currentConvId, ignoreCase = true) &&
                    usageSnapshot?.activeConversation?.isRunning == true)
            )

    val displayServerHost: String
        get() {
            val fromStatus = bridgeStatus?.baseUrl?.takeIf { it.isNotBlank() }
            return PairingUrlParser.displayHost(fromStatus ?: baseUrl).ifBlank { "LAN Bridge" }
        }
}

class AgyPocketViewModel(application: Application) : AndroidViewModel(application) {
    private val storage = PairingStorage(application)
    private val apiClient = AgyPocketApiClient()
    private val deviceLabel = "Android (${Build.MODEL.orEmpty().ifBlank { "Phone" }})".take(48)
    private val wsClient = AgyPocketWsClient(
        okHttpClient = apiClient.okHttpClient,
        scope = viewModelScope,
        clientName = deviceLabel,
    )
    private val voiceClient = VoiceClientManager(sendWsFrame = { frame -> wsClient.sendFrame(frame) })

    @Volatile
    private var accessToken: String = ""

    val imageLoader: ImageLoader = ImageHelper.createAuthorizedImageLoader(
        context = application,
        baseClient = apiClient.okHttpClient,
        tokenProvider = { accessToken },
    )

    private val initialPrefs = storage.loadPreferences()

    private val _uiState = MutableStateFlow(
        AgyPocketUiState(
            preferences = initialPrefs,
            targetMode = initialPrefs.defaultTargetMode,
            serverInput = storage.loadLastServerInput(),
        ),
    )
    val uiState: StateFlow<AgyPocketUiState> = _uiState.asStateFlow()
    val voiceState: StateFlow<VoiceClientUiState> = voiceClient.state

    private val seenStepIds = LinkedHashSet<String>()
    private var chatReturnDestination: AppDestination = AppDestination.HOME
    private var usagePollingJob: Job? = null
    private var taskBannerJob: Job? = null
    private var lastChatTelemetryFetchMs: Long = 0L

    init {
        TaskNotificationHelper.ensureChannel(application)
        wsClient.setAutoReconnectEnabled(initialPrefs.autoReconnectEnabled)
        refreshImageCacheSize()

        viewModelScope.launch {
            wsClient.isConnected.collect { connected ->
                _uiState.update { it.copy(wsConnected = connected) }
            }
        }

        viewModelScope.launch {
            wsClient.events.collect { event ->
                handleWsEvent(event)
            }
        }

        val saved = storage.loadPairing()
        if (saved != null) {
            accessToken = saved.accessToken
            _uiState.update {
                it.copy(
                    baseUrl = saved.baseUrl,
                    serverInput = PairingUrlParser.displayHost(saved.baseUrl),
                    destination = AppDestination.HOME,
                )
            }
            bootstrapSession()
        }
    }

    // ==================== Theme, Tabs & Preferences ====================

    fun toggleTheme() {
        val nextMode = if (_uiState.value.preferences.themeMode == ThemeMode.DARK) {
            ThemeMode.LIGHT
        } else {
            ThemeMode.DARK
        }
        setThemeMode(nextMode)
    }

    fun selectTab(tab: MainTab) {
        _uiState.update { it.copy(activeTab = tab) }
        when (tab) {
            MainTab.MONITOR -> {
                refreshUsageOverview(force = false)
                restartUsagePolling()
            }
            MainTab.SETTINGS -> {
                stopUsagePolling()
                refreshVoiceConfig()
                refreshImageCacheSize()
            }
            MainTab.MESSAGES -> {
                stopUsagePolling()
                wsClient.requestUsageRefresh()
            }
        }
    }

    private fun updatePrefs(transform: (AppPreferences) -> AppPreferences) {
        val updated = transform(_uiState.value.preferences)
        storage.savePreferences(updated)
        _uiState.update { it.copy(preferences = updated) }
    }

    fun setThemeMode(mode: ThemeMode) = updatePrefs { it.copy(themeMode = mode) }

    fun setChatFontSize(size: ChatFontSize) = updatePrefs { it.copy(chatFontSize = size) }

    fun setCollapseThinkingByDefault(enabled: Boolean) = updatePrefs { it.copy(collapseThinkingByDefault = enabled) }

    fun setCollapseToolsByDefault(enabled: Boolean) = updatePrefs { it.copy(collapseToolsByDefault = enabled) }

    fun setDefaultTargetMode(mode: TargetMode) {
        updatePrefs { it.copy(defaultTargetMode = mode) }
        _uiState.update { it.copy(targetMode = mode) }
    }

    fun setHapticFeedbackEnabled(enabled: Boolean) = updatePrefs { it.copy(hapticFeedbackEnabled = enabled) }

    fun setKeepScreenAwakeInChat(enabled: Boolean) = updatePrefs { it.copy(keepScreenAwakeInChat = enabled) }

    fun setChatNotchEnabled(enabled: Boolean) = updatePrefs { it.copy(chatNotchEnabled = enabled) }

    fun setChatNotchAlwaysVisible(alwaysVisible: Boolean) = updatePrefs { it.copy(chatNotchAlwaysVisible = alwaysVisible) }

    fun setChatNotchAutoHide(enabled: Boolean) = updatePrefs { it.copy(chatNotchAutoHide = enabled) }

    fun setChatNotchIdleSec(seconds: Int) = updatePrefs { it.copy(chatNotchIdleSec = seconds.coerceIn(3, 60)) }

    fun setChatNotchSide(side: ChatNotchSide) = updatePrefs { it.copy(chatNotchSide = side) }

    fun setChatNotchVertical(vertical: ChatNotchVertical) = updatePrefs { it.copy(chatNotchVertical = vertical) }

    fun setTaskCompleteNotifyEnabled(enabled: Boolean) = updatePrefs { it.copy(taskCompleteNotifyEnabled = enabled) }

    fun setEnterToSend(enabled: Boolean) = updatePrefs { it.copy(enterToSend = enabled) }

    fun dismissTaskBanner() {
        taskBannerJob?.cancel()
        _uiState.update { it.copy(activeTaskBanner = null) }
    }

    fun openConversationFromNotification(conversationId: String) {
        dismissTaskBanner()
        if (conversationId.isBlank() || _uiState.value.destination == AppDestination.PAIRING) return
        openConversation(conversationId, newMode = false, fromProjectDetail = false)
    }

    fun setAutoReconnectEnabled(enabled: Boolean) {
        updatePrefs { it.copy(autoReconnectEnabled = enabled) }
        wsClient.setAutoReconnectEnabled(enabled)
        if (enabled && !_uiState.value.wsConnected && _uiState.value.baseUrl.isNotBlank() && accessToken.isNotBlank()) {
            wsClient.connect(_uiState.value.baseUrl, accessToken)
        }
    }

    fun setUsageAutoRefreshSec(seconds: Int) {
        updatePrefs { it.copy(usageAutoRefreshSec = seconds) }
        if (_uiState.value.activeTab == MainTab.MONITOR && _uiState.value.destination == AppDestination.HOME) {
            restartUsagePolling()
        }
    }

    fun toggleMonitorModule(module: MonitorModule) {
        updatePrefs { prefs ->
            val next = prefs.visibleMonitorModules.toMutableSet()
            if (next.contains(module)) {
                if (next.size > 1) next.remove(module)
            } else {
                next.add(module)
            }
            prefs.copy(visibleMonitorModules = next)
        }
    }

    // ==================== Tab 2: Usage Monitor ====================

    fun setUsageRange(range: String) {
        if (_uiState.value.usageRange == range && _uiState.value.usageOverview != null) return
        _uiState.update { it.copy(usageRange = range) }
        refreshUsageOverview(force = false)
    }

    fun refreshUsageOverview(force: Boolean = true) {
        val baseUrl = _uiState.value.baseUrl
        if (baseUrl.isBlank() || accessToken.isBlank()) return
        val range = _uiState.value.usageRange
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingUsage = true, usageError = null) }
            when (val res = apiClient.getUsageOverview(baseUrl, accessToken, range = range, force = force)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoadingUsage = false,
                            usageOverview = res.data,
                            usageError = null,
                        )
                    }
                }

                is ApiResult.Unauthorized -> {
                    _uiState.update { it.copy(isLoadingUsage = false) }
                    handleUnauthorized(res.message)
                }

                is ApiResult.Error -> {
                    val friendlyErr = if (res.httpCode == 404 || res.message.contains("API route not found", ignoreCase = true)) {
                        "电脑端 AgyPocket 插件仍在运行旧版进程（未加载监控接口），请重载/重启电脑端插件或 Antigravity 后点右上角刷新"
                    } else {
                        res.message
                    }
                    _uiState.update {
                        it.copy(
                            isLoadingUsage = false,
                            usageError = friendlyErr,
                        )
                    }
                }
            }
        }
    }

    private fun fetchInitialUsageTelemetry() {
        val baseUrl = _uiState.value.baseUrl
        if (baseUrl.isBlank() || accessToken.isBlank()) return
        viewModelScope.launch {
            when (val res = apiClient.getUsageQuota(baseUrl, accessToken, force = false)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(usageSnapshot = res.data) }
                }
                else -> Unit
            }
        }
    }

    private fun restartUsagePolling() {
        usagePollingJob?.cancel()
        val intervalSec = _uiState.value.preferences.usageAutoRefreshSec
        if (intervalSec <= 0) return
        usagePollingJob = viewModelScope.launch {
            while (isActive) {
                delay(intervalSec * 1000L)
                val s = _uiState.value
                if (s.destination == AppDestination.HOME && s.activeTab == MainTab.MONITOR && s.baseUrl.isNotBlank()) {
                    refreshUsageOverview(force = false)
                }
            }
        }
    }

    private fun stopUsagePolling() {
        usagePollingJob?.cancel()
        usagePollingJob = null
    }

    fun openProjectFromUsageRank(workspaceName: String, workspacePath: String) {
        val normPath = workspacePath.replace('\\', '/').trimEnd('/').lowercase()
        val normName = workspaceName.trim().lowercase()
        val match = _uiState.value.projects.find { p ->
            p.workspacePaths.any { wp ->
                val clean = wp.replace('\\', '/').trimEnd('/').lowercase()
                normPath.isNotBlank() && (clean == normPath || clean.endsWith("/$normName"))
            } || p.name.equals(workspaceName, ignoreCase = true)
        }
        if (match != null) {
            stopUsagePolling()
            _uiState.update {
                it.copy(
                    activeTab = MainTab.MESSAGES,
                    activeProjectId = match.id,
                    projectConvSearchQuery = "",
                    destination = AppDestination.PROJECT_DETAIL,
                )
            }
        } else {
            _uiState.update { it.copy(toastMessage = "当前对话目录中暂未匹配到项目「$workspaceName」") }
        }
    }

    // ==================== Tab 3: Desktop-Hosted Voice API Config & Cache ====================

    fun refreshVoiceConfig() {
        val baseUrl = _uiState.value.baseUrl
        if (baseUrl.isBlank() || accessToken.isBlank()) return
        viewModelScope.launch {
            when (val res = apiClient.getVoiceConfig(baseUrl, accessToken)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(voiceConfig = res.data) }
                }
                is ApiResult.Unauthorized -> handleUnauthorized(res.message)
                is ApiResult.Error -> Unit
            }
        }
    }

    fun updateMobileVoiceSwitches(
        bargeInEnabled: Boolean? = null,
        autoTts: Boolean? = null,
    ) {
        val baseUrl = _uiState.value.baseUrl
        if (baseUrl.isBlank() || accessToken.isBlank()) return
        val prev = _uiState.value.voiceConfig
        val optimistic = prev.copy(
            bargeInEnabled = bargeInEnabled ?: prev.bargeInEnabled,
            autoTts = autoTts ?: prev.autoTts,
        )
        _uiState.update { it.copy(voiceConfig = optimistic) }
        viewModelScope.launch {
            val payload = JSONObject()
            if (bargeInEnabled != null) payload.put("bargeInEnabled", bargeInEnabled)
            if (autoTts != null) payload.put("autoTts", autoTts)
            when (val res = apiClient.updateVoiceConfig(baseUrl, accessToken, payload)) {
                is ApiResult.Success -> _uiState.update { it.copy(voiceConfig = res.data) }
                is ApiResult.Unauthorized -> handleUnauthorized(res.message)
                is ApiResult.Error -> _uiState.update { it.copy(voiceConfig = prev, toastMessage = res.message) }
            }
        }
    }

    private fun schedulePruneDeliveredItem(itemId: String) {
        viewModelScope.launch {
            delay(1800)
            _uiState.update { s ->
                s.copy(deliveryItems = s.deliveryItems.filterNot { it.id == itemId && it.status == "delivered" })
            }
        }
    }

    fun saveDesktopVoiceConfig(
        provider: String,
        mode: String,
        endpoint: String,
        model: String,
        apiKeyInput: String?,
        autoTts: Boolean,
        bargeInEnabled: Boolean,
        clearApiKey: Boolean = false,
    ) {
        val baseUrl = _uiState.value.baseUrl
        if (baseUrl.isBlank() || accessToken.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingVoiceConfig = true) }
            val payload = JSONObject()
                .put("provider", provider)
                .put("mode", mode)
                .put("endpoint", endpoint.trim())
                .put("model", model.trim())
                .put("autoTts", autoTts)
                .put("bargeInEnabled", bargeInEnabled)
            if (clearApiKey) {
                payload.put("clearApiKey", true)
            } else if (!apiKeyInput.isNullOrBlank()) {
                payload.put("apiKey", apiKeyInput.trim())
            }
            when (val res = apiClient.updateVoiceConfig(baseUrl, accessToken, payload)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSavingVoiceConfig = false,
                            voiceConfig = res.data,
                            toastMessage = if (clearApiKey) "已清空电脑端保存的语音 API Key" else "已同步保存到电脑端配置",
                        )
                    }
                }

                is ApiResult.Unauthorized -> {
                    _uiState.update { it.copy(isSavingVoiceConfig = false) }
                    handleUnauthorized(res.message)
                }

                is ApiResult.Error -> {
                    val friendlyErr = if (res.httpCode == 404 || res.message.contains("API route not found", ignoreCase = true)) {
                        "电脑端 AgyPocket 插件仍在运行旧版进程，请先重载或重启插件后再保存语音配置"
                    } else {
                        res.message
                    }
                    _uiState.update {
                        it.copy(
                            isSavingVoiceConfig = false,
                            toastMessage = "保存语音配置失败：$friendlyErr",
                        )
                    }
                }
            }
        }
    }

    fun testDesktopVoiceConfig() {
        val baseUrl = _uiState.value.baseUrl
        if (baseUrl.isBlank() || accessToken.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isTestingVoiceConfig = true, voiceTestResult = null) }
            when (val res = apiClient.testVoiceConfig(baseUrl, accessToken)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isTestingVoiceConfig = false,
                            voiceTestResult = res.data,
                            toastMessage = res.data.summary.ifBlank { "配置检查完成" },
                        )
                    }
                }

                is ApiResult.Unauthorized -> {
                    _uiState.update { it.copy(isTestingVoiceConfig = false) }
                    handleUnauthorized(res.message)
                }

                is ApiResult.Error -> {
                    val friendlyErr = if (res.httpCode == 404 || res.message.contains("API route not found", ignoreCase = true)) {
                        "电脑端 AgyPocket 插件仍在运行旧版进程，请重载插件后重试"
                    } else {
                        res.message
                    }
                    _uiState.update {
                        it.copy(
                            isTestingVoiceConfig = false,
                            toastMessage = "校验失败：$friendlyErr",
                        )
                    }
                }
            }
        }
    }

    fun refreshImageCacheSize() {
        viewModelScope.launch {
            val bytes = withContext(Dispatchers.IO) {
                val app = getApplication<Application>()
                val coilDir = File(app.cacheDir, "image_cache")
                folderSizeBytes(coilDir)
            }
            _uiState.update { it.copy(imageCacheSizeLabel = formatBytesCompact(bytes)) }
        }
    }

    fun clearImageCache() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                runCatching { imageLoader.memoryCache?.clear() }
                val app = getApplication<Application>()
                val coilDir = File(app.cacheDir, "image_cache")
                runCatching { coilDir.deleteRecursively() }
            }
            refreshImageCacheSize()
            _uiState.update { it.copy(toastMessage = "已清理本地图片缓存") }
        }
    }

    private fun folderSizeBytes(dir: File): Long {
        if (!dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        return dir.listFiles()?.sumOf { folderSizeBytes(it) } ?: 0L
    }

    private fun formatBytesCompact(bytes: Long): String {
        if (bytes <= 0L) return "0 KB"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format("%.0f KB", kb)
        val mb = kb / 1024.0
        return String.format("%.1f MB", mb)
    }

    fun onServerInputChanged(value: String) {
        _uiState.update { it.copy(serverInput = value, pairingError = "") }
    }

    fun onPinInputChanged(value: String) {
        val digits = value.filter { it.isDigit() }.take(6)
        _uiState.update { it.copy(pinInput = digits, pairingError = "") }
    }

    fun openQrScanner() {
        _uiState.update { it.copy(showQrScanner = true, pairingError = "") }
    }

    fun closeQrScanner() {
        _uiState.update { it.copy(showQrScanner = false) }
    }

    fun onQrScanned(rawPayload: String) {
        _uiState.update { it.copy(showQrScanner = false) }
        val parsed = PairingUrlParser.parsePairingPayload(rawPayload)
        if (parsed == null) {
            _uiState.update {
                it.copy(pairingError = "无法识别该二维码，请扫描电脑端 AgyPocket 侧边栏二维码")
            }
            return
        }

        val hostDisplay = PairingUrlParser.displayHost(parsed.baseUrl)
        storage.saveLastServerInput(hostDisplay)
        _uiState.update { it.copy(serverInput = hostDisplay, pairingError = "") }

        if (!parsed.token.isNullOrBlank()) {
            connectWithDirectToken(parsed.baseUrl, parsed.token)
        } else {
            _uiState.update {
                it.copy(pairingError = "已填入服务器地址，请输入电脑端显示的 6 位配对码")
            }
        }
    }

    fun submitPairing() {
        val cur = _uiState.value
        val rawServer = cur.serverInput.trim()
        if (rawServer.isEmpty()) {
            _uiState.update { it.copy(pairingError = "请输入电脑局域网地址，或点击上方扫码一键连接") }
            return
        }

        val parsed = PairingUrlParser.parsePairingPayload(rawServer)
        if (parsed == null) {
            _uiState.update { it.copy(pairingError = "服务器地址格式无效，例如 192.168.1.5:18765") }
            return
        }

        if (!parsed.token.isNullOrBlank()) {
            connectWithDirectToken(parsed.baseUrl, parsed.token)
            return
        }

        val pin = cur.pinInput.trim()
        if (pin.length != 6 || pin.any { !it.isDigit() }) {
            _uiState.update { it.copy(pairingError = "请输入 6 位数字配对码") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isPairing = true, pairingError = "") }
            storage.saveLastServerInput(PairingUrlParser.displayHost(parsed.baseUrl))
            when (val res = apiClient.pairWithPin(parsed.baseUrl, pin)) {
                is ApiResult.Success -> {
                    accessToken = res.data
                    storage.savePairing(parsed.baseUrl, res.data)
                    _uiState.update {
                        it.copy(
                            isPairing = false,
                            baseUrl = parsed.baseUrl,
                            pinInput = "",
                            pairingError = "",
                            destination = AppDestination.HOME,
                        )
                    }
                    bootstrapSession()
                }

                is ApiResult.Unauthorized -> {
                    _uiState.update { it.copy(isPairing = false, pairingError = res.message) }
                }

                is ApiResult.Error -> {
                    _uiState.update { it.copy(isPairing = false, pairingError = res.message) }
                }
            }
        }
    }

    private fun connectWithDirectToken(baseUrl: String, token: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isPairing = true, pairingError = "") }
            when (val statusRes = apiClient.getStatus(baseUrl, token)) {
                is ApiResult.Success -> {
                    accessToken = token
                    storage.savePairing(baseUrl, token)
                    voiceClient.setServerCapabilities(statusRes.data.voiceCapabilities)
                    _uiState.update {
                        it.copy(
                            isPairing = false,
                            baseUrl = baseUrl,
                            bridgeStatus = statusRes.data,
                            voiceConfig = statusRes.data.voiceConfig ?: it.voiceConfig,
                            activeDesktopConvId = statusRes.data.activeConversationId.ifBlank { it.activeDesktopConvId },
                            pinInput = "",
                            pairingError = "",
                            destination = AppDestination.HOME,
                            activeTab = MainTab.MESSAGES,
                        )
                    }
                    loadDirectoryInternal(showRefresh = false)
                    fetchInitialUsageTelemetry()
                    wsClient.connect(baseUrl, token)
                }

                is ApiResult.Unauthorized -> {
                    _uiState.update {
                        it.copy(
                            isPairing = false,
                            pairingError = "二维码凭证已过期或电脑端已重置密钥，请重新扫码或输入 6 位配对码",
                        )
                    }
                }

                is ApiResult.Error -> {
                    _uiState.update { it.copy(isPairing = false, pairingError = statusRes.message) }
                }
            }
        }
    }

    private fun bootstrapSession() {
        val baseUrl = _uiState.value.baseUrl
        if (baseUrl.isBlank() || accessToken.isBlank()) return

        viewModelScope.launch {
            when (val statusRes = apiClient.getStatus(baseUrl, accessToken)) {
                is ApiResult.Success -> {
                    voiceClient.setServerCapabilities(statusRes.data.voiceCapabilities)
                    _uiState.update {
                        it.copy(
                            bridgeStatus = statusRes.data,
                            voiceConfig = statusRes.data.voiceConfig ?: it.voiceConfig,
                            activeDesktopConvId = statusRes.data.activeConversationId.ifBlank { it.activeDesktopConvId },
                        )
                    }
                }

                is ApiResult.Unauthorized -> {
                    handleUnauthorized(statusRes.message)
                    return@launch
                }

                is ApiResult.Error -> {
                    _uiState.update { it.copy(toastMessage = statusRes.message) }
                }
            }
            loadDirectoryInternal(showRefresh = false)
            fetchInitialUsageTelemetry()
            wsClient.connect(baseUrl, accessToken)
        }
    }

    // ==================== 3-Level Navigation (Home -> Project -> Chat) ====================

    fun refreshDirectory() {
        viewModelScope.launch {
            loadDirectoryInternal(showRefresh = true)
            fetchInitialUsageTelemetry()
        }
    }

    private suspend fun loadDirectoryInternal(showRefresh: Boolean) {
        val baseUrl = _uiState.value.baseUrl
        if (baseUrl.isBlank() || accessToken.isBlank()) return
        if (showRefresh) {
            _uiState.update { it.copy(isRefreshingHome = true) }
        }
        when (val res = apiClient.listConversations(baseUrl, accessToken, limit = 80)) {
            is ApiResult.Success -> {
                val curConvId = _uiState.value.currentConvId
                val curConv = res.data.conversations.find { it.id == curConvId }
                _uiState.update { state ->
                    state.copy(
                        isRefreshingHome = false,
                        conversations = res.data.conversations,
                        projects = res.data.projects,
                        activeDesktopConvId = res.data.activeConversationId.ifBlank { state.activeDesktopConvId },
                        currentConvTitle = curConv?.title ?: state.currentConvTitle,
                        currentConvProjectId = curConv?.projectId ?: state.currentConvProjectId,
                        currentConvProjectName = curConv?.projectName ?: state.currentConvProjectName,
                    )
                }
            }

            is ApiResult.Unauthorized -> {
                _uiState.update { it.copy(isRefreshingHome = false) }
                handleUnauthorized(res.message)
            }

            is ApiResult.Error -> {
                _uiState.update {
                    it.copy(
                        isRefreshingHome = false,
                        toastMessage = res.message,
                    )
                }
            }
        }
    }

    fun onProjectSearchQueryChanged(query: String) {
        _uiState.update { it.copy(projectSearchQuery = query) }
    }

    fun onProjectConvSearchQueryChanged(query: String) {
        _uiState.update { it.copy(projectConvSearchQuery = query) }
    }

    fun openProject(projectId: String) {
        _uiState.update {
            it.copy(
                activeProjectId = projectId,
                projectConvSearchQuery = "",
                destination = AppDestination.PROJECT_DETAIL,
            )
        }
    }

    fun navigateBackToHome() {
        wsClient.unsubscribe()
        _uiState.update {
            it.copy(
                destination = AppDestination.HOME,
                projectConvSearchQuery = "",
            )
        }
        viewModelScope.launch { loadDirectoryInternal(showRefresh = false) }
    }

    fun openConversation(
        conversationId: String,
        newMode: Boolean = false,
        projectId: String = "",
        fromProjectDetail: Boolean = false,
    ) {
        seenStepIds.clear()
        chatReturnDestination = if (fromProjectDetail) AppDestination.PROJECT_DETAIL else AppDestination.HOME

        val state = _uiState.value
        val foundConv = state.conversations.find { it.id == conversationId }
        val resolvedProjectId = foundConv?.projectId?.ifBlank { projectId }
            ?: projectId.ifBlank { state.activeProjectId }
        val resolvedProjectName = foundConv?.projectName?.ifBlank { "" }
            ?: state.projects.find { it.id == resolvedProjectId }?.name.orEmpty()

        val defaultTarget = if (newMode || conversationId.isBlank()) {
            TargetMode.NEW
        } else {
            state.preferences.defaultTargetMode
        }

        _uiState.update {
            it.copy(
                destination = AppDestination.CHAT,
                currentConvId = conversationId,
                currentConvTitle = when {
                    conversationId.isBlank() -> "新建对话"
                    foundConv != null -> foundConv.title
                    else -> "会话 ${conversationId.take(8)}"
                },
                currentConvProjectId = resolvedProjectId,
                currentConvProjectName = resolvedProjectName,
                targetMode = defaultTarget,
                messages = emptyList(),
                deliveryItems = emptyList(),
                pendingImageUris = emptyList(),
                uploadProgressText = null,
                isLoadingMessages = conversationId.isNotBlank(),
                currentChatTelemetry = null,
            )
        }

        if (conversationId.isBlank()) {
            wsClient.unsubscribe()
            return
        }

        wsClient.subscribe(conversationId)
        fetchConversationMessages(conversationId)
        fetchChatSessionTelemetry(conversationId, force = false)
    }

    fun navigateBackFromChat() {
        wsClient.unsubscribe()
        val targetDest = if (chatReturnDestination == AppDestination.PROJECT_DETAIL && _uiState.value.activeProjectId.isNotBlank()) {
            AppDestination.PROJECT_DETAIL
        } else {
            AppDestination.HOME
        }
        _uiState.update {
            it.copy(
                destination = targetDest,
                pendingImageUris = emptyList(),
                uploadProgressText = null,
            )
        }
        viewModelScope.launch { loadDirectoryInternal(showRefresh = false) }
    }

    fun refreshCurrentConversation() {
        val convId = _uiState.value.currentConvId
        if (convId.isBlank()) return
        _uiState.update { it.copy(isLoadingMessages = true) }
        fetchConversationMessages(convId)
        fetchChatSessionTelemetry(convId, force = true)
    }

    fun refreshCurrentChatTelemetry() {
        val convId = _uiState.value.currentConvId
        if (convId.isBlank()) return
        fetchChatSessionTelemetry(convId, force = true)
    }

    private fun fetchChatSessionTelemetry(conversationId: String, force: Boolean) {
        val baseUrl = _uiState.value.baseUrl
        if (conversationId.isBlank() || baseUrl.isBlank() || accessToken.isBlank()) return
        val now = System.currentTimeMillis()
        if (!force && now - lastChatTelemetryFetchMs < 3500L &&
            _uiState.value.currentChatTelemetry?.conversationId.equals(conversationId, ignoreCase = true)
        ) {
            return
        }
        lastChatTelemetryFetchMs = now
        viewModelScope.launch {
            when (
                val res = apiClient.getUsageOverview(
                    baseUrl = baseUrl,
                    token = accessToken,
                    range = "all",
                    sessionId = conversationId,
                    force = force,
                )
            ) {
                is ApiResult.Success -> {
                    if (!_uiState.value.currentConvId.equals(conversationId, ignoreCase = true)) return@launch
                    val sess = res.data.session
                    if (sess != null && sess.cascadeId.equals(conversationId, ignoreCase = true)) {
                        val latestStep = sess.recentSteps.lastOrNull()
                        val liveAc = _uiState.value.usageSnapshot?.activeConversation
                        val liveMatches = liveAc != null && liveAc.cascadeId.equals(conversationId, ignoreCase = true)
                        _uiState.update {
                            it.copy(
                                currentChatTelemetry = ChatSessionTelemetry(
                                    conversationId = conversationId,
                                    title = sess.title,
                                    model = sess.model,
                                    stepCount = sess.stepCount,
                                    usedPct = if (liveMatches && liveAc?.usedPct != null) liveAc.usedPct else sess.usedPct,
                                    ttftSec = latestStep?.ttftSec
                                        ?: (if (liveMatches) liveAc?.latestTtftSec else null)
                                        ?: sess.latestTtftSec
                                        ?: sess.avgTtftSec,
                                    avgTtftSec = sess.avgTtftSec,
                                    tps = latestStep?.tps
                                        ?: (if (liveMatches) liveAc?.latestTps else null)
                                        ?: sess.latestTps
                                        ?: sess.avgTps,
                                    avgTps = sess.avgTps,
                                    cacheHitPct = latestStep?.cacheHitPct ?: sess.cacheHitPct,
                                    contextTokens = sess.contextTokens,
                                    limitTokens = sess.limitTokens,
                                    totalTokens = sess.totalTokens,
                                    costUsd = sess.costUsd,
                                    savedCostUsd = sess.savedCostUsd,
                                    recentSteps = sess.recentSteps,
                                ),
                            )
                        }
                    }
                }
                else -> Unit
            }
        }
    }

    private fun fetchConversationMessages(conversationId: String) {
        val baseUrl = _uiState.value.baseUrl
        if (baseUrl.isBlank() || accessToken.isBlank()) return
        viewModelScope.launch {
            when (val res = apiClient.getMessages(baseUrl, accessToken, conversationId, limit = 80)) {
                is ApiResult.Success -> {
                    if (_uiState.value.currentConvId != conversationId) return@launch
                    seenStepIds.clear()
                    res.data.messages.forEach { if (it.id.isNotBlank()) seenStepIds.add(it.id) }
                    _uiState.update { state ->
                        state.copy(
                            isLoadingMessages = false,
                            messages = res.data.messages,
                            currentConvProjectName = res.data.projectName.ifBlank { state.currentConvProjectName },
                        )
                    }
                }

                is ApiResult.Unauthorized -> {
                    _uiState.update { it.copy(isLoadingMessages = false) }
                    handleUnauthorized(res.message)
                }

                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoadingMessages = false,
                            toastMessage = res.message,
                        )
                    }
                }
            }
        }
    }

    // ==================== Chat Composer & Image Attachments ====================

    fun setTargetMode(mode: TargetMode) {
        _uiState.update { it.copy(targetMode = mode) }
    }

    fun onComposerTextChanged(text: String) {
        _uiState.update { it.copy(composerText = text) }
    }

    fun addPendingImages(uris: List<Uri>) {
        if (uris.isEmpty()) return
        _uiState.update { state ->
            val merged = (state.pendingImageUris + uris).distinct().take(MAX_PENDING_IMAGES)
            val truncatedNotice = if (state.pendingImageUris.size + uris.size > MAX_PENDING_IMAGES) {
                "单次最多同时发送 $MAX_PENDING_IMAGES 张图片"
            } else null
            state.copy(
                pendingImageUris = merged,
                toastMessage = truncatedNotice ?: state.toastMessage,
            )
        }
    }

    fun removePendingImage(uri: Uri) {
        _uiState.update { state ->
            state.copy(pendingImageUris = state.pendingImageUris.filterNot { it == uri })
        }
    }

    fun sendCurrentMessage(viaVoiceGateway: Boolean = false) {
        val state = _uiState.value
        val text = state.composerText.trim()
        val images = state.pendingImageUris
        if ((text.isEmpty() && images.isEmpty()) || state.isSending) return

        if (viaVoiceGateway && images.isEmpty() && state.wsConnected) {
            val ok = voiceClient.sendVoiceTextUtterance(
                text = text,
                target = if (state.targetMode == TargetMode.NEW) TargetMode.NEW else TargetMode.CURRENT,
                conversationId = state.currentConvId,
                inputSource = "android_ime_voice",
            )
            if (ok) {
                _uiState.update { it.copy(composerText = "") }
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSending = true, uploadProgressText = null) }

            val uploadedIds = mutableListOf<String>()
            if (images.isNotEmpty()) {
                val appContext = getApplication<Application>()
                for ((index, uri) in images.withIndex()) {
                    _uiState.update {
                        it.copy(uploadProgressText = "正在上传图片 ${index + 1}/${images.size}…")
                    }
                    val prepared = ImageHelper.prepareImageForUpload(appContext, uri)
                    if (prepared.isFailure) {
                        _uiState.update {
                            it.copy(
                                isSending = false,
                                uploadProgressText = null,
                                toastMessage = "读取图片失败：${prepared.exceptionOrNull()?.localizedMessage ?: "未知错误"}",
                            )
                        }
                        return@launch
                    }
                    val img = prepared.getOrThrow()
                    when (
                        val uploadRes = apiClient.uploadImage(
                            baseUrl = state.baseUrl,
                            token = accessToken,
                            bytes = img.bytes,
                            mimeType = img.mimeType,
                            filename = img.filename,
                        )
                    ) {
                        is ApiResult.Success -> {
                            uploadedIds.add(uploadRes.data.id)
                        }

                        is ApiResult.Unauthorized -> {
                            _uiState.update { it.copy(isSending = false, uploadProgressText = null) }
                            handleUnauthorized(uploadRes.message)
                            return@launch
                        }

                        is ApiResult.Error -> {
                            _uiState.update {
                                it.copy(
                                    isSending = false,
                                    uploadProgressText = null,
                                    toastMessage = uploadRes.message,
                                )
                            }
                            return@launch
                        }
                    }
                }
            }

            _uiState.update {
                it.copy(uploadProgressText = if (uploadedIds.isNotEmpty()) "正在送入电脑对话…" else null)
            }

            when (
                val res = apiClient.sendMessage(
                    baseUrl = state.baseUrl,
                    token = accessToken,
                    text = text,
                    target = state.targetMode,
                    conversationId = state.currentConvId,
                    projectId = state.currentConvProjectId,
                    mediaIds = uploadedIds,
                    clientName = deviceLabel,
                    inputSource = if (uploadedIds.isNotEmpty()) "android_app_multimodal" else "android_app_ime",
                )
            ) {
                is ApiResult.Success -> {
                    val item = res.data
                    _uiState.update { s ->
                        val nextDeliveries = item?.let { upsertDelivery(s.deliveryItems, it) } ?: s.deliveryItems
                        s.copy(
                            isSending = false,
                            uploadProgressText = null,
                            composerText = "",
                            pendingImageUris = emptyList(),
                            deliveryItems = nextDeliveries,
                        )
                    }
                    if (item != null) {
                        maybeBindCreatedConversation(item)
                        if (item.status == "delivered") {
                            schedulePruneDeliveredItem(item.id)
                        }
                    }
                }

                is ApiResult.Unauthorized -> {
                    _uiState.update { it.copy(isSending = false, uploadProgressText = null) }
                    handleUnauthorized(res.message)
                }

                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSending = false,
                            uploadProgressText = null,
                            toastMessage = res.message,
                        )
                    }
                }
            }
        }
    }

    // ==================== Image Viewer & Save to Gallery ====================

    fun openImageViewer(images: List<MediaAttachment>, index: Int) {
        if (images.isEmpty()) return
        val safeIdx = index.coerceIn(0, images.lastIndex)
        _uiState.update { it.copy(imageViewer = ImageViewerState(images = images, initialIndex = safeIdx)) }
    }

    fun closeImageViewer() {
        _uiState.update { it.copy(imageViewer = null) }
    }

    fun saveAttachmentToGallery(attachment: MediaAttachment) {
        val state = _uiState.value
        if (state.isSavingImage || state.baseUrl.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingImage = true) }
            val fullUrl = attachment.fullUrl(state.baseUrl)
            when (val dl = apiClient.downloadImageBytes(fullUrl, accessToken)) {
                is ApiResult.Success -> {
                    val (bytes, mime) = dl.data
                    val saved = ImageHelper.saveImageToGallery(
                        context = getApplication(),
                        bytes = bytes,
                        filename = attachment.filename,
                        mimeType = mime.ifBlank { attachment.mimeType },
                    )
                    _uiState.update {
                        it.copy(
                            isSavingImage = false,
                            toastMessage = saved.getOrElse { err ->
                                "保存失败：${err.localizedMessage ?: "请检查相册权限"}"
                            },
                        )
                    }
                }

                is ApiResult.Unauthorized -> {
                    _uiState.update { it.copy(isSavingImage = false, imageViewer = null) }
                    handleUnauthorized(dl.message)
                }

                is ApiResult.Error -> {
                    _uiState.update { it.copy(isSavingImage = false, toastMessage = dl.message) }
                }
            }
        }
    }

    // ==================== Voice & Lifecycle ====================

    fun openVoiceSheet() {
        _uiState.update { it.copy(showVoiceSheet = true) }
    }

    fun closeVoiceSheet() {
        _uiState.update { it.copy(showVoiceSheet = false) }
    }

    fun runVoicePipelineDiagnostic() {
        viewModelScope.launch {
            voiceClient.appendLog("开始测试预留实时语音控制通道")
            val started = voiceClient.startSession(
                adapterId = "realtime-voice-control-stub",
                mode = "duplex_realtime",
                conversationId = _uiState.value.currentConvId,
            )
            if (!started) return@launch
            delay(250)
            voiceClient.sendProbeAudioFrame(seq = 1)
            delay(280)
            voiceClient.sendBargeIn()
            delay(280)
            voiceClient.stopSession()
        }
    }

    fun sendViaVoiceRouteFromSheet() {
        if (_uiState.value.composerText.trim().isEmpty()) {
            voiceClient.appendLog("请先进入对话并在底部输入框填写内容")
            return
        }
        closeVoiceSheet()
        sendCurrentMessage(viaVoiceGateway = true)
    }

    fun disconnectPairing() {
        stopUsagePolling()
        wsClient.disconnect()
        storage.clearToken()
        accessToken = ""
        seenStepIds.clear()
        _uiState.update {
            it.copy(
                destination = AppDestination.PAIRING,
                activeTab = MainTab.MESSAGES,
                wsConnected = false,
                pairingError = "已主动断开配对",
                showVoiceSheet = false,
                imageViewer = null,
                conversations = emptyList(),
                projects = emptyList(),
                messages = emptyList(),
                deliveryItems = emptyList(),
                pendingImageUris = emptyList(),
                usageSnapshot = null,
                usageOverview = null,
                voiceTestResult = null,
            )
        }
    }

    fun clearToastMessage() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    private fun handleUnauthorized(message: String) {
        wsClient.disconnect()
        storage.clearToken()
        accessToken = ""
        _uiState.update {
            it.copy(
                destination = AppDestination.PAIRING,
                wsConnected = false,
                showVoiceSheet = false,
                imageViewer = null,
                pairingError = message.ifBlank { "配对凭证已失效，请重新扫码或输入配对码" },
            )
        }
    }

    private fun handleWsEvent(event: WsEvent) {
        when (event) {
            is WsEvent.AuthOk -> {
                voiceClient.setServerCapabilities(event.voiceCapabilities)
                _uiState.update {
                    it.copy(
                        bridgeStatus = event.status,
                        voiceConfig = event.voiceConfig ?: event.status.voiceConfig ?: it.voiceConfig,
                        usageSnapshot = event.usageSnapshot ?: it.usageSnapshot,
                        wsConnected = true,
                        activeDesktopConvId = event.status.activeConversationId.ifBlank { it.activeDesktopConvId },
                    )
                }
            }

            is WsEvent.AuthRevoked -> {
                handleUnauthorized(event.reason)
            }

            is WsEvent.BridgeStatusUpdated -> {
                _uiState.update {
                    it.copy(
                        bridgeStatus = event.status,
                        voiceConfig = event.status.voiceConfig ?: it.voiceConfig,
                        activeDesktopConvId = event.status.activeConversationId.ifBlank { it.activeDesktopConvId },
                    )
                }
            }

            is WsEvent.UsageSnapshotUpdated -> {
                _uiState.update { state ->
                    val ac = event.snapshot.activeConversation
                    val curTel = state.currentChatTelemetry
                    val nextTel = if (state.destination == AppDestination.CHAT &&
                        ac != null &&
                        ac.cascadeId.equals(state.currentConvId, ignoreCase = true)
                    ) {
                        (curTel ?: ChatSessionTelemetry(conversationId = state.currentConvId)).copy(
                            usedPct = ac.usedPct ?: curTel?.usedPct,
                            ttftSec = ac.latestTtftSec ?: curTel?.ttftSec,
                            tps = ac.latestTps ?: curTel?.tps,
                        )
                    } else {
                        curTel
                    }
                    state.copy(
                        usageSnapshot = event.snapshot,
                        currentChatTelemetry = nextTel,
                    )
                }
            }

            is WsEvent.VoiceConfigUpdated -> {
                _uiState.update { it.copy(voiceConfig = event.config) }
            }

            is WsEvent.TranscriptAppended -> {
                val state = _uiState.value
                if (state.destination == AppDestination.CHAT && event.conversationId == state.currentConvId) {
                    val fresh = event.items.filter { item ->
                        item.id.isBlank() || seenStepIds.add(item.id)
                    }
                    if (fresh.isNotEmpty()) {
                        val hasUserOrAssistant = fresh.any { it.role == "user" || it.role == "assistant" }
                        _uiState.update { s ->
                            s.copy(
                                messages = s.messages + fresh,
                                deliveryItems = if (hasUserOrAssistant) {
                                    s.deliveryItems.filterNot { it.status == "delivered" }
                                } else {
                                    s.deliveryItems
                                },
                            )
                        }
                        if (fresh.any { it.role == "assistant" }) {
                            fetchChatSessionTelemetry(event.conversationId, force = false)
                        }
                    }
                }
            }

            is WsEvent.TranscriptReplaced -> {
                val state = _uiState.value
                if (state.destination == AppDestination.CHAT && event.conversationId == state.currentConvId) {
                    seenStepIds.clear()
                    event.messages.forEach { if (it.id.isNotBlank()) seenStepIds.add(it.id) }
                    _uiState.update { s ->
                        s.copy(
                            isLoadingMessages = false,
                            messages = event.messages,
                            deliveryItems = s.deliveryItems.filterNot { it.status == "delivered" },
                            conversations = s.conversations.map { conv ->
                                if (conv.id == event.conversationId) conv.copy(runState = event.runState) else conv
                            },
                        )
                    }
                    fetchChatSessionTelemetry(event.conversationId, force = true)
                }
                viewModelScope.launch {
                    loadDirectoryInternal(showRefresh = false)
                    fetchInitialUsageTelemetry()
                }
            }

            is WsEvent.DeliveryUpdated -> {
                val state = _uiState.value
                val matchesConv = event.item.conversationId.isBlank() ||
                    event.item.conversationId == state.currentConvId ||
                    event.item.continuedFromId == state.currentConvId
                if (state.destination == AppDestination.CHAT && matchesConv) {
                    _uiState.update { it.copy(deliveryItems = upsertDelivery(it.deliveryItems, event.item)) }
                    maybeBindCreatedConversation(event.item)
                    if (event.item.status == "delivered") {
                        schedulePruneDeliveredItem(event.item.id)
                    }
                }
            }

            is WsEvent.TaskCompleted -> {
                val state = _uiState.value
                if (state.preferences.taskCompleteNotifyEnabled) {
                    TaskNotificationHelper.showTaskCompletedNotification(
                        context = getApplication(),
                        conversationId = event.conversationId,
                        title = event.title,
                        projectName = event.projectName,
                        preview = event.preview,
                    )
                    val banner = TaskCompletedBanner(
                        conversationId = event.conversationId,
                        title = event.title,
                        projectName = event.projectName,
                        preview = event.preview,
                        completedAt = event.completedAt,
                    )
                    _uiState.update { it.copy(activeTaskBanner = banner) }
                    taskBannerJob?.cancel()
                    taskBannerJob = viewModelScope.launch {
                        delay(6500)
                        _uiState.update { s ->
                            if (s.activeTaskBanner?.completedAt == banner.completedAt) {
                                s.copy(activeTaskBanner = null)
                            } else s
                        }
                    }
                }
                if (state.destination == AppDestination.CHAT && event.conversationId == state.currentConvId) {
                    fetchChatSessionTelemetry(event.conversationId, force = false)
                }
                viewModelScope.launch { loadDirectoryInternal(showRefresh = false) }
            }

            is WsEvent.ConversationsUpdated -> {
                val cur = _uiState.value
                viewModelScope.launch {
                    loadDirectoryInternal(showRefresh = false)
                    fetchInitialUsageTelemetry()
                }
                if (cur.destination == AppDestination.HOME && cur.activeTab == MainTab.MONITOR) {
                    refreshUsageOverview(force = false)
                }
            }

            is WsEvent.VoiceFrame -> {
                voiceClient.handleServerEvent(event.type, event.raw)
                val dispatchItem = event.dispatchItem
                if (dispatchItem != null && _uiState.value.destination == AppDestination.CHAT) {
                    _uiState.update {
                        it.copy(deliveryItems = upsertDelivery(it.deliveryItems, dispatchItem))
                    }
                }
            }
        }
    }

    private fun maybeBindCreatedConversation(item: DeliveryItem) {
        val createdId = item.createdConversationId
        if (createdId.isBlank()) return
        val state = _uiState.value
        val shouldSwitch = state.currentConvId.isBlank() ||
            state.currentConvId == item.continuedFromId ||
            state.currentConvId == item.conversationId
        if (!shouldSwitch || state.currentConvId == createdId) return

        wsClient.subscribe(createdId)
        _uiState.update {
            it.copy(
                currentConvId = createdId,
                activeDesktopConvId = createdId,
                targetMode = TargetMode.CONTINUE,
                toastMessage = if (item.continuationMode == "relay") {
                    "已后台接力开启续写会话（免打开侧边栏）"
                } else it.toastMessage,
            )
        }
        fetchConversationMessages(createdId)
    }

    private fun upsertDelivery(list: List<DeliveryItem>, incoming: DeliveryItem): List<DeliveryItem> {
        val idx = list.indexOfFirst { it.id == incoming.id }
        return if (idx >= 0) {
            list.toMutableList().apply { this[idx] = incoming }
        } else {
            list + incoming
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopUsagePolling()
        wsClient.disconnect()
    }

    companion object {
        const val MAX_PENDING_IMAGES = 6
    }
}
