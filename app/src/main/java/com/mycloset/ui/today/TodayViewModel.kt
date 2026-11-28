package com.mycloset.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mycloset.data.OutfitRepository
import com.mycloset.data.PlaceRepository
import com.mycloset.data.SettingsRepository
import com.mycloset.data.SortOrder
import com.mycloset.data.TempUnit
import com.mycloset.data.Weather
import com.mycloset.data.WeatherRepository
import com.mycloset.data.WeatherState
import com.mycloset.data.model.OutfitSummary
import com.mycloset.data.model.Season
import com.mycloset.data.model.TemperatureBand
import com.mycloset.domain.OutfitPicker
import com.mycloset.domain.sortedBy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class TodayUiState(
    val loading: Boolean = true,
    val hasOutfits: Boolean = false,
    val weatherEnabled: Boolean = false,
    val weatherState: WeatherState = WeatherState.Off,
    /** Latest reading, even while a refresh is running or after one failed. */
    val weather: Weather? = null,
    val manualBand: TemperatureBand? = null,
    val band: TemperatureBand? = null,
    val season: Season = Season.of(LocalDate.now()),
    val pick: OutfitSummary? = null,
    val pickFits: Boolean = false,
    val pickWornToday: Boolean = false,
    val canShuffle: Boolean = false,
    val rested: List<OutfitSummary> = emptyList(),
    val unit: TempUnit = TempUnit.CELSIUS,
    val placeName: String? = null,
)

class TodayViewModel(
    private val repo: OutfitRepository,
    private val settings: SettingsRepository,
    private val weather: WeatherRepository,
    places: PlaceRepository,
) : ViewModel() {

    /** The pick stays put once shown or worn, until the user shuffles or changes conditions. */
    private val pinned = MutableStateFlow<Long?>(null)
    private var ranked: List<OutfitSummary> = emptyList()

    val state: StateFlow<TodayUiState> =
        combine(repo.outfits, settings.settings, weather.state, pinned, places.places) { outfits, s, w, pin, saved ->
            val today = LocalDate.now()
            val reading = when (w) {
                is WeatherState.Ready -> w.weather
                is WeatherState.Loading -> w.last
                is WeatherState.Failed -> w.last
                else -> null
            }?.takeIf { s.weatherEnabled }
            val manual = s.manualBandFor(today)
            val band = reading?.band ?: manual
            val season = Season.of(today, reading?.southernHemisphere == true)
            ranked = OutfitPicker.rank(outfits, band, season, today)
            val wornToday = outfits.firstOrNull { it.lastWorn == today }
            val pick = outfits.firstOrNull { it.id == pin } ?: wornToday ?: ranked.firstOrNull()
            TodayUiState(
                loading = false,
                hasOutfits = outfits.isNotEmpty(),
                weatherEnabled = s.weatherEnabled,
                weatherState = w,
                weather = reading,
                manualBand = manual,
                band = band,
                season = season,
                pick = pick,
                pickFits = pick != null && OutfitPicker.fitsExactly(pick, band, season),
                pickWornToday = pick?.lastWorn == today,
                canShuffle = ranked.size > 1,
                rested = outfits.sortedBy(SortOrder.LAST_WORN).filter { it.id != pick?.id }.take(10),
                unit = s.unit,
                placeName = (saved.firstOrNull { it.id == s.activePlaceId } ?: saved.firstOrNull())?.name,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayUiState())

    fun shuffle() {
        val list = ranked
        if (list.isEmpty()) return
        val index = list.indexOfFirst { it.id == state.value.pick?.id }
        pinned.value = list[(index + 1).mod(list.size)].id
    }

    fun toggleWear(id: Long) {
        pinned.value = id
        viewModelScope.launch { repo.toggleWornToday(id) }
    }

    fun setManualBand(band: TemperatureBand) {
        val current = state.value.manualBand
        settings.setManualBand(if (current == band) null else band, LocalDate.now())
        pinned.value = null
    }

    fun refreshWeather(force: Boolean = false) = weather.refresh(force)

    fun enableWeather() {
        settings.setWeatherEnabled(true)
        weather.refresh(force = true)
    }
}
