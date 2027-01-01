package com.example.agypocket.ui.components

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.agypocket.data.model.MediaAttachment
import com.example.agypocket.ui.state.AgyPocketViewModel
import com.example.agypocket.ui.theme.LocalWorkBuddyPalette
import com.example.agypocket.ui.theme.TabularNumStyle
import com.example.agypocket.ui.theme.WorkBuddyRadii
import kotlinx.coroutines.launch

@Composable
fun MessageAttachmentGrid(
    attachments: List<MediaAttachment>,
    baseUrl: String,
    imageLoader: ImageLoader,
    onImageClick: (List<MediaAttachment>, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (attachments.isEmpty() || baseUrl.isBlank()) return
    val p = LocalWorkBuddyPalette.current
    val tileShape = RoundedCornerShape(14.dp)

    if (attachments.size == 1) {
        val att = attachments.first()
        Surface(
            modifier = modifier
                .widthIn(min = 168.dp, max = 244.dp)
                .heightIn(min = 110.dp, max = 220.dp)
                .clip(tileShape)
                .clickable { onImageClick(attachments, 0) },
            shape = tileShape,
            color = p.surface,
            border = BorderStroke(1.dp, p.subtleBorder),
            shadowElevation = if (p.isDark) 0.dp else 2.dp,
        ) {
            Box {
                RemoteAttachmentImage(
                    url = att.fullUrl(baseUrl),
                    contentDescription = att.filename,
                    imageLoader = imageLoader,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(172.dp),
                )
                SourceBadgeOverlay(
                    text = att.sourceBadge,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(7.dp),
                )
            }
        }
    } else {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            attachments.chunked(2).forEachIndexed { rowIdx, rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowItems.forEachIndexed { colIdx, att ->
                        val flatIndex = rowIdx * 2 + colIdx
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(16f / 11f)
                                .clip(tileShape)
                                .clickable { onImageClick(attachments, flatIndex) },
                            shape = tileShape,
                            color = p.surface,
                            border = BorderStroke(1.dp, p.subtleBorder),
                            shadowElevation = if (p.isDark) 0.dp else 2.dp,
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                RemoteAttachmentImage(
                                    url = att.fullUrl(baseUrl),
                                    contentDescription = att.filename,
                                    imageLoader = imageLoader,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                SourceBadgeOverlay(
                                    text = att.sourceBadge,
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(6.dp),
                                )
                            }
                        }
                    }
                    if (rowItems.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun RemoteAttachmentImage(
    url: String,
    contentDescription: String,
    imageLoader: ImageLoader,
    modifier: Modifier = Modifier,
) {
    val p = LocalWorkBuddyPalette.current
    val context = LocalContext.current
    SubcomposeAsyncImage(
        model = ImageRequest.Builder(context)
            .data(url)
            .crossfade(true)
            .build(),
        imageLoader = imageLoader,
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = modifier,
        loading = {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = p.inkTertiary,
                )
            }
        },
        error = {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = Icons.Outlined.BrokenImage,
                    contentDescription = "图片加载失败",
                    tint = p.inkTertiary,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "图片加载失败",
                    color = p.inkTertiary,
                    fontSize = 11.sp,
                )
            }
        },
    )
}

@Composable
private fun SourceBadgeOverlay(
    text: String,
    modifier: Modifier = Modifier,
) {
    if (text.isBlank()) return
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xB3121418))
            .padding(horizontal = 6.5.dp, vertical = 2.5.dp),
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
fun PendingImagesStrip(
    uris: List<Uri>,
    uploadProgressText: String?,
    onRemove: (Uri) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (uris.isEmpty() && uploadProgressText.isNullOrBlank()) return
    val p = LocalWorkBuddyPalette.current
    val context = LocalContext.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (!uploadProgressText.isNullOrBlank()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(13.dp),
                    strokeWidth = 2.dp,
                    color = p.emerald,
                )
                Text(
                    text = uploadProgressText,
                    color = p.emerald,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (uris.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                contentPadding = PaddingValues(vertical = 2.dp),
            ) {
                items(uris, key = { it.toString() }) { uri ->
                    Box(modifier = Modifier.size(56.dp)) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(uri)
                                .crossfade(true)
                                .build(),
                            contentDescription = "待发送图片",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(11.dp))
                                .background(p.muted)
                                .border(1.dp, p.hairline, RoundedCornerShape(11.dp)),
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(3.dp)
                                .size(19.dp)
                                .clip(CircleShape)
                                .background(Color(0xBF121418))
                                .clickable { onRemove(uri) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "移除图片",
                                tint = Color.White,
                                modifier = Modifier.size(12.dp),
                            )
                        }
                    }
                }
                item(key = "pending_count_badge") {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(WorkBuddyRadii.Pill))
                            .background(p.muted)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "${uris.size}/${AgyPocketViewModel.MAX_PENDING_IMAGES}",
                            color = p.inkSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            style = TabularNumStyle,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ImageViewerDialog(
    images: List<MediaAttachment>,
    initialIndex: Int,
    baseUrl: String,
    imageLoader: ImageLoader,
    isSaving: Boolean,
    onSaveClick: (MediaAttachment) -> Unit,
    onDismiss: () -> Unit,
) {
    if (images.isEmpty()) return
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(
        initialPage = initialIndex.coerceIn(0, images.lastIndex),
        pageCount = { images.size },
    )
    val currentImage = images[pagerState.currentPage]
    val hasMultiple = images.size > 1

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFA0B0C0E)),
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                ZoomableRemoteImage(
                    url = images[page].fullUrl(baseUrl),
                    contentDescription = images[page].filename,
                    imageLoader = imageLoader,
                )
            }

            // Subtle prev/next controls for multi-image galleries
            if (hasMultiple && pagerState.currentPage > 0) {
                ViewerCircleIconButton(
                    icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "上一张",
                    size = 36.dp,
                    onClick = {
                        scope.launch {
                            pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0))
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 12.dp),
                )
            }
            if (hasMultiple && pagerState.currentPage < images.lastIndex) {
                ViewerCircleIconButton(
                    icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "下一张",
                    size = 36.dp,
                    onClick = {
                        scope.launch {
                            pagerState.animateScrollToPage((pagerState.currentPage + 1).coerceAtMost(images.lastIndex))
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 12.dp),
                )
            }

            // Top soft-gradient header with perfect circular × close button & centered counter
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color(0xC80B0C0E),
                            0.72f to Color(0x660B0C0E),
                            1.0f to Color.Transparent,
                        ),
                    )
                    .statusBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ViewerCircleIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "关闭预览",
                    size = 38.dp,
                    onClick = onDismiss,
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = if (hasMultiple) "${pagerState.currentPage + 1} / ${images.size}" else "图片预览",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        style = TabularNumStyle,
                    )
                    if (currentImage.sourceBadge.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = currentImage.sourceBadge,
                            color = Color(0xB8FFFFFF),
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

                Spacer(Modifier.width(38.dp))
            }

            // Bottom soft-gradient bar with filename & single-line solid ceramic "保存到相册" pill
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.26f to Color(0x780B0C0E),
                            1.0f to Color(0xD60B0C0E),
                        ),
                    )
                    .navigationBarsPadding()
                    .padding(start = 18.dp, end = 18.dp, top = 22.dp, bottom = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = currentImage.filename,
                        color = Color(0xE6FFFFFF),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "双指捏合或双击可缩放查看细节",
                        color = Color(0x88FFFFFF),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                val pillShape = RoundedCornerShape(WorkBuddyRadii.Pill)
                Row(
                    modifier = Modifier
                        .height(36.dp)
                        .graphicsLayer { alpha = if (isSaving) 0.78f else 1f }
                        .shadow(
                            elevation = 8.dp,
                            shape = pillShape,
                            ambientColor = Color(0x40000000),
                            spotColor = Color(0x50000000),
                        )
                        .clip(pillShape)
                        .background(Color.White)
                        .clickable(
                            enabled = !isSaving,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { onSaveClick(currentImage) }
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(13.dp),
                            strokeWidth = 2.dp,
                            color = Color(0xFF141518),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Download,
                            contentDescription = "保存到相册",
                            tint = Color(0xFF141518),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Text(
                        text = if (isSaving) "保存中…" else "保存到相册",
                        color = Color(0xFF141518),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun ViewerCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    size: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(0x26FFFFFF))
            .border(1.dp, Color(0x22FFFFFF), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun ZoomableRemoteImage(
    url: String,
    contentDescription: String,
    imageLoader: ImageLoader,
) {
    val context = LocalContext.current
    var scale by remember(url) { mutableFloatStateOf(1f) }
    var offset by remember(url) { mutableStateOf(Offset.Zero) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(url) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1.05f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.5f
                        }
                    },
                )
            }
            .pointerInput(url) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val zoomChange = event.calculateZoom()
                        val panChange = event.calculatePan()
                        val pointerCount = event.changes.count { it.pressed }

                        if (pointerCount >= 2 || scale > 1.02f) {
                            val nextScale = (scale * zoomChange).coerceIn(1f, 4.5f)
                            scale = nextScale
                            if (nextScale <= 1.01f) {
                                offset = Offset.Zero
                            } else {
                                val maxX = (size.width * (nextScale - 1f)) / 2f
                                val maxY = (size.height * (nextScale - 1f)) / 2f
                                offset = Offset(
                                    x = (offset.x + panChange.x).coerceIn(-maxX, maxX),
                                    y = (offset.y + panChange.y).coerceIn(-maxY, maxY),
                                )
                            }
                            event.changes.forEach { if (it.pressed) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(url)
                .crossfade(true)
                .build(),
            imageLoader = imageLoader,
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offset.x,
                    translationY = offset.y,
                ),
        )
    }
}
