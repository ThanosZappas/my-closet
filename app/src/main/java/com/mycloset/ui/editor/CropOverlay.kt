package com.mycloset.ui.editor

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.RectF
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Pan/zoom state of the photo behind a fixed 3:4 frame. */
private class CropState {
    var zoom by mutableFloatStateOf(1f)
    var offset by mutableStateOf(Offset.Zero)
    // Layout facts, refreshed on every composition of the canvas.
    var frame = Rect.Zero
    var baseScale = 1f
    var imageSize = Size.Zero

    fun displayed(): Size = Size(imageSize.width * baseScale * zoom, imageSize.height * baseScale * zoom)

    fun clamp(o: Offset, z: Float): Offset {
        val w = imageSize.width * baseScale * z
        val h = imageSize.height * baseScale * z
        val mx = max(0f, (w - frame.width) / 2)
        val my = max(0f, (h - frame.height) / 2)
        return Offset(o.x.coerceIn(-mx, mx), o.y.coerceIn(-my, my))
    }

    fun transform(centroid: Offset, pan: Offset, gestureZoom: Float) {
        val newZoom = (zoom * gestureZoom).coerceIn(1f, 6f)
        val factor = newZoom / zoom
        val fromCenter = centroid - frame.center
        // Keep the point under the fingers in place while zooming.
        val next = fromCenter - (fromCenter - offset) * factor + pan
        offset = clamp(next, newZoom)
        zoom = newZoom
    }

    fun reset() {
        zoom = 1f
        offset = Offset.Zero
    }

    /** The frame as fractions of the (rotated) image. */
    fun cropFractions(): RectF {
        val d = displayed()
        val left = frame.center.x + offset.x - d.width / 2
        val top = frame.center.y + offset.y - d.height / 2
        return RectF(
            ((frame.left - left) / d.width).coerceIn(0f, 1f),
            ((frame.top - top) / d.height).coerceIn(0f, 1f),
            ((frame.right - left) / d.width).coerceIn(0f, 1f),
            ((frame.bottom - top) / d.height).coerceIn(0f, 1f),
        )
    }
}

@Composable
fun CropOverlay(file: String, onCancel: () -> Unit, onDone: (quarterTurns: Int, crop: RectF) -> Unit) {
    val context = LocalContext.current
    val density = LocalDensity.current
    var source by remember(file) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(file) { source = runCatching { context.container.photos.loadPreview(file) }.getOrNull() }
    var turns by rememberSaveable(file) { mutableIntStateOf(0) }
    val image: ImageBitmap? = remember(source, turns) { source?.let { rotate(it, turns).asImageBitmap() } }
    val crop = remember(image) { CropState() }
    val accent = ClosetTheme.colors.fab
    val onAccent = ClosetTheme.colors.onFab

    BackHandler(onBack = onCancel)

    Box(Modifier.fillMaxSize().background(Color(0xFF0C0C0C))) {
        if (image == null) {
            CircularProgressIndicator(color = Color.White, modifier = Modifier.align(Alignment.Center))
        } else {
            BoxWithConstraints(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(top = 72.dp, bottom = 132.dp),
            ) {
                val w = constraints.maxWidth.toFloat()
                val h = constraints.maxHeight.toFloat()
                val margin = with(density) { 22.dp.toPx() }
                val fw = min(w - 2 * margin, (h - 2 * margin) * 3f / 4f)
                val fh = fw * 4f / 3f
                crop.frame = Rect(Offset((w - fw) / 2, (h - fh) / 2), Size(fw, fh))
                crop.imageSize = Size(image.width.toFloat(), image.height.toFloat())
                crop.baseScale = max(fw / image.width, fh / image.height)
                val cornerPx = with(density) { 6.dp.toPx() }

                Canvas(
                    Modifier
                        .fillMaxSize()
                        .pointerInput(crop) {
                            detectTransformGestures { centroid, pan, zoom, _ -> crop.transform(centroid, pan, zoom) }
                        },
                ) {
                    val frame = crop.frame
                    val d = crop.displayed()
                    val left = frame.center.x + crop.offset.x - d.width / 2
                    val top = frame.center.y + crop.offset.y - d.height / 2
                    drawImage(
                        image,
                        dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                        dstSize = IntSize(d.width.roundToInt(), d.height.roundToInt()),
                        filterQuality = FilterQuality.High,
                    )
                    val outside = Path().apply {
                        fillType = PathFillType.EvenOdd
                        addRect(Rect(Offset.Zero, size))
                        addRoundRect(RoundRect(frame, CornerRadius(cornerPx)))
                    }
                    drawPath(outside, Color.Black.copy(alpha = 0.64f))
                    val thin = 1.dp.toPx()
                    for (i in 1..2) {
                        val x = frame.left + frame.width * i / 3
                        val y = frame.top + frame.height * i / 3
                        drawLine(Color.White.copy(alpha = 0.22f), Offset(x, frame.top), Offset(x, frame.bottom), thin)
                        drawLine(Color.White.copy(alpha = 0.22f), Offset(frame.left, y), Offset(frame.right, y), thin)
                    }
                    drawRoundRect(
                        Color.White.copy(alpha = 0.85f), frame.topLeft, frame.size,
                        CornerRadius(cornerPx), style = Stroke(1.5.dp.toPx()),
                    )
                    val len = 22.dp.toPx()
                    val stroke = 3.5.dp.toPx()
                    val inset = stroke / 2
                    listOf(
                        frame.topLeft + Offset(-inset, -inset) to Offset(1f, 1f),
                        frame.topRight + Offset(inset, -inset) to Offset(-1f, 1f),
                        frame.bottomLeft + Offset(-inset, inset) to Offset(1f, -1f),
                        frame.bottomRight + Offset(inset, inset) to Offset(-1f, -1f),
                    ).forEach { (p, dir) ->
                        drawLine(Color.White, p, p + Offset(len * dir.x, 0f), stroke, StrokeCap.Round)
                        drawLine(Color.White, p, p + Offset(0f, len * dir.y), stroke, StrokeCap.Round)
                    }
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
                    .pressable { if (image != null) onDone(turns, crop.cropFractions()) }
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
                CropTool(Icons.Rounded.RestartAlt, stringResource(R.string.crop_reset)) { crop.reset() }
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
