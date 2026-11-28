package com.mycloset.ui.editor

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.RectF
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Rotate90DegreesCw
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.mycloset.R
import com.mycloset.container
import com.mycloset.ui.components.GlassIconButton
import com.mycloset.ui.components.pressable
import com.mycloset.ui.theme.ClosetTheme
import com.mycloset.ui.theme.ClosetType
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private const val RATIO = 3f / 4f // width / height of the crop frame

private enum class Grip { TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, FRAME, IMAGE }

/**
 * The photo (pan + zoom) under a 3:4 frame the user can move and resize by its corners.
 * All values are in canvas pixels.
 */
private class CropState(private val imageW: Float, private val imageH: Float) {
    var scale by mutableFloatStateOf(1f)
    var origin by mutableStateOf(Offset.Zero) // top-left of the drawn photo
    var frame by mutableStateOf(Rect.Zero)
    private var area = Rect.Zero // where the frame may go
    private var fitScale = 1f
    var minFrameWidth = 120f

    val imageRect: Rect get() = Rect(origin, Size(imageW * scale, imageH * scale))

    /** Photo fitted inside [area], frame as large as possible and centred on it. */
    fun reset(area: Rect) {
        this.area = area
        fitScale = min(area.width / imageW, area.height / imageH)
        scale = fitScale
        origin = Offset(area.center.x - imageW * scale / 2, area.center.y - imageH * scale / 2)
        val bounds = imageRect
        val w = min(bounds.width, bounds.height * RATIO)
        frame = Rect(Offset(bounds.center.x - w / 2, bounds.center.y - w / RATIO / 2), Size(w, w / RATIO))
    }

    /** The frame must stay on the photo and inside the visible area. */
    private fun allowed(): Rect = imageRect.intersect(area)

    fun hit(p: Offset, cornerRadius: Float): Grip {
        val corners = listOf(
            Grip.TOP_LEFT to frame.topLeft, Grip.TOP_RIGHT to frame.topRight,
            Grip.BOTTOM_LEFT to frame.bottomLeft, Grip.BOTTOM_RIGHT to frame.bottomRight,
        )
        corners.minByOrNull { (_, c) -> hypot(c.x - p.x, c.y - p.y) }
            ?.takeIf { (_, c) -> hypot(c.x - p.x, c.y - p.y) <= cornerRadius }
            ?.let { return it.first }
        return if (frame.contains(p)) Grip.FRAME else Grip.IMAGE
    }

    fun moveFrame(delta: Offset) {
        val a = allowed()
        val moved = frame.translate(delta)
        val dx = when {
            moved.left < a.left -> a.left - moved.left
            moved.right > a.right -> a.right - moved.right
            else -> 0f
        }
        val dy = when {
            moved.top < a.top -> a.top - moved.top
            moved.bottom > a.bottom -> a.bottom - moved.bottom
            else -> 0f
        }
        frame = moved.translate(dx, dy)
    }

    /** Resizes from [grip], keeping the opposite corner fixed and the 3:4 ratio. */
    fun resize(grip: Grip, finger: Offset) {
        val a = allowed()
        val anchor = when (grip) {
            Grip.TOP_LEFT -> frame.bottomRight
            Grip.TOP_RIGHT -> frame.bottomLeft
            Grip.BOTTOM_LEFT -> frame.topRight
            Grip.BOTTOM_RIGHT -> frame.topLeft
            else -> return
        }
        val left = grip == Grip.TOP_LEFT || grip == Grip.BOTTOM_LEFT
        val top = grip == Grip.TOP_LEFT || grip == Grip.TOP_RIGHT
        // Follow whichever direction the finger moved further.
        val wanted = max(abs(finger.x - anchor.x), abs(finger.y - anchor.y) * RATIO)
        val maxW = min(
            if (left) anchor.x - a.left else a.right - anchor.x,
            (if (top) anchor.y - a.top else a.bottom - anchor.y) * RATIO,
        )
        val w = wanted.coerceIn(min(minFrameWidth, maxW), maxW)
        val h = w / RATIO
        val l = if (left) anchor.x - w else anchor.x
        val t = if (top) anchor.y - h else anchor.y
        frame = Rect(l, t, l + w, t + h)
    }

    fun panImage(delta: Offset) {
        origin = clampOrigin(origin + delta, scale)
    }

    fun zoom(centroid: Offset, pan: Offset, factor: Float) {
        // Never smaller than what still covers the frame.
        val minScale = max(frame.width / imageW, frame.height / imageH)
        val newScale = (scale * factor).coerceIn(max(minScale, fitScale * 0.5f), fitScale * 8f)
        val f = newScale / scale
        val next = centroid - (centroid - origin) * f + pan
        scale = newScale
        origin = clampOrigin(next, newScale)
    }

    /** Keeps the frame fully on the photo. */
    private fun clampOrigin(o: Offset, s: Float): Offset {
        val w = imageW * s
        val h = imageH * s
        val x = o.x.coerceIn(frame.right - w, frame.left)
        val y = o.y.coerceIn(frame.bottom - h, frame.top)
        return Offset(x, y)
    }

    /** The frame as fractions of the (rotated) photo. */
    fun cropFractions(): RectF {
        val img = imageRect
        return RectF(
            ((frame.left - img.left) / img.width).coerceIn(0f, 1f),
            ((frame.top - img.top) / img.height).coerceIn(0f, 1f),
            ((frame.right - img.left) / img.width).coerceIn(0f, 1f),
            ((frame.bottom - img.top) / img.height).coerceIn(0f, 1f),
        )
    }
}

@Composable
fun CropOverlay(file: String, onCancel: () -> Unit, onDone: (quarterTurns: Int, crop: RectF) -> Unit) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    var source by remember(file) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(file) { source = runCatching { context.container.photos.loadPreview(file) }.getOrNull() }
    var turns by rememberSaveable(file) { mutableIntStateOf(0) }
    val image: ImageBitmap? = remember(source, turns) { source?.let { rotate(it, turns).asImageBitmap() } }
    val crop = remember(image) { image?.let { CropState(it.width.toFloat(), it.height.toFloat()) } }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var activeGrip by remember { mutableStateOf<Grip?>(null) }
    val accent = ClosetTheme.colors.fab
    val onAccent = ClosetTheme.colors.onFab
    val margin = with(density) { 22.dp.toPx() }

    fun area() = Rect(margin, margin, canvasSize.width - margin, canvasSize.height - margin)

    LaunchedEffect(crop, canvasSize) {
        if (crop != null && canvasSize != IntSize.Zero) {
            crop.minFrameWidth = with(density) { 96.dp.toPx() }
            crop.reset(area())
        }
    }

    BackHandler(onBack = onCancel)

    Box(Modifier.fillMaxSize().background(Color(0xFF0C0C0C))) {
        if (image == null || crop == null) {
            CircularProgressIndicator(color = Color.White, modifier = Modifier.align(Alignment.Center))
        } else {
            val cornerPx = with(density) { 6.dp.toPx() }
            val grabRadius = with(density) { 40.dp.toPx() }
            Canvas(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(top = 72.dp, bottom = 132.dp)
                    .onSizeChanged { canvasSize = it }
                    .pointerInput(crop) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val grip = crop.hit(down.position, grabRadius)
                            activeGrip = grip
                            if (grip != Grip.IMAGE && grip != Grip.FRAME) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            var pinching = false
                            do {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.count { it.pressed }
                                if (pressed >= 2) {
                                    pinching = true
                                    activeGrip = Grip.IMAGE
                                    crop.zoom(event.calculateCentroid(), event.calculatePan(), event.calculateZoom())
                                } else if (!pinching) {
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.first()
                                    when (grip) {
                                        Grip.FRAME -> crop.moveFrame(change.positionChange())
                                        Grip.IMAGE -> crop.panImage(change.positionChange())
                                        else -> crop.resize(grip, change.position)
                                    }
                                }
                                event.changes.forEach { if (it.positionChange() != Offset.Zero) it.consume() }
                            } while (event.changes.any { it.pressed })
                            activeGrip = null
                        }
                    },
            ) {
                val img = crop.imageRect
                val frame = crop.frame
                drawImage(
                    image,
                    dstOffset = IntOffset(img.left.roundToInt(), img.top.roundToInt()),
                    dstSize = IntSize(img.width.roundToInt(), img.height.roundToInt()),
                    filterQuality = FilterQuality.High,
                )
                val outside = Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRect(Rect(Offset(-200f, -400f), Size(size.width + 400f, size.height + 800f)))
                    addRoundRect(RoundRect(frame, CornerRadius(cornerPx)))
                }
                drawPath(outside, Color.Black.copy(alpha = if (activeGrip != null) 0.5f else 0.64f))
                val thin = 1.dp.toPx()
                val gridAlpha = if (activeGrip != null) 0.45f else 0.2f
                for (i in 1..2) {
                    val x = frame.left + frame.width * i / 3
                    val y = frame.top + frame.height * i / 3
                    drawLine(Color.White.copy(alpha = gridAlpha), Offset(x, frame.top), Offset(x, frame.bottom), thin)
                    drawLine(Color.White.copy(alpha = gridAlpha), Offset(frame.left, y), Offset(frame.right, y), thin)
                }
                drawRoundRect(
                    Color.White.copy(alpha = 0.9f), frame.topLeft, frame.size,
                    CornerRadius(cornerPx), style = Stroke(1.5.dp.toPx()),
                )
                val len = 24.dp.toPx()
                val stroke = 4.dp.toPx()
                val inset = stroke / 2
                listOf(
                    Triple(Grip.TOP_LEFT, frame.topLeft + Offset(-inset, -inset), Offset(1f, 1f)),
                    Triple(Grip.TOP_RIGHT, frame.topRight + Offset(inset, -inset), Offset(-1f, 1f)),
                    Triple(Grip.BOTTOM_LEFT, frame.bottomLeft + Offset(-inset, inset), Offset(1f, -1f)),
                    Triple(Grip.BOTTOM_RIGHT, frame.bottomRight + Offset(inset, inset), Offset(-1f, -1f)),
                ).forEach { (grip, p, dir) ->
                    val color = if (activeGrip == grip) accent else Color.White
                    drawLine(color, p, p + Offset(len * dir.x, 0f), stroke, StrokeCap.Round)
                    drawLine(color, p, p + Offset(0f, len * dir.y), stroke, StrokeCap.Round)
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassIconButton(Icons.Rounded.Close, stringResource(R.string.action_cancel), onCancel)
            Text(
                stringResource(R.string.crop_title),
                style = ClosetType.section,
                color = Color.White,
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
            )
            Row(
                Modifier
                    .height(42.dp)
                    .clip(RoundedCornerShape(50))
                    .background(accent)
                    .pressable { if (crop != null) onDone(turns, crop.cropFractions()) }
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Check, null, tint = onAccent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.action_done), style = ClosetType.bodyStrong, color = onAccent)
            }
        }

        Column(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.crop_hint), style = ClosetType.caption, color = Color.White.copy(alpha = 0.6f))
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                CropTool(Icons.Rounded.Rotate90DegreesCw, stringResource(R.string.crop_rotate)) { turns = (turns + 1) % 4 }
                CropTool(Icons.Rounded.RestartAlt, stringResource(R.string.crop_reset)) {
                    if (crop != null && canvasSize != IntSize.Zero) crop.reset(area())
                }
            }
        }
    }
}

@Composable
private fun CropTool(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier
            .height(46.dp)
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.10f))
            .pressable(onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, style = ClosetType.bodyStrong, color = Color.White)
    }
}

private fun rotate(bitmap: Bitmap, quarterTurns: Int): Bitmap {
    if (quarterTurns % 4 == 0) return bitmap
    val matrix = Matrix().apply { postRotate(90f * quarterTurns) }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
}
