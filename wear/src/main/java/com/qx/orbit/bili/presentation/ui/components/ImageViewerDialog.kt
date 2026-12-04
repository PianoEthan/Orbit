package com.qx.orbit.bili.presentation.ui.components

import android.Manifest
import android.content.ContentValues
import android.content.pm.PackageManager
import android.graphics.drawable.Animatable
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.wear.compose.foundation.pager.HorizontalPager
import androidx.wear.compose.foundation.pager.PagerState
import androidx.wear.compose.foundation.pager.rememberPagerState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.Dialog
import androidx.wear.compose.material3.HorizontalPageIndicator
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButton
import androidx.wear.compose.material3.IconButtonDefaults
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.touchTargetAwareSize
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import coil.size.Size
import com.qx.orbit.bili.data.remote.HttpClient
import com.qx.orbit.bili.presentation.theme.LocalScreenRound
import com.qx.orbit.bili.util.ImageSavePlan
import com.qx.orbit.bili.util.imageSaveFinalizesPending
import com.qx.orbit.bili.util.imageSavePlan
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import okhttp3.Request
import kotlin.math.exp
import kotlin.math.hypot

private const val ROTARY_IMAGE_ZOOM_SENSITIVITY = 0.005f
private const val DOUBLE_TAP_ANIMATION_DURATION_MS = 260
private const val DOUBLE_TAP_IMAGE_SCALE = 2.5f
private const val MIN_IMAGE_SCALE = 0.8f
private const val MAX_IMAGE_SCALE = 5.0f
private const val STANDARD_IMAGE_DECODE_PX = 1024
private const val ORIGINAL_IMAGE_DECODE_PX = 2048

internal data class FittedImageSize(
    val width: Float,
    val height: Float
)

internal fun calculateFittedImageSize(viewportSize: IntSize, imageSize: IntSize): FittedImageSize {
    if (viewportSize.width <= 0 || viewportSize.height <= 0 || imageSize.width <= 0 || imageSize.height <= 0) {
        return FittedImageSize(viewportSize.width.toFloat(), viewportSize.height.toFloat())
    }
    val widthScale = viewportSize.width.toFloat() / imageSize.width.toFloat()
    val heightScale = viewportSize.height.toFloat() / imageSize.height.toFloat()
    val fitScale = minOf(widthScale, heightScale)
    return FittedImageSize(
        width = imageSize.width * fitScale,
        height = imageSize.height * fitScale
    )
}

internal fun calculateInitialRoundScale(
    isRoundScreen: Boolean,
    viewportSize: IntSize,
    fittedSize: FittedImageSize
): Float {
    if (!isRoundScreen || viewportSize.width <= 0 || viewportSize.height <= 0) return 1f
    val diagonal = hypot(fittedSize.width, fittedSize.height)
    if (diagonal <= 0f) return 1f
    val diameter = minOf(viewportSize.width, viewportSize.height).toFloat()
    return (diameter / diagonal).coerceAtMost(1f)
}

internal fun clampTranslation(
    translation: Offset,
    scale: Float,
    viewportWidth: Float,
    viewportHeight: Float
): Offset {
    if (scale <= 1f || viewportWidth <= 0f || viewportHeight <= 0f) return Offset.Zero
    val maxOffsetX = (scale - 1f) * viewportWidth / 2f
    val maxOffsetY = (scale - 1f) * viewportHeight / 2f
    return Offset(
        x = translation.x.coerceIn(-maxOffsetX, maxOffsetX),
        y = translation.y.coerceIn(-maxOffsetY, maxOffsetY)
    )
}

/**
 * Translation that keeps the content under [centroid] in place while the scale changes.
 *
 * The image layer is scaled around the viewport center, so the point under the fingers
 * drifts by `(centroid - center) * (1 - newScale / oldScale)`; shifting the translation
 * by the opposite amount keeps that point anchored.
 */
internal fun anchorTranslation(
    translation: Offset,
    oldScale: Float,
    newScale: Float,
    centroid: Offset,
    viewportSize: IntSize
): Offset {
    if (oldScale <= 0f || viewportSize.width <= 0 || viewportSize.height <= 0) return translation
    val center = Offset(viewportSize.width / 2f, viewportSize.height / 2f)
    val focal = centroid - center
    val ratio = newScale / oldScale
    return focal - (focal - translation) * ratio
}

@Composable
fun ImageViewerDialog(
    imageUrls: List<String>,
    initialIndex: Int = 0,
    onDismiss: () -> Unit
) {
    if (imageUrls.isEmpty()) return

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var showMenuForIndex by remember { mutableStateOf<Int?>(null) }
    var useOriginalQuality by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }

    Dialog(
        visible = true,
        onDismissRequest = onDismiss
    ) {
        val pagerState = rememberPagerState(
            initialPage = initialIndex.coerceIn(0, imageUrls.lastIndex),
            pageCount = { imageUrls.size }
        )

        var currentScale by remember(pagerState.currentPage) { mutableFloatStateOf(1f) }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                userScrollEnabled = currentScale <= 1.05f
            ) { page ->
                val baseDialogUrl = imageUrls[page]
                val originalUrl = if (baseDialogUrl.contains("@")) {
                    baseDialogUrl.substringBeforeLast("@")
                } else {
                    baseDialogUrl
                }

                val dialogUrl = if (useOriginalQuality) {
                    originalUrl
                } else {
                    if (!baseDialogUrl.contains("@")) "$baseDialogUrl@1024w.webp" else baseDialogUrl
                }

                ZoomableImagePage(
                    url = dialogUrl,
                    isOriginal = useOriginalQuality,
                    isCurrentPage = pagerState.currentPage == page,
                    onScaleChanged = { scale ->
                        if (pagerState.currentPage == page) {
                            currentScale = scale
                        }
                    },
                    onTap = {
                        controlsVisible = !controlsVisible
                    },
                    onLongPress = {
                        showMenuForIndex = page
                    }
                )
            }

            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                ImageViewerControls(
                    pagerState = pagerState,
                    onClose = onDismiss,
                    onMore = { showMenuForIndex = pagerState.currentPage }
                )
            }
        }
    }

    val activeIndex = showMenuForIndex
    if (activeIndex != null) {
        val currentUrl = imageUrls.getOrNull(activeIndex) ?: ""
        val menuItems = listOf(
            WysActionMenuItem(
                label = if (useOriginalQuality) "已开启原图 (切换标清)" else "查看高清原图",
                icon = if (useOriginalQuality) Icons.Default.HighQuality else Icons.Default.Image,
                onClick = {
                    useOriginalQuality = !useOriginalQuality
                    showMenuForIndex = null
                    RoundToast.show(context, if (useOriginalQuality) "已切换为原图模式" else "已切换为标清模式")
                }
            ),
            WysActionMenuItem(
                label = "保存图片到相册",
                icon = Icons.Default.Save,
                onClick = {
                    showMenuForIndex = null
                    val saveUrl = if (currentUrl.contains("@")) currentUrl.substringBeforeLast("@") else currentUrl
                    if (saveUrl.isBlank()) return@WysActionMenuItem

                    coroutineScope.launch {
                        val ext = when {
                            saveUrl.endsWith(".png", true) -> "png"
                            saveUrl.endsWith(".webp", true) -> "webp"
                            else -> "jpg"
                        }
                        val plan = imageSavePlan(
                            displayName = "Orbit_${System.currentTimeMillis()}.$ext",
                            mimeType = "image/$ext",
                            sdkInt = Build.VERSION.SDK_INT,
                            picturesDirectory = Environment.DIRECTORY_PICTURES,
                        )
                        if (plan.needsLegacyPermission &&
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.WRITE_EXTERNAL_STORAGE
                            ) != PackageManager.PERMISSION_GRANTED
                        ) {
                            RoundToast.show(context, "请先在设置中授予存储权限")
                            return@launch
                        }

                        var insertedUri: Uri? = null
                        var tempFile: File? = null
                        var saved = false
                        try {
                            withContext(Dispatchers.IO) {
                                // Download first: a failed or cancelled transfer must not leave an
                                // empty row in the gallery.
                                val temp = File.createTempFile("orbit-image-", ".$ext", context.cacheDir)
                                tempFile = temp
                                val request = Request.Builder()
                                    .url(saveUrl)
                                    .header("Referer", "https://www.bilibili.com/")
                                    .build()
                                HttpClient.client.newCall(request).execute().use { response ->
                                    if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                                    temp.outputStream().use { output ->
                                        response.body.byteStream().copyTo(output)
                                    }
                                }

                                val uri = context.contentResolver.insert(
                                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                                    plan.toContentValues()
                                ) ?: throw IOException("无法创建文件")
                                insertedUri = uri
                                context.contentResolver.openOutputStream(uri)?.use { output ->
                                    temp.inputStream().use { it.copyTo(output) }
                                } ?: throw IOException("无法写入文件")
                                if (imageSaveFinalizesPending(Build.VERSION.SDK_INT)) {
                                    context.contentResolver.update(uri, imageSaveFinalizeValues(), null, null)
                                }
                            }
                            saved = true
                            RoundToast.show(context, "已保存到相册")
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            RoundToast.show(context, "保存失败: ${e.message ?: "未知错误"}")
                        } finally {
                            tempFile?.delete()
                            if (!saved) {
                                insertedUri?.let { runCatching { context.contentResolver.delete(it, null, null) } }
                            }
                        }
                    }
                }
            )
        )

        WysActionMenu(
            show = true,
            title = "图片操作",
            items = menuItems,
            onDismissRequest = { showMenuForIndex = null }
        )
    }
}

@Composable
private fun ImageViewerControls(pagerState: PagerState, onClose: () -> Unit, onMore: () -> Unit) {
    val isRound = LocalScreenRound.current
    val hasPages = pagerState.pageCount > 1
    val buttonModifier = if (isRound) Modifier.touchTargetAwareSize(36.dp) else Modifier.size(34.dp)
    val iconSize = if (isRound) 24.dp else 18.dp
    val colors = IconButtonDefaults.iconButtonColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.8f),
        contentColor = MaterialTheme.colorScheme.onSurface
    )

    Box(
        modifier = Modifier.fillMaxSize().padding(
            horizontal = if (isRound) 0.dp else 14.dp,
            vertical = if (isRound) 4.dp else 6.dp
        )
    ) {
        Column(
            modifier = Modifier.align(if (isRound) Alignment.TopCenter else Alignment.TopStart),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            IconButton(onClick = onClose, modifier = buttonModifier, colors = colors) {
                Icon(Icons.Default.Close, contentDescription = "关闭", modifier = Modifier.size(iconSize))
            }
            if (isRound && hasPages) ImagePageNumber(pagerState)
        }

        Column(
            modifier = Modifier.align(if (isRound) Alignment.BottomCenter else Alignment.TopEnd),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (isRound && hasPages) HorizontalPageIndicator(pagerState)
            IconButton(onClick = onMore, modifier = buttonModifier, colors = colors) {
                Icon(Icons.Default.MoreVert, contentDescription = "更多操作", modifier = Modifier.size(iconSize))
            }
        }

        if (!isRound && hasPages) {
            Box(
                modifier = Modifier.align(Alignment.TopCenter).height(34.dp),
                contentAlignment = Alignment.Center
            ) {
                ImagePageNumber(pagerState)
            }
            HorizontalPageIndicator(pagerState, modifier = Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
private fun ImagePageNumber(pagerState: PagerState) {
    Text(
        text = "${pagerState.currentPage + 1}/${pagerState.pageCount}",
        modifier = Modifier
            .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.8f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 3.dp),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1
    )
}

@Composable
private fun ZoomableImagePage(
    url: String,
    isOriginal: Boolean,
    isCurrentPage: Boolean,
    onScaleChanged: (Float) -> Unit,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val isRound = LocalScreenRound.current

    var retryTrigger by remember { mutableStateOf(0) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var imageSize by remember { mutableStateOf(IntSize.Zero) }

    var scale by remember(url) { mutableFloatStateOf(1f) }
    var translation by remember(url) { mutableStateOf(Offset.Zero) }
    var gestureCentroid by remember { mutableStateOf<Offset?>(null) }

    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(isCurrentPage) {
        if (isCurrentPage) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    LaunchedEffect(scale) {
        onScaleChanged(scale)
    }

    val updateTransform: (Float, Offset, Offset?) -> Unit = { zoomChange, panChange, centroid ->
        val previousScale = scale
        val nextScale = (previousScale * zoomChange).coerceIn(MIN_IMAGE_SCALE, MAX_IMAGE_SCALE)
        val anchored = if (nextScale != previousScale) {
            anchorTranslation(
                translation = translation,
                oldScale = previousScale,
                newScale = nextScale,
                centroid = centroid ?: Offset(viewportSize.width / 2f, viewportSize.height / 2f),
                viewportSize = viewportSize,
            )
        } else {
            translation
        }
        scale = nextScale
        translation = if (nextScale > 1f) {
            clampTranslation(
                translation = anchored + panChange,
                scale = nextScale,
                viewportWidth = viewportSize.width.toFloat(),
                viewportHeight = viewportSize.height.toFloat()
            )
        } else {
            Offset.Zero
        }
    }

    val transformableState = rememberTransformableState { _, zoomChange, panChange, _ ->
        updateTransform(zoomChange, panChange, gestureCentroid)
    }

    val painter = rememberAsyncImagePainter(
        model = ImageRequest.Builder(context)
            .data(url)
            // Coil defaults to the layout constraints, which downsamples both the 1024w preview
            // and the original URL to the watch viewport. Request a size that still carries
            // detail at the maximum zoom instead.
            .size(
                if (isOriginal) {
                    Size(ORIGINAL_IMAGE_DECODE_PX, ORIGINAL_IMAGE_DECODE_PX)
                } else {
                    Size(STANDARD_IMAGE_DECODE_PX, STANDARD_IMAGE_DECODE_PX)
                }
            )
            .crossfade(true)
            .setParameter("retry", retryTrigger)
            .build()
    )

    val painterState = painter.state

    // Handle GIF / WebP animated drawables
    DisposableEffect(painterState) {
        val animatable = (painterState as? AsyncImagePainter.State.Success)?.result?.drawable as? Animatable
        animatable?.start()
        onDispose {
            animatable?.stop()
        }
    }

    // Capture intrinsic image dimensions
    LaunchedEffect(painterState) {
        if (painterState is AsyncImagePainter.State.Success) {
            val drawable = painterState.result.drawable
            val w = drawable.intrinsicWidth
            val h = drawable.intrinsicHeight
            if (w > 0 && h > 0) {
                imageSize = IntSize(w, h)
            }
        }
    }

    val fittedSize = remember(viewportSize, imageSize) {
        calculateFittedImageSize(viewportSize, imageSize)
    }
    val initialRoundScale = remember(isRound, viewportSize, fittedSize) {
        calculateInitialRoundScale(isRound, viewportSize, fittedSize)
    }
    val effectiveScale = initialRoundScale * scale

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .onSizeChanged { viewportSize = it }
            .focusRequester(focusRequester)
            .focusable()
            .onRotaryScrollEvent { event ->
                val zoomChange = exp(event.verticalScrollPixels * ROTARY_IMAGE_ZOOM_SENSITIVITY)
                updateTransform(zoomChange, Offset.Zero, null)
                true
            }
            .pointerInput(Unit) {
                // Track the finger centroid in the initial pass: the transformable below reports
                // only zoom/pan deltas, and it must keep the event so the pager still receives
                // single-finger swipes.
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        gestureCentroid = if (event.changes.count { it.pressed } >= 2) {
                            event.calculateCentroid(useCurrent = true)
                        } else {
                            null
                        }
                    }
                }
            }
            .transformable(
                state = transformableState,
                canPan = { scale > 1.05f }
            )
            .pointerInput(url, viewportSize, imageSize, scale, translation) {
                detectTapGestures(
                    onTap = { position ->
                        val halfWidth = fittedSize.width * effectiveScale / 2f
                        val halfHeight = fittedSize.height * effectiveScale / 2f
                        val centerX = viewportSize.width / 2f + translation.x
                        val centerY = viewportSize.height / 2f + translation.y
                        val insideImage = position.x in (centerX - halfWidth)..(centerX + halfWidth) &&
                            position.y in (centerY - halfHeight)..(centerY + halfHeight)
                        onTap()
                    },
                    onDoubleTap = { position ->
                        val startScale = scale
                        val startTranslation = translation
                        val targetScale = if (startScale > 1.2f) 1f else DOUBLE_TAP_IMAGE_SCALE
                        coroutineScope.launch {
                            animate(0f, 1f, animationSpec = tween(DOUBLE_TAP_ANIMATION_DURATION_MS)) { fraction, _ ->
                                val animatedScale = startScale + (targetScale - startScale) * fraction
                                scale = animatedScale
                                translation = if (animatedScale > 1f) {
                                    clampTranslation(
                                        translation = anchorTranslation(
                                            translation = startTranslation,
                                            oldScale = startScale,
                                            newScale = animatedScale,
                                            centroid = position,
                                            viewportSize = viewportSize,
                                        ),
                                        scale = animatedScale,
                                        viewportWidth = viewportSize.width.toFloat(),
                                        viewportHeight = viewportSize.height.toFloat()
                                    )
                                } else {
                                    Offset.Zero
                                }
                            }
                            scale = targetScale
                            translation = if (targetScale > 1f) {
                                clampTranslation(
                                    translation = anchorTranslation(
                                        translation = startTranslation,
                                        oldScale = startScale,
                                        newScale = targetScale,
                                        centroid = position,
                                        viewportSize = viewportSize,
                                    ),
                                    scale = targetScale,
                                    viewportWidth = viewportSize.width.toFloat(),
                                    viewportHeight = viewportSize.height.toFloat()
                                )
                            } else {
                                Offset.Zero
                            }
                        }
                    },
                    onLongPress = {
                        onLongPress()
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        // Coil gets the request size on draw, including while the loading indicator is visible.
        Image(
            painter = painter,
            contentDescription = if (painterState is AsyncImagePainter.State.Success) "图片" else null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = effectiveScale
                    scaleY = effectiveScale
                    translationX = translation.x
                    translationY = translation.y
                    transformOrigin = TransformOrigin.Center
                }
        )
        when (painterState) {
            is AsyncImagePainter.State.Loading -> {
                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    strokeWidth = 3.dp
                )
            }
            is AsyncImagePainter.State.Error -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = "图片加载失败",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = { retryTrigger++ },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                        )
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "重试",
                                modifier = Modifier.size(16.dp)
                            )
                            Text(text = " 重试")
                        }
                    }
                }
            }
            else -> Unit
        }
    }
}

private fun ImageSavePlan.toContentValues(): ContentValues = ContentValues().apply {
    put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
    put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
    relativePath?.let { put(MediaStore.MediaColumns.RELATIVE_PATH, it) }
    if (pending) put(MediaStore.MediaColumns.IS_PENDING, 1)
}

private fun imageSaveFinalizeValues(): ContentValues = ContentValues().apply {
    put(MediaStore.MediaColumns.IS_PENDING, 0)
}
