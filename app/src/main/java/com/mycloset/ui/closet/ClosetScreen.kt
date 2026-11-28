package com.mycloset.ui.closet

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mycloset.R
import com.mycloset.data.SortOrder
import com.mycloset.data.model.Occasion
import com.mycloset.data.model.Season
import com.mycloset.data.model.TemperatureBand
import com.mycloset.ui.common.icon
import com.mycloset.ui.common.label
import com.mycloset.ui.components.ClosetChip
import com.mycloset.ui.components.EmptyState
import com.mycloset.ui.components.FieldLabel
import com.mycloset.ui.components.PrimaryButton
import com.mycloset.ui.components.ScreenHeader
import com.mycloset.ui.components.SelectTile
import com.mycloset.ui.components.SoftIconButton
import com.mycloset.ui.components.closetViewModel
import com.mycloset.ui.components.pressable
import com.mycloset.ui.theme.ClosetTheme
import com.mycloset.ui.theme.ClosetType

@Composable
fun ClosetScreen(onOpen: (Long) -> Unit, onAdd: () -> Unit) {
    val vm = closetViewModel { c, _ -> ClosetViewModel(c.outfits, c.settings) }
    val state by vm.state.collectAsStateWithLifecycle()
    val c = ClosetTheme.colors
    var showFilters by rememberSaveable { mutableStateOf(false) }
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val f = state.filter

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = top + 14.dp, bottom = 140.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item(key = "header", span = { GridItemSpan(maxLineSpan) }) {
            Column {
                ScreenHeader(
                    eyebrow = pluralStringResource(R.plurals.closet_count, state.total, state.total),
                    title = stringResource(R.string.closet_title),
                ) {
                    SortButton(state.sort, vm::setSort)
                }
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SearchField(f.query, vm::setQuery, Modifier.weight(1f))
                    Spacer(Modifier.width(10.dp))
                    SoftIconButton(
                        icon = Icons.Rounded.Tune,
                        contentDescription = stringResource(R.string.closet_filters),
                        onClick = { showFilters = true },
                        size = 50.dp,
                        shape = RoundedCornerShape(17.dp),
                        container = c.field,
                        borderColor = c.line,
                        badge = f.sheetCount,
                    )
                }
                Spacer(Modifier.height(14.dp))
                LazyRow(
                    modifier = Modifier.bleed(20.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        ClosetChip(
                            label = stringResource(R.string.closet_all),
                            selected = f.sheetCount == 0 && !f.favoritesOnly,
                            onClick = vm::clearFilters,
                            count = state.total,
                        )
                    }
                    item {
                        ClosetChip(
                            label = stringResource(R.string.closet_favorites),
                            selected = f.favoritesOnly,
                            onClick = vm::toggleFavorites,
                            icon = Icons.Rounded.FavoriteBorder,
                        )
                    }
                    Season.entries.forEach { s ->
                        item { ClosetChip(s.label(), s in f.seasons, { vm.toggle(s) }, showCheck = true) }
                    }
                    Occasion.entries.forEach { o ->
                        item { ClosetChip(o.label(), o in f.occasions, { vm.toggle(o) }, showCheck = true) }
                    }
                }
            }
        }

        when {
            state.loading -> Unit
            state.total == 0 -> item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                EmptyState(
                    icon = Icons.Rounded.Checkroom,
                    title = stringResource(R.string.closet_empty_title),
                    body = stringResource(R.string.closet_empty_body),
                    actionLabel = stringResource(R.string.closet_empty_cta),
                    actionIcon = Icons.Rounded.Add,
                    onAction = onAdd,
                    modifier = Modifier.padding(top = 48.dp),
                )
            }
            state.outfits.isEmpty() -> item(key = "nomatch", span = { GridItemSpan(maxLineSpan) }) {
                EmptyState(
                    icon = Icons.Rounded.SearchOff,
                    title = stringResource(R.string.closet_no_match_title),
                    body = stringResource(R.string.closet_no_match_body),
                    actionLabel = stringResource(R.string.closet_clear_filters),
                    onAction = vm::clearAll,
                    modifier = Modifier.padding(top = 48.dp),
                )
            }
            else -> items(state.outfits, key = { it.id }) { outfit ->
                OutfitCard(
                    outfit = outfit,
                    onClick = { onOpen(outfit.id) },
                    onToggleFavorite = { vm.toggleFavorite(outfit) },
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }

    if (showFilters) {
        FilterSheet(state, vm, onDismiss = { showFilters = false })
    }
}

/** Lets a full-width row (chips) run edge to edge inside padded content. */
fun Modifier.bleed(horizontal: Dp) = layout { measurable, constraints ->
    val px = horizontal.roundToPx()
    val placeable = measurable.measure(
        constraints.copy(minWidth = constraints.maxWidth + 2 * px, maxWidth = constraints.maxWidth + 2 * px),
    )
    layout(constraints.maxWidth, placeable.height) { placeable.place(-px, 0) }
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = ClosetTheme.colors
    val focus = LocalFocusManager.current
    val shape = RoundedCornerShape(17.dp)
    Row(
        modifier
            .height(50.dp)
            .clip(shape)
            .background(c.field)
            .border(1.dp, c.line, shape)
            .padding(start = 14.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, null, tint = c.text2, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(stringResource(R.string.closet_search_hint), style = ClosetType.body, color = c.text3)
            }
            BasicTextField(
                value = query,
                onValueChange = onChange,
                singleLine = true,
                textStyle = ClosetType.body.copy(color = c.text),
                cursorBrush = SolidColor(c.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { focus.clearFocus() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        AnimatedVisibility(query.isNotEmpty(), enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
            SoftIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.action_clear),
                onClick = { onChange(""); focus.clearFocus() },
                size = 34.dp,
            )
        }
    }
}

@Composable
private fun SortButton(sort: SortOrder, onSort: (SortOrder) -> Unit) {
    val c = ClosetTheme.colors
    var open by remember { mutableStateOf(false) }
    Box {
        SoftIconButton(Icons.Rounded.SwapVert, stringResource(R.string.sort_title), { open = true }, size = 44.dp)
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            shape = RoundedCornerShape(20.dp),
            containerColor = c.surfaceHigh,
            border = androidx.compose.foundation.BorderStroke(1.dp, c.line),
        ) {
            Text(
                stringResource(R.string.sort_title),
                style = ClosetType.caption,
                color = c.text3,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            SortOrder.entries.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(option.labelRes()),
                            style = ClosetType.bodyStrong,
                            color = if (option == sort) c.text else c.text2,
                        )
                    },
                    trailingIcon = {
                        if (option == sort) Icon(Icons.Rounded.Check, null, tint = c.accent, modifier = Modifier.size(18.dp))
                    },
                    onClick = { onSort(option); open = false },
                )
            }
        }
    }
}

private fun SortOrder.labelRes() = when (this) {
    SortOrder.NEWEST -> R.string.sort_newest
    SortOrder.MOST_WORN -> R.string.sort_most_worn
    SortOrder.LEAST_WORN -> R.string.sort_least_worn
    SortOrder.RATING -> R.string.sort_rating
    SortOrder.LAST_WORN -> R.string.sort_last_worn
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun FilterSheet(state: ClosetUiState, vm: ClosetViewModel, onDismiss: () -> Unit) {
    val c = ClosetTheme.colors
    val f = state.filter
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.filter_sheet_title), style = ClosetType.headline, color = c.text, modifier = Modifier.weight(1f))
                if (f.sheetCount > 0 || f.favoritesOnly) {
                    Text(
                        stringResource(R.string.filter_clear_all),
                        style = ClosetType.bodyStrong,
                        color = c.accent,
                        modifier = Modifier.pressable(onClick = vm::clearFilters).padding(8.dp),
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            FieldLabel(stringResource(R.string.filter_temperature))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TemperatureBand.entries.forEach { b ->
                    SelectTile(b.label(state.unit), b.icon, b in f.temperatures, { vm.toggle(b) }, Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(18.dp))
            FieldLabel(stringResource(R.string.filter_season))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Season.entries.forEach { s -> ClosetChip(s.label(), s in f.seasons, { vm.toggle(s) }, icon = s.icon) }
            }
            Spacer(Modifier.height(18.dp))
            FieldLabel(stringResource(R.string.filter_occasion))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Occasion.entries.forEach { o -> ClosetChip(o.label(), o in f.occasions, { vm.toggle(o) }, icon = o.icon) }
                ClosetChip(stringResource(R.string.filter_favorites_only), f.favoritesOnly, vm::toggleFavorites, icon = Icons.Rounded.FavoriteBorder)
            }
            if (state.tags.isNotEmpty()) {
                Spacer(Modifier.height(18.dp))
                FieldLabel(stringResource(R.string.filter_tags))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.tags.forEach { t -> ClosetChip(t.name, t.id in f.tagIds, { vm.toggleTag(t.id) }, icon = Icons.Rounded.Sell) }
                }
            }
            Spacer(Modifier.height(26.dp))
            PrimaryButton(
                text = pluralStringResource(R.plurals.filter_show, state.outfits.size, state.outfits.size),
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}
