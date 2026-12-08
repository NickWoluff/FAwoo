package com.nickwoluff.fawoo.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animate
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import com.nickwoluff.fawoo.R
import kotlin.math.abs
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.roundToInt

private const val MaxPreviewZoom = 10f

internal data class SubmissionPreviewImage(
    val url: String,
    val title: String,
    val painter: Painter,
    val initialSource: PreviewImageBounds,
    val currentSource: () -> PreviewImageBounds?,
)

internal data class PreviewImageBounds(val image: Rect, val clip: Rect)

internal fun fitImageBounds(image: Size, area: Rect): Rect {
    if (!image.isSpecifiedAndPositive()) return area
    val fit = minOf(area.width / image.width, area.height / image.height)
    val size = image * fit
    return Rect(area.center - Offset(size.width / 2, size.height / 2), size)
}

internal fun previewSourceBounds(intrinsicSize: Size, layout: Size, origin: Offset, clip: Rect): PreviewImageBounds {
    val fitted = fitImageBounds(intrinsicSize, Rect(Offset.Zero, layout)).size
    // 与 Coil 的 ContentPainterModifier 使用相同的整数像素对齐。
    val alignment = Alignment.Center.align(
        IntSize(fitted.width.roundToInt(), fitted.height.roundToInt()),
        IntSize(layout.width.roundToInt(), layout.height.roundToInt()),
        LayoutDirection.Ltr,
    )
    return PreviewImageBounds(Rect(origin + Offset(alignment.x.toFloat(), alignment.y.toFloat()), fitted), clip)
}

private fun Size.isSpecifiedAndPositive(): Boolean =
    this != Size.Unspecified && width > 0f && height > 0f && width.isFinite() && height.isFinite()

private data class ImageTransform(
    val zoom: Float = 1f,
    val pan: Offset = Offset.Zero,
    val pull: Offset = Offset.Zero,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SubmissionImageViewer(
    image: SubmissionPreviewImage,
    origin: Offset,
    onClosed: () -> Unit,
) {
    val motion = MaterialTheme.motionScheme
    val spatial = motion.defaultSpatialSpec<Float>()
    val effects = motion.defaultEffectsSpec<Float>()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val context = LocalContext.current
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    val scrim = MaterialTheme.colorScheme.scrim
    val paneLabel = stringResource(R.string.action_view_full_image)

    BoxWithConstraints(
        Modifier.fillMaxSize().clipToBounds().semantics { paneTitle = paneLabel },
    ) {
        val viewport = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        if (viewport.width <= 0f || viewport.height <= 0f) return@BoxWithConstraints
        val safeTop = with(density) { insets.calculateTopPadding().toPx() }
        val safeBottom = with(density) { insets.calculateBottomPadding().toPx() }
        val pictureArea = Rect(0f, safeTop, viewport.width, (viewport.height - safeBottom).coerceAtLeast(safeTop + 1f))
        val bounds = fitImageBounds(image.painter.intrinsicSize, pictureArea)
        val source = image.initialSource.image.translate(-origin)
        val threshold = with(density) {
            (minOf(viewport.width, viewport.height) * 0.25f).coerceIn(72.dp.toPx(), 144.dp.toPx())
        }
        var transform by remember(bounds) { mutableStateOf(ImageTransform()) }
        var travel by remember { mutableFloatStateOf(0f) }
        var veil by remember { mutableFloatStateOf(0f) }
        var closingFrom by remember { mutableStateOf<Rect?>(null) }
        var returnSource by remember { mutableStateOf(image.initialSource) }
        var gestureMotion by remember { mutableStateOf<Job?>(null) }
        var ready by remember { mutableStateOf(false) }

        fun currentBounds(): Rect {
            val state = transform
            val pullFraction = (state.pull.getDistance() / threshold).coerceIn(0f, 1f)
            val scale = state.zoom * (1f - 0.16f * pullFraction)
            val center = bounds.center + state.pan + state.pull * 0.62f
            val size = bounds.size * scale
            return Rect(center - Offset(size.width / 2, size.height / 2), size)
        }

        fun imageBounds(): Rect = closingFrom?.let {
            val liveSource = image.currentSource() ?: returnSource
            lerp(it, liveSource.image.translate(-origin), travel.coerceIn(0f, 1f))
        }
            ?: if (ready) currentBounds() else lerp(source, bounds, travel)

        fun close() {
            if (closingFrom != null) return
            gestureMotion?.cancel()
            val current = imageBounds()
            returnSource = image.currentSource() ?: image.initialSource
            travel = 0f
            closingFrom = current
        }

        LaunchedEffect(closingFrom) {
            coroutineScope {
                if (closingFrom == null) {
                    launch { animate(veil, 1f, animationSpec = effects) { value, _ -> veil = value } }
                    animate(0f, 1f, animationSpec = spatial) { value, _ -> travel = value }
                    ready = true
                } else {
                    // 第一帧继续绘制松手时的边界，直接由该位置返回原图。
                    launch { animate(veil, 0f, animationSpec = effects) { value, _ -> veil = value } }
                    animate(0f, 1f, animationSpec = spatial) { value, _ -> travel = value }
                }
            }
            if (closingFrom != null) {
                travel = 1f
                // 将图片完整绘制在原处后，再移交给详情页。
                withFrameNanos {}
                onClosed()
            }
        }

        fun limitPan(pan: Offset, zoom: Float): Offset {
            val maxX = ((bounds.width * zoom - viewport.width) / 2f).coerceAtLeast(0f)
            val maxY = ((bounds.height * zoom - pictureArea.height) / 2f).coerceAtLeast(0f)
            return Offset(pan.x.coerceIn(-maxX, maxX), pan.y.coerceIn(-maxY, maxY))
        }

        fun zoomAt(anchor: Offset, zoom: Float, pan: Offset = Offset.Zero): ImageTransform {
            val ratio = zoom / transform.zoom
            val candidate = (transform.pan - (anchor - bounds.center)) * ratio + (anchor - bounds.center) + pan
            return ImageTransform(zoom, limitPan(candidate, zoom))
        }

        fun settle(target: ImageTransform) {
            gestureMotion?.cancel()
            val start = transform
            gestureMotion = scope.launch {
                animate(0f, 1f, animationSpec = spatial) { progress, _ ->
                    transform = ImageTransform(
                        zoom = (start.zoom + (target.zoom - start.zoom) * progress).coerceIn(1f, MaxPreviewZoom),
                        pan = lerp(start.pan, target.pan, progress),
                        pull = lerp(start.pull, target.pull, progress),
                    )
                }
                transform = target
            }
        }

        fun drag(delta: Offset, horizontal: Boolean) {
            val state = transform
            val candidate = state.pan + delta + state.pull
            val pan = limitPan(candidate, state.zoom)
            val excess = candidate - pan
            val pull = if (horizontal) Offset(excess.x, 0f) else Offset(0f, excess.y)
            transform = state.copy(pan = pan, pull = pull)
        }

        BackHandler(onBack = ::close)
        val request = remember(context, image.url, viewport) {
            ImageRequest.Builder(context).data(image.url)
                .size((viewport.width * 2).toInt().coerceIn(1, 4096), (viewport.height * 2).toInt().coerceIn(1, 4096))
                .build()
        }
        val higherResolution = rememberAsyncImagePainter(request)
        val enhancedPainter = higherResolution.takeIf { ready && it.state is AsyncImagePainter.State.Success }
        val interactive = ready && closingFrom == null
        val backdropAlpha = {
            val dragFraction = (transform.pull.getDistance() / threshold).coerceIn(0f, 1f)
            (veil * (0.76f - 0.42f * dragFraction)).coerceIn(0f, 1f)
        }

        Box(
            Modifier.fillMaxSize()
                .graphicsLayer { alpha = backdropAlpha() }
                .background(scrim),
        )
        Canvas(Modifier.fillMaxSize().semantics {
            contentDescription = image.title
            dismiss { close(); true }
        }) {
            val drawn = imageBounds()
            val viewportClip = Rect(Offset.Zero, size)
            val clip = when {
                closingFrom != null -> lerp(
                    viewportClip,
                    (image.currentSource() ?: returnSource).clip.translate(-origin),
                    travel.coerceIn(0f, 1f),
                )
                !ready -> lerp(image.initialSource.clip.translate(-origin), viewportClip, travel.coerceIn(0f, 1f))
                else -> viewportClip
            }
            // 放大预览使用更高分辨率，回到原图时恢复为详情页的同一份绘制内容。
            val originalAlpha = if (closingFrom != null) ((travel - 0.7f) / 0.3f).coerceIn(0f, 1f) else 0f
            clipRect(clip.left, clip.top, clip.right, clip.bottom) {
                translate(drawn.left, drawn.top) {
                    if (enhancedPainter != null && originalAlpha < 1f) {
                        with(enhancedPainter) { draw(drawn.size) }
                    }
                    if (enhancedPainter == null || originalAlpha > 0f) {
                        with(image.painter) { draw(drawn.size, if (enhancedPainter == null) 1f else originalAlpha) }
                    }
                }
            }
        }
        Box(
            Modifier.fillMaxSize()
                .pointerInput(interactive, bounds, source) {
                    detectTapGestures(
                        onTap = { position -> if (interactive && !imageBounds().contains(position)) close() },
                        onDoubleTap = { position ->
                            if (interactive && imageBounds().contains(position)) {
                                settle(zoomAt(position, if (transform.zoom > 1.01f) 1f else 2.5f))
                            }
                        },
                    )
                }
                .pointerInput(interactive, bounds, source) {
                    if (!interactive) return@pointerInput
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var accumulatedPan = Offset.Zero
                        var accumulatedZoom = 1f
                        var dragging = false
                        var pinching = false
                        var horizontal = false
                        var canceled = false
                        do {
                            val event = awaitPointerEvent()
                            if (event.changes.none { it.pressed }) break
                            if (event.changes.any { it.isConsumed }) {
                                canceled = true
                                break
                            }
                            val pan = event.calculatePan()
                            val zoom = event.calculateZoom()
                            if (!dragging) {
                                accumulatedPan += pan
                                accumulatedZoom *= zoom
                                val zoomMotion = abs(1f - accumulatedZoom) * event.calculateCentroidSize()
                                if (accumulatedPan.getDistance() > viewConfiguration.touchSlop ||
                                    zoomMotion > viewConfiguration.touchSlop
                                ) {
                                    dragging = true
                                    horizontal = abs(accumulatedPan.x) > abs(accumulatedPan.y)
                                    gestureMotion?.cancel()
                                }
                            }
                            if (dragging) {
                                if (event.changes.count { it.pressed } > 1) pinching = true
                                if (pinching) {
                                    transform = zoomAt(
                                        event.calculateCentroid(),
                                        (transform.zoom * zoom).coerceIn(1f, MaxPreviewZoom),
                                        pan,
                                    )
                                } else {
                                    drag(pan, horizontal)
                                }
                                event.changes.forEach { change ->
                                    if (change.position != change.previousPosition) change.consume()
                                }
                            }
                        } while (true)
                        if (dragging && !pinching && !canceled && transform.pull.getDistance() >= threshold) {
                            close()
                        } else if (transform.pull != Offset.Zero) {
                            settle(transform.copy(pull = Offset.Zero))
                        }
                    }
                },
        )
    }
}
