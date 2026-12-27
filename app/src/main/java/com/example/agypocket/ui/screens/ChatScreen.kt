package com.example.agypocket.ui.screens

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.net.Uri
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import kotlinx.coroutines.delay
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.ArrowUpward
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.pow
import kotlin.math.roundToInt
import androidx.core.content.ContextCompat
import coil.ImageLoader
import com.example.agypocket.data.media.ImageHelper
import com.example.agypocket.data.model.ChatFontSize
import com.example.agypocket.data.model.ChatNotchSide
import com.example.agypocket.data.model.ChatNotchVertical
import com.example.agypocket.data.model.ChatSessionTelemetry
import com.example.agypocket.data.model.MediaAttachment
import com.example.agypocket.data.model.TargetMode
import com.example.agypocket.data.model.ToolCallItem
import com.example.agypocket.data.model.TranscriptMessage
import com.example.agypocket.data.model.UsageRecentStep
import com.example.agypocket.ui.components.DeliveryStatusChip
import com.example.agypocket.ui.components.MarkdownContent
import com.example.agypocket.ui.components.MessageAttachmentGrid
import com.example.agypocket.ui.components.PendingImagesStrip
import com.example.agypocket.ui.components.StatusDot
import com.example.agypocket.ui.components.StatusTone
import com.example.agypocket.ui.components.TopBarActionButton
import com.example.agypocket.ui.components.formatRelativeTime
import com.example.agypocket.ui.state.AgyPocketUiState
import com.example.agypocket.ui.state.AgyPocketViewModel
import com.example.agypocket.ui.theme.AgyPocketThemeTokens

@Composable
fun ChatScreen(
    state: AgyPocketUiState,
    imageLoader: ImageLoader,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onRefreshTelemetry: () -> Unit,
    onOpenVoiceSheet: () -> Unit,
    onTargetModeChange: (TargetMode) -> Unit,
    onComposerTextChange: (String) -> Unit,
    onAddImages: (List<Uri>) -> Unit,
    onRemoveImage: (Uri) -> Unit,
    onImageClick: (List<MediaAttachment>, Int) -> Unit,
    onSendClick: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val c = AgyPocketThemeTokens.colors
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
    // Keyed per conversation so opening or switching chats always starts directly at index 0 (newest at bottom)
    val listState = remember(state.currentConvId) { LazyListState() }
    val reversedMessages = remember(state.messages) { state.messages.asReversed() }
    val reversedDeliveries = remember(state.deliveryItems) { state.deliveryItems.asReversed() }
    val totalFeedCount = state.messages.size + state.deliveryItems.size
    var lastObservedConvId by remember { mutableStateOf(state.currentConvId) }
    var lastFeedCount by remember { mutableIntStateOf(0) }
    var lastDeliveryCount by remember { mutableIntStateOf(0) }
    var showAttachTray by remember { mutableStateOf(false) }
    var showStepsSheet by remember { mutableStateOf(false) }
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    var notchBoundsInRoot by remember { mutableStateOf<Rect?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    BackHandler(enabled = showStepsSheet) {
        showStepsSheet = false
    }

    val islandExpandProgress by animateFloatAsState(
        targetValue = if (showStepsSheet) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = 125f,
        ),
        label = "dynamic-island-droplet",
    )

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

    LaunchedEffect(state.currentConvId, totalFeedCount, state.deliveryItems.size) {
        if (lastObservedConvId != state.currentConvId) {
            lastObservedConvId = state.currentConvId
            lastFeedCount = 0
            lastDeliveryCount = 0
        }
        if (totalFeedCount <= 0) return@LaunchedEffect

        val isInitialLoad = lastFeedCount == 0
        val hasNewDelivery = state.deliveryItems.size > lastDeliveryCount
        val hasNewMessages = totalFeedCount > lastFeedCount
        val nearBottom = listState.firstVisibleItemIndex <= 2

        if (isInitialLoad) {
            // reverseLayout = true already positions index 0 (latest message) at the bottom immediately on frame 1;
            // only snap without animation if needed.
            if (listState.firstVisibleItemIndex != 0 || listState.firstVisibleItemScrollOffset != 0) {
                listState.scrollToItem(0)
            }
        } else if (hasNewDelivery || (hasNewMessages && nearBottom)) {
            listState.animateScrollToItem(0)
        }

        lastFeedCount = totalFeedCount
        lastDeliveryCount = state.deliveryItems.size
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.chatBg)
            .onGloballyPositioned { coords ->
                rootOrigin = coords.boundsInRoot().topLeft
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(c.chatBg)
                .imePadding(),
        ) {
        // Minimal Native Chat Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.chatBg)
                .statusBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                TopBarActionButton(
                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "返回上一页",
                    onClick = onBack,
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp),
                ) {
                    Text(
                        text = state.currentConvTitle.ifBlank { "对话详情" },
                        color = c.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        StatusDot(tone = state.statusTone, size = 6.dp)
                        val sub = if (state.currentConvProjectName.isNotBlank()) {
                            "${state.currentConvProjectName} · ${state.statusLabel}"
                        } else {
                            state.statusLabel
                        }
                        Text(
                            text = sub,
                            color = c.textMuted,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (state.currentConvId.isNotBlank()) {
                    TopBarActionButton(
                        icon = Icons.Outlined.Refresh,
                        contentDescription = "刷新当前对话",
                        onClick = onRefresh,
                    )
                }
                TopBarActionButton(
                    icon = Icons.Outlined.Call,
                    contentDescription = if (state.voiceCallReady) "发起语音通话" else "语音通话未在电脑端启用",
                    onClick = onOpenVoiceSheet,
                    enabled = state.voiceCallReady,
                    active = state.voiceCallReady,
                    tint = if (state.voiceCallReady) c.accent else c.textMuted,
                )
            }
            HorizontalDivider(color = c.border, thickness = 0.6.dp)
        }

        // Subtle floating warning notice when desktop sidebar isn't open
        val banner = state.bridgeBannerText
        if (banner != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.surfaceSubtle)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatusDot(tone = StatusTone.WARN, size = 6.dp)
                Text(
                    text = banner,
                    color = c.textSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
            }
        }

        // Open-Canvas Messages Stream
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            when {
                state.isLoadingMessages && state.messages.isEmpty() -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.dp,
                            color = c.accent,
                        )
                        Text(
                            text = "正在加载对话记录",
                            color = c.textMuted,
                            fontSize = 13.5.sp,
                        )
                    }
                }

                state.messages.isEmpty() && state.deliveryItems.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = if (state.currentConvId.isBlank()) "开始新对话" else "暂无对话内容",
                            color = c.textPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = if (state.currentConvId.isBlank()) {
                                "在下方输入文字、语音听写或点「+」拍照选图，发送后将在电脑端创建新会话"
                            } else {
                                "在下方输入问题或发送图片，即可续接对话"
                            },
                            color = c.textMuted,
                            fontSize = 13.5.sp,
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
                            start = 18.dp,
                            end = 18.dp,
                            top = 18.dp,
                            bottom = 18.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.Top),
                    ) {
                        items(
                            items = reversedDeliveries,
                            key = { "delivery_${it.id}" },
                        ) { delivery ->
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (delivery.attachments.isNotEmpty() && delivery.status != "delivered") {
                                    MessageAttachmentGrid(
                                        attachments = delivery.attachments,
                                        baseUrl = state.baseUrl,
                                        imageLoader = imageLoader,
                                        onImageClick = onImageClick,
                                        modifier = Modifier.widthIn(max = 260.dp),
                                    )
                                }
                                DeliveryStatusChip(item = delivery)
                            }
                        }

                        items(
                            items = reversedMessages,
                            key = { "${it.id}_${it.stepIndex ?: 0}" },
                        ) { message ->
                            TranscriptMessageNode(
                                message = message,
                                baseUrl = state.baseUrl,
                                imageLoader = imageLoader,
                                fontSize = prefs.chatFontSize,
                                collapseThinkingByDefault = prefs.collapseThinkingByDefault,
                                collapseToolsByDefault = prefs.collapseToolsByDefault,
                                onImageClick = onImageClick,
                            )
                        }
                    }
                }
            }

            // Live running indicator synced with desktop execution state
            if (state.isCurrentConversationRunning) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 16.dp, bottom = 10.dp),
                    shape = RoundedCornerShape(999.dp),
                    color = c.surface.copy(alpha = 0.94f),
                    shadowElevation = 3.dp,
                    border = BorderStroke(0.7.dp, c.accentBorder),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(12.dp),
                            strokeWidth = 1.8.dp,
                            color = c.accent,
                        )
                        Text(
                            text = "电脑端 AI 执行中…",
                            color = c.accent,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            // Configurable Per-Conversation Telemetry Side Notch (Left/Right x Top/Center/Bottom)
            if (prefs.chatNotchEnabled && state.currentConvId.isNotBlank()) {
                val notchAlignment = when (prefs.chatNotchSide) {
                    ChatNotchSide.LEFT -> when (prefs.chatNotchVertical) {
                        ChatNotchVertical.TOP -> Alignment.TopStart
                        ChatNotchVertical.CENTER -> Alignment.CenterStart
                        ChatNotchVertical.BOTTOM -> Alignment.BottomStart
                    }
                    ChatNotchSide.RIGHT -> when (prefs.chatNotchVertical) {
                        ChatNotchVertical.TOP -> Alignment.TopEnd
                        ChatNotchVertical.CENTER -> Alignment.CenterEnd
                        ChatNotchVertical.BOTTOM -> Alignment.BottomEnd
                    }
                }
                val verticalPadMod = when (prefs.chatNotchVertical) {
                    ChatNotchVertical.TOP -> Modifier.padding(top = 8.dp)
                    ChatNotchVertical.CENTER -> Modifier
                    ChatNotchVertical.BOTTOM -> Modifier.padding(bottom = 8.dp)
                }
                ChatTelemetrySideNotch(
                    telemetry = state.currentChatTelemetry,
                    side = prefs.chatNotchSide,
                    alwaysVisible = prefs.chatNotchAlwaysVisible,
                    autoHideEnabled = prefs.chatNotchAutoHide,
                    idleTimeoutSec = prefs.chatNotchIdleSec,
                    isPanelOpen = showStepsSheet,
                    expandProgress = islandExpandProgress,
                    onOpenDetailSheet = {
                        if (prefs.hapticFeedbackEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onRefreshTelemetry()
                        showStepsSheet = true
                    },
                    modifier = Modifier
                        .align(notchAlignment)
                        .then(verticalPadMod)
                        .onGloballyPositioned { coords ->
                            val r = coords.boundsInRoot()
                            if (r.width > 0f && r.height > 0f) {
                                notchBoundsInRoot = r
                            }
                        },
                )
            }
        }

        // Modern Floating Capsule Composer
        FloatingCapsuleComposer(
            state = state,
            showAttachTray = showAttachTray,
            onToggleAttachTray = { showAttachTray = !showAttachTray },
            onTakePhotoClick = { launchCameraCapture() },
            onPickGalleryClick = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
            },
            onTargetModeChange = onTargetModeChange,
            onTextChange = onComposerTextChange,
            onRemoveImage = onRemoveImage,
            onSendClick = {
                showAttachTray = false
                if (prefs.hapticFeedbackEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onSendClick()
            },
        )
        }

        // Dynamic Island Side Water-Drop Detached Steps Panel
        if (showStepsSheet || islandExpandProgress > 0.005f) {
            val localNotchRect = notchBoundsInRoot?.translate(-rootOrigin.x, -rootOrigin.y)
            DynamicIslandStepsOverlay(
                expandProgress = islandExpandProgress,
                side = prefs.chatNotchSide,
                verticalPos = prefs.chatNotchVertical,
                notchBounds = localNotchRect,
                convTitle = state.currentConvTitle.ifBlank { state.currentChatTelemetry?.title.orEmpty() },
                isRunning = state.conversations.find { it.id == state.currentConvId }?.runState == "RUN_STATE_RUNNING",
                telemetry = state.currentChatTelemetry,
                onRefresh = onRefreshTelemetry,
                onDismiss = { showStepsSheet = false },
            )
        }
    }
}

@Composable
private fun TranscriptMessageNode(
    message: TranscriptMessage,
    baseUrl: String,
    imageLoader: ImageLoader,
    fontSize: ChatFontSize,
    collapseThinkingByDefault: Boolean,
    collapseToolsByDefault: Boolean,
    onImageClick: (List<MediaAttachment>, Int) -> Unit,
) {
    val c = AgyPocketThemeTokens.colors
    val metaText = listOfNotNull(
        message.model.takeIf { it.isNotBlank() },
        formatRelativeTime(message.createdAt).takeIf { it.isNotBlank() },
    ).joinToString(" · ")

    when (message.role) {
        "user" -> {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (message.attachments.isNotEmpty()) {
                    MessageAttachmentGrid(
                        attachments = message.attachments,
                        baseUrl = baseUrl,
                        imageLoader = imageLoader,
                        onImageClick = onImageClick,
                        modifier = Modifier.widthIn(max = 270.dp),
                    )
                }

                if (message.text.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 310.dp)
                            .clip(
                                RoundedCornerShape(
                                    topStart = 18.dp,
                                    topEnd = 18.dp,
                                    bottomEnd = 5.dp,
                                    bottomStart = 18.dp,
                                ),
                            )
                            .background(c.userBubble)
                            .padding(horizontal = 15.dp, vertical = 10.dp),
                    ) {
                        SelectionContainer {
                            Text(
                                text = message.text,
                                color = c.userBubbleText,
                                fontSize = fontSize.bodySp.sp,
                                lineHeight = fontSize.lineHeightSp.sp,
                            )
                        }
                    }
                }

                if (metaText.isNotBlank()) {
                    Text(
                        text = metaText,
                        color = c.textMuted,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
        }

        "system" -> {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth(0.94f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.statusErr.copy(alpha = 0.08f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = c.statusErr,
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .size(16.dp),
                    )
                    Text(
                        text = message.text,
                        color = c.statusErr,
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp,
                    )
                }
                if (metaText.isNotBlank()) {
                    Text(
                        text = metaText,
                        color = c.textMuted,
                        fontSize = 11.sp,
                    )
                }
            }
        }

        else -> {
            // Open-Canvas Assistant Reply (ChatGPT / Claude mobile style: zero boxed card border!)
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AssistantFoldables(
                    messageId = message.id,
                    thinking = message.thinking,
                    toolCalls = message.toolCalls,
                    collapseThinkingByDefault = collapseThinkingByDefault,
                    collapseToolsByDefault = collapseToolsByDefault,
                )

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

                if (metaText.isNotBlank() && (message.text.isNotBlank() || message.attachments.isNotEmpty())) {
                    Text(
                        text = metaText,
                        color = c.textMuted,
                        fontSize = 11.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun AssistantFoldables(
    messageId: String,
    thinking: String,
    toolCalls: List<ToolCallItem>,
    collapseThinkingByDefault: Boolean,
    collapseToolsByDefault: Boolean,
) {
    val c = AgyPocketThemeTokens.colors

    if (thinking.isNotBlank()) {
        InlineFoldablePill(
            key = "${messageId}_think_${collapseThinkingByDefault}",
            icon = Icons.Outlined.Schedule,
            title = "思考过程",
            defaultExpanded = !collapseThinkingByDefault,
        ) {
            Text(
                text = thinking,
                color = c.textSecondary,
                fontSize = 12.5.sp,
                lineHeight = 19.sp,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            )
        }
    }

    if (toolCalls.isNotEmpty()) {
        val visibleTools = toolCalls.filter { it.name != "update_focus" && it.name != "update_steps" }
        val focusCall = toolCalls.find { it.name == "update_focus" && it.summary.isNotBlank() }
        val listToShow = visibleTools.ifEmpty { toolCalls }
        val label = if (focusCall != null) {
            "${focusCall.summary} (${listToShow.size})"
        } else {
            "执行步骤 (${listToShow.size})"
        }

        InlineFoldablePill(
            key = "${messageId}_tools_${collapseToolsByDefault}",
            icon = Icons.Outlined.Build,
            title = label,
            defaultExpanded = !collapseToolsByDefault,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listToShow.forEach { tool ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = tool.name,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = c.textPrimary,
                        )
                        if (tool.summary.isNotBlank()) {
                            Text(
                                text = tool.summary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                color = c.textMuted,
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
}

@Composable
private fun InlineFoldablePill(
    key: String,
    icon: ImageVector,
    title: String,
    defaultExpanded: Boolean = false,
    content: @Composable () -> Unit,
) {
    val c = AgyPocketThemeTokens.colors
    var expanded by rememberSaveable(key) { mutableStateOf(defaultExpanded) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(c.surfaceSubtle),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = c.textMuted,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = title,
                color = c.textSecondary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = if (expanded) "收起" else "展开",
                tint = c.textMuted,
                modifier = Modifier.size(16.dp),
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column {
                HorizontalDivider(color = c.border, thickness = 0.6.dp)
                content()
            }
        }
    }
}

@Composable
private fun FloatingCapsuleComposer(
    state: AgyPocketUiState,
    showAttachTray: Boolean,
    onToggleAttachTray: () -> Unit,
    onTakePhotoClick: () -> Unit,
    onPickGalleryClick: () -> Unit,
    onTargetModeChange: (TargetMode) -> Unit,
    onTextChange: (String) -> Unit,
    onRemoveImage: (Uri) -> Unit,
    onSendClick: () -> Unit,
) {
    val c = AgyPocketThemeTokens.colors
    val canSend = (state.composerText.isNotBlank() || state.pendingImageUris.isNotEmpty()) && !state.isSending
    val isHistoricalConv = state.currentConvId.isNotBlank() && !state.isCurrentConversationActiveOnDesktop

    val modeHint = when {
        state.currentConvId.isBlank() -> "在「${state.currentConvProjectName.ifBlank { "当前项目" }}」新建"
        state.isCurrentConversationActiveOnDesktop && state.targetMode != TargetMode.NEW ->
            "已对齐电脑当前会话"
        isHistoricalConv && state.targetMode == TargetMode.CONTINUE ->
            "带入上下文自动续聊"
        isHistoricalConv && state.targetMode == TargetMode.CURRENT ->
            "发往电脑当前打开会话"
        else -> "开启全新对话"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(c.chatBg)
            .navigationBarsPadding()
            .padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Minimal borderless mode pill strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (state.currentConvId.isBlank()) {
                    ModePill(
                        label = "新建对话",
                        selected = true,
                        onClick = { onTargetModeChange(TargetMode.NEW) },
                    )
                } else if (state.isCurrentConversationActiveOnDesktop) {
                    ModePill(
                        label = "直接续发",
                        selected = state.targetMode != TargetMode.NEW,
                        onClick = { onTargetModeChange(TargetMode.CONTINUE) },
                    )
                    ModePill(
                        label = "新建",
                        selected = state.targetMode == TargetMode.NEW,
                        onClick = { onTargetModeChange(TargetMode.NEW) },
                    )
                } else {
                    ModePill(
                        label = "接力续写",
                        selected = state.targetMode == TargetMode.CONTINUE,
                        accentStyle = true,
                        onClick = { onTargetModeChange(TargetMode.CONTINUE) },
                    )
                    ModePill(
                        label = "电脑当前",
                        selected = state.targetMode == TargetMode.CURRENT,
                        onClick = { onTargetModeChange(TargetMode.CURRENT) },
                    )
                    ModePill(
                        label = "新建",
                        selected = state.targetMode == TargetMode.NEW,
                        onClick = { onTargetModeChange(TargetMode.NEW) },
                    )
                }
            }

            Text(
                text = modeHint,
                color = c.textMuted,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 8.dp),
            )
        }

        // Floating Rounded Capsule (24dp radius, whisper shadow on Light mode)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = if (c.isDark) c.surfaceRaised else c.surface,
            shadowElevation = if (c.isDark) 0.dp else 4.dp,
            border = BorderStroke(0.8.dp, if (c.isDark) c.border else c.borderStrong),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (state.pendingImageUris.isNotEmpty() || !state.uploadProgressText.isNullOrBlank()) {
                    PendingImagesStrip(
                        uris = state.pendingImageUris,
                        uploadProgressText = state.uploadProgressText,
                        onRemove = onRemoveImage,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Circular '+' Attach Button
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(if (showAttachTray) c.accentSoft else c.surfaceRaised)
                            .clickable(enabled = !state.isSending, onClick = onToggleAttachTray),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (showAttachTray) Icons.Outlined.Close else Icons.Outlined.Add,
                            contentDescription = "添加图片",
                            tint = if (showAttachTray) c.accent else c.textSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    // Smooth Multi-line Text Input
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 36.dp, max = 140.dp)
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (state.composerText.isEmpty()) {
                            Text(
                                text = if (state.pendingImageUris.isNotEmpty()) {
                                    "补充说明（可选），或直接发送"
                                } else {
                                    "输入消息、语音听写或传图"
                                },
                                color = c.textMuted,
                                fontSize = 15.sp,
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
                                color = c.textPrimary,
                                fontSize = 15.5.sp,
                                lineHeight = 22.sp,
                            ),
                            cursorBrush = SolidColor(c.accent),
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

                    // Signature Circular Up-Arrow Send Button
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(
                                if (canSend) c.btnPrimaryBg else c.surfaceRaised,
                            )
                            .clickable(enabled = canSend, onClick = onSendClick),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (state.isSending) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = c.btnPrimaryFg,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.ArrowUpward,
                                contentDescription = "发送",
                                tint = if (canSend) c.btnPrimaryFg else c.textMuted,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }

        // Expandable Soft Attachment Tray
        AnimatedVisibility(visible = showAttachTray) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AttachmentActionTile(
                    icon = Icons.Outlined.PhotoCamera,
                    title = "立即拍照",
                    subtitle = "调用系统相机",
                    onClick = onTakePhotoClick,
                    modifier = Modifier.weight(1f),
                )
                AttachmentActionTile(
                    icon = Icons.Outlined.PhotoLibrary,
                    title = "相册 / 截图",
                    subtitle = "最多选 6 张",
                    onClick = onPickGalleryClick,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun AttachmentActionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = AgyPocketThemeTokens.colors
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(c.surfaceSubtle)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(c.accentSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = c.accent,
                modifier = Modifier.size(19.dp),
            )
        }
        Column {
            Text(
                text = title,
                color = c.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = subtitle,
                color = c.textMuted,
                fontSize = 11.5.sp,
            )
        }
    }
}

@Composable
private fun ModePill(
    label: String,
    selected: Boolean,
    accentStyle: Boolean = false,
    onClick: () -> Unit,
) {
    val c = AgyPocketThemeTokens.colors
    val bg = when {
        selected && accentStyle -> c.accentSoft
        selected -> c.surfaceRaised
        else -> Color.Transparent
    }
    val fg = when {
        selected && accentStyle -> c.accent
        selected -> c.textPrimary
        else -> c.textMuted
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
        )
    }
}

/**
 * Builds the concave-fillet notch silhouette path.
 * When [closeBezelEdge] is false and [inset] > 0, produces an open contour path
 * along the exposed edge only (excluding the phone bezel side) for crisp hairline borders.
 */
private fun buildSideNotchPath(
    w: Float,
    h: Float,
    f: Float,
    r: Float,
    isLeft: Boolean,
    closeBezelEdge: Boolean = true,
    inset: Float = 0f,
): Path {
    val d = inset.coerceAtLeast(0f).coerceAtMost(r * 0.45f)
    val fi = f + d
    val ri = (r - d).coerceAtLeast(1f)
    return Path().apply {
        if (!isLeft) {
            // Attached to RIGHT bezel (x = w), protruding leftward to x = d
            moveTo(w + d, 0f)
            arcTo(
                rect = Rect(left = w - f - fi, top = -fi, right = w - f + fi, bottom = fi),
                startAngleDegrees = 0f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false,
            )
            lineTo(r, f + d)
            arcTo(
                rect = Rect(left = d, top = f + d, right = r + ri, bottom = f + r + ri),
                startAngleDegrees = 270f,
                sweepAngleDegrees = -90f,
                forceMoveTo = false,
            )
            lineTo(d, h - f - r)
            arcTo(
                rect = Rect(left = d, top = h - f - r - ri, right = r + ri, bottom = h - f - d),
                startAngleDegrees = 180f,
                sweepAngleDegrees = -90f,
                forceMoveTo = false,
            )
            lineTo(w - f, h - f - d)
            arcTo(
                rect = Rect(left = w - f - fi, top = h - fi, right = w - f + fi, bottom = h + fi),
                startAngleDegrees = 270f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false,
            )
            if (closeBezelEdge) close()
        } else {
            // Attached to LEFT bezel (x = 0), protruding rightward to x = w - d
            moveTo(-d, 0f)
            arcTo(
                rect = Rect(left = f - fi, top = -fi, right = f + fi, bottom = fi),
                startAngleDegrees = 180f,
                sweepAngleDegrees = -90f,
                forceMoveTo = false,
            )
            lineTo(w - r, f + d)
            arcTo(
                rect = Rect(left = w - r - ri, top = f + d, right = w - d, bottom = f + r + ri),
                startAngleDegrees = 270f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false,
            )
            lineTo(w - d, h - f - r)
            arcTo(
                rect = Rect(left = w - r - ri, top = h - f - r - ri, right = w - d, bottom = h - f - d),
                startAngleDegrees = 0f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false,
            )
            lineTo(f, h - f - d)
            arcTo(
                rect = Rect(left = f - fi, top = h - fi, right = f + fi, bottom = h + fi),
                startAngleDegrees = 270f,
                sweepAngleDegrees = -90f,
                forceMoveTo = false,
            )
            if (closeBezelEdge) close()
        }
    }
}

/**
 * Authentic hardware-notch silhouette with concave top/bottom fillets that
 * flare seamlessly into the left or right phone screen bezel.
 */
private class SideNotchShape(
    private val isLeft: Boolean,
    private val cornerRadius: Dp = 18.dp,
    private val filletRadius: Dp = 14.dp,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val w = size.width
        val h = size.height
        val f = with(density) { filletRadius.toPx() }
            .coerceAtMost(h * 0.24f)
            .coerceAtMost(w * 0.45f)
            .coerceAtLeast(1f)
        val r = with(density) { cornerRadius.toPx() }
            .coerceAtMost((h - 2f * f) * 0.48f)
            .coerceAtMost((w - f).coerceAtLeast(1f))
            .coerceAtLeast(1f)

        return Outline.Generic(
            buildSideNotchPath(
                w = w,
                h = h,
                f = f,
                r = r,
                isLeft = isLeft,
                closeBezelEdge = true,
                inset = 0f,
            ),
        )
    }
}

private val CompactNoPadStyle = TextStyle(
    platformStyle = PlatformTextStyle(includeFontPadding = false),
)

@Composable
private fun ChatTelemetrySideNotch(
    telemetry: ChatSessionTelemetry?,
    side: ChatNotchSide,
    alwaysVisible: Boolean,
    autoHideEnabled: Boolean,
    idleTimeoutSec: Int,
    isPanelOpen: Boolean,
    expandProgress: Float,
    onOpenDetailSheet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var collapsed by rememberSaveable(alwaysVisible) { mutableStateOf(!alwaysVisible) }
    var isIdleTucked by remember { mutableStateOf(false) }
    var wakeTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(autoHideEnabled, idleTimeoutSec, collapsed, isPanelOpen, wakeTick) {
        if (!autoHideEnabled || collapsed || isPanelOpen) {
            isIdleTucked = false
            return@LaunchedEffect
        }
        isIdleTucked = false
        delay(idleTimeoutSec.coerceIn(3, 60) * 1000L)
        isIdleTucked = true
    }

    val isLeft = side == ChatNotchSide.LEFT
    val effectiveIdle = autoHideEnabled && isIdleTucked && !collapsed && !isPanelOpen
    val filletDp = when {
        effectiveIdle -> 6.dp
        collapsed -> 8.dp
        else -> 11.dp
    }
    val cornerDp = when {
        effectiveIdle -> 9.dp
        collapsed -> 9.dp
        else -> 14.dp
    }
    val notchShape = remember(isLeft, cornerDp, filletDp) {
        SideNotchShape(isLeft = isLeft, cornerRadius = cornerDp, filletRadius = filletDp)
    }

    val themeColors = AgyPocketThemeTokens.colors
    val isDark = themeColors.isDark
    val notchBg = if (isDark) Color(0xFF090B10) else Color(0xFFF7F8FA)
    val notchBorder = if (isDark) Color(0x2EFFFFFF) else Color(0x2B111317)
    val notchDivider = if (isDark) Color(0x29FFFFFF) else Color(0x1C111317)
    val notchTrack = if (isDark) Color(0x33FFFFFF) else Color(0x1F111317)
    val notchPrimaryText = if (isDark) Color(0xFFF8FAFC) else Color(0xFF111317)
    val notchMuted = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)
    val notchChevronTint = if (isDark) Color(0xFFD1D5DB) else Color(0xFF475569)
    val notchChipBg = if (isDark) Color(0x1FFFFFFF) else Color(0x14111317)

    val ctxPct = telemetry?.usedPct?.coerceIn(0.0, 100.0)
    val ttftSec = telemetry?.ttftSec
    val tps = telemetry?.tps
    val cacheHit = telemetry?.cacheHitPct?.coerceIn(0.0, 100.0)

    val ctxColor = when {
        ctxPct == null -> notchMuted
        ctxPct >= 82.0 -> if (isDark) Color(0xFFF43F5E) else Color(0xFFE11D48)
        ctxPct >= 65.0 -> if (isDark) Color(0xFFF59E0B) else Color(0xFFD97706)
        else -> if (isDark) Color(0xFF6366F1) else Color(0xFF4F46E5)
    }
    val cacheColor = when {
        cacheHit == null -> notchMuted
        cacheHit >= 80.0 -> if (isDark) Color(0xFF34D399) else Color(0xFF059669)
        cacheHit >= 50.0 -> if (isDark) Color(0xFFFBBF24) else Color(0xFFD97706)
        else -> if (isDark) Color(0xFFF87171) else Color(0xFFDC2626)
    }
    val tpsColor = when {
        tps == null -> notchMuted
        tps < 15.0 -> if (isDark) Color(0xFFF87171) else Color(0xFFDC2626)
        tps < 50.0 -> if (isDark) Color(0xFF38BDF8) else Color(0xFF0284C7)
        else -> if (isDark) Color(0xFF34D399) else Color(0xFF059669)
    }
    val ttftColor = when {
        ttftSec == null -> notchMuted
        ttftSec >= 20.0 -> if (isDark) Color(0xFFF87171) else Color(0xFFDC2626)
        ttftSec >= 12.0 -> if (isDark) Color(0xFFFB923C) else Color(0xFFEA580C)
        else -> notchPrimaryText
    }

    // Smooth idle fade (1.0 -> 0.42) + Dynamic Island handoff alpha
    val idleAlpha by animateFloatAsState(
        targetValue = if (effectiveIdle) 0.42f else 1f,
        animationSpec = tween(durationMillis = 460, easing = FastOutSlowInEasing),
        label = "notch-idle-alpha",
    )
    val restingAlpha = ((1f - (expandProgress / 0.14f)).coerceIn(0f, 1f)) * idleAlpha

    val displayMode = when {
        effectiveIdle -> "idle"
        collapsed -> "collapsed"
        else -> "expanded"
    }

    val isMinimized = effectiveIdle || collapsed
    val hitInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .clickable(
                enabled = expandProgress < 0.08f,
                interactionSource = hitInteraction,
                indication = null,
            ) {
                when {
                    effectiveIdle || collapsed -> {
                        isIdleTucked = false
                        collapsed = false
                        wakeTick++
                    }
                    else -> {
                        wakeTick++
                        onOpenDetailSheet()
                    }
                }
            }
            .then(
                if (isMinimized) {
                    Modifier
                        .widthIn(min = 38.dp)
                        .padding(vertical = 12.dp)
                } else {
                    Modifier
                },
            ),
        contentAlignment = if (isLeft) Alignment.CenterStart else Alignment.CenterEnd,
    ) {
    Box(
        modifier = Modifier
            .graphicsLayer { alpha = restingAlpha }
            .clip(notchShape)
            .background(notchBg)
            .drawWithContent {
                drawContent()
                val w = size.width
                val h = size.height
                if (w > 2f && h > 4f) {
                    val f = filletDp.toPx()
                        .coerceAtMost(h * 0.24f)
                        .coerceAtMost(w * 0.45f)
                        .coerceAtLeast(1f)
                    val r = cornerDp.toPx()
                        .coerceAtMost((h - 2f * f) * 0.48f)
                        .coerceAtMost((w - f).coerceAtLeast(1f))
                        .coerceAtLeast(1f)
                    val sw = 1.dp.toPx()
                    val strokePath = buildSideNotchPath(
                        w = w,
                        h = h,
                        f = f,
                        r = r,
                        isLeft = isLeft,
                        closeBezelEdge = false,
                        inset = sw * 0.5f,
                    )
                    drawPath(
                        path = strokePath,
                        color = notchBorder,
                        style = Stroke(width = sw, cap = StrokeCap.Round),
                    )
                }
            },
    ) {
        AnimatedContent(
            targetState = displayMode,
            label = "chat-notch-dynamic",
        ) { mode ->
            when (mode) {
                "idle" -> {
                    Box(
                        modifier = Modifier
                            .width(12.dp)
                            .padding(
                                start = if (isLeft) 2.dp else 4.dp,
                                end = if (isLeft) 4.dp else 2.dp,
                                top = filletDp + 10.dp,
                                bottom = filletDp + 10.dp,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(2.5.dp)
                                .height(24.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(ctxColor),
                        )
                    }
                }

                "collapsed" -> {
                    Column(
                        modifier = Modifier.padding(
                            start = if (isLeft) 3.dp else 5.dp,
                            end = if (isLeft) 5.dp else 3.dp,
                            top = filletDp + 10.dp,
                            bottom = filletDp + 10.dp,
                        ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(ctxColor),
                        )
                        Icon(
                            imageVector = if (isLeft) Icons.Outlined.ChevronRight else Icons.Outlined.ChevronLeft,
                            contentDescription = "展开灵动刘海",
                            tint = notchChevronTint,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }

                else -> {
                    Column(
                        modifier = Modifier
                            .width(42.dp)
                            .padding(
                                start = if (isLeft) 2.dp else 3.dp,
                                end = if (isLeft) 3.dp else 2.dp,
                                top = filletDp + 8.dp,
                                bottom = filletDp + 8.dp,
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.5.dp),
                    ) {
                        if (!alwaysVisible) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(notchChipBg)
                                    .clickable { collapsed = true }
                                    .padding(horizontal = 5.dp, vertical = 2.dp),
                            ) {
                                Icon(
                                    imageVector = if (isLeft) Icons.Outlined.ChevronLeft else Icons.Outlined.ChevronRight,
                                    contentDescription = "收起刘海",
                                    tint = notchMuted,
                                    modifier = Modifier.size(10.dp),
                                )
                            }
                        }

                        // 1. Context % (Clean hollow ring + percentage)
                        NotchRingMetric(
                            fraction = ((ctxPct ?: 0.0) / 100.0).toFloat(),
                            ringColor = ctxColor,
                            trackColor = notchTrack,
                            valueText = ctxPct?.let { "${it.roundToInt()}%" } ?: "--",
                            valueColor = if (ctxPct != null && ctxPct >= 65.0) ctxColor else notchPrimaryText,
                            valueFontSizeSp = 9.5f,
                        )

                        Box(
                            modifier = Modifier
                                .width(18.dp)
                                .height(0.6.dp)
                                .background(notchDivider),
                        )

                        // 2. TTFT (Value + unit directly, e.g. 8.0s)
                        Text(
                            text = ttftSec?.let { String.format("%.1fs", it) } ?: "--",
                            color = ttftColor,
                            style = CompactNoPadStyle.copy(
                                fontSize = 9.5.sp,
                                lineHeight = 10.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                            ),
                            maxLines = 1,
                        )

                        Box(
                            modifier = Modifier
                                .width(18.dp)
                                .height(0.6.dp)
                                .background(notchDivider),
                        )

                        // 3. Speed (Value + unit tightly paired, e.g. 83.6 / t/s)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(1.dp),
                        ) {
                            Text(
                                text = tps?.let { String.format("%.1f", it) } ?: "--",
                                color = tpsColor,
                                style = CompactNoPadStyle.copy(
                                    fontSize = 9.5.sp,
                                    lineHeight = 10.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                ),
                                maxLines = 1,
                            )
                            Text(
                                text = "t/s",
                                color = notchMuted,
                                style = CompactNoPadStyle.copy(
                                    fontSize = 7.5.sp,
                                    lineHeight = 8.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Medium,
                                ),
                                maxLines = 1,
                            )
                        }

                        Box(
                            modifier = Modifier
                                .width(18.dp)
                                .height(0.6.dp)
                                .background(notchDivider),
                        )

                        // 4. Cache Hit % (Clean hollow ring + percentage)
                        NotchRingMetric(
                            fraction = ((cacheHit ?: 0.0) / 100.0).toFloat(),
                            ringColor = cacheColor,
                            trackColor = notchTrack,
                            valueText = cacheHit?.let { String.format("%.1f%%", it) } ?: "--",
                            valueColor = cacheColor,
                            valueFontSizeSp = 8.5f,
                        )
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun NotchRingMetric(
    fraction: Float,
    ringColor: Color,
    trackColor: Color,
    valueText: String,
    valueColor: Color,
    valueFontSizeSp: Float = 10.5f,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.5.dp),
    ) {
        Canvas(modifier = Modifier.size(14.dp)) {
            val sw = 2.1.dp.toPx()
            val pad = sw / 2f
            val sz = Size(size.width - sw, size.height - sw)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(pad, pad),
                size = sz,
                style = Stroke(width = sw, cap = StrokeCap.Round),
            )
            if (fraction > 0f) {
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = 360f * fraction.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = Offset(pad, pad),
                    size = sz,
                    style = Stroke(width = sw, cap = StrokeCap.Round),
                )
            }
        }
        Text(
            text = valueText,
            color = valueColor,
            style = CompactNoPadStyle.copy(
                fontSize = valueFontSizeSp.sp,
                lineHeight = (valueFontSizeSp + 1f).sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
        )
    }
}

/**
 * Dynamic Island liquid water-drop side-expansion overlay:
 * pulls sideways out of the exact side notch position, stretches a concave black
 * liquid meniscus bridge that pinches & snaps cleanly like a water droplet, and
 * blooms into a detached floating dark island card showing per-step usage details.
 */
@Composable
private fun DynamicIslandStepsOverlay(
    expandProgress: Float,
    side: ChatNotchSide,
    verticalPos: ChatNotchVertical,
    notchBounds: Rect?,
    convTitle: String,
    isRunning: Boolean,
    telemetry: ChatSessionTelemetry?,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
) {
    val density = LocalDensity.current
    val statusBarTopPx = WindowInsets.statusBars.getTop(density).toFloat()
    val navBarBotPx = WindowInsets.navigationBars.getBottom(density).toFloat()

    val themeColors = AgyPocketThemeTokens.colors
    val isDark = themeColors.isDark
    val isLeft = side == ChatNotchSide.LEFT
    val pClamped = expandProgress.coerceIn(0f, 1f)
    val morphStartBg = if (isDark) Color(0xFF090B10) else Color(0xFFF7F8FA)
    val sheetBg = if (isDark) Color(0xFF090B10) else Color(0xFFFFFFFF)
    val cardBg = if (isDark) Color(0xFF131722) else Color(0xFFF4F6F9)
    val sheetBorderCol = if (isDark) Color(0x2BFFFFFF) else Color(0x26111317)
    val borderCol = if (isDark) Color(0x1EFFFFFF) else Color(0x17111317)
    val textMain = if (isDark) Color(0xFFF1F5F9) else Color(0xFF111317)
    val textSub = if (isDark) Color(0xFF94A3B8) else Color(0xFF545B66)
    val textDim = if (isDark) Color(0xFF64748B) else Color(0xFF8A919E)
    val scrimMaxAlpha = if (isDark) 0.46f else 0.24f
    val stepsDesc = remember(telemetry?.recentSteps) {
        telemetry?.recentSteps.orEmpty().asReversed()
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val screenW = constraints.maxWidth.toFloat()
        val screenH = constraints.maxHeight.toFloat()

        val sideInsetPx = with(density) { 14.dp.toPx() }
        val filletPx = with(density) { 11.dp.toPx() }
        val panelW = (screenW - sideInsetPx * 2f).coerceAtLeast(240f)
        val panelH = (screenH * 0.64f).coerceAtMost(with(density) { 560.dp.toPx() }).coerceAtLeast(300f)

        val minTopPx = statusBarTopPx + with(density) { 52.dp.toPx() }
        val maxBottomPx = screenH - navBarBotPx - with(density) { 20.dp.toPx() }
        val panelTop = when (verticalPos) {
            ChatNotchVertical.TOP -> minTopPx
            ChatNotchVertical.CENTER -> ((screenH - panelH) / 2f).coerceIn(minTopPx, (maxBottomPx - panelH).coerceAtLeast(minTopPx))
            ChatNotchVertical.BOTTOM -> (maxBottomPx - with(density) { 56.dp.toPx() } - panelH).coerceAtLeast(minTopPx)
        }
        val panelLeft = sideInsetPx
        val panelRight = panelLeft + panelW
        val panelBottom = panelTop + panelH

        // Starting body rect of the side notch (excluding top/bottom concave flares)
        val defaultNotchW = with(density) { 42.dp.toPx() }
        val defaultNotchH = with(density) { 144.dp.toPx() }
        val defaultCenterY = when (verticalPos) {
            ChatNotchVertical.TOP -> minTopPx + defaultNotchH / 2f + 24f
            ChatNotchVertical.CENTER -> screenH * 0.5f
            ChatNotchVertical.BOTTOM -> maxBottomPx - defaultNotchH / 2f - 76f
        }
        val startL = notchBounds?.left ?: if (isLeft) 0f else screenW - defaultNotchW
        val startR = notchBounds?.right ?: if (isLeft) defaultNotchW else screenW
        val startT = (notchBounds?.let { it.top + filletPx }) ?: (defaultCenterY - defaultNotchH / 2f)
        val startB = (notchBounds?.let { it.bottom - filletPx }) ?: (defaultCenterY + defaultNotchH / 2f)
        val anchorY = ((startT + startB) / 2f).coerceIn(panelTop + 48f, panelBottom - 48f)

        // 1. Translucent Scrim (tap outside to suck droplet back into side notch)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = scrimMaxAlpha * pClamped))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
        )

        // 2. GPU Theme-Adaptive Liquid Droplet Morph + Water-Drop Neck Bridge Canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            val t = expandProgress.coerceAtLeast(0f)
            val curL = startL + (panelLeft - startL) * t
            val curR = startR + (panelRight - startR) * t
            val curT = startT + (panelTop - startT) * t
            val curB = startB + (panelBottom - startB) * t
            val curW = (curR - curL).coerceAtLeast(4f)
            val curH = (curB - curT).coerceAtLeast(4f)

            val cornerR = with(density) { (14f + 14f * pClamped).dp.toPx() }
                .coerceAtMost(curW * 0.45f)
                .coerceAtMost(curH * 0.45f)

            // Liquid water-drop separation bridge between screen bezel and detaching island (p ∈ 0.0..0.66)
            val detachT = ((pClamped - 0.04f) / 0.62f).coerceIn(0f, 1f)
            if (detachT < 0.99f) {
                val inv = 1f - detachT
                val baseHalf = ((startB - startT) * 0.48f * inv.pow(1.05f)).coerceAtLeast(0f)
                val flareExtra = filletPx * inv.pow(1.1f)
                val waistHalf = baseHalf * inv.pow(1.85f)
                val cardAttachHalf = ((curH * 0.38f) * inv.pow(1.25f)).coerceAtLeast(0f)
                val overlap = with(density) { 14.dp.toPx() }.coerceAtMost(curW * 0.4f)

                val neckPath = Path().apply {
                    if (!isLeft) {
                        val bezelX = screenW
                        val nearX = curR.coerceAtMost(screenW)
                        val cardInX = (nearX - overlap).coerceAtLeast(curL)
                        moveTo(bezelX, anchorY - baseHalf - flareExtra)
                        cubicTo(
                            bezelX,
                            anchorY - waistHalf,
                            nearX,
                            anchorY - waistHalf,
                            cardInX,
                            anchorY - cardAttachHalf,
                        )
                        lineTo(cardInX, anchorY + cardAttachHalf)
                        cubicTo(
                            nearX,
                            anchorY + waistHalf,
                            bezelX,
                            anchorY + waistHalf,
                            bezelX,
                            anchorY + baseHalf + flareExtra,
                        )
                        close()
                    } else {
                        val bezelX = 0f
                        val nearX = curL.coerceAtLeast(0f)
                        val cardInX = (nearX + overlap).coerceAtMost(curR)
                        moveTo(bezelX, anchorY - baseHalf - flareExtra)
                        cubicTo(
                            bezelX,
                            anchorY - waistHalf,
                            nearX,
                            anchorY - waistHalf,
                            cardInX,
                            anchorY - cardAttachHalf,
                        )
                        lineTo(cardInX, anchorY + cardAttachHalf)
                        cubicTo(
                            nearX,
                            anchorY + waistHalf,
                            bezelX,
                            anchorY + waistHalf,
                            bezelX,
                            anchorY + baseHalf + flareExtra,
                        )
                        close()
                    }
                }
                drawPath(path = neckPath, color = morphStartBg)
            }

            // Main morphing Dynamic Island theme-adaptive body
            drawRoundRect(
                color = if (pClamped < 0.45f) morphStartBg else sheetBg,
                topLeft = Offset(curL, curT),
                size = Size(curW, curH),
                cornerRadius = CornerRadius(cornerR, cornerR),
            )

            // Crisp theme-adaptive hairline contour (subtle dark border on light theme, subtle light border on dark theme)
            val rimAlpha = (0.55f + 0.45f * pClamped).coerceIn(0f, 1f)
            drawRoundRect(
                color = sheetBorderCol.copy(alpha = sheetBorderCol.alpha * rimAlpha),
                topLeft = Offset(curL, curT),
                size = Size(curW, curH),
                cornerRadius = CornerRadius(cornerR, cornerR),
                style = Stroke(width = 1.dp.toPx()),
            )
        }

        // 3. Detached Floating Island Content (zero relayout jank via graphicsLayer scale from notch pivot)
        val panelWdp = with(density) { panelW.toDp() }
        val panelHdp = with(density) { panelH.toDp() }
        val pivotY = ((anchorY - panelTop) / panelH).coerceIn(0.12f, 0.88f)
        val contentAlpha = ((pClamped - 0.28f) / 0.48f).coerceIn(0f, 1f)
        val contentScaleX = (0.22f + 0.78f * expandProgress).coerceAtLeast(0.15f)
        val contentScaleY = (0.34f + 0.66f * expandProgress).coerceAtLeast(0.20f)
        val slideOffsetX = (if (isLeft) -1f else 1f) * (1f - pClamped) * sideInsetPx

        Box(
            modifier = Modifier
                .offset { IntOffset(panelLeft.roundToInt(), panelTop.roundToInt()) }
                .width(panelWdp)
                .height(panelHdp)
                .graphicsLayer {
                    transformOrigin = TransformOrigin(if (isLeft) 0f else 1f, pivotY)
                    scaleX = contentScaleX
                    scaleY = contentScaleY
                    translationX = slideOffsetX
                    alpha = contentAlpha
                    clip = true
                    shape = RoundedCornerShape(28.dp)
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(11.dp),
            ) {
                // Header mirroring Image 2
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = convTitle.ifBlank { "当前会话调用明细" },
                            color = textMain,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "按步查看 (${telemetry?.stepCount ?: stepsDesc.size} 步 · ${telemetry?.model?.ifBlank { "--" } ?: "--"})",
                            color = textSub,
                            fontSize = 11.5.sp,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (isRunning) {
                                    if (isDark) Color(0x33F97316) else Color(0x1FEA580C)
                                } else {
                                    if (isDark) Color(0x2234D399) else Color(0x1C059669)
                                },
                            )
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = if (isRunning) "⚡ 生成中" else "● 已就绪",
                            color = if (isRunning) {
                                if (isDark) Color(0xFFFB923C) else Color(0xFFEA580C)
                            } else {
                                if (isDark) Color(0xFF34D399) else Color(0xFF059669)
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(cardBg)
                            .clickable(onClick = onRefresh),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "刷新步明细",
                            tint = textSub,
                            modifier = Modifier.size(16.dp),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(cardBg)
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "收起灵动岛",
                            tint = textSub,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                // 4-Metric Session Summary Strip
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = cardBg,
                    border = BorderStroke(0.6.dp, borderCol),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        StepSummaryMetric(
                            label = "上下文",
                            value = telemetry?.usedPct?.let { String.format("%.0f%%", it) } ?: "--",
                            color = if (isDark) Color(0xFF38BDF8) else Color(0xFF0284C7),
                            labelColor = textSub,
                        )
                        StepSummaryMetric(
                            label = "均速",
                            value = telemetry?.avgTps?.let { String.format("%.1f t/s", it) }
                                ?: telemetry?.tps?.let { String.format("%.1f t/s", it) }
                                ?: "--",
                            color = if (isDark) Color(0xFF34D399) else Color(0xFF059669),
                            labelColor = textSub,
                        )
                        StepSummaryMetric(
                            label = "缓存命中",
                            value = telemetry?.cacheHitPct?.let { String.format("%.1f%%", it) } ?: "--",
                            color = if (isDark) Color(0xFF34D399) else Color(0xFF059669),
                            labelColor = textSub,
                        )
                        StepSummaryMetric(
                            label = "累计费用",
                            value = telemetry?.let { String.format("$%.3f", it.costUsd) } ?: "--",
                            color = if (isDark) Color(0xFFFBBF24) else Color(0xFFD97706),
                            labelColor = textSub,
                        )
                    }
                }

                // Column Legend Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("步序 · 模型 / 上下文·思考·正文", color = textDim, fontSize = 11.sp)
                    Text("速度 · 首字 / 缓存 · 费用", color = textDim, fontSize = 11.sp)
                }

                // Per-step table rows (newest first, with timeline rail)
                if (stepsDesc.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "暂无当前会话的调用步骤记录",
                            color = textDim,
                            fontSize = 13.5.sp,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(
                            items = stepsDesc,
                            key = { "step_${it.index}_${it.createdAtMs}" },
                        ) { step ->
                            ChatStepDetailRow(
                                step = step,
                                isDark = isDark,
                                cardBg = cardBg,
                                borderCol = borderCol,
                                textMain = textMain,
                                textSub = textSub,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StepSummaryMetric(label: String, value: String, color: Color, labelColor: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            color = color,
            fontSize = 13.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = label,
            color = labelColor,
            fontSize = 10.5.sp,
        )
    }
}

@Composable
private fun ChatStepDetailRow(
    step: UsageRecentStep,
    isDark: Boolean,
    cardBg: Color,
    borderCol: Color,
    textMain: Color,
    textSub: Color,
) {
    val railColor = when {
        step.isCompaction -> if (isDark) Color(0xFFF59E0B) else Color(0xFFD97706)
        step.isSubagent -> if (isDark) Color(0xFFA78BFA) else Color(0xFF7C3AED)
        else -> if (isDark) Color(0xFF3B82F6) else Color(0xFF2563EB)
    }
    val speedColor = when {
        step.tps == null -> textSub
        step.tps < 15.0 -> if (isDark) Color(0xFFF87171) else Color(0xFFDC2626)
        step.tps < 50.0 -> if (isDark) Color(0xFF38BDF8) else Color(0xFF0284C7)
        else -> if (isDark) Color(0xFF34D399) else Color(0xFF059669)
    }
    val ttftColor = when {
        step.ttftSec == null -> textSub
        step.ttftSec >= 18.0 -> if (isDark) Color(0xFFFB923C) else Color(0xFFEA580C)
        else -> textMain
    }
    val cacheColor = when {
        step.cacheHitPct == null -> textSub
        step.cacheHitPct >= 80.0 -> if (isDark) Color(0xFF34D399) else Color(0xFF059669)
        step.cacheHitPct >= 50.0 -> if (isDark) Color(0xFFFBBF24) else Color(0xFFD97706)
        else -> if (isDark) Color(0xFFF87171) else Color(0xFFDC2626)
    }
    val costColor = when {
        step.costUsd == null -> textSub
        step.costUsd >= 0.15 -> if (isDark) Color(0xFFFB923C) else Color(0xFFEA580C)
        else -> textMain
    }

    val ctxTriple = "${formatStepTokens(step.contextTokens)} / ${formatStepTokens(step.thinkingTokens)} / ${formatStepTokens(step.responseTokens)}"

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = cardBg,
        border = BorderStroke(0.6.dp, borderCol),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            // Left vertical timeline indicator
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(railColor),
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                // Row 1: #Step + Model  |  Speed + TTFT
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "#${step.index}",
                            color = textMain,
                            fontSize = 12.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = step.model.ifBlank { "--" },
                            color = textSub,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (step.isCompaction) {
                            Text("压缩", color = Color(0xFFF59E0B), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                        } else if (step.isSubagent) {
                            Text("子代理", color = Color(0xFFA78BFA), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = step.tps?.let { String.format("%.1f tok/s", it) } ?: "--",
                            color = speedColor,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = step.ttftSec?.let { String.format("%.1fs", it) } ?: "--",
                            color = ttftColor,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }

                // Row 2: Context / Thinking / Response  |  Cache % + Cost
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = ctxTriple,
                        color = textSub,
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = step.cacheHitPct?.let { String.format("%.1f%%", it) } ?: "--",
                            color = cacheColor,
                            fontSize = 11.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = step.costUsd?.let { String.format("$%.3f", it) } ?: "--",
                            color = costColor,
                            fontSize = 11.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

private fun formatStepTokens(tokens: Long): String {
    if (tokens < 1_000L) return "$tokens"
    if (tokens < 1_000_000L) return String.format("%.1fk", tokens / 1_000.0)
    return String.format("%.2fM", tokens / 1_000_000.0)
}
