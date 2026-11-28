package com.mycloset.ui.today

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mycloset.R
import com.mycloset.data.TempUnit
import com.mycloset.data.Weather
import com.mycloset.data.WeatherState
import com.mycloset.data.model.OutfitSummary
import com.mycloset.data.model.TemperatureBand
import com.mycloset.ui.closet.bleed
import com.mycloset.ui.common.degrees
import com.mycloset.ui.common.formatStars
import com.mycloset.ui.common.icon
import com.mycloset.ui.common.label
import com.mycloset.ui.common.labelWithUnit
import com.mycloset.ui.common.name
import com.mycloset.ui.common.relativeDay
import com.mycloset.ui.components.EmptyState
import com.mycloset.ui.components.Eyebrow
import com.mycloset.ui.components.GlassIconButton
import com.mycloset.ui.components.OutfitPhoto
import com.mycloset.ui.components.SectionCard
import com.mycloset.ui.components.SectionTitle
import com.mycloset.ui.components.SelectTile
import com.mycloset.ui.components.closetViewModel
import com.mycloset.ui.components.pressable
import com.mycloset.ui.components.softShadow
import com.mycloset.ui.places.PlacesSheet
import com.mycloset.ui.theme.ClosetTheme
import com.mycloset.ui.theme.ClosetType
import com.mycloset.ui.theme.Serif
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun TodayScreen(onOpen: (Long) -> Unit, onAdd: () -> Unit) {
    val vm = closetViewModel { c, _ -> TodayViewModel(c.outfits, c.settings, c.weather, c.places) }
    val state by vm.state.collectAsStateWithLifecycle()
    val c = ClosetTheme.colors
    var showPlaces by rememberSaveable { mutableStateOf(false) }

    fun turnOnWeather() {
        vm.enableWeather()
        if (state.placeName == null) showPlaces = true
    }
    LifecycleResumeEffect(Unit) {
        vm.refreshWeather()
        onPauseOrDispose { }
    }

    val hour = LocalTime.now().hour
    val greeting = stringResource(
        when {
            hour < 12 -> R.string.greeting_morning
            hour < 18 -> R.string.greeting_afternoon
            else -> R.string.greeting_evening
        },
    )
    val date = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()))

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(14.dp))
        Eyebrow(date)
        Spacer(Modifier.height(2.dp))
        Text(greeting, style = ClosetType.display, color = c.text)
        Spacer(Modifier.height(18.dp))

        val reading = state.weather
        if (state.weatherEnabled && reading != null) {
            WeatherHero(
                weather = reading,
                place = state.placeName,
                onPlace = { showPlaces = true },
                unit = state.unit,
                refreshing = state.weatherState is WeatherState.Loading,
                failed = state.weatherState is WeatherState.Failed,
                onRefresh = { vm.refreshWeather(force = true) },
            )
        } else {
            ManualConditions(
                state,
                onPick = vm::setManualBand,
                onTurnOn = ::turnOnWeather,
                onAddPlace = { showPlaces = true },
                onRetry = { vm.refreshWeather(true) },
            )
        }

        if (!state.loading && !state.hasOutfits) {
            Spacer(Modifier.height(40.dp))
            EmptyState(
                icon = Icons.Rounded.WbSunny,
                title = stringResource(R.string.today_empty_title),
                body = stringResource(R.string.today_empty_body),
                actionLabel = stringResource(R.string.closet_empty_cta),
                actionIcon = Icons.Rounded.Add,
                onAction = onAdd,
            )
        }

        val pick = state.pick
        if (pick != null) {
            Spacer(Modifier.height(26.dp))
            SectionTitle(stringResource(R.string.today_pick))
            Spacer(Modifier.height(12.dp))
            AnimatedContent(
                targetState = pick,
                contentKey = { it.id },
                transitionSpec = { (fadeIn(tween(320)) + scaleIn(initialScale = 0.97f)) togetherWith fadeOut(tween(200)) },
                label = "pick",
            ) { shown ->
                PickCard(
                    outfit = shown,
                    fits = state.pickFits,
                    wornToday = state.pickWornToday,
                    canShuffle = state.canShuffle,
                    onWear = { vm.toggleWear(shown.id) },
                    onShuffle = vm::shuffle,
                    onOpen = { onOpen(shown.id) },
                )
            }
        }

        if (state.rested.isNotEmpty()) {
            Spacer(Modifier.height(28.dp))
            SectionTitle(stringResource(R.string.today_rested_title))
            Spacer(Modifier.height(12.dp))
            LazyRow(
                modifier = Modifier.bleed(20.dp),
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(state.rested, key = { it.id }) { o -> MiniCard(o) { onOpen(o.id) } }
            }
        }
        Spacer(Modifier.height(150.dp))
    }

    if (showPlaces) PlacesSheet(onDismiss = { showPlaces = false })
}

@Composable
private fun WeatherHero(
    weather: Weather,
    place: String?,
    onPlace: () -> Unit,
    unit: TempUnit,
    refreshing: Boolean,
    failed: Boolean,
    onRefresh: () -> Unit,
) {
    val c = ClosetTheme.colors
    val shape = RoundedCornerShape(28.dp)
    val text = c.heroText
    Box(
        Modifier
            .fillMaxWidth()
            .softShadow(shape, 16.dp)
            .clip(shape)
            .background(Brush.linearGradient(c.hero)),
    ) {
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset(x = 40.dp, y = (-50).dp)
                .size(190.dp)
                .background(Brush.radialGradient(listOf(c.heroGlow, Color.Transparent)), CircleShape),
        )
        Icon(
            weather.condition.icon(weather.isDay),
            null,
            tint = text.copy(alpha = 0.92f),
            modifier = Modifier.align(Alignment.TopEnd).padding(20.dp).size(58.dp),
        )
        Column(Modifier.padding(20.dp)) {
            Row(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(text.copy(alpha = 0.12f))
                    .pressable(onClick = onPlace)
                    .padding(start = 8.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.LocationOn, null, tint = text.copy(alpha = 0.85f), modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Eyebrow(place ?: stringResource(R.string.weather_your_location), color = text.copy(alpha = 0.9f))
                Icon(Icons.Rounded.ExpandMore, stringResource(R.string.weather_change_place), tint = text.copy(alpha = 0.85f), modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                degrees(unit, weather.tempC),
                style = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Normal, fontSize = 64.sp, lineHeight = 64.sp, letterSpacing = (-2).sp),
                color = text,
            )
            Text(
                weather.condition.label() + " · " + stringResource(R.string.weather_feels, degrees(unit, weather.feelsC)),
                style = ClosetType.label,
                color = text.copy(alpha = 0.85f),
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                HeroPill(weather.band.icon, weather.band.name() + " · " + weather.band.labelWithUnit(unit))
                HeroPill(null, stringResource(R.string.weather_high_low, degrees(unit, weather.highC), degrees(unit, weather.lowC)))
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier.size(32.dp).clip(CircleShape).background(text.copy(alpha = 0.14f)).pressable(onClick = onRefresh),
                    contentAlignment = Alignment.Center,
                ) {
                    if (refreshing) CircularProgressIndicator(color = text, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    else Icon(Icons.Rounded.Refresh, stringResource(R.string.action_retry), tint = text, modifier = Modifier.size(17.dp))
                }
            }
            if (failed) {
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.weather_failed), style = ClosetType.caption, color = text.copy(alpha = 0.7f))
            }
        }
    }
}

@Composable
private fun HeroPill(icon: ImageVector?, text: String) {
    val color = ClosetTheme.colors.heroText
    Row(
        Modifier
            .height(30.dp)
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.20f), RoundedCornerShape(50))
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = color, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(5.dp))
        }
        Text(text, style = ClosetType.caption, color = color, maxLines = 1)
    }
}

@Composable
private fun ManualConditions(
    state: TodayUiState,
    onPick: (TemperatureBand) -> Unit,
    onTurnOn: () -> Unit,
    onAddPlace: () -> Unit,
    onRetry: () -> Unit,
) {
    val c = ClosetTheme.colors
    val ws = state.weatherState
    SectionCard(padding = 18.dp) {
        val noPlace = state.weatherEnabled && ws is WeatherState.NoPlace
        Text(
            stringResource(if (noPlace) R.string.weather_no_place_title else R.string.weather_manual_title),
            style = ClosetType.section,
            color = c.text,
        )
        Spacer(Modifier.height(4.dp))
        val body = when {
            !state.weatherEnabled -> stringResource(R.string.weather_manual_body)
            noPlace -> stringResource(R.string.weather_no_place_body)
            ws is WeatherState.Loading -> stringResource(R.string.weather_loading)
            ws is WeatherState.Failed -> stringResource(R.string.weather_failed)
            else -> stringResource(R.string.weather_manual_body)
        }
        Text(body, style = ClosetType.body, color = c.text2)
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TemperatureBand.entries.forEach { b ->
                SelectTile(b.label(state.unit), b.icon, state.manualBand == b, { onPick(b) }, Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(12.dp))
        val (icon, label, action) = when {
            !state.weatherEnabled -> Triple(Icons.Rounded.CloudQueue, stringResource(R.string.weather_turn_on), onTurnOn)
            noPlace -> Triple(Icons.Rounded.AddLocationAlt, stringResource(R.string.places_add), onAddPlace)
            ws is WeatherState.Loading -> Triple(null, null, {})
            else -> Triple(Icons.Rounded.Refresh, stringResource(R.string.action_retry), onRetry)
        }
        if (label != null) {
            Row(
                Modifier.clip(RoundedCornerShape(12.dp)).pressable(onClick = action).padding(vertical = 6.dp, horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (icon != null) Icon(icon, null, tint = c.accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(7.dp))
                Text(label, style = ClosetType.bodyStrong, color = c.accent)
            }
        } else {
            CircularProgressIndicator(color = c.accent, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun PickCard(
    outfit: OutfitSummary,
    fits: Boolean,
    wornToday: Boolean,
    canShuffle: Boolean,
    onWear: () -> Unit,
    onShuffle: () -> Unit,
    onOpen: () -> Unit,
) {
    val c = ClosetTheme.colors
    val shape = RoundedCornerShape(28.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .height(318.dp)
            .softShadow(shape, 18.dp)
            .clip(shape)
            .pressable(scaleDown = 0.98f, onClick = onOpen),
    ) {
        OutfitPhoto(outfit.coverFile, Modifier.fillMaxSize())
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(0.35f to Color.Transparent, 1f to c.photoScrim)),
        )
        if (fits) {
            Row(
                Modifier
                    .padding(14.dp)
                    .height(30.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.92f))
                    .padding(horizontal = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = Color(0xFF151515), modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(5.dp))
                Text(stringResource(R.string.today_fits), style = ClosetType.caption, color = Color(0xFF151515))
            }
        }
        Column(Modifier.align(Alignment.BottomStart).padding(18.dp)) {
            Text(
                outfit.name.ifBlank { stringResource(R.string.outfit_untitled) },
                style = ClosetType.headline.copy(fontSize = 26.sp, lineHeight = 30.sp),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val last = outfit.lastWorn?.let { stringResource(R.string.today_last_worn, relativeDay(it).lowercaseFirst()) }
                ?: stringResource(R.string.today_never_worn)
            Text(
                last + if (outfit.rating > 0) " · ★ ${formatStars(outfit.rating)}" else "",
                style = ClosetType.label,
                color = Color.White.copy(alpha = 0.82f),
            )
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (wornToday) Color.White.copy(alpha = 0.18f) else c.surfaceCta())
                        .pressable(onClick = onWear),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val fg = if (wornToday) Color.White else c.onSurfaceCta()
                    Icon(Icons.Rounded.Check, null, tint = fg, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(7.dp))
                    Text(
                        stringResource(if (wornToday) R.string.today_worn else R.string.today_wear_this),
                        style = ClosetType.bodyStrong,
                        color = fg,
                    )
                }
                if (canShuffle) {
                    Spacer(Modifier.width(8.dp))
                    GlassIconButton(Icons.Rounded.Shuffle, stringResource(R.string.today_shuffle), onShuffle, size = 48.dp, shape = RoundedCornerShape(16.dp))
                }
                Spacer(Modifier.width(8.dp))
                GlassIconButton(Icons.Rounded.NorthEast, stringResource(R.string.today_open), onOpen, size = 48.dp, shape = RoundedCornerShape(16.dp))
            }
        }
    }
}

/** Light call-to-action on top of a photo: ivory for Wine, white for Ocean. */
private fun com.mycloset.ui.theme.ClosetColors.surfaceCta(): Color = if (isDark) text else Color.White
private fun com.mycloset.ui.theme.ClosetColors.onSurfaceCta(): Color = if (isDark) background else text

private fun String.lowercaseFirst(): String = replaceFirstChar { it.lowercase(Locale.getDefault()) }

@Composable
private fun MiniCard(outfit: OutfitSummary, onClick: () -> Unit) {
    val c = ClosetTheme.colors
    val shape = RoundedCornerShape(18.dp)
    Column(Modifier.width(108.dp).pressable(scaleDown = 0.96f, onClick = onClick)) {
        Box(Modifier.fillMaxWidth().height(144.dp).softShadow(shape, 8.dp).clip(shape)) {
            OutfitPhoto(outfit.coverFile, Modifier.fillMaxSize(), thumbnail = true)
        }
        Spacer(Modifier.height(7.dp))
        Text(
            outfit.name.ifBlank { stringResource(R.string.outfit_untitled) },
            style = ClosetType.cardTitle.copy(fontSize = 12.5.sp),
            color = c.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            outfit.lastWorn?.let { relativeDay(it) } ?: stringResource(R.string.today_never_worn),
            style = ClosetType.caption,
            color = c.text3,
            maxLines = 1,
        )
    }
}
