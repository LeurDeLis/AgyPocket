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
import com.example.agypocket.data.model.ConnectedClientInfo
import com.example.agypocket.data.model.ConversationItem
import com.example.agypocket.data.model.DeliveryItem
import com.example.agypocket.data.model.HomeNavigationMode
import com.example.agypocket.data.model.MainTab
import com.example.agypocket.data.model.MediaAttachment
import com.example.agypocket.data.model.MonitorModule
import com.example.agypocket.data.model.PlanBadgeStyle
import com.example.agypocket.data.model.ProjectItem
import com.example.agypocket.data.model.TargetMode
import com.example.agypocket.data.model.ThemeMode
import com.example.agypocket.data.model.TranscriptMessage
import com.example.agypocket.data.model.UsageLiveSnapshot
import com.example.agypocket.data.model.UsageOverviewResponse
import com.example.agypocket.data.network.AgyPocketApiClient
import com.example.agypocket.data.network.AgyPocketWsClient
import com.example.agypocket.data.network.ApiResult
import com.example.agypocket.data.network.PairingUrlParser
import com.example.agypocket.data.network.WsEvent
import com.example.agypocket.data.notifications.TaskNotificationHelper
import com.example.agypocket.data.storage.AppPreferences
import com.example.agypocket.data.storage.PairingStorage
import com.example.agypocket.data.update.AppBuildInfo
import com.example.agypocket.data.update.AppUpdateManager
import com.example.agypocket.data.update.AppUpdateRelease
import com.example.agypocket.data.update.AppUpdateUiState
import com.example.agypocket.data.update.UpdateChannel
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
    val isDrawerOpen: Boolean = false,
    val drawerHighlightedProjectId: String = "",
    val drawerSearchQuery: String = "",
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
    val queueItems: List<DeliveryItem> = emptyList(),
    val isLoadingQueue: Boolean = false,
    val targetMode: TargetMode = TargetMode.CONTINUE,
    val composerText: String = "",
    val pendingImageUris: List<Uri> = emptyList(),
    val uploadProgressText: String? = null,
    val isSending: Boolean = false,
    val isSavingImage: Boolean = false,
    val imageViewer: ImageViewerState? = null,
    val toastMessage: String? = null,
    val activeTaskBanner: TaskCompletedBanner? = null,
    val showQrScanner: Boolean = false,
    // Tab 2: Usage Monitor State
    val usageSnapshot: UsageLiveSnapshot? = null,
    val usageOverview: UsageOverviewResponse? = null,
    val usageRange: String = "7d",
    val isLoadingUsage: Boolean = false,
    val isRefreshingUsage: Boolean = false,
    val usageError: String? = null,
    // Level 3 Chat Side Notch (per-conversation telemetry)
    val currentChatTelemetry: ChatSessionTelemetry? = null,
    // Tab 3: Maintenance & Updates
    val appUpdate: AppUpdateUiState = AppUpdateUiState(),
    val imageCacheSizeLabel: String = "计算中…",
) {
    val isDarkTheme: Boolean
        get() = preferences.themeMode == ThemeMode.DARK

    val homeNavigationMode: HomeNavigationMode
        get() = preferences.homeNavigationMode

    val isDrawerMode: Boolean
        get() = preferences.homeNavigationMode == HomeNavigationMode.DRAWER

    val isWorkspaceMode: Boolean
        get() = preferences.homeNavigationMode == HomeNavigationMode.WORKSPACE

    /**
     * True when the chat stream is actively shown (either full-screen secondary chat or drawer-mode Tab 0).
     */
    val isViewingChat: Boolean
        get() = destination == AppDestination.CHAT ||
            (destination == AppDestination.HOME && activeTab == MainTab.MESSAGES && isDrawerMode)

    val connectedClients: List<ConnectedClientInfo>
        get() = bridgeStatus?.connectedClients ?: emptyList()

    val connectedClientsCount: Int
        get() {
            val reported = bridgeStatus?.connectedClients?.size ?: 0
            if (reported > 0) return reported
            return if (wsConnected) 1 else 0
        }

    val pendingQueueCount: Int
        get() {
            val fromStatus = bridgeStatus?.queuedCount ?: 0
            if (fromStatus > 0) return fromStatus
            return queueItems.count { it.status == "queued" || it.status == "dispatching" }
        }

    val allowMobileSend: Boolean
        get() = bridgeStatus?.allowMobileSend ?: true

    val autoInjectOnPanel: Boolean
        get() = bridgeStatus?.autoInjectOnPanel ?: true

    val waitUntilDesktopIdle: Boolean
        get() = bridgeStatus?.waitUntilDesktopIdle ?: true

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

    val isCurrentConversationRunning: Boolean
        get() = currentConvId.isNotBlank() && (
            conversations.any { it.id == currentConvId && it.runState == "RUN_STATE_RUNNING" } ||
                usageSnapshot?.activeSessions?.any {
                    it.cascadeId.equals(currentConvId, ignoreCase = true) && it.isRunning
                } == true ||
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
    private val appUpdateManager = AppUpdateManager(apiClient.okHttpClient)
    private val updatePrefs = application.getSharedPreferences("agypocket_ota_prefs", android.content.Context.MODE_PRIVATE)
    private var initialLanUpdateChecked = false
    private val deviceLabel = "Android (${Build.MODEL.orEmpty().ifBlank { "Phone" }})".take(48)
    private val wsClient = AgyPocketWsClient(
        okHttpClient = apiClient.okHttpClient,
        scope = viewModelScope,
        clientName = deviceLabel,
    )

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

    private val seenStepIds = LinkedHashSet<String>()
    private var chatReturnDestination: AppDestination = AppDestination.HOME
    private var drawerExplicitNewChat: Boolean = false
    private var usagePollingJob: Job? = null
    private var usageRefreshJob: Job? = null
    private var usageRefreshSeq: Long = 0L
    private var taskBannerJob: Job? = null
    private var lastChatTelemetryFetchMs: Long = 0L

    init {
        TaskNotificationHelper.ensureChannel(application)
        wsClient.setAutoReconnectEnabled(initialPrefs.autoReconnectEnabled)
        viewModelScope.launch(Dispatchers.IO) { AppUpdateManager.cleanupCachedApks(application) }
        val buildInfo = AppBuildInfo()
        val defaultChannel = UpdateChannel.fromWire(buildInfo.updateChannel)
        val savedChan = updatePrefs.getString("preferred_update_channel", null)
        val selectedChan = if (defaultChannel == UpdateChannel.STORE) {
            UpdateChannel.STORE
        } else if (!savedChan.isNullOrBlank()) {
            UpdateChannel.fromWire(savedChan)
        } else {
            defaultChannel
        }
        _uiState.update {
            it.copy(appUpdate = AppUpdateUiState(buildInfo = buildInfo, selectedChannel = selectedChan))
        }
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
        _uiState.update {
            it.copy(
                activeTab = tab,
                isDrawerOpen = false,
                drawerHighlightedProjectId = "",
            )
        }
        when (tab) {
            MainTab.MONITOR -> {
                refreshUsageOverview(force = false, showRefresh = false)
                restartUsagePolling()
            }
            MainTab.SETTINGS -> {
                stopUsagePolling()
                refreshImageCacheSize()
                fetchQueue(silent = true)
            }
            MainTab.MESSAGES -> {
                stopUsagePolling()
                wsClient.requestUsageRefresh()
                val cur = _uiState.value
                if (cur.isDrawerMode) {
                    if (cur.currentConvId.isBlank() && !drawerExplicitNewChat) {
                        ensureDrawerConversationSelected()
                    } else if (cur.currentConvId.isNotBlank()) {
                        wsClient.subscribe(cur.currentConvId)
                    }
                }
            }
        }
    }

    fun setHomeNavigationMode(mode: HomeNavigationMode) {
        if (_uiState.value.preferences.homeNavigationMode == mode) {
            if (_uiState.value.isDrawerOpen) closeDrawer()
            return
        }
        updatePrefs { it.copy(homeNavigationMode = mode) }

        if (mode == HomeNavigationMode.DRAWER) {
            val cur = _uiState.value
            val wasInSubPage = cur.destination == AppDestination.CHAT ||
                cur.destination == AppDestination.PROJECT_DETAIL
            _uiState.update {
                it.copy(
                    isDrawerOpen = false,
                    drawerHighlightedProjectId = "",
                    destination = if (wasInSubPage) AppDestination.HOME else it.destination,
                    activeTab = if (wasInSubPage) MainTab.MESSAGES else it.activeTab,
                )
            }
            ensureDrawerConversationSelected()
        } else {
            _uiState.update {
                it.copy(
                    isDrawerOpen = false,
                    drawerHighlightedProjectId = "",
                )
            }
            if (!_uiState.value.isViewingChat) {
                wsClient.unsubscribe()
            }
        }
    }

    /**
     * Jumps directly to Tab 0 (Chat in drawer mode, Workspace in workspace mode).
     */
    fun goToHomeTab() {
        stopUsagePolling()
        _uiState.update {
            it.copy(
                destination = AppDestination.HOME,
                activeTab = MainTab.MESSAGES,
                isDrawerOpen = false,
                drawerHighlightedProjectId = "",
            )
        }
        wsClient.requestUsageRefresh()
        val cur = _uiState.value
        if (cur.isDrawerMode) {
            if (cur.currentConvId.isBlank() && !drawerExplicitNewChat) {
                ensureDrawerConversationSelected()
            } else if (cur.currentConvId.isNotBlank()) {
                wsClient.subscribe(cur.currentConvId)
            }
        } else {
            wsClient.unsubscribe()
            if (cur.projects.isEmpty()) {
                viewModelScope.launch { loadDirectoryInternal(showRefresh = false) }
            }
        }
    }

    fun openDrawer(highlightProjectId: String? = null) {
        if (_uiState.value.destination == AppDestination.PAIRING) return
        _uiState.update {
            it.copy(
                isDrawerOpen = true,
                drawerHighlightedProjectId = highlightProjectId ?: it.drawerHighlightedProjectId,
            )
        }
        fetchQueue(silent = true)
    }

    fun closeDrawer() {
        val cur = _uiState.value
        if (!cur.isDrawerOpen && cur.drawerHighlightedProjectId.isEmpty()) return
        _uiState.update {
            it.copy(
                isDrawerOpen = false,
                drawerHighlightedProjectId = "",
            )
        }
    }

    fun toggleDrawer() {
        if (_uiState.value.isDrawerOpen) {
            closeDrawer()
        } else {
            openDrawer()
        }
    }

    fun onDrawerSearchQueryChanged(query: String) {
        _uiState.update { it.copy(drawerSearchQuery = query) }
    }

    /**
     * Read-only fetch of recent delivery queue items (`GET /api/queue`).
     * Silently returns empty list on legacy servers returning 404.
     */
    fun fetchQueue(silent: Boolean = true) {
        val baseUrl = _uiState.value.baseUrl
        if (baseUrl.isBlank() || accessToken.isBlank()) return
        viewModelScope.launch {
            if (!silent) {
                _uiState.update { it.copy(isLoadingQueue = true) }
            }
            when (val res = apiClient.fetchQueue(baseUrl, accessToken)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoadingQueue = false,
                            queueItems = res.data,
                        )
                    }
                }
                is ApiResult.Unauthorized -> {
                    _uiState.update { it.copy(isLoadingQueue = false) }
                    if (!silent) handleUnauthorized(res.message)
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoadingQueue = false,
                            toastMessage = if (silent) it.toastMessage else res.message,
                        )
                    }
                }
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

    fun setPlanBadgeStyle(style: PlanBadgeStyle) = updatePrefs { it.copy(planBadgeStyle = style) }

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
        refreshUsageOverview(force = false, showRefresh = false)
    }

    fun refreshUsageOverview(
        force: Boolean = true,
        showRefresh: Boolean = force,
    ) {
        val baseUrl = _uiState.value.baseUrl
        if (baseUrl.isBlank() || accessToken.isBlank()) return
        if (!showRefresh && _uiState.value.isRefreshingUsage) return
        val range = _uiState.value.usageRange
        usageRefreshJob?.cancel()
        val seq = ++usageRefreshSeq
        usageRefreshJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingUsage = true,
                    isRefreshingUsage = showRefresh,
                    usageError = if (showRefresh) null else it.usageError,
                )
            }
            when (val res = apiClient.getUsageOverview(baseUrl, accessToken, range = range, force = force)) {
                is ApiResult.Success -> {
                    if (seq != usageRefreshSeq) return@launch
                    _uiState.update {
                        it.copy(
                            isLoadingUsage = false,
                            isRefreshingUsage = false,
                            usageOverview = res.data,
                            usageError = null,
                        )
                    }
                }

                is ApiResult.Unauthorized -> {
                    if (seq != usageRefreshSeq) return@launch
                    _uiState.update {
                        it.copy(
                            isLoadingUsage = false,
                            isRefreshingUsage = false,
                        )
                    }
                    handleUnauthorized(res.message)
                }

                is ApiResult.Error -> {
                    if (seq != usageRefreshSeq) return@launch
                    val friendlyErr = if (res.httpCode == 404 || res.message.contains("API route not found", ignoreCase = true)) {
                        "电脑端 AgyPocket 插件仍在运行旧版进程（未加载监控接口），请重载/重启电脑端插件或 Antigravity 后点右上角刷新"
                    } else {
                        res.message
                    }
                    _uiState.update {
                        it.copy(
                            isLoadingUsage = false,
                            isRefreshingUsage = false,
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
                    refreshUsageOverview(force = false, showRefresh = false)
                }
            }
        }
    }

    private fun stopUsagePolling() {
        usagePollingJob?.cancel()
        usagePollingJob = null
    }

    /**
     * Smart cross-tab routing from Usage Monitor project ranking:
     * - Drawer mode: switches to home chat tab, opens the 82% drawer, and highlights the target project.
     * - Workspace mode: navigates directly to ProjectDetailScreen for the target project.
     */
    fun openProjectFromMonitor(projectId: String) {
        val match = _uiState.value.projects.find { it.id == projectId }
        if (match == null) {
            _uiState.update { it.copy(toastMessage = "当前对话目录中暂未找到该项目") }
            return
        }
        stopUsagePolling()
        if (_uiState.value.isDrawerMode) {
            _uiState.update {
                it.copy(
                    destination = AppDestination.HOME,
                    activeTab = MainTab.MESSAGES,
                    isDrawerOpen = true,
                    drawerHighlightedProjectId = match.id,
                )
            }
            if (_uiState.value.currentConvId.isBlank() && !drawerExplicitNewChat) {
                ensureDrawerConversationSelected()
            }
            fetchQueue(silent = true)
        } else {
            _uiState.update {
                it.copy(
                    activeTab = MainTab.MESSAGES,
                    activeProjectId = match.id,
                    projectConvSearchQuery = "",
                    destination = AppDestination.PROJECT_DETAIL,
                    isDrawerOpen = false,
                    drawerHighlightedProjectId = "",
                )
            }
            fetchQueue(silent = true)
        }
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
            openProjectFromMonitor(match.id)
        } else {
            _uiState.update { it.copy(toastMessage = "当前对话目录中暂未匹配到项目「$workspaceName」") }
        }
    }

    // ==================== Tab 3: Maintenance & Cache ====================

    private fun schedulePruneDeliveredItem(itemId: String) {
        viewModelScope.launch {
            delay(1800)
            _uiState.update { s ->
                s.copy(deliveryItems = s.deliveryItems.filterNot { it.id == itemId && it.status == "delivered" })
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
                it.copy(
                    destination = AppDestination.PAIRING,
                    pairingError = "已填入服务器地址，请输入电脑端显示的 6 位配对码",
                )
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
                    val prevBaseUrl = _uiState.value.baseUrl
                    val serverChanged = !prevBaseUrl.equals(parsed.baseUrl, ignoreCase = true)
                    accessToken = res.data
                    storage.savePairing(parsed.baseUrl, res.data)
                    // Reset LAN OTA check flag so re-pairing or switching ports always auto-checks once.
                    initialLanUpdateChecked = false
                    if (serverChanged) {
                        seenStepIds.clear()
                        drawerExplicitNewChat = false
                    }
                    _uiState.update {
                        it.copy(
                            isPairing = false,
                            baseUrl = parsed.baseUrl,
                            pinInput = "",
                            pairingError = "",
                            destination = AppDestination.HOME,
                            activeTab = MainTab.MESSAGES,
                            isDrawerOpen = false,
                            drawerHighlightedProjectId = "",
                            currentConvId = if (serverChanged) "" else it.currentConvId,
                            currentConvTitle = if (serverChanged) "" else it.currentConvTitle,
                            currentConvProjectId = if (serverChanged) "" else it.currentConvProjectId,
                            currentConvProjectName = if (serverChanged) "" else it.currentConvProjectName,
                            messages = if (serverChanged) emptyList() else it.messages,
                            deliveryItems = if (serverChanged) emptyList() else it.deliveryItems,
                            queueItems = if (serverChanged) emptyList() else it.queueItems,
                            currentChatTelemetry = if (serverChanged) null else it.currentChatTelemetry,
                            appUpdate = if (it.appUpdate.isDownloading) {
                                it.appUpdate
                            } else {
                                it.appUpdate.copy(
                                    availableRelease = null,
                                    dismissedReleaseId = "",
                                    errorMessage = null,
                                )
                            },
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
                    val prevBaseUrl = _uiState.value.baseUrl
                    val serverChanged = !prevBaseUrl.equals(baseUrl, ignoreCase = true)
                    accessToken = token
                    storage.savePairing(baseUrl, token)
                    // Reset LAN OTA check flag so re-scanning QR or switching server/port always auto-checks once.
                    initialLanUpdateChecked = false
                    if (serverChanged) {
                        seenStepIds.clear()
                        drawerExplicitNewChat = false
                    }
                    _uiState.update {
                        it.copy(
                            isPairing = false,
                            baseUrl = baseUrl,
                            bridgeStatus = statusRes.data,
                            activeDesktopConvId = statusRes.data.activeConversationId.ifBlank {
                                if (serverChanged) "" else it.activeDesktopConvId
                            },
                            pinInput = "",
                            pairingError = "",
                            destination = AppDestination.HOME,
                            activeTab = MainTab.MESSAGES,
                            isDrawerOpen = false,
                            drawerHighlightedProjectId = "",
                            currentConvId = if (serverChanged) "" else it.currentConvId,
                            currentConvTitle = if (serverChanged) "" else it.currentConvTitle,
                            currentConvProjectId = if (serverChanged) "" else it.currentConvProjectId,
                            currentConvProjectName = if (serverChanged) "" else it.currentConvProjectName,
                            messages = if (serverChanged) emptyList() else it.messages,
                            deliveryItems = if (serverChanged) emptyList() else it.deliveryItems,
                            queueItems = if (serverChanged) emptyList() else it.queueItems,
                            currentChatTelemetry = if (serverChanged) null else it.currentChatTelemetry,
                            appUpdate = if (it.appUpdate.isDownloading) {
                                it.appUpdate
                            } else {
                                it.appUpdate.copy(
                                    availableRelease = null,
                                    dismissedReleaseId = "",
                                    errorMessage = null,
                                )
                            },
                        )
                    }
                    loadDirectoryInternal(showRefresh = false)
                    fetchInitialUsageTelemetry()
                    fetchQueue(silent = true)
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
                    _uiState.update {
                        it.copy(
                            bridgeStatus = statusRes.data,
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
            fetchQueue(silent = true)
            wsClient.connect(baseUrl, accessToken)
        }
    }

    // ==================== 3-Level & Dual-Mode Navigation ====================

    fun refreshDirectory() {
        viewModelScope.launch {
            loadDirectoryInternal(showRefresh = true)
            fetchInitialUsageTelemetry()
            fetchQueue(silent = true)
        }
    }

    private fun resolveAutoConversationId(
        conversations: List<ConversationItem>,
        activeDesktopConvId: String,
    ): String {
        if (activeDesktopConvId.isNotBlank() && conversations.any { it.id == activeDesktopConvId }) {
            return activeDesktopConvId
        }
        val running = conversations
            .filter { it.runState == "RUN_STATE_RUNNING" }
            .sortedByDescending { it.updateTime }
        if (running.isNotEmpty()) return running.first().id
        val latest = conversations.sortedByDescending { it.updateTime }.firstOrNull()
        return latest?.id.orEmpty()
    }

    private fun ensureDrawerConversationSelected(force: Boolean = false) {
        val cur = _uiState.value
        if (!cur.isDrawerMode || cur.destination == AppDestination.PAIRING) return
        if (!force && (cur.currentConvId.isNotBlank() || drawerExplicitNewChat)) return

        val resolvedId = resolveAutoConversationId(
            conversations = cur.conversations,
            activeDesktopConvId = cur.activeDesktopConvId,
        )
        if (resolvedId.isBlank()) {
            wsClient.unsubscribe()
            _uiState.update {
                it.copy(
                    currentConvId = "",
                    currentConvTitle = "新建对话",
                    targetMode = TargetMode.NEW,
                    isLoadingMessages = false,
                    messages = emptyList(),
                    deliveryItems = emptyList(),
                    currentChatTelemetry = null,
                )
            }
            return
        }
        bindConversation(
            conversationId = resolvedId,
            newMode = false,
            projectId = "",
            targetDestination = cur.destination,
            targetTab = cur.activeTab,
            closeDrawerAfter = false,
        )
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
                val updated = _uiState.value
                if (updated.isDrawerMode && updated.currentConvId.isBlank() && !drawerExplicitNewChat) {
                    ensureDrawerConversationSelected()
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
                isDrawerOpen = false,
                drawerHighlightedProjectId = "",
            )
        }
        fetchQueue(silent = true)
    }

    fun navigateBackToHome() {
        if (!_uiState.value.isDrawerMode) {
            wsClient.unsubscribe()
        }
        _uiState.update {
            it.copy(
                destination = AppDestination.HOME,
                projectConvSearchQuery = "",
                isDrawerOpen = false,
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
        drawerExplicitNewChat = newMode || conversationId.isBlank()
        val state = _uiState.value

        if (state.isDrawerMode && !fromProjectDetail) {
            if (!newMode &&
                conversationId.isNotBlank() &&
                conversationId == state.currentConvId &&
                state.messages.isNotEmpty()
            ) {
                _uiState.update {
                    it.copy(
                        destination = AppDestination.HOME,
                        activeTab = MainTab.MESSAGES,
                        isDrawerOpen = false,
                        drawerHighlightedProjectId = "",
                    )
                }
                wsClient.subscribe(conversationId)
                fetchChatSessionTelemetry(conversationId, force = false)
                return
            }
            bindConversation(
                conversationId = conversationId,
                newMode = newMode,
                projectId = projectId,
                targetDestination = AppDestination.HOME,
                targetTab = MainTab.MESSAGES,
                closeDrawerAfter = true,
            )
            return
        }

        chatReturnDestination = if (fromProjectDetail) AppDestination.PROJECT_DETAIL else AppDestination.HOME
        bindConversation(
            conversationId = conversationId,
            newMode = newMode,
            projectId = projectId,
            targetDestination = AppDestination.CHAT,
            targetTab = state.activeTab,
            closeDrawerAfter = true,
        )
    }

    private fun bindConversation(
        conversationId: String,
        newMode: Boolean,
        projectId: String,
        targetDestination: AppDestination,
        targetTab: MainTab,
        closeDrawerAfter: Boolean,
    ) {
        seenStepIds.clear()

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
                destination = targetDestination,
                activeTab = targetTab,
                isDrawerOpen = if (closeDrawerAfter) false else it.isDrawerOpen,
                drawerHighlightedProjectId = if (closeDrawerAfter) "" else it.drawerHighlightedProjectId,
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
                        val snap = _uiState.value.usageSnapshot
                        val matchedLive = snap?.activeSessions?.find {
                            it.cascadeId.equals(conversationId, ignoreCase = true)
                        } ?: snap?.activeConversation?.takeIf {
                            it.cascadeId.equals(conversationId, ignoreCase = true)
                        }
                        _uiState.update {
                            it.copy(
                                currentChatTelemetry = ChatSessionTelemetry(
                                    conversationId = conversationId,
                                    title = sess.title,
                                    model = sess.model,
                                    stepCount = sess.stepCount,
                                    usedPct = matchedLive?.usedPct ?: sess.usedPct,
                                    ttftSec = latestStep?.ttftSec
                                        ?: matchedLive?.latestTtftSec
                                        ?: sess.latestTtftSec
                                        ?: sess.avgTtftSec,
                                    avgTtftSec = sess.avgTtftSec,
                                    tps = latestStep?.tps
                                        ?: matchedLive?.latestTps
                                        ?: sess.latestTps
                                        ?: sess.avgTps,
                                    avgTps = sess.avgTps,
                                    cacheHitPct = latestStep?.cacheHitPct ?: sess.cacheHitPct,
                                    contextTokens = matchedLive?.contextTokens ?: sess.contextTokens,
                                    limitTokens = matchedLive?.limitTokens ?: sess.limitTokens,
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

    fun sendCurrentMessage() {
        val state = _uiState.value
        val text = state.composerText.trim()
        val images = state.pendingImageUris
        if ((text.isEmpty() && images.isEmpty()) || state.isSending) return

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
                        val nextQueue = item?.let { upsertQueueSnapshot(s.queueItems, it) } ?: s.queueItems
                        s.copy(
                            isSending = false,
                            uploadProgressText = null,
                            composerText = "",
                            pendingImageUris = emptyList(),
                            deliveryItems = nextDeliveries,
                            queueItems = nextQueue,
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

    // ==================== App OTA Updates (LAN / GitHub / Store) ====================

    fun setPreferredUpdateChannel(channel: UpdateChannel) {
        val cur = _uiState.value.appUpdate
        if (cur.isStoreLocked) return
        val next = if (channel == UpdateChannel.STORE) UpdateChannel.GITHUB else channel
        updatePrefs.edit().putString("preferred_update_channel", next.wireValue).apply()
        _uiState.update {
            it.copy(
                appUpdate = cur.copy(
                    selectedChannel = next,
                    availableRelease = null,
                    errorMessage = null,
                    statusMessage = "已切换更新源：${next.label}",
                ),
            )
        }
    }

    fun dismissUpdateBanner() {
        val rel = _uiState.value.appUpdate.availableRelease ?: return
        _uiState.update {
            it.copy(appUpdate = it.appUpdate.copy(dismissedReleaseId = rel.releaseId))
        }
    }

    fun checkForAppUpdate(manual: Boolean = true) {
        val cur = _uiState.value.appUpdate
        if (cur.isChecking || cur.isDownloading) return
        if (cur.isEmulator) {
            val msg = "虚拟设备不使用 OTA，请直接构建安装最新代码"
            _uiState.update {
                it.copy(
                    appUpdate = cur.copy(
                        isChecking = false,
                        availableRelease = null,
                        errorMessage = null,
                        statusMessage = msg,
                    ),
                    toastMessage = if (manual) msg else it.toastMessage,
                )
            }
            return
        }
        val channel = cur.effectiveChannel
        _uiState.update {
            it.copy(
                appUpdate = cur.copy(
                    isChecking = true,
                    errorMessage = null,
                    statusMessage = if (manual) "正在检查 ${channel.label}…" else cur.statusMessage,
                ),
            )
        }
        viewModelScope.launch {
            val res = appUpdateManager.checkForUpdate(
                channel = channel,
                buildInfo = cur.buildInfo,
                lanBaseUrl = _uiState.value.baseUrl,
                lanToken = accessToken,
            )
            val latest = _uiState.value.appUpdate
            if (!res.ok) {
                _uiState.update {
                    it.copy(
                        appUpdate = latest.copy(
                            isChecking = false,
                            errorMessage = if (manual) (res.error ?: "检查更新失败") else null,
                            statusMessage = if (manual) "" else latest.statusMessage,
                        ),
                        toastMessage = if (manual) (res.error ?: "检查更新失败") else it.toastMessage,
                    )
                }
                return@launch
            }
            if (res.hasUpdate && res.release != null) {
                val rel = res.release
                _uiState.update {
                    it.copy(
                        appUpdate = latest.copy(
                            isChecking = false,
                            availableRelease = rel,
                            dismissedReleaseId = if (manual) "" else latest.dismissedReleaseId,
                            statusMessage = "发现新版本 v${rel.versionName}${if (rel.sizeLabel.isNotBlank()) " (${rel.sizeLabel})" else ""}",
                            errorMessage = null,
                        ),
                    )
                }
                return@launch
            }
            if (channel == UpdateChannel.STORE && manual && !res.release?.externalPageUrl.isNullOrBlank()) {
                AppUpdateManager.openExternalUrl(getApplication(), res.release!!.externalPageUrl)
            }
            val msg = when {
                channel == UpdateChannel.STORE -> "当前为应用商店分发版，请在商店更新"
                res.reason == "no_matching_package" -> "电脑端尚未推送匹配当前架构的本地包"
                else -> "当前已是最新版本"
            }
            _uiState.update {
                it.copy(
                    appUpdate = latest.copy(
                        isChecking = false,
                        availableRelease = null,
                        errorMessage = null,
                        statusMessage = msg,
                    ),
                    toastMessage = if (manual) msg else it.toastMessage,
                )
            }
        }
    }

    fun startAppUpdateInstall() {
        val cur = _uiState.value.appUpdate
        val rel = cur.availableRelease ?: return
        if (cur.isDownloading) return

        if (cur.isStoreLocked || rel.channel == UpdateChannel.STORE) {
            AppUpdateManager.openExternalUrl(getApplication(), rel.externalPageUrl)
            return
        }
        if (rel.downloadUrl.isBlank() && rel.externalPageUrl.isNotBlank()) {
            AppUpdateManager.openExternalUrl(getApplication(), rel.externalPageUrl)
            return
        }

        _uiState.update {
            it.copy(
                appUpdate = cur.copy(
                    isDownloading = true,
                    downloadProgress = 0f,
                    downloadedBytes = 0L,
                    totalBytes = rel.sizeBytes,
                    needsInstallPermission = false,
                    errorMessage = null,
                    statusMessage = "正在下载安装包…",
                ),
            )
        }
        viewModelScope.launch {
            var lastEmit = 0L
            try {
                val apkFile = appUpdateManager.downloadAndVerifyApk(
                    context = getApplication(),
                    release = rel,
                    lanBaseUrl = _uiState.value.baseUrl,
                    lanToken = accessToken,
                ) { received, total ->
                    val now = System.currentTimeMillis()
                    if (now - lastEmit < 120L && received < total) return@downloadAndVerifyApk
                    lastEmit = now
                    val pct = if (total > 0L) (received.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                    val label = if (total > 0L) {
                        String.format(
                            "正在下载 %.0f%% (%.1f/%.1f MB)",
                            pct * 100f,
                            received / (1024.0 * 1024.0),
                            total / (1024.0 * 1024.0),
                        )
                    } else {
                        String.format("正在下载 %.1f MB…", received / (1024.0 * 1024.0))
                    }
                    _uiState.update {
                        it.copy(
                            appUpdate = it.appUpdate.copy(
                                downloadProgress = pct,
                                downloadedBytes = received,
                                totalBytes = total,
                                statusMessage = label,
                            ),
                        )
                    }
                }
                _uiState.update {
                    it.copy(
                        appUpdate = it.appUpdate.copy(
                            downloadProgress = 1f,
                            statusMessage = "SHA-256 校验通过，正在调起系统安装器…",
                        ),
                    )
                }
                val status = AppUpdateManager.launchApkInstaller(getApplication(), apkFile)
                if (status == "need_permission") {
                    _uiState.update {
                        it.copy(
                            appUpdate = it.appUpdate.copy(
                                isDownloading = false,
                                needsInstallPermission = true,
                                statusMessage = "请允许「安装未知应用」后回来再点一次安装",
                            ),
                            toastMessage = "请先在系统设置中允许安装未知来源应用",
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            appUpdate = it.appUpdate.copy(
                                isDownloading = false,
                                statusMessage = "已调起系统安装界面",
                            ),
                        )
                    }
                }
            } catch (t: Throwable) {
                val err = t.localizedMessage ?: "更新失败"
                _uiState.update {
                    it.copy(
                        appUpdate = it.appUpdate.copy(
                            isDownloading = false,
                            errorMessage = err,
                            statusMessage = "",
                        ),
                        toastMessage = "更新失败：$err",
                    )
                }
            }
        }
    }

    // ==================== Lifecycle ====================

    fun disconnectPairing() {
        stopUsagePolling()
        usageRefreshJob?.cancel()
        usageRefreshJob = null
        wsClient.disconnect()
        storage.clearToken()
        accessToken = ""
        seenStepIds.clear()
        drawerExplicitNewChat = false
        initialLanUpdateChecked = false
        _uiState.update {
            it.copy(
                destination = AppDestination.PAIRING,
                activeTab = MainTab.MESSAGES,
                isDrawerOpen = false,
                drawerHighlightedProjectId = "",
                drawerSearchQuery = "",
                wsConnected = false,
                pairingError = "已主动断开配对",
                imageViewer = null,
                conversations = emptyList(),
                projects = emptyList(),
                currentConvId = "",
                currentConvTitle = "",
                currentConvProjectId = "",
                currentConvProjectName = "",
                messages = emptyList(),
                deliveryItems = emptyList(),
                queueItems = emptyList(),
                pendingImageUris = emptyList(),
                usageSnapshot = null,
                usageOverview = null,
                currentChatTelemetry = null,
                isLoadingUsage = false,
                isRefreshingUsage = false,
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
        drawerExplicitNewChat = false
        initialLanUpdateChecked = false
        _uiState.update {
            it.copy(
                destination = AppDestination.PAIRING,
                isDrawerOpen = false,
                drawerHighlightedProjectId = "",
                wsConnected = false,
                imageViewer = null,
                pairingError = message.ifBlank { "配对凭证已失效，请重新扫码或输入配对码" },
            )
        }
    }

    private fun handleWsEvent(event: WsEvent) {
        when (event) {
            is WsEvent.AuthOk -> {
                _uiState.update {
                    it.copy(
                        bridgeStatus = event.status,
                        usageSnapshot = event.usageSnapshot ?: it.usageSnapshot,
                        wsConnected = true,
                        activeDesktopConvId = event.status.activeConversationId.ifBlank { it.activeDesktopConvId },
                    )
                }
                if (!initialLanUpdateChecked &&
                    !_uiState.value.appUpdate.isEmulator &&
                    _uiState.value.appUpdate.effectiveChannel == UpdateChannel.LAN
                ) {
                    initialLanUpdateChecked = true
                    checkForAppUpdate(manual = false)
                }
            }

            is WsEvent.AuthRevoked -> {
                handleUnauthorized(event.reason)
            }

            is WsEvent.BridgeStatusUpdated -> {
                _uiState.update {
                    it.copy(
                        bridgeStatus = event.status,
                        activeDesktopConvId = event.status.activeConversationId.ifBlank { it.activeDesktopConvId },
                    )
                }
            }

            is WsEvent.UsageSnapshotUpdated -> {
                _uiState.update { state ->
                    val matched = event.snapshot.activeSessions.find {
                        it.cascadeId.equals(state.currentConvId, ignoreCase = true)
                    } ?: event.snapshot.activeConversation?.takeIf {
                        it.cascadeId.equals(state.currentConvId, ignoreCase = true)
                    }
                    val curTel = state.currentChatTelemetry
                    val nextTel = if (state.isViewingChat && matched != null) {
                        (curTel ?: ChatSessionTelemetry(conversationId = state.currentConvId)).copy(
                            usedPct = matched.usedPct ?: curTel?.usedPct,
                            ttftSec = matched.latestTtftSec ?: curTel?.ttftSec,
                            tps = matched.latestTps ?: curTel?.tps,
                            contextTokens = matched.contextTokens ?: curTel?.contextTokens,
                            limitTokens = matched.limitTokens ?: curTel?.limitTokens,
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

            is WsEvent.TranscriptAppended -> {
                val state = _uiState.value
                if (state.isViewingChat && event.conversationId == state.currentConvId) {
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
                if (state.isViewingChat && event.conversationId == state.currentConvId) {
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
                if (state.isViewingChat && matchesConv) {
                    _uiState.update {
                        it.copy(
                            deliveryItems = upsertDelivery(it.deliveryItems, event.item),
                            queueItems = upsertQueueSnapshot(it.queueItems, event.item),
                        )
                    }
                    maybeBindCreatedConversation(event.item)
                    if (event.item.status == "delivered") {
                        schedulePruneDeliveredItem(event.item.id)
                    }
                } else {
                    _uiState.update {
                        it.copy(queueItems = upsertQueueSnapshot(it.queueItems, event.item))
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
                if (state.isViewingChat && event.conversationId == state.currentConvId) {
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
                    refreshUsageOverview(force = false, showRefresh = false)
                }
            }

            is WsEvent.AppUpdateAvailable -> {
                val curUp = _uiState.value.appUpdate
                if (!curUp.isEmulator && curUp.effectiveChannel == UpdateChannel.LAN) {
                    val rel = AppUpdateRelease.fromJson(event.raw)
                    if (rel != null && AppUpdateManager.isReleaseApplicable(rel, curUp.buildInfo)) {
                        _uiState.update {
                            it.copy(
                                appUpdate = curUp.copy(
                                    availableRelease = rel,
                                    dismissedReleaseId = "",
                                    statusMessage = "收到电脑端新安装包 v${rel.versionName}${if (rel.sizeLabel.isNotBlank()) " (${rel.sizeLabel})" else ""}",
                                    errorMessage = null,
                                ),
                            )
                        }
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

    private fun upsertQueueSnapshot(list: List<DeliveryItem>, incoming: DeliveryItem): List<DeliveryItem> {
        val copy = list.toMutableList()
        val idx = copy.indexOfFirst { it.id == incoming.id }
        if (idx >= 0) {
            copy[idx] = incoming
        } else {
            copy.add(0, incoming)
        }
        return if (copy.size > 30) copy.subList(0, 30) else copy
    }

    override fun onCleared() {
        super.onCleared()
        stopUsagePolling()
        usageRefreshJob?.cancel()
        wsClient.disconnect()
    }

    companion object {
        const val MAX_PENDING_IMAGES = 6
    }
}
