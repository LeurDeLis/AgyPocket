package com.example.agypocket

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.agypocket.data.model.MainTab
import com.example.agypocket.data.model.ThemeMode
import com.example.agypocket.data.notifications.TaskNotificationHelper
import com.example.agypocket.ui.components.ImageViewerDialog
import com.example.agypocket.ui.components.QrScannerDialog
import com.example.agypocket.ui.screens.ChatScreen
import com.example.agypocket.ui.screens.HomeScreen
import com.example.agypocket.ui.screens.PairingScreen
import com.example.agypocket.ui.screens.ProjectDetailScreen
import com.example.agypocket.ui.screens.SettingsScreen
import com.example.agypocket.ui.screens.UsageMonitorScreen
import com.example.agypocket.ui.screens.VoiceControlSheet
import com.example.agypocket.ui.state.AgyPocketUiState
import com.example.agypocket.ui.state.AgyPocketViewModel
import com.example.agypocket.ui.state.AppDestination
import com.example.agypocket.ui.state.TaskCompletedBanner
import com.example.agypocket.ui.theme.AgyPocketTheme
import com.example.agypocket.ui.theme.AgyPocketThemeTokens

class MainActivity : ComponentActivity() {
    private var pendingNotificationConvId by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        TaskNotificationHelper.ensureChannel(this)
        handleNotificationIntent(intent)
        enableEdgeToEdge()
        setContent {
            AgyPocketRoot(
                pendingNotificationConvId = pendingNotificationConvId,
                onConsumeNotificationConvId = { pendingNotificationConvId = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleNotificationIntent(intent: Intent?) {
        val convId = intent?.getStringExtra(TaskNotificationHelper.EXTRA_CONVERSATION_ID)
        if (!convId.isNullOrBlank()) {
            pendingNotificationConvId = convId
        }
    }
}

private fun AppDestination.navDepth(): Int = when (this) {
    AppDestination.PAIRING -> 0
    AppDestination.HOME -> 1
    AppDestination.PROJECT_DETAIL -> 2
    AppDestination.CHAT -> 3
}

@Composable
fun AgyPocketRoot(
    pendingNotificationConvId: String? = null,
    onConsumeNotificationConvId: () -> Unit = {},
    viewModel: AgyPocketViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val effectiveDarkTheme = when (state.preferences.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ -> }

    LaunchedEffect(state.destination, state.preferences.taskCompleteNotifyEnabled) {
        if (state.destination != AppDestination.PAIRING &&
            state.preferences.taskCompleteNotifyEnabled &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !TaskNotificationHelper.hasNotificationPermission(context)
        ) {
            notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(pendingNotificationConvId, state.destination) {
        val convId = pendingNotificationConvId
        if (!convId.isNullOrBlank() && state.destination != AppDestination.PAIRING) {
            viewModel.openConversationFromNotification(convId)
            onConsumeNotificationConvId()
        }
    }

    AgyPocketTheme(darkTheme = effectiveDarkTheme) {
        val snackbarHostState = remember { SnackbarHostState() }
        val c = AgyPocketThemeTokens.colors

        LaunchedEffect(state.toastMessage) {
            val msg = state.toastMessage ?: return@LaunchedEffect
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToastMessage()
        }

        Box(modifier = Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = state.destination,
                transitionSpec = {
                    val forward = targetState.navDepth() > initialState.navDepth()
                    val isPairingSwap =
                        initialState == AppDestination.PAIRING || targetState == AppDestination.PAIRING
                    val anim = tween<androidx.compose.ui.unit.IntOffset>(220, easing = FastOutSlowInEasing)
                    val fade = tween<Float>(200, easing = FastOutSlowInEasing)

                    if (isPairingSwap) {
                        fadeIn(fade) togetherWith fadeOut(fade)
                    } else if (forward) {
                        (slideInHorizontally(anim) { it / 3 } + fadeIn(fade)) togetherWith
                            (slideOutHorizontally(anim) { -it / 6 } + fadeOut(fade))
                    } else {
                        (slideInHorizontally(anim) { -it / 4 } + fadeIn(fade)) togetherWith
                            (slideOutHorizontally(anim) { it / 3 } + fadeOut(fade))
                    }
                },
                label = "nav-transition",
            ) { destination ->
                when (destination) {
                    AppDestination.PAIRING -> {
                        PairingScreen(
                            isDarkTheme = effectiveDarkTheme,
                            serverInput = state.serverInput,
                            pinInput = state.pinInput,
                            errorMessage = state.pairingError,
                            isPairing = state.isPairing,
                            onToggleTheme = viewModel::toggleTheme,
                            onServerInputChange = viewModel::onServerInputChanged,
                            onPinInputChange = viewModel::onPinInputChanged,
                            onScanQrClick = viewModel::openQrScanner,
                            onSubmitClick = viewModel::submitPairing,
                        )
                    }

                    AppDestination.HOME -> {
                        MainTabsShell(
                            state = state,
                            onSelectTab = viewModel::selectTab,
                            onRefreshDirectory = viewModel::refreshDirectory,
                            onOpenLiveConversation = { cid ->
                                viewModel.openConversation(cid, newMode = false, fromProjectDetail = false)
                            },
                            onOpenProject = viewModel::openProject,
                            onSearchQueryChange = viewModel::onProjectSearchQueryChanged,
                            onRefreshUsage = { viewModel.refreshUsageOverview(force = true) },
                            onSelectUsageRange = viewModel::setUsageRange,
                            onToggleMonitorModule = viewModel::toggleMonitorModule,
                            onOpenWorkspaceProject = viewModel::openProjectFromUsageRank,
                            onSetThemeMode = viewModel::setThemeMode,
                            onSetChatFontSize = viewModel::setChatFontSize,
                            onSetCollapseThinking = viewModel::setCollapseThinkingByDefault,
                            onSetCollapseTools = viewModel::setCollapseToolsByDefault,
                            onSetDefaultTargetMode = viewModel::setDefaultTargetMode,
                            onSetHapticFeedback = viewModel::setHapticFeedbackEnabled,
                            onSetKeepScreenAwake = viewModel::setKeepScreenAwakeInChat,
                            onSetChatNotchEnabled = viewModel::setChatNotchEnabled,
                            onSetChatNotchAlwaysVisible = viewModel::setChatNotchAlwaysVisible,
                            onSetChatNotchAutoHide = viewModel::setChatNotchAutoHide,
                            onSetChatNotchIdleSec = viewModel::setChatNotchIdleSec,
                            onSetChatNotchSide = viewModel::setChatNotchSide,
                            onSetChatNotchVertical = viewModel::setChatNotchVertical,
                            onSetTaskCompleteNotify = { enabled ->
                                viewModel.setTaskCompleteNotifyEnabled(enabled)
                                if (enabled &&
                                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !TaskNotificationHelper.hasNotificationPermission(context)
                                ) {
                                    notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            onSetEnterToSend = viewModel::setEnterToSend,
                            onSetAutoReconnect = viewModel::setAutoReconnectEnabled,
                            onSetUsageRefreshSec = viewModel::setUsageAutoRefreshSec,
                            onSetVoiceBargeIn = { v -> viewModel.updateMobileVoiceSwitches(bargeInEnabled = v) },
                            onSetVoiceAutoTts = { v -> viewModel.updateMobileVoiceSwitches(autoTts = v) },
                            onRescanQrClick = viewModel::openQrScanner,
                            onDisconnectClick = viewModel::disconnectPairing,
                            onClearImageCache = viewModel::clearImageCache,
                        )
                    }

                    AppDestination.PROJECT_DETAIL -> {
                        ProjectDetailScreen(
                            state = state,
                            onBack = viewModel::navigateBackToHome,
                            onRefresh = viewModel::refreshDirectory,
                            onSearchQueryChange = viewModel::onProjectConvSearchQueryChanged,
                            onOpenConversation = { cid ->
                                viewModel.openConversation(
                                    conversationId = cid,
                                    newMode = false,
                                    projectId = state.activeProjectId,
                                    fromProjectDetail = true,
                                )
                            },
                            onNewChatClick = {
                                viewModel.openConversation(
                                    conversationId = "",
                                    newMode = true,
                                    projectId = state.activeProjectId,
                                    fromProjectDetail = true,
                                )
                            },
                        )
                    }

                    AppDestination.CHAT -> {
                        ChatScreen(
                            state = state,
                            imageLoader = viewModel.imageLoader,
                            onBack = viewModel::navigateBackFromChat,
                            onRefresh = viewModel::refreshCurrentConversation,
                            onRefreshTelemetry = viewModel::refreshCurrentChatTelemetry,
                            onOpenVoiceSheet = viewModel::openVoiceSheet,
                            onTargetModeChange = viewModel::setTargetMode,
                            onComposerTextChange = viewModel::onComposerTextChanged,
                            onAddImages = viewModel::addPendingImages,
                            onRemoveImage = viewModel::removePendingImage,
                            onImageClick = viewModel::openImageViewer,
                            onSendClick = { viewModel.sendCurrentMessage(viaVoiceGateway = false) },
                        )
                    }
                }
            }

            if (state.showVoiceSheet) {
                VoiceControlSheet(
                    voiceState = voiceState,
                    onDismiss = viewModel::closeVoiceSheet,
                    onTestPipeline = viewModel::runVoicePipelineDiagnostic,
                    onSendViaVoiceRoute = viewModel::sendViaVoiceRouteFromSheet,
                )
            }

            if (state.showQrScanner) {
                QrScannerDialog(
                    onScanned = viewModel::onQrScanned,
                    onDismiss = viewModel::closeQrScanner,
                )
            }

            val viewer = state.imageViewer
            if (viewer != null) {
                ImageViewerDialog(
                    images = viewer.images,
                    initialIndex = viewer.initialIndex,
                    baseUrl = state.baseUrl,
                    imageLoader = viewModel.imageLoader,
                    isSaving = state.isSavingImage,
                    onSaveClick = viewModel::saveAttachmentToGallery,
                    onDismiss = viewModel::closeImageViewer,
                )
            }

            // Top Floating In-App Task Completed Notification Popup
            AnimatedVisibility(
                visible = state.activeTaskBanner != null,
                enter = slideInVertically(tween(340, easing = FastOutSlowInEasing)) { -it } + fadeIn(tween(240)),
                exit = slideOutVertically(tween(260, easing = FastOutSlowInEasing)) { -it } + fadeOut(tween(200)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                state.activeTaskBanner?.let { banner ->
                    TaskCompletedBannerPopup(
                        banner = banner,
                        onOpen = { viewModel.openConversationFromNotification(banner.conversationId) },
                        onDismiss = viewModel::dismissTaskBanner,
                    )
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        bottom = if (state.destination == AppDestination.HOME) 92.dp else 16.dp,
                    ),
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = RoundedCornerShape(12.dp),
                    containerColor = c.btnPrimaryBg,
                    contentColor = c.btnPrimaryFg,
                )
            }
        }
    }
}

@Composable
private fun MainTabsShell(
    state: AgyPocketUiState,
    onSelectTab: (MainTab) -> Unit,
    onRefreshDirectory: () -> Unit,
    onOpenLiveConversation: (String) -> Unit,
    onOpenProject: (String) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onRefreshUsage: () -> Unit,
    onSelectUsageRange: (String) -> Unit,
    onToggleMonitorModule: (com.example.agypocket.data.model.MonitorModule) -> Unit,
    onOpenWorkspaceProject: (String, String) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetChatFontSize: (com.example.agypocket.data.model.ChatFontSize) -> Unit,
    onSetCollapseThinking: (Boolean) -> Unit,
    onSetCollapseTools: (Boolean) -> Unit,
    onSetDefaultTargetMode: (com.example.agypocket.data.model.TargetMode) -> Unit,
    onSetHapticFeedback: (Boolean) -> Unit,
    onSetKeepScreenAwake: (Boolean) -> Unit,
    onSetChatNotchEnabled: (Boolean) -> Unit,
    onSetChatNotchAlwaysVisible: (Boolean) -> Unit,
    onSetChatNotchAutoHide: (Boolean) -> Unit,
    onSetChatNotchIdleSec: (Int) -> Unit,
    onSetChatNotchSide: (com.example.agypocket.data.model.ChatNotchSide) -> Unit,
    onSetChatNotchVertical: (com.example.agypocket.data.model.ChatNotchVertical) -> Unit,
    onSetTaskCompleteNotify: (Boolean) -> Unit,
    onSetEnterToSend: (Boolean) -> Unit,
    onSetAutoReconnect: (Boolean) -> Unit,
    onSetUsageRefreshSec: (Int) -> Unit,
    onSetVoiceBargeIn: (Boolean) -> Unit,
    onSetVoiceAutoTts: (Boolean) -> Unit,
    onRescanQrClick: () -> Unit,
    onDisconnectClick: () -> Unit,
    onClearImageCache: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = state.activeTab,
            transitionSpec = {
                fadeIn(tween(170, easing = FastOutSlowInEasing)) togetherWith
                    fadeOut(tween(140, easing = FastOutSlowInEasing))
            },
            label = "main-tab-transition",
        ) { tab ->
            when (tab) {
                MainTab.MESSAGES -> HomeScreen(
                    state = state,
                    onRefresh = onRefreshDirectory,
                    onOpenLiveConversation = onOpenLiveConversation,
                    onOpenProject = onOpenProject,
                    onSearchQueryChange = onSearchQueryChange,
                )

                MainTab.MONITOR -> UsageMonitorScreen(
                    state = state,
                    onRefresh = onRefreshUsage,
                    onSelectRange = onSelectUsageRange,
                    onToggleModule = onToggleMonitorModule,
                    onOpenWorkspaceProject = onOpenWorkspaceProject,
                    onOpenConversation = onOpenLiveConversation,
                )

                MainTab.SETTINGS -> SettingsScreen(
                    state = state,
                    onSetThemeMode = onSetThemeMode,
                    onSetChatFontSize = onSetChatFontSize,
                    onSetCollapseThinking = onSetCollapseThinking,
                    onSetCollapseTools = onSetCollapseTools,
                    onSetDefaultTargetMode = onSetDefaultTargetMode,
                    onSetHapticFeedback = onSetHapticFeedback,
                    onSetKeepScreenAwake = onSetKeepScreenAwake,
                    onSetChatNotchEnabled = onSetChatNotchEnabled,
                    onSetChatNotchAlwaysVisible = onSetChatNotchAlwaysVisible,
                    onSetChatNotchAutoHide = onSetChatNotchAutoHide,
                    onSetChatNotchIdleSec = onSetChatNotchIdleSec,
                    onSetChatNotchSide = onSetChatNotchSide,
                    onSetChatNotchVertical = onSetChatNotchVertical,
                    onSetTaskCompleteNotify = onSetTaskCompleteNotify,
                    onSetEnterToSend = onSetEnterToSend,
                    onSetAutoReconnect = onSetAutoReconnect,
                    onSetUsageRefreshSec = onSetUsageRefreshSec,
                    onSetVoiceBargeIn = onSetVoiceBargeIn,
                    onSetVoiceAutoTts = onSetVoiceAutoTts,
                    onRescanQrClick = onRescanQrClick,
                    onDisconnectClick = onDisconnectClick,
                    onClearImageCache = onClearImageCache,
                )
            }
        }

        // Scheme 3 Signature Floating Pill Bottom Navigation Bar
        FloatingPillBottomBar(
            activeTab = state.activeTab,
            hasRunningBadge = state.hasRunningConversation,
            onSelectTab = onSelectTab,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 14.dp),
        )
    }
}

@Composable
private fun FloatingPillBottomBar(
    activeTab: MainTab,
    hasRunningBadge: Boolean,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = AgyPocketThemeTokens.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(999.dp),
        color = c.surface.copy(alpha = if (c.isDark) 0.94f else 0.96f),
        shadowElevation = if (c.isDark) 6.dp else 10.dp,
        border = BorderStroke(0.9.dp, c.borderStrong),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FloatingTabItem(
                label = "消息",
                icon = if (activeTab == MainTab.MESSAGES) Icons.Rounded.ChatBubble else Icons.Outlined.ChatBubbleOutline,
                selected = activeTab == MainTab.MESSAGES,
                showDot = hasRunningBadge,
                onClick = { onSelectTab(MainTab.MESSAGES) },
                modifier = Modifier.weight(1f),
            )
            FloatingTabItem(
                label = "监控",
                icon = if (activeTab == MainTab.MONITOR) Icons.Rounded.Insights else Icons.Outlined.Insights,
                selected = activeTab == MainTab.MONITOR,
                showDot = false,
                onClick = { onSelectTab(MainTab.MONITOR) },
                modifier = Modifier.weight(1f),
            )
            FloatingTabItem(
                label = "设置",
                icon = if (activeTab == MainTab.SETTINGS) Icons.Rounded.Settings else Icons.Outlined.Settings,
                selected = activeTab == MainTab.SETTINGS,
                showDot = false,
                onClick = { onSelectTab(MainTab.SETTINGS) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun FloatingTabItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    showDot: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = AgyPocketThemeTokens.colors
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) c.accentSoft else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) c.accent else c.textMuted,
                modifier = Modifier.size(19.dp),
            )
            if (showDot) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(c.statusOk),
                )
            }
        }
        Text(
            text = label,
            color = if (selected) c.accent else c.textMuted,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            modifier = Modifier.padding(start = 6.dp),
        )
    }
}

@Composable
private fun TaskCompletedBannerPopup(
    banner: TaskCompletedBanner,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF0C1018),
        shadowElevation = 14.dp,
        border = BorderStroke(1.dp, Color(0x5534D399)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 13.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color(0x2834D399)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = Color(0xFF34D399),
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                val heading = buildString {
                    if (banner.projectName.isNotBlank()) append("[${banner.projectName}] ")
                    append(banner.title.ifBlank { "电脑端任务" })
                    append(" · 已完成")
                }
                Text(
                    text = heading,
                    color = Color(0xFFF8FAFC),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = banner.preview.ifBlank { "点击查看最新回复" },
                    color = Color(0xFF94A3B8),
                    fontSize = 11.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xFF0D9488))
                    .clickable(onClick = onOpen)
                    .padding(horizontal = 11.dp, vertical = 5.dp),
            ) {
                Text(
                    text = "查看",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "关闭通知",
                    tint = Color(0xFF94A3B8),
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}
