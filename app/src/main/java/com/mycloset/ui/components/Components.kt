package com.mycloset.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.mycloset.container
import com.mycloset.ui.common.eyebrowCase
import com.mycloset.ui.theme.ClosetTheme
import com.mycloset.ui.theme.ClosetType

/** Click with a soft spring "press" instead of a ripple. */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.pressable(
    enabled: Boolean = true,
    scaleDown: Float = 0.95f,
    role: Role = Role.Button,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) scaleDown else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "press",
    )
    graphicsLayer { scaleX = scale; scaleY = scale }
        .combinedClickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            role = role,
            onLongClick = onLongClick,
            onClick = onClick,
        )
}

@Composable
fun Modifier.softShadow(shape: Shape, elevation: Dp = 14.dp): Modifier {
    val c = ClosetTheme.colors
    return shadow(
        elevation = elevation,
        shape = shape,
        clip = false,
        ambientColor = c.shadow.copy(alpha = if (c.isDark) 0.45f else 0.10f),
        spotColor = c.shadow.copy(alpha = if (c.isDark) 0.55f else 0.18f),
    )
}

@Composable
fun SoftIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    shape: Shape = CircleShape,
    container: Color = ClosetTheme.colors.soft,
    tint: Color = ClosetTheme.colors.text,
    borderColor: Color? = null,
    badge: Int = 0,
) {
    Box(modifier.size(size)) {
        Box(
            Modifier
                .matchParentSize()
                .clip(shape)
                .background(container)
                .then(if (borderColor != null) Modifier.border(1.dp, borderColor, shape) else Modifier)
                .pressable(onClick = onClick)
                .semantics { if (contentDescription != null) this.contentDescription = contentDescription },
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.47f))
        }
        if (badge > 0) {
            val c = ClosetTheme.colors
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 2.dp, y = (-2).dp)
                    .sizeIn(minWidth = 17.dp, minHeight = 17.dp)
                    .border(2.dp, c.background, CircleShape)
                    .clip(CircleShape)
                    .background(c.fab)
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("$badge", color = c.onFab, fontSize = 9.5.sp, style = ClosetType.navLabel)
            }
        }
    }
}

/** Translucent round button for use on top of photos. */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    tint: Color = Color.White,
    shape: Shape = CircleShape,
) {
    Box(
        modifier
            .size(size)
            .clip(shape)
            .background(Color.Black.copy(alpha = 0.30f))
            .border(1.dp, Color.White.copy(alpha = 0.18f), shape)
            .pressable(onClick = onClick)
            .semantics { if (contentDescription != null) this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.47f))
    }
}

@Composable
fun ClosetChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    showCheck: Boolean = false,
    dashed: Boolean = false,
    count: Int? = null,
) {
    val c = ClosetTheme.colors
    val shape = RoundedCornerShape(50)
    val idleBg = if (c.isDark) Color.Transparent else c.card
    val bg by animateColorAsState(if (selected) c.selectedBg else idleBg, label = "chipBg")
    val fg by animateColorAsState(if (selected) c.selectedFg else c.text2, label = "chipFg")
    val border by animateColorAsState(if (selected) c.selectedBorder else c.line, label = "chipBorder")
    val haptics = LocalHapticFeedback.current
    Row(
        modifier
            .height(36.dp)
            .clip(shape)
            .background(bg)
            .then(
                if (dashed) Modifier.drawBehind {
                    drawRoundRect(
                        color = border,
                        style = Stroke(width = 1.2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))),
                        cornerRadius = CornerRadius(size.height / 2),
                    )
                } else Modifier.border(1.dp, border, shape),
            )
            .pressable(role = Role.Checkbox) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .semantics { this.selected = selected }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        AnimatedVisibility(
            visible = showCheck && selected,
            enter = fadeIn() + expandHorizontally(),
            exit = fadeOut() + shrinkHorizontally(),
        ) {
            Icon(Icons.Rounded.Check, null, tint = fg, modifier = Modifier.size(15.dp))
        }
        if (icon != null) Icon(icon, null, tint = fg, modifier = Modifier.size(15.dp))
        Text(label, style = ClosetType.label, color = fg, maxLines = 1)
        if (count != null) Text("$count", style = ClosetType.label, color = fg.copy(alpha = 0.6f))
    }
}

/** Square-ish selectable tile with an icon above the label (temperature ranges). */
@Composable
fun SelectTile(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = ClosetTheme.colors
    val shape = RoundedCornerShape(16.dp)
    val idleBg = if (c.isDark) Color.Transparent else c.card
    val bg by animateColorAsState(if (selected) c.selectedBg else idleBg, label = "tileBg")
    val fg by animateColorAsState(if (selected) c.selectedFg else c.text2, label = "tileFg")
    val border by animateColorAsState(if (selected) c.selectedBorder else c.line, label = "tileBorder")
    val haptics = LocalHapticFeedback.current
    Column(
        modifier
            .height(68.dp)
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .pressable(role = Role.Checkbox) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .semantics { this.selected = selected },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(5.dp))
        Text(label, style = ClosetType.caption.copy(fontSize = 11.sp), color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * Stars in half steps ([halves] 0–10). Editable when [onChange] is set: tap the left half of
 * a star for x.5, the right half for a whole star, tap the current value again to clear,
 * or slide a finger across.
 */
@Composable
fun StarRating(
    halves: Int,
    modifier: Modifier = Modifier,
    size: Dp = 16.dp,
    spacing: Dp = 2.dp,
    onChange: ((Int) -> Unit)? = null,
) {
    val c = ClosetTheme.colors
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    var dragging by remember { mutableStateOf<Int?>(null) }
    val shown = dragging ?: halves
    val currentHalves by rememberUpdatedState(halves)
    val change by rememberUpdatedState(onChange)

    fun valueAt(x: Float): Int {
        val starPx = with(density) { size.toPx() }
        val pitch = starPx + with(density) { spacing.toPx() }
        val star = (x / pitch).toInt().coerceIn(0, 4)
        val within = ((x - star * pitch) / starPx).coerceIn(0f, 1f)
        return star * 2 + if (within < 0.5f) 1 else 2
    }

    val input = if (onChange == null) Modifier else Modifier
        .pointerInput(Unit) {
            detectTapGestures { offset ->
                val v = valueAt(offset.x)
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                change?.invoke(if (v == currentHalves) 0 else v)
            }
        }
        .pointerInput(Unit) {
            detectHorizontalDragGestures(
                onDragStart = { dragging = valueAt(it.x) },
                onDragEnd = { dragging?.let { v -> change?.invoke(v) }; dragging = null },
                onDragCancel = { dragging = null },
            ) { pointer, _ ->
                val v = valueAt(pointer.position.x)
                if (v != dragging) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    dragging = v
                }
            }
        }

    Row(modifier.then(input), horizontalArrangement = Arrangement.spacedBy(spacing)) {
        for (i in 1..5) {
            val full = shown >= i * 2
            val half = shown == i * 2 - 1
            val scale by animateFloatAsState(
                if (full || half) 1f else 0.9f,
                spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMediumLow),
                label = "starScale",
            )
            Box(Modifier.size(size).graphicsLayer { scaleX = scale; scaleY = scale }) {
                Icon(Icons.Rounded.Star, null, tint = c.starOff, modifier = Modifier.matchParentSize())
                if (full || half) {
                    Icon(
                        Icons.Rounded.Star,
                        null,
                        tint = c.star,
                        modifier = Modifier
                            .matchParentSize()
                            .then(
                                if (half) Modifier.drawWithContent {
                                    clipRect(right = this.size.width / 2) { this@drawWithContent.drawContent() }
                                } else Modifier,
                            ),
                    )
                }
            }
        }
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    container: Color = ClosetTheme.colors.primary,
    content: Color = ClosetTheme.colors.onPrimary,
    height: Dp = 54.dp,
) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier
            .height(height)
            .clip(shape)
            .background(container)
            .pressable(scaleDown = 0.97f, onClick = onClick)
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = content, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = ClosetType.button, color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun SoftButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    height: Dp = 54.dp,
    content: Color = ClosetTheme.colors.text,
) = PrimaryButton(text, onClick, modifier, icon, ClosetTheme.colors.soft, content, height)

@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier, color: Color = ClosetTheme.colors.text3) {
    Text(text.eyebrowCase(), style = ClosetType.eyebrow, color = color, modifier = modifier, maxLines = 1)
}

@Composable
fun ScreenHeader(
    eyebrow: String,
    title: String,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Eyebrow(eyebrow)
            Spacer(Modifier.height(2.dp))
            Text(title, style = ClosetType.display, color = ClosetTheme.colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        trailing()
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = ClosetType.section, color = ClosetTheme.colors.text, modifier = Modifier.weight(1f))
        trailing()
    }
}

@Composable
fun FieldLabel(text: String, modifier: Modifier = Modifier, hint: String? = null) {
    Row(modifier.fillMaxWidth().padding(bottom = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = ClosetType.caption.copy(fontSize = 12.sp), color = ClosetTheme.colors.text2, modifier = Modifier.weight(1f))
        if (hint != null) Text(hint, style = ClosetType.caption, color = ClosetTheme.colors.text3)
    }
}

@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    padding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = ClosetTheme.colors
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier
            .then(if (!c.isDark) Modifier.softShadow(shape, 10.dp) else Modifier)
            .clip(shape)
            .background(c.card)
            .border(1.dp, c.cardBorder, shape)
            .padding(padding),
        content = content,
    )
}

@Composable
fun TagPill(text: String, icon: ImageVector?, modifier: Modifier = Modifier) {
    val c = ClosetTheme.colors
    Row(
        modifier
            .height(32.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(c.accentSoft)
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) Icon(icon, null, tint = c.text2, modifier = Modifier.size(15.dp))
        Text(text, style = ClosetType.label.copy(fontSize = 12.sp), color = c.text)
    }
}

/** A stored outfit photo, or a branded placeholder when there is none. */
@Composable
fun OutfitPhoto(
    file: String?,
    modifier: Modifier = Modifier,
    thumbnail: Boolean = false,
    contentDescription: String? = null,
) {
    if (file == null) {
        PhotoPlaceholder(modifier)
        return
    }
    val context = LocalContext.current
    val platformContext = LocalPlatformContext.current
    val request = remember(file, thumbnail) {
        ImageRequest.Builder(platformContext)
            .data(context.container.photos.file(file))
            .apply {
                if (thumbnail) memoryCacheKey("thumb:$file") else placeholderMemoryCacheKey("thumb:$file")
            }
            .crossfade(220)
            .build()
    }
    AsyncImage(
        model = request,
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = modifier,
    )
}

@Composable
fun PhotoPlaceholder(modifier: Modifier = Modifier) {
    val c = ClosetTheme.colors
    Box(
        modifier.background(Brush.linearGradient(c.hero)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.Checkroom, null, tint = c.heroText.copy(alpha = 0.45f), modifier = Modifier.size(44.dp))
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    actionIcon: ImageVector? = null,
    onAction: () -> Unit = {},
) {
    val c = ClosetTheme.colors
    Column(modifier.fillMaxWidth().padding(horizontal = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(104.dp)
                .softShadow(CircleShape, 18.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(c.hero)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = c.heroText, modifier = Modifier.size(44.dp))
        }
        Spacer(Modifier.height(22.dp))
        Text(title, style = ClosetType.headline, color = c.text, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(body, style = ClosetType.body, color = c.text2, textAlign = TextAlign.Center)
        if (actionLabel != null) {
            Spacer(Modifier.height(22.dp))
            PrimaryButton(actionLabel, onAction, icon = actionIcon)
        }
    }
}
