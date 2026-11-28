package com.mycloset.ui.details

import android.app.Activity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mycloset.R
import com.mycloset.data.model.OutfitDetail
import com.mycloset.data.model.Wear
import com.mycloset.ui.common.formatStars
import com.mycloset.ui.common.icon
import com.mycloset.ui.common.label
import com.mycloset.ui.common.labelWithUnit
import com.mycloset.ui.common.mediumDate
import com.mycloset.ui.common.relativeDay
import com.mycloset.ui.components.Eyebrow
import com.mycloset.ui.components.FieldLabel
import com.mycloset.ui.components.LocalSnackbar
import com.mycloset.ui.components.OutfitPhoto
import com.mycloset.ui.components.PrimaryButton
import com.mycloset.ui.components.SectionCard
import com.mycloset.ui.components.SoftButton
import com.mycloset.ui.components.SoftIconButton
import com.mycloset.ui.components.StarRating
import com.mycloset.ui.components.TagPill
import com.mycloset.ui.components.closetViewModel
import com.mycloset.ui.components.pressable
import com.mycloset.ui.components.sharedPhoto
import com.mycloset.ui.theme.ClosetTheme
import com.mycloset.ui.theme.ClosetType
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun DetailsScreen(onBack: () -> Unit, onEdit: (Long) -> Unit, onDelete: (Long) -> Unit) {
    val vm = closetViewModel { c, h -> DetailsViewModel(h, c.outfits, c.settings) }
    val state by vm.state.collectAsStateWithLifecycle()
    val c = ClosetTheme.colors
    val outfit = state.outfit

    if (state.loaded && outfit == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }

    var showHistory by rememberSaveable { mutableStateOf(false) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val scroll = rememberScrollState()
    val density = LocalDensity.current

    BoxWithConstraints(Modifier.fillMaxSize().background(c.background)) {
        val screenHeight = maxHeight
        val photoHeight = minOf(maxWidth * 4f / 3f, screenHeight * 0.64f)
        val photoPx = with(density) { photoHeight.toPx() }
        val statusPx = WindowInsets.statusBars.getTop(density)
        val barPx = with(density) { 64.dp.toPx() }
        val collapse by remember(photoPx) {
            derivedStateOf { ((scroll.value - (photoPx - statusPx - barPx * 2)) / barPx).coerceIn(0f, 1f) }
        }
        StatusBarIcons(lightIcons = collapse < 0.5f || c.isDark)

        Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(photoHeight)
                    .graphicsLayer { translationY = scroll.value * 0.45f },
            ) {
                if (outfit != null) PhotoPager(outfit, Modifier.fillMaxSize())
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = screenHeight - photoHeight + 30.dp)
                    .offset(y = (-30).dp)
                    .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                    .background(c.background)
                    .padding(horizontal = 20.dp),
            ) {
                Box(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(top = 10.dp, bottom = 14.dp)
                        .size(width = 36.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(c.line),
                )
                if (outfit != null) {
                    DetailsBody(
                        outfit = outfit,
                        state = state,
                        onToggleWorn = vm::toggleWornToday,
                        onHistory = { showHistory = true },
                        onLogPast = { showDatePicker = true },
                        onEdit = { onEdit(outfit.summary.id) },
                        onDelete = { confirmDelete = true },
                    )
                }
                Spacer(Modifier.navigationBarsPadding().height(40.dp))
            }
        }

        TopBar(
            title = outfit?.summary?.name.orEmpty().ifBlank { stringResource(R.string.outfit_untitled) },
            favorite = outfit?.summary?.favorite == true,
            collapse = collapse,
            onBack = onBack,
            onFavorite = vm::toggleFavorite,
            onEdit = { outfit?.let { onEdit(it.summary.id) } },
            onDelete = { confirmDelete = true },
        )
    }

    if (showHistory && outfit != null) {
        HistorySheet(
            wears = outfit.wears,
            onRemove = vm::removeWear,
            onLogPast = { showDatePicker = true },
            onDismiss = { showHistory = false },
        )
    }
    if (showDatePicker) {
        val snackbar = LocalSnackbar.current
        val scope = rememberCoroutineScope()
        val context = LocalContext.current
        PastDayPicker(
            onPick = { day ->
                showDatePicker = false
                if (!vm.logWear(day)) scope.launch { snackbar.showSnackbar(context.getString(R.string.history_already)) }
            },
            onDismiss = { showDatePicker = false },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = c.surface,
            shape = RoundedCornerShape(26.dp),
            title = { Text(stringResource(R.string.details_delete_title), style = ClosetType.headline, color = c.text) },
            text = { Text(stringResource(R.string.details_delete_body), style = ClosetType.body, color = c.text2) },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete(vm.id) }) {
                    Text(stringResource(R.string.action_delete), style = ClosetType.bodyStrong, color = c.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(stringResource(R.string.action_cancel), style = ClosetType.bodyStrong, color = c.text2)
                }
            },
        )
    }
}

/** White status bar icons while the photo is behind them. */
@Composable
private fun StatusBarIcons(lightIcons: Boolean) {
    val view = LocalView.current
    val window = (view.context as? Activity)?.window ?: return
    val defaultLight = !ClosetTheme.colors.isDark
    LaunchedEffect(lightIcons) {
        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !lightIcons
    }
    DisposableEffect(Unit) {
        onDispose { WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = defaultLight }
    }
}

@Composable
private fun PhotoPager(outfit: OutfitDetail, modifier: Modifier) {
    val photos = outfit.photos
    val pager = rememberPagerState { photos.size.coerceAtLeast(1) }
    Box(modifier) {
        HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
            OutfitPhoto(
                photos.getOrNull(page),
                Modifier
                    .fillMaxSize()
                    .then(if (page == 0) Modifier.sharedPhoto(outfit.summary.id) else Modifier),
            )
        }
        // Gentle darkening at the top so the buttons and clock stay readable.
        Box(
            Modifier
                .fillMaxWidth()
                .height(130.dp)
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.38f), Color.Transparent))),
        )
        if (photos.size > 1) {
            Row(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 46.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.25f))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                repeat(photos.size) { i ->
                    val selected = pager.currentPage == i
                    val width by animateDpAsState(if (selected) 18.dp else 6.dp, label = "dot")
                    Box(
                        Modifier
                            .size(width = width, height = 6.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (selected) 1f else 0.55f)),
                    )
                }
            }
        }
    }
}

@Composable
private fun TopBar(
    title: String,
    favorite: Boolean,
    collapse: Float,
    onBack: () -> Unit,
    onFavorite: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val c = ClosetTheme.colors
    var menu by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().background(c.background.copy(alpha = collapse))) {
        Spacer(Modifier.windowInsetsTopHeight(WindowInsets.statusBars))
        Row(
            Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HeaderButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back), collapse, onBack)
            Text(
                title,
                style = ClosetType.section,
                color = c.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = 14.dp).graphicsLayer { alpha = collapse },
            )
            val heartTint by animateColorAsState(
                if (favorite) c.heart else lerp(Color.White, c.text, collapse),
                label = "heart",
            )
            HeaderButton(
                if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                stringResource(if (favorite) R.string.favorite_remove else R.string.favorite_add),
                collapse, onFavorite, tint = heartTint,
            )
            Spacer(Modifier.width(8.dp))
            Box {
                HeaderButton(Icons.Rounded.MoreVert, stringResource(R.string.action_more), collapse, { menu = true })
                DropdownMenu(
                    expanded = menu,
                    onDismissRequest = { menu = false },
                    shape = RoundedCornerShape(20.dp),
                    containerColor = c.surfaceHigh,
                    border = BorderStroke(1.dp, c.line),
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_edit), style = ClosetType.bodyStrong, color = c.text) },
                        leadingIcon = { Icon(Icons.Rounded.Edit, null, tint = c.text2) },
                        onClick = { menu = false; onEdit() },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_delete), style = ClosetType.bodyStrong, color = c.danger) },
                        leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = c.danger) },
                        onClick = { menu = false; onDelete() },
                    )
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.line.copy(alpha = c.line.alpha * collapse)))
    }
}

/** Glass on the photo, soft once the bar collapses over the page. */
@Composable
private fun HeaderButton(
    icon: ImageVector,
    contentDescription: String,
    collapse: Float,
    onClick: () -> Unit,
    tint: Color = lerp(Color.White, ClosetTheme.colors.text, collapse),
) {
    val c = ClosetTheme.colors
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(lerp(Color.Black.copy(alpha = 0.30f), c.soft, collapse))
            .border(1.dp, Color.White.copy(alpha = 0.18f * (1 - collapse)), CircleShape)
            .pressable(onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(19.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailsBody(
    outfit: OutfitDetail,
    state: DetailsUiState,
    onToggleWorn: () -> Unit,
    onHistory: () -> Unit,
    onLogPast: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val c = ClosetTheme.colors
    val o = outfit.summary
    val today = LocalDate.now()
    val added = Instant.ofEpochMilli(o.createdAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate()

    Row(verticalAlignment = Alignment.CenterVertically) {
        Eyebrow(stringResource(R.string.details_added, mediumDate(added)), Modifier.weight(1f))
        if (o.rating > 0) {
            StarRating(o.rating, size = 15.dp)
            Spacer(Modifier.width(6.dp))
            Text(formatStars(o.rating), style = ClosetType.caption, color = c.text2)
        }
    }
    Spacer(Modifier.height(6.dp))
    Text(
        o.name.ifBlank { stringResource(R.string.outfit_untitled) },
        style = ClosetType.title,
        color = c.text,
    )
    Spacer(Modifier.height(14.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        o.temperatures.sortedBy { it.ordinal }.forEach { TagPill(it.labelWithUnit(state.unit), it.icon) }
        o.seasons.sortedBy { it.ordinal }.forEach { TagPill(it.label(), it.icon) }
        o.occasions.sortedBy { it.ordinal }.forEach { TagPill(it.label(), it.icon) }
        outfit.tags.forEach { TagPill(it.name, Icons.Rounded.Sell) }
        TagPill(pluralStringResource(R.plurals.layers_count, o.layers, o.layers), Icons.Rounded.Layers)
    }

    Spacer(Modifier.height(18.dp))
    SectionCard {
        Row(verticalAlignment = Alignment.Bottom) {
            AnimatedContent(o.wornCount, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "count") { n ->
                Text("$n", style = ClosetType.bigNumber, color = c.text)
            }
            Spacer(Modifier.width(10.dp))
            Text(
                pluralStringResource(R.plurals.details_worn_label, o.wornCount),
                style = ClosetType.caption,
                color = c.text3,
                modifier = Modifier.padding(bottom = 4.dp),
            )
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                Text(stringResource(R.string.details_last_worn), style = ClosetType.caption, color = c.text3)
                Text(
                    o.lastWorn?.let { relativeDay(it, today) } ?: stringResource(R.string.details_never),
                    style = ClosetType.bodyStrong,
                    color = c.text,
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.details_last_14), style = ClosetType.caption, color = c.text3)
        Spacer(Modifier.height(8.dp))
        val worn = remember(outfit.wears) { outfit.wears.map { it.day }.toSet() }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (i in 13 downTo 0) {
                val day = today.minusDays(i.toLong())
                val on = day in worn
                val color by animateColorAsState(if (on) c.bar else c.track, label = "day")
                Box(
                    Modifier
                        .weight(1f)
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(color)
                        .then(if (i == 0) Modifier.border(1.5.dp, c.text3, RoundedCornerShape(6.dp)) else Modifier),
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        AnimatedContent(state.wornToday, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "wear") { wornToday ->
            if (wornToday) {
                SoftButton(stringResource(R.string.details_worn_today), onToggleWorn, Modifier.fillMaxWidth(), icon = Icons.Rounded.Check)
            } else {
                PrimaryButton(stringResource(R.string.details_wore_today), onToggleWorn, Modifier.fillMaxWidth(), icon = Icons.Rounded.Check)
            }
        }
        Spacer(Modifier.height(6.dp))
        Row {
            SmallAction(Icons.Rounded.History, stringResource(R.string.details_history), onHistory, Modifier.weight(1f))
            SmallAction(Icons.Rounded.EventAvailable, stringResource(R.string.details_log_past), onLogPast, Modifier.weight(1f))
        }
    }

    if (o.notes.isNotBlank()) {
        Spacer(Modifier.height(22.dp))
        FieldLabel(stringResource(R.string.details_notes))
        Text(o.notes, style = ClosetType.body, color = c.text2)
    }

    Spacer(Modifier.height(24.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        SoftButton(stringResource(R.string.details_edit), onEdit, Modifier.weight(1f), icon = Icons.Rounded.Edit)
        Spacer(Modifier.width(10.dp))
        SoftIconButton(
            Icons.Rounded.DeleteOutline,
            stringResource(R.string.action_delete),
            onDelete,
            size = 54.dp,
            shape = RoundedCornerShape(18.dp),
            tint = c.danger,
        )
    }
}

@Composable
private fun SmallAction(icon: ImageVector, text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = ClosetTheme.colors
    Row(
        modifier.pressable(onClick = onClick).padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = c.text2, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, style = ClosetType.label, color = c.text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HistorySheet(
    wears: List<Wear>,
    onRemove: (Long) -> Unit,
    onLogPast: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = ClosetTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.surface,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        dragHandle = {
            Box(Modifier.padding(top = 12.dp, bottom = 6.dp).size(width = 38.dp, height = 4.dp).clip(RoundedCornerShape(2.dp)).background(c.line))
        },
    ) {
        Column(Modifier.padding(horizontal = 20.dp).navigationBarsPadding()) {
            Text(stringResource(R.string.details_history), style = ClosetType.headline, color = c.text)
            Spacer(Modifier.height(12.dp))
            if (wears.isEmpty()) {
                Text(
                    stringResource(R.string.history_empty),
                    style = ClosetType.body,
                    color = c.text2,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            } else {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(wears, key = { it.id }) { w ->
                        Row(
                            Modifier.fillMaxWidth().animateItem().padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(c.accentSoft),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("${w.day.dayOfMonth}", style = ClosetType.bodyStrong, color = c.text)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(mediumDate(w.day), style = ClosetType.bodyStrong, color = c.text)
                                Text(relativeDay(w.day), style = ClosetType.caption, color = c.text3)
                            }
                            SoftIconButton(Icons.Rounded.Close, stringResource(R.string.history_remove), { onRemove(w.id) }, size = 34.dp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            SoftButton(stringResource(R.string.details_log_past), onLogPast, Modifier.fillMaxWidth(), icon = Icons.Rounded.EventAvailable)
            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PastDayPicker(onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val c = ClosetTheme.colors
    val todayUtc = remember { LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }
    val picker = rememberDatePickerState(
        initialSelectedDateMillis = todayUtc,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= todayUtc
            override fun isSelectableYear(year: Int) = year <= LocalDate.now().year
        },
    )
    val colors = DatePickerDefaults.colors(
        containerColor = c.surface,
        selectedDayContainerColor = c.fab,
        selectedDayContentColor = c.onFab,
        todayDateBorderColor = c.accent,
        todayContentColor = c.text,
        selectedYearContainerColor = c.fab,
        selectedYearContentColor = c.onFab,
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        colors = colors,
        confirmButton = {
            TextButton(onClick = {
                picker.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
            }) { Text(stringResource(R.string.action_add), style = ClosetType.bodyStrong, color = c.accent) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel), style = ClosetType.bodyStrong, color = c.text2) }
        },
    ) {
        DatePicker(state = picker, colors = colors, showModeToggle = false)
    }
}
