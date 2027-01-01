package com.example.agypocket.ui.screens

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.pm.PackageManager
import android.net.Uri
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.ImageLoader
import com.example.agypocket.data.media.ImageHelper
import com.example.agypocket.data.model.ChatFontSize
import com.example.agypocket.data.model.ChatSessionTelemetry
import com.example.agypocket.data.model.ConversationItem
import com.example.agypocket.data.model.MediaAttachment
import com.example.agypocket.data.model.TargetMode
import com.example.agypocket.data.model.TranscriptMessage
import com.example.agypocket.data.model.UsageRecentStep
import com.example.agypocket.ui.components.DeliveryStatusChip
import com.example.agypocket.ui.components.LocalWorkBuddyShell
import com.example.agypocket.ui.components.MarkdownContent
import com.example.agypocket.ui.components.MessageAttachmentGrid
import com.example.agypocket.ui.components.PendingImagesStrip
import com.example.agypocket.ui.components.WorkBuddyCircleButton
import com.example.agypocket.ui.components.WorkBuddyDoublePillButton
import com.example.agypocket.ui.components.WorkBuddyEmeraldDot
import com.example.agypocket.ui.components.WorkBuddyTopFadeHeader
import com.example.agypocket.ui.components.formatRelativeTime
import com.example.agypocket.ui.state.AgyPocketUiState
import com.example.agypocket.ui.state.AgyPocketViewModel
import com.example.agypocket.ui.state.AppDestination
import com.example.agypocket.ui.theme.LocalWorkBuddyPalette
import com.example.agypocket.ui.theme.MonoSmallStyle
import com.example.agypocket.ui.theme.TabularNumStyle
import com.example.agypocket.ui.theme.WorkBuddyMotion
import com.example.agypocket.ui.theme.WorkBuddyPalette
import com.example.agypocket.ui.theme.WorkBuddyRadii
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun ChatScreen(
    state: AgyPocketUiState,
    imageLoader: ImageLoader,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onRefreshTelemetry: () -> Unit,
    onTargetModeChange: (TargetMode) -> Unit,
    onComposerTextChange: (String) -> Unit,
    onAddImages: (List<Uri>) -> Unit,
    onRemoveImage: (Uri) -> Unit,
    onImageClick: (List<MediaAttachment>, Int) -> Unit,
    onSendClick: () -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val p = LocalWorkBuddyPalette.current
    val shell = LocalWorkBuddyShell.current
    val prefs = state.preferences

    // Keep screen awake inside ChatScreen when enabled in Settings
    DisposableEffect(context, prefs.keepScreenAwakeInChat) {
        val window = (context as? Activity)?.window
        if (prefs.keepScreenAwakeInChat) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            if (prefs.keepScreenAwakeInChat) {
                window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    val isDrawerRoot = state.isDrawerMode &&
        (state.destination == AppDestination.HOME || shell.hasFloatingNavBar)

    // Keyed per conversation so opening or switching chats always starts directly at index 0 (newest at bottom)
    val listState = remember(state.currentConvId) { LazyListState() }
    val reversedMessages = remember(state.messages) { state.messages.asReversed() }
    val reversedDeliveries = remember(state.deliveryItems) { state.deliveryItems.asReversed() }
    val latestAssistantId = remember(state.messages) {
        state.messages.lastOrNull { it.role == "assistant" }?.id
    }
    val totalFeedCount = state.messages.size + state.deliveryItems.size

    var lastObservedConvId by remember { mutableStateOf(state.currentConvId) }
    var lastFeedCount by remember { mutableIntStateOf(0) }
    var lastDeliveryCount by remember { mutableIntStateOf(0) }
    var wasRunning by remember { mutableStateOf(false) }

    var showAttachTray by remember { mutableStateOf(false) }
    var showSendModePopover by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showQuickSwitcher by remember { mutableStateOf(false) }
    var showStepsOverlay by remember { mutableStateOf(false) }

    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var composerDockHeightPx by remember { mutableIntStateOf(0) }

    val hasAnyPopover = showAttachTray || showSendModePopover || showMoreMenu || showQuickSwitcher
    val hasAnyLocalOverlay = hasAnyPopover || showStepsOverlay

    fun clearPopovers() {
        showAttachTray = false
        showSendModePopover = false
        showMoreMenu = false
        showQuickSwitcher = false
    }

    fun closeAllLocalOverlays() {
        clearPopovers()
        showStepsOverlay = false
    }

    fun triggerHaptic() {
        if (prefs.hapticFeedbackEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    fun openTelemetryOverlay() {
        if (state.currentConvId.isBlank()) return
        triggerHaptic()
        focusManager.clearFocus()
        keyboardController?.hide()
        onRefreshTelemetry()
        clearPopovers()
        showStepsOverlay = true
    }

    fun toggleTelemetryOverlay() {
        if (showStepsOverlay) {
            showStepsOverlay = false
            return
        }
        openTelemetryOverlay()
    }

    // Priority back handling: dismiss local overlays first; only pop route when in secondary chat
    BackHandler(enabled = hasAnyLocalOverlay) {
        closeAllLocalOverlays()
    }
    BackHandler(enabled = !isDrawerRoot && !hasAnyLocalOverlay) {
        onBack()
    }

    LaunchedEffect(state.currentConvId) {
        clearPopovers()
        if (state.currentConvId.isBlank()) {
            showStepsOverlay = false
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(AgyPocketViewModel.MAX_PENDING_IMAGES),
    ) { uris ->
        showAttachTray = false
        if (uris.isNotEmpty()) {
            onAddImages(uris)
        }
    }

    val cameraCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        val captured = pendingCameraUri
        pendingCameraUri = null
        showAttachTray = false
        if (success && captured != null) {
            onAddImages(listOf(captured))
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            val outUri = ImageHelper.createCameraOutputUri(context)
            pendingCameraUri = outUri
            cameraCaptureLauncher.launch(outUri)
        }
    }

    fun launchCameraCapture() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            val outUri = ImageHelper.createCameraOutputUri(context)
            pendingCameraUri = outUri
            cameraCaptureLauncher.launch(outUri)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val telemetry = remember(state.currentConvId, state.currentChatTelemetry, state.usageSnapshot) {
        resolveEffectiveTelemetry(state)
    }
    val isRunning = state.isCurrentConversationRunning
    val desktopBusy = isRunning || (state.bridgeStatus?.desktopBusy == true)

    LaunchedEffect(state.currentConvId, totalFeedCount, state.deliveryItems.size, isRunning) {
        if (lastObservedConvId != state.currentConvId) {
            lastObservedConvId = state.currentConvId
            lastFeedCount = 0
            lastDeliveryCount = 0
            wasRunning = false
        }
        val becameRunning = isRunning && !wasRunning
        wasRunning = isRunning
        if (totalFeedCount <= 0 && !isRunning) return@LaunchedEffect

        val isInitialLoad = lastFeedCount == 0
        val hasNewDelivery = state.deliveryItems.size > lastDeliveryCount
        val hasNewMessages = totalFeedCount > lastFeedCount
        val nearBottom = listState.firstVisibleItemIndex <= 2

        if (isInitialLoad) {
            if (listState.firstVisibleItemIndex != 0 || listState.firstVisibleItemScrollOffset != 0) {
                listState.scrollToItem(0)
            }
        } else if (hasNewDelivery || ((hasNewMessages || becameRunning) && nearBottom)) {
            listState.animateScrollToItem(0)
        }

        lastFeedCount = totalFeedCount
        lastDeliveryCount = state.deliveryItems.size
    }

    val statusBarTopDp = with(density) { WindowInsets.statusBars.getTop(density).toDp() }
    val navBarInsetBottomDp = with(density) { WindowInsets.navigationBars.getBottom(density).toDp() }
    val imeBottomDp = with(density) { WindowInsets.ime.getBottom(density).toDp() }

    val restingComposerBottom = if (shell.hasFloatingNavBar) {
        shell.navBarClearance
    } else {
        maxOf(12.dp, navBarInsetBottomDp + 8.dp)
    }
    val composerBottomPadding = maxOf(restingComposerBottom, imeBottomDp + 10.dp)

    val hasPendingImages = state.pendingImageUris.isNotEmpty()
    val hasUploadText = !state.uploadProgressText.isNullOrBlank()
    val isMultiline = state.composerText.contains('\n') || state.composerText.length > 36
    val attachTrayExtra = if (showAttachTray) 152.dp else 0.dp
    val measuredComposerVisibleDp = if (composerDockHeightPx > 0) {
        with(density) { composerDockHeightPx.toDp() } - 26.dp
    } else {
        composerBottomPadding + 62.dp
    }
    val fallbackListBottom = composerBottomPadding +
        80.dp +
        (if (hasPendingImages) 68.dp else 0.dp) +
        (if (hasUploadText) 24.dp else 0.dp) +
        (if (isMultiline) 24.dp else 0.dp)
    val listTopPadding = statusBarTopDp + 100.dp
    val listBottomPadding = maxOf(fallbackListBottom, measuredComposerVisibleDp + 18.dp) + attachTrayExtra

    val titleText = state.currentConvTitle.ifBlank {
        if (state.currentConvId.isBlank()) "新对话" else "对话详情"
    }
    val projectName = state.currentConvProjectName.ifBlank { "当前项目" }
    val canQuickSwitch = !isDrawerRoot && state.conversations.isNotEmpty()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(p.canvas),
    ) {
        // 1. Open-Canvas Message Stream / Loading / Empty State
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                state.isLoadingMessages && state.messages.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(top = listTopPadding * 0.35f, bottom = listBottomPadding * 0.55f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp,
                            color = p.emerald,
                        )
                        Text(
                            text = "正在同步对话记录",
                            color = p.inkSecondary,
                            fontSize = 13.5.sp,
                        )
                    }
                }

                state.messages.isEmpty() && state.deliveryItems.isEmpty() && !isRunning -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(
                                start = 32.dp,
                                end = 32.dp,
                                top = listTopPadding * 0.45f,
                                bottom = listBottomPadding * 0.65f,
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val iconShape = RoundedCornerShape(18.dp)
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .shadow(
                                    elevation = if (p.isDark) 8.dp else 7.dp,
                                    shape = iconShape,
                                    ambientColor = p.ambientShadowColor,
                                    spotColor = p.spotShadowColor,
                                )
                                .clip(iconShape)
                                .background(p.surface)
                                .then(
                                    if (p.isDark) {
                                        Modifier.border(1.dp, p.floatingControlBorderColor, iconShape)
                                    } else {
                                        Modifier
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (state.currentConvId.isBlank()) {
                                    Icons.Rounded.Add
                                } else {
                                    Icons.Outlined.ChatBubbleOutline
                                },
                                contentDescription = null,
                                tint = p.inkPrimary,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (state.currentConvId.isBlank()) "在 $projectName 开启新对话" else "暂无对话内容",
                            color = p.inkPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = if (state.currentConvId.isBlank()) {
                                "发送文本或最多 6 张截图，桌面端 Antigravity 将自动创建新会话并同步实时遥测"
                            } else {
                                "在下方输入问题或发送图片，即可续接当前对话"
                            },
                            color = p.inkSecondary,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 20.sp,
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        state = listState,
                        reverseLayout = true,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            top = listTopPadding,
                            bottom = listBottomPadding,
                        ),
                        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.Top),
                    ) {
                        if (isRunning) {
                            item(key = "quiet_running_indicator") {
                                QuietRunningIndicator(
                                    modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 2.dp, bottom = 4.dp),
                                )
                            }
                        }

                        items(
                            items = reversedDeliveries,
                            key = { "delivery_${it.id}" },
                        ) { delivery ->
                            val canOpenQueue = delivery.status == "queued" || delivery.status == "dispatching"
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (delivery.attachments.isNotEmpty() && delivery.status != "delivered") {
                                    MessageAttachmentGrid(
                                        attachments = delivery.attachments,
                                        baseUrl = state.baseUrl,
                                        imageLoader = imageLoader,
                                        onImageClick = onImageClick,
                                        modifier = Modifier.widthIn(max = 268.dp),
                                    )
                                }
                                DeliveryStatusChip(
                                    item = delivery,
                                    modifier = if (canOpenQueue) {
                                        Modifier
                                            .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                                            .clickable { shell.onOpenQueueSheet() }
                                    } else {
                                        Modifier
                                    },
                                )
                            }
                        }

                        items(
                            items = reversedMessages,
                            key = { "${it.id}_${it.stepIndex ?: 0}" },
                        ) { message ->
                            val isLatestAssistant = message.role == "assistant" && message.id == latestAssistantId
                            TranscriptMessageNode(
                                message = message,
                                baseUrl = state.baseUrl,
                                imageLoader = imageLoader,
                                fontSize = prefs.chatFontSize,
                                collapseThinkingByDefault = prefs.collapseThinkingByDefault,
                                collapseToolsByDefault = prefs.collapseToolsByDefault,
                                hapticEnabled = prefs.hapticFeedbackEnabled,
                                telemetryForFooter = if (isLatestAssistant) telemetry else null,
                                canOpenTelemetry = state.currentConvId.isNotBlank(),
                                onOpenTelemetry = ::openTelemetryOverlay,
                                onImageClick = onImageClick,
                            )
                        }
                    }
                }
            }
        }

        // 2. Transparent Tap-to-Dismiss Barrier when any Popover is open
        if (hasAnyPopover) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = ::clearPopovers,
                    ),
            )
        }

        // 3. Pure-White Floating Capsule Composer + Anti-Bleed Veil + Upward Popovers
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
        ) {
            // 3a. Anti-bleed soft bottom curtain + ceramic floating composer capsule
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .onSizeChanged { composerDockHeightPx = it.height },
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(p.composerVeilBrush()),
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = WorkBuddyRadii.PagePadding,
                            end = WorkBuddyRadii.PagePadding,
                            top = 26.dp,
                            bottom = composerBottomPadding,
                        ),
                ) {
                    FloatingWorkBuddyComposer(
                        state = state,
                        desktopBusy = desktopBusy,
                        showSendModePopover = showSendModePopover,
                        showAttachTray = showAttachTray,
                        onToggleSendMode = {
                            triggerHaptic()
                            focusManager.clearFocus()
                            keyboardController?.hide()
                            val next = !showSendModePopover
                            clearPopovers()
                            showSendModePopover = next
                        },
                        onToggleAttachTray = {
                            triggerHaptic()
                            focusManager.clearFocus()
                            keyboardController?.hide()
                            val next = !showAttachTray
                            clearPopovers()
                            showAttachTray = next
                        },
                        onTextChange = onComposerTextChange,
                        onRemoveImage = onRemoveImage,
                        onSendClick = {
                            clearPopovers()
                            triggerHaptic()
                            onSendClick()
                        },
                    )
                }
            }

            // 3b. Upward Ceramic Send-Mode Popover & Image Attachment Tray
            val popoverBottomOffset = if (composerDockHeightPx > 0) {
                (with(density) { composerDockHeightPx.toDp() } - 26.dp + 8.dp)
                    .coerceAtLeast(composerBottomPadding + 62.dp)
            } else {
                composerBottomPadding + 62.dp
            }

            AnimatedVisibility(
                visible = showSendModePopover,
                enter = fadeIn(tween(150)) + slideInVertically(tween(200, easing = WorkBuddyMotion.SpringEasing)) { it / 4 },
                exit = fadeOut(tween(120)) + slideOutVertically(tween(150)) { it / 5 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(
                        start = WorkBuddyRadii.PagePadding,
                        end = WorkBuddyRadii.PagePadding,
                        bottom = popoverBottomOffset,
                    ),
            ) {
                val isNewDraft = state.currentConvId.isBlank()
                val isDesktopActive = state.isCurrentConversationActiveOnDesktop
                val effectiveMode = when {
                    isNewDraft -> TargetMode.NEW
                    isDesktopActive && state.targetMode == TargetMode.CURRENT -> TargetMode.CONTINUE
                    else -> state.targetMode
                }
                SendModePopover(
                    isNewDraft = isNewDraft,
                    isDesktopActive = isDesktopActive,
                    selectedMode = effectiveMode,
                    waitUntilDesktopIdle = state.waitUntilDesktopIdle,
                    projectName = projectName,
                    onSelect = { mode ->
                        triggerHaptic()
                        onTargetModeChange(mode)
                        showSendModePopover = false
                    },
                )
            }

            AnimatedVisibility(
                visible = showAttachTray,
                enter = fadeIn(tween(150)) + slideInVertically(tween(200, easing = WorkBuddyMotion.SpringEasing)) { it / 4 },
                exit = fadeOut(tween(120)) + slideOutVertically(tween(150)) { it / 5 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(
                        start = WorkBuddyRadii.PagePadding,
                        end = WorkBuddyRadii.PagePadding,
                        bottom = popoverBottomOffset,
                    ),
            ) {
                ImageAttachTray(
                    selectedCount = state.pendingImageUris.size,
                    onTakePhoto = {
                        showAttachTray = false
                        launchCameraCapture()
                    },
                    onPickGallery = {
                        showAttachTray = false
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                )
            }
        }

        // 4. Centered Ceramic Steps Telemetry Overlay (beneath TopFadeHeader so telemetry pill highlights cleanly)
        AnimatedVisibility(
            visible = showStepsOverlay,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(150)),
            modifier = Modifier.fillMaxSize(),
        ) {
            StepsTelemetryOverlay(
                convTitle = state.currentConvTitle.ifBlank {
                    telemetry?.title?.takeIf { it.isNotBlank() } ?: "当前会话调用明细"
                },
                projectName = state.currentConvProjectName,
                isRunning = isRunning,
                telemetry = telemetry,
                topClearance = statusBarTopDp + 80.dp,
                bottomClearance = maxOf(24.dp, navBarInsetBottomDp + 18.dp),
                onRefresh = onRefreshTelemetry,
                onDismiss = { showStepsOverlay = false },
                cardModifier = Modifier.animateEnterExit(
                    enter = scaleIn(
                        animationSpec = tween(220, easing = WorkBuddyMotion.SpringEasing),
                        initialScale = 0.94f,
                    ),
                    exit = scaleOut(
                        animationSpec = tween(150),
                        targetScale = 0.95f,
                    ),
                ),
            )
        }

        // 5. Borderless Soft-Fade Top Header with Integrated Zero-Occlusion Telemetry Pill
        WorkBuddyTopFadeHeader(
            modifier = Modifier.align(Alignment.TopCenter),
            horizontalPadding = WorkBuddyRadii.PagePadding,
            extraTopPadding = 8.dp,
            bottomFadePadding = 24.dp,
            transparentBackdrop = showStepsOverlay,
        ) {
            val sideAlpha by animateFloatAsState(
                targetValue = if (showStepsOverlay) 0.28f else 1f,
                animationSpec = tween(180),
                label = "chat-header-side-alpha",
            )
            val titleAlpha by animateFloatAsState(
                targetValue = if (showStepsOverlay) 0.45f else 1f,
                animationSpec = tween(180),
                label = "chat-header-title-alpha",
            )
            val quickSwitchRotation by animateFloatAsState(
                targetValue = if (showQuickSwitcher) 180f else 0f,
                animationSpec = tween(200, easing = WorkBuddyMotion.SpringEasing),
                label = "quick-switch-chevron",
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Adaptive Left Button: Drawer Menu (root) vs Back Chevron (secondary workspace chat)
                Box(modifier = Modifier.alpha(sideAlpha)) {
                    if (isDrawerRoot) {
                        WorkBuddyCircleButton(
                            isDrawerMenu = true,
                            contentDescription = "打开项目与会话侧抽屉",
                            onClick = {
                                if (showStepsOverlay) {
                                    showStepsOverlay = false
                                } else {
                                    clearPopovers()
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                    shell.openDrawer()
                                }
                            },
                        )
                    } else {
                        WorkBuddyCircleButton(
                            icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            iconSize = 24.dp,
                            contentDescription = "返回上一页",
                            onClick = {
                                if (showStepsOverlay) {
                                    showStepsOverlay = false
                                } else {
                                    clearPopovers()
                                    onBack()
                                }
                            },
                        )
                    }
                }

                // Center Title + Zero-Occlusion Integrated Telemetry Pill
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        modifier = Modifier
                            .alpha(titleAlpha)
                            .clip(RoundedCornerShape(10.dp))
                            .then(
                                if (canQuickSwitch && !showStepsOverlay) {
                                    Modifier.clickable {
                                        triggerHaptic()
                                        focusManager.clearFocus()
                                        keyboardController?.hide()
                                        val next = !showQuickSwitcher
                                        clearPopovers()
                                        showQuickSwitcher = next
                                    }
                                } else if (showStepsOverlay) {
                                    Modifier.clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) { showStepsOverlay = false }
                                } else {
                                    Modifier
                                },
                            )
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = titleText,
                            color = p.inkPrimary,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (canQuickSwitch) {
                            Spacer(Modifier.width(2.dp))
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "速切会话",
                                tint = p.inkSecondary,
                                modifier = Modifier
                                    .size(16.dp)
                                    .graphicsLayer { rotationZ = quickSwitchRotation },
                            )
                        }
                    }

                    Spacer(Modifier.height(3.dp))

                    if (prefs.chatNotchEnabled) {
                        HeaderTelemetryPill(
                            projectName = projectName,
                            isNewChat = state.currentConvId.isBlank(),
                            wsConnected = state.wsConnected,
                            isRunning = isRunning,
                            telemetry = telemetry,
                            highlighted = showStepsOverlay,
                            dimmed = !showStepsOverlay && !isRunning && prefs.chatNotchAutoHide,
                            onClick = ::toggleTelemetryOverlay,
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                                .then(
                                    if (canQuickSwitch && !showStepsOverlay) {
                                        Modifier.clickable {
                                            triggerHaptic()
                                            val next = !showQuickSwitcher
                                            clearPopovers()
                                            showQuickSwitcher = next
                                        }
                                    } else {
                                        Modifier
                                    },
                                )
                                .padding(horizontal = 4.dp, vertical = 1.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            WorkBuddyEmeraldDot(
                                active = state.wsConnected,
                                pulse = isRunning,
                                size = 6.dp,
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = projectName,
                                color = p.inkSecondary,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Text(
                                text = if (state.currentConvId.isBlank()) {
                                    " · 新建会话"
                                } else {
                                    " · ${if (isRunning) "执行中" else state.statusLabel}"
                                },
                                color = p.inkSecondary,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }

                // Right Double Pill: New Chat + More Menu (strictly 0 fake write actions)
                Box(modifier = Modifier.alpha(sideAlpha)) {
                    WorkBuddyDoublePillButton(
                        leftIcon = Icons.Outlined.Edit,
                        leftContentDescription = "新建对话",
                        onLeftClick = {
                            if (showStepsOverlay) {
                                showStepsOverlay = false
                            } else {
                                triggerHaptic()
                                clearPopovers()
                                shell.newChat(state.currentConvProjectId)
                            }
                        },
                        rightIcon = Icons.Outlined.MoreHoriz,
                        rightContentDescription = "更多选项",
                        onRightClick = {
                            if (showStepsOverlay) {
                                showStepsOverlay = false
                            } else {
                                triggerHaptic()
                                focusManager.clearFocus()
                                keyboardController?.hide()
                                val next = !showMoreMenu
                                clearPopovers()
                                showMoreMenu = next
                            }
                        },
                    )
                }
            }
        }

        // 6. Top More Menu Popover (strictly real actions only)
        AnimatedVisibility(
            visible = showMoreMenu,
            enter = fadeIn(tween(140)) + scaleIn(tween(180, easing = WorkBuddyMotion.SpringEasing), initialScale = 0.94f),
            exit = fadeOut(tween(120)) + scaleOut(tween(130), targetScale = 0.95f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = statusBarTopDp + 60.dp, end = WorkBuddyRadii.PagePadding),
        ) {
            MoreMenuPopover(
                canRefresh = state.currentConvId.isNotBlank(),
                canShowTelemetry = state.currentConvId.isNotBlank(),
                pendingQueueCount = state.pendingQueueCount,
                onRefresh = {
                    clearPopovers()
                    onRefresh()
                },
                onOpenTelemetry = ::openTelemetryOverlay,
                onOpenQueueSheet = {
                    clearPopovers()
                    shell.onOpenQueueSheet()
                },
                onOpenCompanionTab = {
                    clearPopovers()
                    shell.onOpenCompanionTab()
                },
            )
        }

        // 7. Workspace-Mode Quick Switcher Popover (tap header title in secondary chat)
        AnimatedVisibility(
            visible = showQuickSwitcher && !isDrawerRoot,
            enter = fadeIn(tween(150)) + slideInVertically(tween(200, easing = WorkBuddyMotion.SpringEasing)) { -it / 6 },
            exit = fadeOut(tween(120)) + slideOutVertically(tween(140)) { -it / 6 },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(
                    start = WorkBuddyRadii.PagePadding,
                    end = WorkBuddyRadii.PagePadding,
                    top = statusBarTopDp + 60.dp,
                ),
        ) {
            QuickSwitcherPopover(
                state = state,
                onSelectConversation = { conv ->
                    clearPopovers()
                    if (conv.id == state.currentConvId) return@QuickSwitcherPopover
                    shell.selectConversation(
                        conversationId = conv.id,
                        projectId = conv.projectId,
                        fromProjectDetail = state.activeProjectId.isNotBlank(),
                    )
                },
                onNewChat = {
                    clearPopovers()
                    shell.newChat(state.currentConvProjectId)
                },
            )
        }
    }
}

/**
 * Resolves telemetry strictly for the currently opened conversation (never leaks unrelated windows).
 */
private fun resolveEffectiveTelemetry(state: AgyPocketUiState): ChatSessionTelemetry? {
    if (state.currentConvId.isBlank()) return null
    val curId = state.currentConvId
    val direct = state.currentChatTelemetry
    if (direct != null &&
        (direct.conversationId.isBlank() || direct.conversationId.equals(curId, ignoreCase = true))
    ) {
        return direct
    }
    val snap = state.usageSnapshot ?: return null
    val matched = snap.activeSessions.firstOrNull { it.cascadeId.equals(curId, ignoreCase = true) }
        ?: snap.activeConversation?.takeIf { it.cascadeId.equals(curId, ignoreCase = true) }
        ?: return null
    return ChatSessionTelemetry(
        conversationId = curId,
        title = matched.title,
        model = matched.model,
        stepCount = matched.stepCount,
        usedPct = matched.usedPct,
        ttftSec = matched.latestTtftSec,
        tps = matched.latestTps ?: matched.avgTps,
        avgTps = matched.avgTps,
        contextTokens = matched.contextTokens,
        limitTokens = matched.limitTokens,
    )
}

// ==================== Zero-Occlusion Integrated Header Telemetry Pill ====================

@Composable
private fun HeaderTelemetryPill(
    projectName: String,
    isNewChat: Boolean,
    wsConnected: Boolean,
    isRunning: Boolean,
    telemetry: ChatSessionTelemetry?,
    highlighted: Boolean,
    dimmed: Boolean,
    onClick: () -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    val ctxPct = telemetry?.usedPct?.coerceIn(0.0, 100.0)
    val rate = telemetry?.tps ?: telemetry?.avgTps
    val hasMetrics = !isNewChat && (ctxPct != null || rate != null)

    val statusFallback = when {
        isNewChat -> "就绪"
        isRunning -> "执行中"
        wsConnected -> "在线"
        else -> "未在线"
    }
    val dotColor = when {
        !wsConnected -> p.dangerRed
        isRunning -> p.emerald
        isNewChat -> p.inkTertiary
        else -> p.emerald
    }

    val scale by animateFloatAsState(
        targetValue = if (highlighted) 1.03f else 1f,
        animationSpec = tween(180, easing = WorkBuddyMotion.SpringEasing),
        label = "telemetry-pill-scale",
    )
    val pillAlpha by animateFloatAsState(
        targetValue = if (dimmed) 0.72f else 1f,
        animationSpec = tween(200),
        label = "telemetry-pill-alpha",
    )

    val pillShape = RoundedCornerShape(WorkBuddyRadii.Pill)
    val clickable = !isNewChat

    Surface(
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = pillAlpha
            }
            .then(
                if (highlighted) {
                    Modifier.shadow(
                        elevation = 10.dp,
                        shape = pillShape,
                        ambientColor = p.emerald.copy(alpha = 0.35f),
                        spotColor = p.emerald.copy(alpha = 0.45f),
                    )
                } else {
                    Modifier
                },
            )
            .clip(pillShape)
            .then(if (clickable) Modifier.clickable(onClick = onClick) else Modifier),
        shape = pillShape,
        color = p.surface,
        shadowElevation = if (highlighted || p.isDark) 0.dp else 2.dp,
        border = BorderStroke(
            width = if (highlighted) 1.2.dp else 1.dp,
            color = if (highlighted) p.emerald else p.subtleBorder,
        ),
    ) {
        Row(
            modifier = Modifier.padding(start = 7.dp, top = 3.dp, end = if (clickable) 5.dp else 8.dp, bottom = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.DesktopWindows,
                contentDescription = null,
                tint = if (highlighted) p.inkPrimary else p.inkSecondary,
                modifier = Modifier.size(11.dp),
            )
            Spacer(Modifier.width(3.5.dp))
            if (wsConnected && isRunning) {
                WorkBuddyEmeraldDot(active = true, pulse = true, size = 6.dp)
            } else {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
            }
            Spacer(Modifier.width(4.dp))
            // Narrow-screen 360dp guard: project name yields gracefully without clipping metrics
            Text(
                text = projectName,
                color = if (highlighted) p.inkPrimary else p.inkSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (hasMetrics) {
                if (ctxPct != null) {
                    TelemetryDotSep(p)
                    Text(
                        text = "${ctxPct.roundToInt()}%",
                        color = when {
                            ctxPct >= 82.0 -> p.dangerRed
                            ctxPct >= 65.0 -> p.warnAmber
                            else -> p.inkPrimary
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        style = TabularNumStyle,
                    )
                }
                if (rate != null) {
                    TelemetryDotSep(p)
                    Text(
                        text = String.format(Locale.US, "%.1ft/s", rate),
                        color = if (isRunning) p.emerald else p.inkSecondary,
                        fontSize = 11.sp,
                        fontWeight = if (isRunning) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        style = TabularNumStyle,
                    )
                }
            } else {
                TelemetryDotSep(p)
                Text(
                    text = statusFallback,
                    color = when {
                        !wsConnected -> p.dangerRed
                        isRunning -> p.emerald
                        else -> p.inkSecondary
                    },
                    fontSize = 11.sp,
                    fontWeight = if (isRunning) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            if (clickable) {
                Spacer(Modifier.width(1.5.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "查看按步遥测",
                    tint = if (highlighted) p.emerald else p.inkTertiary,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
    }
}

@Composable
private fun TelemetryDotSep(p: WorkBuddyPalette) {
    Text(
        text = "·",
        color = p.inkTertiary.copy(alpha = 0.72f),
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier.padding(horizontal = 3.dp),
    )
}

// ==================== Message Stream Nodes (WorkBuddy Minimalist Style) ====================

@Composable
private fun TranscriptMessageNode(
    message: TranscriptMessage,
    baseUrl: String,
    imageLoader: ImageLoader,
    fontSize: ChatFontSize,
    collapseThinkingByDefault: Boolean,
    collapseToolsByDefault: Boolean,
    hapticEnabled: Boolean,
    telemetryForFooter: ChatSessionTelemetry?,
    canOpenTelemetry: Boolean,
    onOpenTelemetry: () -> Unit,
    onImageClick: (List<MediaAttachment>, Int) -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    val haptic = LocalHapticFeedback.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val relTime = formatRelativeTime(message.createdAt)

    when (message.role) {
        "user" -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (message.attachments.isNotEmpty()) {
                    MessageAttachmentGrid(
                        attachments = message.attachments,
                        baseUrl = baseUrl,
                        imageLoader = imageLoader,
                        onImageClick = onImageClick,
                        modifier = Modifier.widthIn(max = 274.dp),
                    )
                }

                if (message.text.isNotBlank()) {
                    UserMessageBubble(
                        messageKey = "${message.id}_${message.stepIndex ?: 0}",
                        text = message.text,
                        fontSize = fontSize,
                    )
                }

                if (relTime.isNotBlank()) {
                    Text(
                        text = relTime,
                        color = p.inkTertiary,
                        fontSize = 11.sp,
                        style = TabularNumStyle,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
        }

        "system" -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                horizontalAlignment = Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(p.dangerRedSoft)
                        .border(1.dp, p.dangerRed.copy(alpha = 0.2f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 13.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = p.dangerRed,
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .size(16.dp),
                    )
                    Text(
                        text = message.text,
                        color = p.dangerRed,
                        fontSize = 13.5.sp,
                        lineHeight = 19.5.sp,
                    )
                }
                if (relTime.isNotBlank()) {
                    Text(
                        text = relTime,
                        color = p.inkTertiary,
                        fontSize = 11.sp,
                        style = TabularNumStyle,
                    )
                }
            }
        }

        else -> {
            // Open-Canvas Assistant Reply: full-width, zero bubble box
            var copied by remember(message.id, message.text) { mutableStateOf(false) }
            LaunchedEffect(copied) {
                if (copied) {
                    delay(1500)
                    copied = false
                }
            }

            val visibleTools = message.toolCalls.filter { it.name != "update_focus" && it.name != "update_steps" }
            val focusCall = message.toolCalls.firstOrNull { it.name == "update_focus" && it.summary.isNotBlank() }
            val listToShow = visibleTools.ifEmpty { message.toolCalls }

            val footerParts = buildList {
                when {
                    message.model.isNotBlank() -> add(message.model)
                    telemetryForFooter != null && telemetryForFooter.model.isNotBlank() -> add(telemetryForFooter.model)
                }
                telemetryForFooter?.tps?.let { add(String.format(Locale.US, "%.1f t/s", it)) }
                if (telemetryForFooter != null && telemetryForFooter.costUsd > 0.0) {
                    add(String.format(Locale.US, "$%.3f", telemetryForFooter.costUsd))
                }
                if (telemetryForFooter == null && relTime.isNotBlank()) {
                    add(relTime)
                }
            }
            val hasCopyableText = message.text.trim().isNotEmpty()
            val showFooter = hasCopyableText || footerParts.isNotEmpty()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                horizontalAlignment = Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (message.thinking.isNotBlank()) {
                    WorkBuddyFoldBlock(
                        key = "${message.id}_think_$collapseThinkingByDefault",
                        icon = Icons.Outlined.Schedule,
                        iconColor = p.inkSecondary,
                        title = "思考过程",
                        trailingMeta = "${message.thinking.length} 字",
                        defaultExpanded = !collapseThinkingByDefault,
                    ) {
                        Text(
                            text = message.thinking,
                            color = p.inkSecondary,
                            fontSize = 12.5.sp,
                            lineHeight = 19.5.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                }

                if (message.toolCalls.isNotEmpty()) {
                    WorkBuddyFoldBlock(
                        key = "${message.id}_tools_$collapseToolsByDefault",
                        icon = Icons.Rounded.Check,
                        iconColor = p.emerald,
                        title = focusCall?.summary ?: "执行步骤",
                        trailingMeta = "${listToShow.size} 步",
                        defaultExpanded = !collapseToolsByDefault,
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listToShow.forEach { tool ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(p.surface)
                                            .border(1.dp, p.subtleBorder, RoundedCornerShape(6.dp))
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    ) {
                                        Text(
                                            text = tool.name,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = p.inkPrimary,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                    if (tool.summary.isNotBlank()) {
                                        Text(
                                            text = tool.summary,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.5.sp,
                                            color = p.inkSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (message.text.isNotBlank()) {
                    SelectionContainer {
                        MarkdownContent(
                            markdown = message.text,
                            bodyFontSizeSp = fontSize.bodySp + 0.5f,
                            lineHeightSp = fontSize.lineHeightSp + 2.5f,
                        )
                    }
                }

                if (message.attachments.isNotEmpty()) {
                    MessageAttachmentGrid(
                        attachments = message.attachments,
                        baseUrl = baseUrl,
                        imageLoader = imageLoader,
                        onImageClick = onImageClick,
                    )
                }

                if (showFooter) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = if (hasCopyableText) Arrangement.SpaceBetween else Arrangement.End,
                    ) {
                        if (hasCopyableText) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        scope.launch {
                                            clipboard.setClipEntry(
                                                ClipEntry(ClipData.newPlainText("reply", message.text.trim())),
                                            )
                                            if (hapticEnabled) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                            copied = true
                                        }
                                    }
                                    .padding(horizontal = 4.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                                    contentDescription = "复制回复",
                                    tint = if (copied) p.emerald else p.inkSecondary,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = if (copied) "已复制" else "复制",
                                    color = if (copied) p.emerald else p.inkSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }

                        if (hasCopyableText && footerParts.isNotEmpty()) {
                            Spacer(Modifier.width(10.dp))
                        }

                        if (footerParts.isNotEmpty()) {
                            val pillShape = RoundedCornerShape(WorkBuddyRadii.Pill)
                            Surface(
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .clip(pillShape)
                                    .then(
                                        if (canOpenTelemetry) {
                                            Modifier.clickable(onClick = onOpenTelemetry)
                                        } else {
                                            Modifier
                                        },
                                    ),
                                shape = pillShape,
                                color = p.surface,
                                border = BorderStroke(1.dp, p.subtleBorder),
                                shadowElevation = if (p.isDark) 0.dp else 1.dp,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        text = footerParts.joinToString(" · "),
                                        color = p.inkSecondary,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = TabularNumStyle,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (canOpenTelemetry) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                            contentDescription = "查看按步遥测",
                                            tint = p.inkTertiary,
                                            modifier = Modifier.size(13.dp),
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
private fun UserMessageBubble(
    messageKey: String,
    text: String,
    fontSize: ChatFontSize,
) {
    val p = LocalWorkBuddyPalette.current
    val newlineCount = remember(text) { text.count { it == '\n' } }
    val isLongText = text.length > 110 || newlineCount >= 3
    val initiallyCollapsed = text.length > 260 || newlineCount >= 7
    var collapsed by rememberSaveable(messageKey, text.length) { mutableStateOf(initiallyCollapsed) }

    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.CenterEnd,
    ) {
        val maxBubbleWidth = (maxWidth * 0.82f).coerceAtMost(340.dp)
        Column(
            modifier = Modifier
                .widthIn(max = maxBubbleWidth)
                .clip(RoundedCornerShape(WorkBuddyRadii.UserBubble))
                .background(p.bubbleUser)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            if (isLongText && collapsed) {
                Text(
                    text = text,
                    color = p.inkPrimary,
                    fontSize = (fontSize.bodySp + 0.5f).sp,
                    lineHeight = (fontSize.lineHeightSp + 1.5f).sp,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                SelectionContainer {
                    Text(
                        text = text,
                        color = p.inkPrimary,
                        fontSize = (fontSize.bodySp + 0.5f).sp,
                        lineHeight = (fontSize.lineHeightSp + 1.5f).sp,
                    )
                }
            }

            if (isLongText) {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { collapsed = !collapsed }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = if (collapsed) "展开" else "收起",
                        color = p.linkBlue,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Icon(
                        imageVector = if (collapsed) {
                            Icons.Rounded.KeyboardArrowDown
                        } else {
                            Icons.Rounded.KeyboardArrowUp
                        },
                        contentDescription = if (collapsed) "展开长消息" else "收起长消息",
                        tint = p.linkBlue,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun WorkBuddyFoldBlock(
    key: String,
    icon: ImageVector,
    iconColor: Color,
    title: String,
    trailingMeta: String? = null,
    defaultExpanded: Boolean = false,
    content: @Composable () -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    var expanded by rememberSaveable(key) { mutableStateOf(defaultExpanded) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(200, easing = WorkBuddyMotion.SpringEasing),
        label = "fold-chevron",
    )
    val shape = RoundedCornerShape(WorkBuddyRadii.FoldBlock)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(p.muted)
            .border(1.dp, p.subtleBorder, shape),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = title,
                color = p.inkPrimary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (!trailingMeta.isNullOrBlank()) {
                Text(
                    text = trailingMeta,
                    color = p.inkSecondary,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    softWrap = false,
                    style = TabularNumStyle,
                )
            }
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = if (expanded) "收起" else "展开",
                tint = p.inkSecondary,
                modifier = Modifier
                    .size(17.dp)
                    .graphicsLayer { rotationZ = chevronRotation },
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column {
                HorizontalDivider(color = p.hairline, thickness = 0.8.dp)
                content()
            }
        }
    }
}

// ==================== Quiet 3-Dot Wave Running Indicator ====================

@Composable
private fun QuietRunningIndicator(
    modifier: Modifier = Modifier,
) {
    val p = LocalWorkBuddyPalette.current
    val transition = rememberInfiniteTransition(label = "quiet-running-wave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1300, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "quiet-wave-t",
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "电脑端 AI 执行中",
            color = p.inkSecondary,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
        )
        Spacer(Modifier.width(7.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(3.5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (i in 0 until 3) {
                val t = ((phase - i * 0.16f) % 1f + 1f) % 1f
                val wave = sin(t * 2.0 * PI).toFloat()
                val liftDp = if (wave > 0f) (-wave * 2.2f).dp else 0.dp
                val dotAlpha = (0.28f + if (wave > 0f) wave * 0.72f else 0f).coerceIn(0.25f, 1f)
                Box(
                    modifier = Modifier
                        .offset(y = liftDp)
                        .size(4.5.dp)
                        .clip(CircleShape)
                        .background(p.emerald.copy(alpha = dotAlpha)),
                )
            }
        }
        Spacer(Modifier.weight(1f))
        Text(
            text = "续发将安全排队",
            color = p.inkTertiary,
            fontSize = 11.sp,
            maxLines = 1,
            softWrap = false,
        )
    }
}

// ==================== Floating Pure-White Capsule Composer & Upward Popovers ====================

@Composable
private fun FloatingWorkBuddyComposer(
    state: AgyPocketUiState,
    desktopBusy: Boolean,
    showSendModePopover: Boolean,
    showAttachTray: Boolean,
    onToggleSendMode: () -> Unit,
    onToggleAttachTray: () -> Unit,
    onTextChange: (String) -> Unit,
    onRemoveImage: (Uri) -> Unit,
    onSendClick: () -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    val canSend = (state.composerText.isNotBlank() || state.pendingImageUris.isNotEmpty()) && !state.isSending
    val hasPendingMedia = state.pendingImageUris.isNotEmpty() || !state.uploadProgressText.isNullOrBlank()
    val isExpanded = hasPendingMedia || state.composerText.contains('\n')
    val isNewDraft = state.currentConvId.isBlank()
    val isDesktopActive = state.isCurrentConversationActiveOnDesktop

    val effectiveMode = when {
        isNewDraft -> TargetMode.NEW
        isDesktopActive && state.targetMode == TargetMode.CURRENT -> TargetMode.CONTINUE
        else -> state.targetMode
    }
    val modeShortLabel = when (effectiveMode) {
        TargetMode.CONTINUE -> if (isDesktopActive) "续发" else "接力"
        TargetMode.CURRENT -> "当前"
        TargetMode.NEW -> "新建"
    }
    val modeIcon = when (effectiveMode) {
        TargetMode.CONTINUE -> Icons.Rounded.Sync
        TargetMode.CURRENT -> Icons.Outlined.DesktopWindows
        TargetMode.NEW -> Icons.Rounded.Add
    }

    val modeChevronRotation by animateFloatAsState(
        targetValue = if (showSendModePopover) 180f else 0f,
        animationSpec = tween(180, easing = WorkBuddyMotion.SpringEasing),
        label = "mode-chevron-rot",
    )
    val attachRotation by animateFloatAsState(
        targetValue = if (showAttachTray) 45f else 0f,
        animationSpec = tween(200, easing = WorkBuddyMotion.SpringEasing),
        label = "attach-plus-rot",
    )

    val capsuleShape = RoundedCornerShape(
        if (isExpanded) WorkBuddyRadii.ComposerExpanded else WorkBuddyRadii.Composer,
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (p.isDark) 12.dp else 9.dp,
                shape = capsuleShape,
                ambientColor = p.ambientShadowColor,
                spotColor = p.spotShadowColor,
            ),
        shape = capsuleShape,
        color = p.surface,
        border = BorderStroke(1.dp, p.composerBorderColor),
    ) {
        Column(
            modifier = Modifier.padding(start = 9.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (hasPendingMedia) {
                PendingImagesStrip(
                    uris = state.pendingImageUris,
                    uploadProgressText = state.uploadProgressText,
                    onRemove = onRemoveImage,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                // Left Compact Send-Mode Capsule Trigger ([↻ 接力 ▾])
                Row(
                    modifier = Modifier
                        .padding(bottom = 1.dp)
                        .height(36.dp)
                        .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                        .background(if (showSendModePopover) p.surface else p.muted)
                        .border(
                            width = 1.dp,
                            color = if (showSendModePopover) p.inkPrimary else p.subtleBorder,
                            shape = RoundedCornerShape(WorkBuddyRadii.Pill),
                        )
                        .clickable(enabled = !state.isSending, onClick = onToggleSendMode)
                        .padding(start = 9.dp, end = if (isNewDraft) 10.dp else 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        imageVector = modeIcon,
                        contentDescription = "切换发送模式",
                        tint = p.inkPrimary,
                        modifier = Modifier.size(13.5.dp),
                    )
                    Text(
                        text = modeShortLabel,
                        color = p.inkPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                    )
                    if (!isNewDraft) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = p.inkSecondary,
                            modifier = Modifier
                                .size(14.dp)
                                .graphicsLayer { rotationZ = modeChevronRotation },
                        )
                    }
                }

                // Frameless Multi-Line Text Input
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 36.dp, max = 112.dp)
                        .padding(horizontal = 2.dp, vertical = 7.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (state.composerText.isEmpty()) {
                        Text(
                            text = if (state.pendingImageUris.isNotEmpty()) {
                                "补充说明（可选），或直接发送"
                            } else {
                                "发往桌面 Antigravity..."
                            },
                            color = p.inkTertiary,
                            fontSize = 14.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val enterToSend = state.preferences.enterToSend
                    BasicTextField(
                        value = state.composerText,
                        onValueChange = { next ->
                            if (enterToSend &&
                                next.length == state.composerText.length + 1 &&
                                next.endsWith("\n") &&
                                next.dropLast(1) == state.composerText
                            ) {
                                if (canSend) onSendClick()
                            } else {
                                onTextChange(next)
                            }
                        },
                        textStyle = TextStyle(
                            color = p.inkPrimary,
                            fontSize = 15.sp,
                            lineHeight = 21.5.sp,
                        ),
                        cursorBrush = SolidColor(p.emerald),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = if (enterToSend) ImeAction.Send else ImeAction.Default,
                        ),
                        keyboardActions = if (enterToSend) {
                            KeyboardActions(onSend = { if (canSend) onSendClick() })
                        } else {
                            KeyboardActions.Default
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .onPreviewKeyEvent { event ->
                                if (enterToSend &&
                                    event.type == KeyEventType.KeyDown &&
                                    (event.key == Key.Enter || event.key == Key.NumPadEnter) &&
                                    !event.isShiftPressed
                                ) {
                                    if (canSend) onSendClick()
                                    true
                                } else {
                                    false
                                }
                            },
                    )
                }

                // Right '+' Circular Image Attachment Trigger (strictly images <= 6)
                Box(
                    modifier = Modifier
                        .padding(bottom = 1.dp)
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (showAttachTray) p.mutedStrong else p.muted)
                        .clickable(enabled = !state.isSending, onClick = onToggleAttachTray),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "添加图片",
                        tint = p.inkPrimary,
                        modifier = Modifier
                            .size(20.dp)
                            .graphicsLayer { rotationZ = attachRotation },
                    )
                }

                // Rightmost Pure Ink-Black Up-Arrow Send Button (NO mic, NO stop square; amber queue micro-badge when busy)
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(if (canSend) p.btnPrimaryBg else p.muted)
                            .clickable(enabled = canSend, onClick = onSendClick),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (state.isSending) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = if (canSend) p.btnPrimaryInk else p.inkSecondary,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.ArrowUpward,
                                contentDescription = if (desktopBusy) "发送至桌面（将安全排队）" else "发送至桌面",
                                tint = if (canSend) p.btnPrimaryInk else p.inkTertiary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    if (desktopBusy && !state.isSending) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = (-1).dp, y = 0.dp)
                                .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                                .background(p.warnAmber)
                                .border(1.5.dp, p.surface, RoundedCornerShape(WorkBuddyRadii.Pill))
                                .padding(horizontal = 4.dp, vertical = 1.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "队",
                                color = Color.White,
                                fontSize = 8.5.sp,
                                lineHeight = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SendModePopover(
    isNewDraft: Boolean,
    isDesktopActive: Boolean,
    selectedMode: TargetMode,
    waitUntilDesktopIdle: Boolean,
    projectName: String,
    onSelect: (TargetMode) -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    val shape = RoundedCornerShape(WorkBuddyRadii.CardLarge)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (p.isDark) 16.dp else 12.dp,
                shape = shape,
                ambientColor = p.ambientShadowColor,
                spotColor = p.spotShadowColor,
            ),
        shape = shape,
        color = p.surface,
        border = BorderStroke(1.dp, p.sheetBorderColor),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 6.dp, top = 2.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "发送目标模式",
                    color = p.inkSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                        .background(if (waitUntilDesktopIdle) p.emeraldSoft else p.muted)
                        .padding(horizontal = 8.dp, vertical = 2.5.dp),
                ) {
                    Text(
                        text = if (waitUntilDesktopIdle) "防误注保护已开启" else "即时注入",
                        color = if (waitUntilDesktopIdle) p.emerald else p.inkSecondary,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            if (!isNewDraft) {
                SendModeOptionRow(
                    icon = Icons.Rounded.Sync,
                    title = if (isDesktopActive) "直接续发" else "接力续写",
                    desc = if (isDesktopActive) {
                        "已对齐电脑当前打开会话，直接续接发送"
                    } else {
                        "自动定位本会话或带入上下文续聊，绝不静默误注其他窗口"
                    },
                    selected = selectedMode == TargetMode.CONTINUE,
                    enabled = true,
                    onClick = { onSelect(TargetMode.CONTINUE) },
                )
                SendModeOptionRow(
                    icon = Icons.Outlined.DesktopWindows,
                    title = "电脑当前",
                    desc = if (isDesktopActive) {
                        "当前会话已在电脑端打开，使用「直接续发」即可"
                    } else {
                        "直接送达电脑端 Antigravity 当前激活会话"
                    },
                    selected = selectedMode == TargetMode.CURRENT,
                    enabled = !isDesktopActive,
                    onClick = { onSelect(TargetMode.CURRENT) },
                )
            }

            SendModeOptionRow(
                icon = Icons.Rounded.Add,
                title = "新建对话",
                desc = "在「$projectName」工作区下开启全新独立会话",
                selected = selectedMode == TargetMode.NEW,
                enabled = true,
                onClick = { onSelect(TargetMode.NEW) },
            )
        }
    }
}

@Composable
private fun SendModeOptionRow(
    icon: ImageVector,
    title: String,
    desc: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.42f)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) p.muted else Color.Transparent)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 11.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .padding(top = 1.dp)
                .size(30.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(p.surface)
                .border(1.dp, p.subtleBorder, RoundedCornerShape(9.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = p.inkPrimary,
                modifier = Modifier.size(16.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                color = p.inkPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = desc,
                color = p.inkSecondary,
                fontSize = 12.sp,
                lineHeight = 16.5.sp,
            )
        }
        Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = null,
            tint = if (selected) p.emerald else Color.Transparent,
            modifier = Modifier
                .padding(top = 5.dp)
                .size(16.dp),
        )
    }
}

@Composable
private fun ImageAttachTray(
    selectedCount: Int,
    onTakePhoto: () -> Unit,
    onPickGallery: () -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    val shape = RoundedCornerShape(WorkBuddyRadii.CardLarge)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (p.isDark) 16.dp else 12.dp,
                shape = shape,
                ambientColor = p.ambientShadowColor,
                spotColor = p.spotShadowColor,
            ),
        shape = shape,
        color = p.surface,
        border = BorderStroke(1.dp, p.sheetBorderColor),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "添加图片附件",
                    color = p.inkSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "已选 $selectedCount / ${AgyPocketViewModel.MAX_PENDING_IMAGES} 张",
                    color = p.inkSecondary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                    style = TabularNumStyle,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AttachmentTile(
                    icon = Icons.Outlined.PhotoCamera,
                    title = "拍照",
                    subtitle = "现场拍摄屏幕或笔记",
                    onClick = onTakePhoto,
                    modifier = Modifier.weight(1f),
                )
                AttachmentTile(
                    icon = Icons.Outlined.PhotoLibrary,
                    title = "相册",
                    subtitle = "最多选 6 张截图",
                    onClick = onPickGallery,
                    modifier = Modifier.weight(1f),
                )
            }

            Text(
                text = "仅支持图片 · 自动压缩长边至 1600px JPEG (≤16MB)",
                color = p.inkTertiary,
                fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 2.dp),
            )
        }
    }
}

@Composable
private fun AttachmentTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalWorkBuddyPalette.current
    val tileShape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .clip(tileShape)
            .background(p.muted)
            .border(1.dp, p.subtleBorder, tileShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(p.surface),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = p.inkPrimary,
                modifier = Modifier.size(19.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = p.inkPrimary,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = p.inkSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ==================== Top More Menu & Workspace Quick Switcher Popovers ====================

@Composable
private fun MoreMenuPopover(
    canRefresh: Boolean,
    canShowTelemetry: Boolean,
    pendingQueueCount: Int,
    onRefresh: () -> Unit,
    onOpenTelemetry: () -> Unit,
    onOpenQueueSheet: () -> Unit,
    onOpenCompanionTab: () -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    val shape = RoundedCornerShape(18.dp)

    Surface(
        modifier = Modifier
            .width(224.dp)
            .shadow(
                elevation = if (p.isDark) 16.dp else 12.dp,
                shape = shape,
                ambientColor = p.ambientShadowColor,
                spotColor = p.spotShadowColor,
            ),
        shape = shape,
        color = p.surface,
        border = BorderStroke(1.dp, p.sheetBorderColor),
    ) {
        Column(modifier = Modifier.padding(6.dp)) {
            MoreMenuRow(
                icon = Icons.Outlined.Refresh,
                label = "刷新当前会话",
                enabled = canRefresh,
                onClick = onRefresh,
            )
            MoreMenuRow(
                icon = Icons.Outlined.Insights,
                label = "按步遥测明细",
                enabled = canShowTelemetry,
                onClick = onOpenTelemetry,
            )
            MoreMenuRow(
                icon = Icons.Outlined.FactCheck,
                label = "送达队列（只读）",
                badge = if (pendingQueueCount > 0) "$pendingQueueCount" else null,
                enabled = true,
                onClick = onOpenQueueSheet,
            )
            HorizontalDivider(
                color = p.hairline,
                thickness = 0.8.dp,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
            MoreMenuRow(
                icon = Icons.Outlined.Tune,
                label = "伴侣与导航设置",
                enabled = true,
                onClick = onOpenCompanionTab,
            )
        }
    }
}

@Composable
private fun MoreMenuRow(
    icon: ImageVector,
    label: String,
    badge: String? = null,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.42f)
            .clip(RoundedCornerShape(12.dp))
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 11.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = p.inkPrimary,
            modifier = Modifier.size(17.dp),
        )
        Text(
            text = label,
            color = p.inkPrimary,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (!badge.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                    .background(p.warnAmberSoft)
                    .padding(horizontal = 6.dp, vertical = 1.5.dp),
            ) {
                Text(
                    text = badge,
                    color = p.warnAmber,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    style = TabularNumStyle,
                )
            }
        }
    }
}

@Composable
private fun QuickSwitcherPopover(
    state: AgyPocketUiState,
    onSelectConversation: (ConversationItem) -> Unit,
    onNewChat: () -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    val shape = RoundedCornerShape(WorkBuddyRadii.CardLarge)

    val running = remember(state.conversations) {
        state.conversations.filter { it.runState == "RUN_STATE_RUNNING" }
    }
    val sameProject = remember(state.conversations, state.currentConvProjectId) {
        if (state.currentConvProjectId.isNotBlank()) {
            state.conversations
                .filter { it.projectId == state.currentConvProjectId && it.runState != "RUN_STATE_RUNNING" }
                .take(8)
        } else {
            emptyList()
        }
    }
    val others = remember(state.conversations, running, sameProject) {
        val shownIds = HashSet<String>().apply {
            running.forEach { add(it.id) }
            sameProject.forEach { add(it.id) }
        }
        state.conversations.filter { it.id !in shownIds }.take(8)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 420.dp)
            .shadow(
                elevation = if (p.isDark) 16.dp else 12.dp,
                shape = shape,
                ambientColor = p.ambientShadowColor,
                spotColor = p.spotShadowColor,
            ),
        shape = shape,
        color = p.surface,
        border = BorderStroke(1.dp, p.sheetBorderColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 6.dp, top = 2.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "速切项目与会话",
                    color = p.inkSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                        .background(p.muted)
                        .clickable(onClick = onNewChat)
                        .padding(horizontal = 9.dp, vertical = 3.5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = p.inkPrimary,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = "新建",
                        color = p.inkPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (running.isNotEmpty()) {
                    item(key = "qs_hdr_running") {
                        QuickSwitchGroupLabel("运行中 (${running.size})")
                    }
                    items(running, key = { "qs_run_${it.id}" }) { conv ->
                        QuickSwitchConvRow(
                            conv = conv,
                            isCurrent = conv.id == state.currentConvId,
                            isDesktopActive = state.activeDesktopConvId.isNotBlank() &&
                                conv.id == state.activeDesktopConvId,
                            onClick = { onSelectConversation(conv) },
                        )
                    }
                }
                if (sameProject.isNotEmpty()) {
                    item(key = "qs_hdr_proj") {
                        QuickSwitchGroupLabel(state.currentConvProjectName.ifBlank { "当前项目" })
                    }
                    items(sameProject, key = { "qs_proj_${it.id}" }) { conv ->
                        QuickSwitchConvRow(
                            conv = conv,
                            isCurrent = conv.id == state.currentConvId,
                            isDesktopActive = state.activeDesktopConvId.isNotBlank() &&
                                conv.id == state.activeDesktopConvId,
                            onClick = { onSelectConversation(conv) },
                        )
                    }
                }
                if (others.isNotEmpty()) {
                    item(key = "qs_hdr_others") {
                        QuickSwitchGroupLabel("最近其他会话")
                    }
                    items(others, key = { "qs_other_${it.id}" }) { conv ->
                        QuickSwitchConvRow(
                            conv = conv,
                            isCurrent = conv.id == state.currentConvId,
                            isDesktopActive = state.activeDesktopConvId.isNotBlank() &&
                                conv.id == state.activeDesktopConvId,
                            onClick = { onSelectConversation(conv) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickSwitchGroupLabel(text: String) {
    val p = LocalWorkBuddyPalette.current
    Text(
        text = text,
        color = p.inkTertiary,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 3.dp),
    )
}

@Composable
private fun QuickSwitchConvRow(
    conv: ConversationItem,
    isCurrent: Boolean,
    isDesktopActive: Boolean,
    onClick: () -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    val running = conv.runState == "RUN_STATE_RUNNING"
    val timeStr = formatRelativeTime(conv.updateTime)
    val subText = listOfNotNull(
        conv.projectName.takeIf { it.isNotBlank() },
        if (running) "运行中" else timeStr.takeIf { it.isNotBlank() },
    ).joinToString(" · ")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(if (isCurrent) p.muted else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = conv.title.ifBlank { "未命名会话" },
                    color = p.inkPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (conv.pinned) {
                    Icon(
                        imageVector = Icons.Outlined.PushPin,
                        contentDescription = "桌面置顶（只读）",
                        tint = p.inkTertiary,
                        modifier = Modifier.size(12.dp),
                    )
                }
                if (conv.starred) {
                    Icon(
                        imageVector = Icons.Outlined.StarOutline,
                        contentDescription = "桌面星标（只读）",
                        tint = p.inkTertiary,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (isDesktopActive) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                            .background(p.emeraldSoft)
                            .padding(horizontal = 5.5.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = "桌面当前",
                            color = p.emerald,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                if (subText.isNotBlank()) {
                    Text(
                        text = subText,
                        color = p.inkSecondary,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TabularNumStyle,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        when {
            running -> WorkBuddyEmeraldDot(active = true, pulse = true, size = 7.5.dp)
            isCurrent -> Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "当前会话",
                tint = p.emerald,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

// ==================== Centered WorkBuddy Ceramic Steps Telemetry Overlay ====================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StepsTelemetryOverlay(
    convTitle: String,
    projectName: String,
    isRunning: Boolean,
    telemetry: ChatSessionTelemetry?,
    topClearance: Dp,
    bottomClearance: Dp,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
    cardModifier: Modifier = Modifier,
) {
    val p = LocalWorkBuddyPalette.current
    val stepsDesc = remember(telemetry?.recentSteps) {
        telemetry?.recentSteps.orEmpty().asReversed()
    }
    val stepCount = telemetry?.stepCount ?: stepsDesc.size
    val modelName = telemetry?.model?.takeIf { it.isNotBlank() } ?: "--"

    val ctxPct = telemetry?.usedPct?.coerceIn(0.0, 100.0)
    val ctxTokens = telemetry?.contextTokens
    val limitTokens = telemetry?.limitTokens
    val ctxSub = if (ctxTokens != null && limitTokens != null) {
        "${formatStepTokens(ctxTokens)} / ${formatStepTokens(limitTokens)} tokens"
    } else {
        "当前会话窗口占比"
    }

    val tpsVal = telemetry?.avgTps ?: telemetry?.tps
    val ttftVal = telemetry?.avgTtftSec ?: telemetry?.ttftSec
    val tpsSub = ttftVal?.let { String.format(Locale.US, "平均 TTFT %.1fs", it) } ?: "输出吞吐速率"

    val cachePct = telemetry?.cacheHitPct
    val cacheSub = when {
        telemetry != null && telemetry.savedCostUsd > 0.0 ->
            String.format(Locale.US, "已节省 $%.3f", telemetry.savedCostUsd)
        telemetry != null && telemetry.totalTokens > 0L ->
            "累计 ${formatStepTokens(telemetry.totalTokens)} tokens"
        else -> "提示词缓存命中"
    }

    val costVal = telemetry?.let { String.format(Locale.US, "$%.3f", it.costUsd) } ?: "--"
    val costSub = if (stepCount > 0) "共 $stepCount 次模型调用" else "等待调用账本同步"
    val sheetShape = RoundedCornerShape(WorkBuddyRadii.Sheet)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(p.scrimModal)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            )
            .padding(
                start = 14.dp,
                end = 14.dp,
                top = topClearance,
                bottom = bottomClearance,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = cardModifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .heightIn(max = 560.dp)
                .shadow(
                    elevation = if (p.isDark) 20.dp else 16.dp,
                    shape = sheetShape,
                    ambientColor = p.ambientShadowColor,
                    spotColor = p.spotShadowColor,
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
            shape = sheetShape,
            color = p.surface,
            border = BorderStroke(1.dp, p.sheetBorderColor),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 12.dp, top = 15.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = convTitle,
                            color = p.inkPrimary,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        val subtitle = listOfNotNull(
                            projectName.takeIf { it.isNotBlank() },
                            "$stepCount 步",
                            modelName,
                        ).joinToString(" · ")
                        Text(
                            text = subtitle,
                            color = p.inkSecondary,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TabularNumStyle,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                            .background(if (isRunning) p.warnAmberSoft else p.emeraldSoft)
                            .padding(horizontal = 8.5.dp, vertical = 3.5.dp),
                    ) {
                        Text(
                            text = if (isRunning) "生成中" else "已就绪",
                            color = if (isRunning) p.warnAmber else p.emerald,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }

                    DialogCircleIconButton(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "刷新遥测",
                        onClick = onRefresh,
                    )
                    DialogCircleIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "关闭",
                        onClick = onDismiss,
                    )
                }

                HorizontalDivider(color = p.hairline, thickness = 1.dp)

                // Body: 2x2 KPI + Reversed Step List + FlowRow Color Legend
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .padding(start = 16.dp, end = 16.dp, top = 13.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TelemetryKpiTile(
                                label = "上下文窗口",
                                value = ctxPct?.let { "${it.roundToInt()}%" } ?: "--",
                                valueColor = when {
                                    ctxPct != null && ctxPct >= 82.0 -> p.dangerRed
                                    ctxPct != null && ctxPct >= 65.0 -> p.warnAmber
                                    else -> p.inkPrimary
                                },
                                sub = ctxSub,
                                modifier = Modifier.weight(1f),
                            )
                            TelemetryKpiTile(
                                label = "平均输出速率",
                                value = tpsVal?.let { String.format(Locale.US, "%.1f t/s", it) } ?: "--",
                                valueColor = if (tpsVal != null) p.emerald else p.inkPrimary,
                                sub = tpsSub,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TelemetryKpiTile(
                                label = "缓存命中率",
                                value = cachePct?.let { String.format(Locale.US, "%.1f%%", it) } ?: "--",
                                valueColor = p.inkPrimary,
                                sub = cacheSub,
                                modifier = Modifier.weight(1f),
                            )
                            TelemetryKpiTile(
                                label = "会话累计估算",
                                value = costVal,
                                valueColor = p.inkPrimary,
                                sub = costSub,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    if (stepsDesc.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(p.canvas)
                                .border(1.dp, p.subtleBorder, RoundedCornerShape(14.dp))
                                .padding(vertical = 28.dp, horizontal = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "暂无当前会话的调用步骤记录",
                                color = p.inkSecondary,
                                fontSize = 13.sp,
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(
                                items = stepsDesc,
                                key = { "step_${it.index}_${it.createdAtMs}" },
                            ) { step ->
                                TelemetryStepCard(step = step)
                            }
                        }
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        LegendDotItem(color = p.emerald, label = "常规调用")
                        LegendDotItem(color = p.subagentSlate, label = "Subagent")
                        LegendDotItem(color = p.warnAmber, label = "Compaction")
                    }
                }
            }
        }
    }
}

@Composable
private fun DialogCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val p = LocalWorkBuddyPalette.current
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(p.muted)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = p.inkSecondary,
            modifier = Modifier.size(15.dp),
        )
    }
}

@Composable
private fun TelemetryKpiTile(
    label: String,
    value: String,
    valueColor: Color,
    sub: String,
    modifier: Modifier = Modifier,
) {
    val p = LocalWorkBuddyPalette.current
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(p.canvas)
            .border(1.dp, p.subtleBorder, shape)
            .padding(horizontal = 11.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            color = p.inkSecondary,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            color = valueColor,
            fontSize = 16.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            style = TabularNumStyle,
        )
        Text(
            text = sub,
            color = p.inkTertiary,
            fontSize = 10.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TabularNumStyle,
        )
    }
}

@Composable
private fun TelemetryStepCard(
    step: UsageRecentStep,
) {
    val p = LocalWorkBuddyPalette.current
    val railColor = when {
        step.isCompaction -> p.warnAmber
        step.isSubagent -> p.subagentSlate
        else -> p.emerald
    }
    val speedText = listOfNotNull(
        step.tps?.let { String.format(Locale.US, "%.1f t/s", it) },
        step.ttftSec?.let { String.format(Locale.US, "%.1fs", it) },
    ).joinToString(" · ").ifBlank { "--" }

    val cardShape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(cardShape)
            .background(p.canvas)
            .border(1.dp, p.subtleBorder, cardShape),
    ) {
        Box(
            modifier = Modifier
                .width(3.5.dp)
                .fillMaxHeight()
                .background(railColor),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 11.dp, end = 12.dp, top = 9.dp, bottom = 9.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            // Row 1: #index + model | speed · ttft
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "#${step.index}",
                    color = p.inkSecondary,
                    style = MonoSmallStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    text = step.model.ifBlank { "--" },
                    color = p.inkPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = speedText,
                    color = p.inkPrimary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    style = TabularNumStyle,
                )
            }

            // Row 2: context / thinking / response tokens
            Text(
                text = "上下文 ${formatStepTokens(step.contextTokens)} · 思考 ${formatStepTokens(step.thinkingTokens)} · 回复 ${formatStepTokens(step.responseTokens)}",
                color = p.inkSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TabularNumStyle,
            )

            // Row 3: optional single-line tag + cache hit + cost
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val anomaly = step.anomalyKind
                when {
                    step.isCompaction -> StepKindBadge(p.warnAmberSoft, p.warnAmber, "Compaction")
                    step.isSubagent -> StepKindBadge(p.subagentSlateSoft, p.subagentSlate, "Subagent")
                    !anomaly.isNullOrBlank() -> StepKindBadge(p.dangerRedSoft, p.dangerRed, anomaly)
                }
                Text(
                    text = step.cacheHitPct?.let { String.format(Locale.US, "缓存命中 %.1f%%", it) } ?: "缓存命中 --",
                    color = p.inkSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TabularNumStyle,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = step.costUsd?.let { String.format(Locale.US, "$%.3f", it) } ?: "--",
                    color = p.inkPrimary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    style = TabularNumStyle,
                )
            }
        }
    }
}

@Composable
private fun StepKindBadge(
    bg: Color,
    fg: Color,
    label: String,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 6.5.dp, vertical = 2.dp),
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun LegendDotItem(
    color: Color,
    label: String,
) {
    val p = LocalWorkBuddyPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.5.dp)
                .clip(RoundedCornerShape(2.5.dp))
                .background(color),
        )
        Text(
            text = label,
            color = p.inkSecondary,
            fontSize = 11.sp,
            maxLines = 1,
            softWrap = false,
        )
    }
}

private fun formatStepTokens(tokens: Long): String {
    if (tokens < 1_000L) return "$tokens"
    if (tokens < 1_000_000L) return String.format(Locale.US, "%.1fk", tokens / 1_000.0)
    return String.format(Locale.US, "%.2fM", tokens / 1_000_000.0)
}
