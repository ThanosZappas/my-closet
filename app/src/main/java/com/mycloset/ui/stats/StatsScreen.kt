package com.mycloset.ui.stats

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mycloset.R
import com.mycloset.data.OutfitRepository
import com.mycloset.data.model.OutfitSummary
import com.mycloset.domain.Stats
import com.mycloset.domain.StatsPeriod
import com.mycloset.domain.computeStats
import com.mycloset.ui.closet.bleed
import com.mycloset.ui.common.label
import com.mycloset.ui.components.EmptyState
import com.mycloset.ui.components.OutfitPhoto
import com.mycloset.ui.components.ScreenHeader
import com.mycloset.ui.components.SectionCard
import com.mycloset.ui.components.closetViewModel
import com.mycloset.ui.components.pressable
import com.mycloset.ui.components.softShadow
import com.mycloset.ui.theme.ClosetTheme
import com.mycloset.ui.theme.ClosetType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.util.Locale

data class StatsUiState(
    val loading: Boolean = true,
    val period: StatsPeriod = StatsPeriod.DAYS_90,
    val stats: Stats? = null,
    val totalWearsEver: Int = 0,
)

class StatsViewModel(repo: OutfitRepository) : ViewModel() {
    private val period = MutableStateFlow(StatsPeriod.DAYS_90)

    val state: StateFlow<StatsUiState> = combine(repo.outfits, repo.wears, period) { outfits, wears, p ->
        StatsUiState(false, p, computeStats(outfits, wears, p, LocalDate.now()), wears.size)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState())

    fun setPeriod(p: StatsPeriod) {
        period.value = p
    }
}

@Composable
fun StatsScreen(onOpen: (Long) -> Unit) {
    val vm = closetViewModel { c, _ -> StatsViewModel(c.outfits) }
    val state by vm.state.collectAsStateWithLifecycle()
    val c = ClosetTheme.colors
    val stats = state.stats

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(14.dp))
        ScreenHeader(eyebrow = stringResource(state.period.labelRes()), title = stringResource(R.string.stats_title)) {
            PeriodPicker(state.period, vm::setPeriod)
        }
        if (stats == null) return@Column

        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Metric("${stats.outfitCount}", stringResource(R.string.stats_outfits), Modifier.weight(1f))
            Metric("${stats.wearCount}", stringResource(R.string.stats_wears), Modifier.weight(1f))
            Metric(
                stats.averageRating?.let { String.format(Locale.getDefault(), "%.1f", it) } ?: "–",
                stringResource(R.string.stats_avg_rating),
                Modifier.weight(1f),
            )
        }

        if (state.totalWearsEver == 0) {
            Spacer(Modifier.height(48.dp))
            EmptyState(
                icon = Icons.Rounded.Insights,
                title = stringResource(R.string.stats_empty_title),
                body = stringResource(R.string.stats_empty_body),
            )
        } else {
            Spacer(Modifier.height(12.dp))
            SectionCard {
                Text(stringResource(R.string.stats_most_worn), style = ClosetType.section, color = c.text)
                Spacer(Modifier.height(8.dp))
                if (stats.mostWorn.isEmpty()) {
                    Text(stringResource(R.string.stats_no_wears), style = ClosetType.body, color = c.text3, modifier = Modifier.padding(vertical = 10.dp))
                } else {
                    val max = stats.mostWorn.first().second.toFloat()
                    stats.mostWorn.forEach { (outfit, count) ->
                        RankRow(outfit, count, count / max) { onOpen(outfit.id) }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            SectionCard {
                Text(stringResource(R.string.stats_by_season), style = ClosetType.section, color = c.text)
                Spacer(Modifier.height(14.dp))
                Bars(stats.bySeason.map { (s, n) -> s.label() to n })
            }
            Spacer(Modifier.height(12.dp))
            SectionCard {
                Text(stringResource(R.string.stats_by_occasion), style = ClosetType.section, color = c.text)
                Spacer(Modifier.height(14.dp))
                Bars(stats.byOccasion.map { (o, n) -> o.label() to n })
            }
        }

        if (stats.neverWorn.isNotEmpty() && stats.outfitCount > 0) {
            Spacer(Modifier.height(12.dp))
            SectionCard {
                Text(stringResource(R.string.stats_never_worn), style = ClosetType.section, color = c.text)
                Spacer(Modifier.height(2.dp))
                Text(
                    pluralStringResource(R.plurals.stats_never_worn_body, stats.neverWorn.size, stats.neverWorn.size),
                    style = ClosetType.body,
                    color = c.text2,
                )
                Spacer(Modifier.height(12.dp))
                LazyRow(
                    modifier = Modifier.bleed(16.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(stats.neverWorn, key = { it.id }) { o ->
                        val shape = RoundedCornerShape(14.dp)
                        Box(
                            Modifier
                                .size(width = 72.dp, height = 96.dp)
                                .clip(shape)
                                .pressable(onClick = { onOpen(o.id) }),
                        ) { OutfitPhoto(o.coverFile, Modifier.fillMaxSize(), thumbnail = true) }
                    }
                }
            }
        }
        Spacer(Modifier.height(150.dp))
    }
}

private fun StatsPeriod.labelRes() = when (this) {
    StatsPeriod.DAYS_30 -> R.string.period_30
    StatsPeriod.DAYS_90 -> R.string.period_90
    StatsPeriod.YEAR -> R.string.period_year
    StatsPeriod.ALL -> R.string.period_all
}

@Composable
private fun PeriodPicker(period: StatsPeriod, onPick: (StatsPeriod) -> Unit) {
    val c = ClosetTheme.colors
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier
                .height(40.dp)
                .clip(RoundedCornerShape(50))
                .background(c.soft)
                .pressable { open = true }
                .padding(start = 14.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(period.labelRes()), style = ClosetType.label, color = c.text)
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Rounded.ExpandMore, null, tint = c.text2, modifier = Modifier.size(18.dp))
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            shape = RoundedCornerShape(20.dp),
            containerColor = c.surfaceHigh,
            border = BorderStroke(1.dp, c.line),
        ) {
            StatsPeriod.entries.forEach { p ->
                DropdownMenuItem(
                    text = { Text(stringResource(p.labelRes()), style = ClosetType.bodyStrong, color = if (p == period) c.text else c.text2) },
                    trailingIcon = { if (p == period) Icon(Icons.Rounded.Check, null, tint = c.accent, modifier = Modifier.size(18.dp)) },
                    onClick = { onPick(p); open = false },
                )
            }
        }
    }
}

@Composable
private fun Metric(value: String, label: String, modifier: Modifier) {
    val c = ClosetTheme.colors
    SectionCard(modifier, padding = 14.dp) {
        Text(value, style = ClosetType.number, color = c.text, maxLines = 1)
        Spacer(Modifier.height(6.dp))
        Text(label, style = ClosetType.caption, color = c.text3, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun RankRow(outfit: OutfitSummary, count: Int, fraction: Float, onClick: () -> Unit) {
    val c = ClosetTheme.colors
    val progress = remember(outfit.id) { Animatable(0f) }
    LaunchedEffect(fraction) { progress.animateTo(fraction, tween(700, easing = FastOutSlowInEasing)) }
    Row(
        Modifier.fillMaxWidth().pressable(scaleDown = 0.98f, onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val shape = RoundedCornerShape(11.dp)
        Box(Modifier.size(width = 40.dp, height = 52.dp).softShadow(shape, 4.dp).clip(shape)) {
            OutfitPhoto(outfit.coverFile, Modifier.fillMaxSize(), thumbnail = true)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                outfit.name.ifBlank { stringResource(R.string.outfit_untitled) },
                style = ClosetType.cardTitle,
                color = c.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(c.track)) {
                Box(Modifier.fillMaxWidth(progress.value).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(c.bar))
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(stringResource(R.string.worn_times_short, count), style = ClosetType.section.copy(fontSize = ClosetType.section.fontSize), color = c.text)
    }
}

@Composable
private fun Bars(values: List<Pair<String, Int>>) {
    val c = ClosetTheme.colors
    val max = (values.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)
    val top = values.maxByOrNull { it.second }?.takeIf { it.second > 0 }?.first
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        values.forEach { (label, n) ->
            val height = remember(label) { Animatable(0f) }
            LaunchedEffect(n, max) { height.animateTo(n / max.toFloat(), tween(700, easing = FastOutSlowInEasing)) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("$n", style = ClosetType.caption, color = if (n > 0) c.text else c.text3)
                Spacer(Modifier.height(6.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height((96f * height.value).dp.coerceAtLeast(5.dp))
                        .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 6.dp, bottomEnd = 6.dp))
                        .background(if (label == top) c.bar else if (n > 0) c.bar2 else c.track),
                )
                Spacer(Modifier.height(8.dp))
                Text(label, style = ClosetType.caption, color = c.text3, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            }
        }
    }
}
