package com.example.agypocket

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.agypocket.data.model.ChatFontSize
import com.example.agypocket.data.model.ChatNotchSide
import com.example.agypocket.data.model.ChatNotchVertical
import com.example.agypocket.data.model.HomeNavigationMode
import com.example.agypocket.data.model.MainTab
import com.example.agypocket.data.model.MonitorModule
import com.example.agypocket.data.model.PlanBadgeStyle
import com.example.agypocket.data.model.TargetMode
import com.example.agypocket.data.model.ThemeMode
import com.example.agypocket.data.notifications.TaskNotificationHelper
import com.example.agypocket.data.update.UpdateChannel
import com.example.agypocket.ui.components.ImageViewerDialog
import com.example.agypocket.ui.components.LocalWorkBuddyShell
import com.example.agypocket.ui.components.QrScannerDialog
import com.example.agypocket.ui.components.WorkBuddyAppUpdateBanner
import com.example.agypocket.ui.components.WorkBuddyDrawer
import com.example.agypocket.ui.components.WorkBuddyFloatingNavBar
import com.example.agypocket.ui.components.WorkBuddyFloatingNavBarDefaults
import com.example.agypocket.ui.components.WorkBuddyQueueSheet
import com.example.agypocket.ui.components.WorkBuddyShellState
import com.example.agypocket.ui.components.WorkBuddyTaskCompletedBanner
import com.example.agypocket.ui.components.rememberFloatingNavBarBottomOffset
import com.example.agypocket.ui.screens.ChatScreen
import com.example.agypocket.ui.screens.HomeScreen
import com.example.agypocket.ui.screens.PairingScreen
import com.example.agypocket.ui.screens.ProjectDetailScreen
import com.example.agypocket.ui.screens.SettingsScreen
import com.example.agypocket.ui.screens.UsageMonitorScreen
import com.example.agypocket.ui.state.AgyPocketUiState
import com.example.agypocket.ui.state.AgyPocketViewModel
import com.example.agypocket.ui.state.AppDestination
import com.example.agypocket.ui.theme.AgyPocketTheme
import com.example.agypocket.ui.theme.LocalWorkBuddyPalette
import com.example.agypocket.ui.theme.WorkBuddyMotion
import com.example.agypocket.ui.theme.WorkBuddyRadii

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

private fun lerpFloat(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction

@Composable
fun AgyPocketRoot(
    pendingNotificationConvId: String? = null,
    onConsumeNotificationConvId: () -> Unit = {},
    viewModel: AgyPocketViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val density = LocalDensity.current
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

    var showQueueSheet by remember { mutableStateOf(false) }

    AgyPocketTheme(darkTheme = effectiveDarkTheme) {
        val snackbarHostState = remember { SnackbarHostState() }
        val p = LocalWorkBuddyPalette.current

        val imeBottomPx = WindowInsets.ime.getBottom(density)
        val isKeyboardVisible = imeBottomPx > with(density) { 80.dp.roundToPx() }
        val showFloatingNav = state.destination == AppDestination.HOME && !isKeyboardVisible
        val navBarBottomOffset = rememberFloatingNavBarBottomOffset()
        val navBarClearance = if (showFloatingNav) {
            navBarBottomOffset + WorkBuddyFloatingNavBarDefaults.BarHeight + WorkBuddyFloatingNavBarDefaults.BreathingGap
        } else {
            0.dp
        }

        val openQueueSheetAction = remember(viewModel) {
            {
                viewModel.fetchQueue(silent = true)
                showQueueSheet = true
            }
        }

        val shellState = remember(
            showFloatingNav,
            navBarBottomOffset,
            navBarClearance,
            state.destination,
            state.currentConvProjectId,
        ) {
            WorkBuddyShellState(
                hasFloatingNavBar = showFloatingNav,
                floatingNavBarHeight = WorkBuddyFloatingNavBarDefaults.BarHeight,
                floatingNavBarBottomOffset = navBarBottomOffset,
                navBarClearance = navBarClearance,
                onOpenDrawer = { highlightProjectId -> viewModel.openDrawer(highlightProjectId) },
                onCloseDrawer = viewModel::closeDrawer,
                onToggleDrawer = viewModel::toggleDrawer,
                onNewChat = { projectId ->
                    viewModel.openConversation(
                        conversationId = "",
                        newMode = true,
                        projectId = projectId.ifBlank { state.currentConvProjectId },
                        fromProjectDetail = state.destination == AppDestination.PROJECT_DETAIL,
                    )
                },
                onSelectConversation = { cid, projectId, fromProjectDetail ->
                    viewModel.openConversation(
                        conversationId = cid,
                        newMode = false,
                        projectId = projectId,
                        fromProjectDetail = fromProjectDetail,
                    )
                },
                onOpenProjectFromMonitor = viewModel::openProjectFromMonitor,
                onSetHomeNavigationMode = viewModel::setHomeNavigationMode,
                onGoToHomeTab = viewModel::goToHomeTab,
                onOpenCompanionTab = {
                    viewModel.closeDrawer()
                    if (state.destination != AppDestination.HOME) {
                        viewModel.navigateBackToHome()
                    }
                    viewModel.selectTab(MainTab.SETTINGS)
                },
                onOpenQueueSheet = openQueueSheetAction,
                onRefreshQueue = { viewModel.fetchQueue(silent = false) },
                onRescanQr = viewModel::openQrScanner,
            )
        }

        LaunchedEffect(state.toastMessage) {
            val msg = state.toastMessage ?: return@LaunchedEffect
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToastMessage()
        }

        CompositionLocalProvider(LocalWorkBuddyShell provides shellState) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(p.canvas),
            ) {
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
                            WorkBuddyDrawerHost(
                                enabled = state.isDrawerMode,
                                isOpen = state.isDrawerMode && state.isDrawerOpen,
                                allowEdgeSwipeOpen = state.isDrawerMode && state.activeTab == MainTab.MESSAGES,
                                onOpenChanged = { open ->
                                    if (open) viewModel.openDrawer() else viewModel.closeDrawer()
                                },
                                drawer = {
                                    WorkBuddyDrawer(
                                        state = state,
                                        onSelectConversation = { cid, projectId ->
                                            viewModel.openConversation(
                                                conversationId = cid,
                                                newMode = false,
                                                projectId = projectId,
                                                fromProjectDetail = false,
                                            )
                                        },
                                        onNewChat = { projectId ->
                                            viewModel.openConversation(
                                                conversationId = "",
                                                newMode = true,
                                                projectId = projectId,
                                                fromProjectDetail = false,
                                            )
                                        },
                                        onRefresh = viewModel::refreshDirectory,
                                        onRescanQr = {
                                            viewModel.closeDrawer()
                                            viewModel.openQrScanner()
                                        },
                                        onOpenCompanionTab = {
                                            viewModel.closeDrawer()
                                            viewModel.selectTab(MainTab.SETTINGS)
                                        },
                                        onOpenQueueDetails = {
                                            viewModel.closeDrawer()
                                            openQueueSheetAction()
                                        },
                                        onSearchQueryChanged = viewModel::onDrawerSearchQueryChanged,
                                        onClose = viewModel::closeDrawer,
                                    )
                                },
                            ) {
                                MainTabsShell(
                                    state = state,
                                    showFloatingNavBar = showFloatingNav,
                                    imageLoader = viewModel.imageLoader,
                                    onSelectTab = viewModel::selectTab,
                                    onToggleDrawer = viewModel::toggleDrawer,
                                    onRefreshDirectory = viewModel::refreshDirectory,
                                    onOpenLiveConversation = { cid ->
                                        viewModel.openConversation(cid, newMode = false, fromProjectDetail = false)
                                    },
                                    onOpenProject = viewModel::openProject,
                                    onSearchQueryChange = viewModel::onProjectSearchQueryChanged,
                                    onRefreshCurrentConversation = viewModel::refreshCurrentConversation,
                                    onRefreshChatTelemetry = viewModel::refreshCurrentChatTelemetry,
                                    onTargetModeChange = viewModel::setTargetMode,
                                    onComposerTextChange = viewModel::onComposerTextChanged,
                                    onAddImages = viewModel::addPendingImages,
                                    onRemoveImage = viewModel::removePendingImage,
                                    onImageClick = viewModel::openImageViewer,
                                    onSendClick = viewModel::sendCurrentMessage,
                                    onRefreshUsage = { viewModel.refreshUsageOverview(force = true) },
                                    onSelectUsageRange = viewModel::setUsageRange,
                                    onToggleMonitorModule = viewModel::toggleMonitorModule,
                                    onOpenWorkspaceProject = viewModel::openProjectFromUsageRank,
                                    onSetThemeMode = viewModel::setThemeMode,
                                    onSetChatFontSize = viewModel::setChatFontSize,
                                    onSetPlanBadgeStyle = viewModel::setPlanBadgeStyle,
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
                                    onRescanQrClick = viewModel::openQrScanner,
                                    onDisconnectClick = viewModel::disconnectPairing,
                                    onClearImageCache = viewModel::clearImageCache,
                                    onSelectUpdateChannel = viewModel::setPreferredUpdateChannel,
                                    onCheckAppUpdate = { viewModel.checkForAppUpdate(manual = true) },
                                    onStartAppUpdateInstall = viewModel::startAppUpdateInstall,
                                )
                            }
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
                                onTargetModeChange = viewModel::setTargetMode,
                                onComposerTextChange = viewModel::onComposerTextChanged,
                                onAddImages = viewModel::addPendingImages,
                                onRemoveImage = viewModel::removePendingImage,
                                onImageClick = viewModel::openImageViewer,
                                onSendClick = viewModel::sendCurrentMessage,
                            )
                        }
                    }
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

                if (showQueueSheet) {
                    WorkBuddyQueueSheet(
                        state = state,
                        onRefresh = { viewModel.fetchQueue(silent = false) },
                        onDismiss = { showQueueSheet = false },
                    )
                }

                // Top Floating Adaptive Ceramic OTA Update Banner (LAN / GitHub / Store)
                AnimatedVisibility(
                    visible = state.appUpdate.shouldShowBanner,
                    enter = slideInVertically(tween(320, easing = WorkBuddyMotion.SpringEasing)) { -it } + fadeIn(tween(220)),
                    exit = slideOutVertically(tween(240, easing = WorkBuddyMotion.SpringEasing)) { -it } + fadeOut(tween(180)),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(start = 12.dp, end = 12.dp, top = 8.dp),
                ) {
                    WorkBuddyAppUpdateBanner(
                        updateState = state.appUpdate,
                        onInstall = viewModel::startAppUpdateInstall,
                        onDismiss = viewModel::dismissUpdateBanner,
                    )
                }

                // Top Floating Adaptive Ceramic Task Completed Notification Banner
                AnimatedVisibility(
                    visible = state.activeTaskBanner != null,
                    enter = slideInVertically(tween(340, easing = WorkBuddyMotion.SpringEasing)) { -it } + fadeIn(tween(240)),
                    exit = slideOutVertically(tween(260, easing = WorkBuddyMotion.SpringEasing)) { -it } + fadeOut(tween(200)),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    state.activeTaskBanner?.let { banner ->
                        WorkBuddyTaskCompletedBanner(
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
                        .then(if (showFloatingNav) Modifier else Modifier.navigationBarsPadding())
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            bottom = if (showFloatingNav) navBarClearance + 4.dp else 16.dp,
                        ),
                ) { data ->
                    Snackbar(
                        snackbarData = data,
                        shape = RoundedCornerShape(16.dp),
                        containerColor = p.btnPrimaryBg,
                        contentColor = p.btnPrimaryInk,
                    )
                }
            }
        }
    }
}

/**
 * 82%-width WorkBuddy right-push card side drawer root host.
 * Smoothly pushes the main canvas to `translateX(width * 0.82f)` + `scale(0.96f)` +
 * `RoundedCornerShape(28.dp)` + left shadow + light mist scrim, supporting tap-to-close,
 * horizontal swipe-left dismissal, edge-swipe open, and system Back priority dismissal.
 */
@Composable
private fun WorkBuddyDrawerHost(
    enabled: Boolean,
    isOpen: Boolean,
    allowEdgeSwipeOpen: Boolean,
    onOpenChanged: (Boolean) -> Unit,
    drawer: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    if (!enabled) {
        content()
        return
    }

    val p = LocalWorkBuddyPalette.current
    val density = LocalDensity.current
    var dragFraction by remember { mutableStateOf<Float?>(null) }

    LaunchedEffect(enabled) {
        if (!enabled) dragFraction = null
    }

    val targetFraction = dragFraction ?: if (isOpen) 1f else 0f
    val progress by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = if (dragFraction != null) {
            snap()
        } else {
            tween(
                durationMillis = if (isOpen) 360 else 300,
                easing = WorkBuddyMotion.SpringEasing,
            )
        },
        label = "workbuddy-drawer-progress",
    )

    val latestProgress by rememberUpdatedState(progress)
    val latestOnOpenChanged by rememberUpdatedState(onOpenChanged)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(p.canvas),
    ) {
        val drawerWidth = maxWidth * 0.82f
        val drawerWidthPx = with(density) { drawerWidth.toPx() }.coerceAtLeast(1f)
        val drawerSlideMinPx = with(density) { (-18).dp.toPx() }
        val t = progress.coerceIn(0f, 1f)
        val isVisible = t > 0.01f
        val cornerRadius = WorkBuddyRadii.DrawerCanvas * t
        val canvasShape = RoundedCornerShape(cornerRadius)

        // Underlying 82% card drawer layer
        if (isVisible || isOpen || dragFraction != null) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(drawerWidth)
                    .align(Alignment.CenterStart)
                    .graphicsLayer {
                        translationX = lerpFloat(drawerSlideMinPx, 0f, t)
                        alpha = lerpFloat(0.35f, 1f, t)
                    },
            ) {
                drawer()
            }
        }

        // Right-pushed, scaled, rounded main canvas with left shadow & mist scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0f, 0.5f)
                    translationX = drawerWidthPx * t
                    val s = lerpFloat(1f, 0.96f, t)
                    scaleX = s
                    scaleY = s
                    shape = canvasShape
                    clip = isVisible
                    shadowElevation = if (isVisible) with(density) { (22.dp * t).toPx() } else 0f
                    ambientShadowColor = p.ambientShadowColor
                    spotShadowColor = p.spotShadowColor
                }
                .then(
                    if (p.isDark && isVisible) {
                        Modifier.border(
                            width = 1.dp,
                            color = Color.White.copy(alpha = 0.08f * t),
                            shape = canvasShape,
                        )
                    } else {
                        Modifier
                    },
                ),
        ) {
            content()

            // Mist scrim over pushed main canvas: tap or swipe left to close
            if (isVisible) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(p.scrim.copy(alpha = p.scrim.alpha * t))
                        .pointerInput(Unit) {
                            detectTapGestures(onTap = { latestOnOpenChanged(false) })
                        }
                        .pointerInput(drawerWidthPx) {
                            var lastDelta = 0f
                            detectHorizontalDragGestures(
                                onDragStart = {
                                    lastDelta = 0f
                                    dragFraction = latestProgress
                                },
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    lastDelta = dragAmount
                                    val base = dragFraction ?: latestProgress
                                    dragFraction = (base + dragAmount / drawerWidthPx).coerceIn(0f, 1f)
                                },
                                onDragEnd = {
                                    val cur = dragFraction ?: latestProgress
                                    val shouldOpen = lastDelta > 14f || (lastDelta >= -14f && cur >= 0.34f)
                                    dragFraction = null
                                    latestOnOpenChanged(shouldOpen)
                                },
                                onDragCancel = {
                                    dragFraction = null
                                },
                            )
                        },
                )
            }

            // Subtle left-edge swipe strip to open drawer smoothly in Drawer mode
            if (!isVisible && allowEdgeSwipeOpen) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxHeight()
                        .padding(top = 84.dp, bottom = 120.dp)
                        .width(22.dp)
                        .pointerInput(drawerWidthPx) {
                            var lastDelta = 0f
                            detectHorizontalDragGestures(
                                onDragStart = {
                                    lastDelta = 0f
                                    dragFraction = 0f
                                },
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    lastDelta = dragAmount
                                    val base = dragFraction ?: 0f
                                    dragFraction = (base + dragAmount / drawerWidthPx).coerceIn(0f, 1f)
                                },
                                onDragEnd = {
                                    val cur = dragFraction ?: 0f
                                    val shouldOpen = lastDelta > 12f || (lastDelta >= -12f && cur >= 0.30f)
                                    dragFraction = null
                                    latestOnOpenChanged(shouldOpen)
                                },
                                onDragCancel = {
                                    dragFraction = null
                                },
                            )
                        },
                )
            }
        }
    }

    // Registered AFTER content() so system Back prioritizes closing an open drawer over inner screens
    BackHandler(enabled = isOpen) {
        onOpenChanged(false)
    }
}

@Composable
private fun MainTabsShell(
    state: AgyPocketUiState,
    showFloatingNavBar: Boolean,
    imageLoader: coil.ImageLoader,
    onSelectTab: (MainTab) -> Unit,
    onToggleDrawer: () -> Unit,
    onRefreshDirectory: () -> Unit,
    onOpenLiveConversation: (String) -> Unit,
    onOpenProject: (String) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onRefreshCurrentConversation: () -> Unit,
    onRefreshChatTelemetry: () -> Unit,
    onTargetModeChange: (TargetMode) -> Unit,
    onComposerTextChange: (String) -> Unit,
    onAddImages: (List<android.net.Uri>) -> Unit,
    onRemoveImage: (android.net.Uri) -> Unit,
    onImageClick: (List<com.example.agypocket.data.model.MediaAttachment>, Int) -> Unit,
    onSendClick: () -> Unit,
    onRefreshUsage: () -> Unit,
    onSelectUsageRange: (String) -> Unit,
    onToggleMonitorModule: (MonitorModule) -> Unit,
    onOpenWorkspaceProject: (String, String) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetChatFontSize: (ChatFontSize) -> Unit,
    onSetPlanBadgeStyle: (PlanBadgeStyle) -> Unit,
    onSetCollapseThinking: (Boolean) -> Unit,
    onSetCollapseTools: (Boolean) -> Unit,
    onSetDefaultTargetMode: (TargetMode) -> Unit,
    onSetHapticFeedback: (Boolean) -> Unit,
    onSetKeepScreenAwake: (Boolean) -> Unit,
    onSetChatNotchEnabled: (Boolean) -> Unit,
    onSetChatNotchAlwaysVisible: (Boolean) -> Unit,
    onSetChatNotchAutoHide: (Boolean) -> Unit,
    onSetChatNotchIdleSec: (Int) -> Unit,
    onSetChatNotchSide: (ChatNotchSide) -> Unit,
    onSetChatNotchVertical: (ChatNotchVertical) -> Unit,
    onSetTaskCompleteNotify: (Boolean) -> Unit,
    onSetEnterToSend: (Boolean) -> Unit,
    onSetAutoReconnect: (Boolean) -> Unit,
    onSetUsageRefreshSec: (Int) -> Unit,
    onRescanQrClick: () -> Unit,
    onDisconnectClick: () -> Unit,
    onClearImageCache: () -> Unit,
    onSelectUpdateChannel: (UpdateChannel) -> Unit,
    onCheckAppUpdate: () -> Unit,
    onStartAppUpdateInstall: () -> Unit,
) {
    val p = LocalWorkBuddyPalette.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(p.canvas),
    ) {
        AnimatedContent(
            targetState = state.activeTab to state.homeNavigationMode,
            transitionSpec = {
                fadeIn(tween(170, easing = FastOutSlowInEasing)) togetherWith
                    fadeOut(tween(140, easing = FastOutSlowInEasing))
            },
            label = "main-tab-transition",
        ) { (tab, navMode) ->
            when (tab) {
                MainTab.MESSAGES -> {
                    if (navMode == HomeNavigationMode.DRAWER) {
                        ChatScreen(
                            state = state,
                            imageLoader = imageLoader,
                            onBack = onToggleDrawer,
                            onRefresh = onRefreshCurrentConversation,
                            onRefreshTelemetry = onRefreshChatTelemetry,
                            onTargetModeChange = onTargetModeChange,
                            onComposerTextChange = onComposerTextChange,
                            onAddImages = onAddImages,
                            onRemoveImage = onRemoveImage,
                            onImageClick = onImageClick,
                            onSendClick = onSendClick,
                        )
                    } else {
                        HomeScreen(
                            state = state,
                            onRefresh = onRefreshDirectory,
                            onOpenLiveConversation = onOpenLiveConversation,
                            onOpenProject = onOpenProject,
                            onSearchQueryChange = onSearchQueryChange,
                        )
                    }
                }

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
                    onSetPlanBadgeStyle = onSetPlanBadgeStyle,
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
                    onRescanQrClick = onRescanQrClick,
                    onDisconnectClick = onDisconnectClick,
                    onClearImageCache = onClearImageCache,
                    onSelectUpdateChannel = onSelectUpdateChannel,
                    onCheckAppUpdate = onCheckAppUpdate,
                    onStartAppUpdateInstall = onStartAppUpdateInstall,
                )
            }
        }

        // Near-full-width floating ceramic pill navigation bar (auto-hidden when IME is open)
        AnimatedVisibility(
            visible = showFloatingNavBar,
            enter = slideInVertically(tween(220, easing = WorkBuddyMotion.SpringEasing)) { it } + fadeIn(tween(180)),
            exit = slideOutVertically(tween(200, easing = WorkBuddyMotion.SpringEasing)) { it } + fadeOut(tween(160)),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            WorkBuddyFloatingNavBar(
                activeTab = state.activeTab,
                navigationMode = state.homeNavigationMode,
                hasRunningConversation = state.hasRunningConversation,
                onSelectTab = onSelectTab,
            )
        }
    }
}
