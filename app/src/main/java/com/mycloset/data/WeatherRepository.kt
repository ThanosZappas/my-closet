package com.mycloset.data

import android.content.Context
import androidx.core.content.edit
import com.mycloset.data.model.Place
import com.mycloset.data.model.TemperatureBand
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL
import java.util.Locale

enum class WeatherCondition {
    CLEAR, PARTLY_CLOUDY, CLOUDY, FOG, DRIZZLE, RAIN, SNOW, THUNDER;

    companion object {
        /** WMO weather interpretation codes, as returned by Open-Meteo. */
        fun fromCode(code: Int): WeatherCondition = when (code) {
            0 -> CLEAR
            1, 2 -> PARTLY_CLOUDY
            3 -> CLOUDY
            45, 48 -> FOG
            in 51..57 -> DRIZZLE
            in 61..67, in 80..82 -> RAIN
            in 71..77, 85, 86 -> SNOW
            in 95..99 -> THUNDER
            else -> CLOUDY
        }
    }
}

data class Weather(
    val placeId: Long,
    val tempC: Double,
    val feelsC: Double,
    val highC: Double,
    val lowC: Double,
    val condition: WeatherCondition,
    val isDay: Boolean,
    val southernHemisphere: Boolean,
    val fetchedAt: Long,
) {
    val band: TemperatureBand get() = TemperatureBand.forCelsius(tempC)
}

sealed interface WeatherState {
    data object Off : WeatherState
    /** Live weather is on, but no place has been saved yet. */
    data object NoPlace : WeatherState
    data class Loading(val last: Weather?) : WeatherState
    data class Ready(val weather: Weather) : WeatherState
    data class Failed(val last: Weather?) : WeatherState
}

/**
 * Optional live weather from Open-Meteo (free, no key) for the chosen saved place. Only runs
 * when the user turned it on, and caches the last reading for offline starts.
 */
class WeatherRepository(
    context: Context,
    private val settings: SettingsRepository,
    private val places: PlaceRepository,
    private val scope: CoroutineScope,
) {
    private val prefs = context.getSharedPreferences("weather", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow<WeatherState>(WeatherState.Off)
    val state: StateFlow<WeatherState> = _state.asStateFlow()
    private var job: Job? = null

    fun refresh(force: Boolean = false) {
        if (!settings.settings.value.weatherEnabled) {
            job?.cancel()
            _state.value = WeatherState.Off
            return
        }
        if (!force && job?.isActive == true) return
        job?.cancel()
        job = scope.launch {
            val place = activePlace()
            if (place == null) {
                _state.value = WeatherState.NoPlace
                return@launch
            }
            val cached = readCache()?.takeIf { it.placeId == place.id }
            if (!force && cached != null && System.currentTimeMillis() - cached.fetchedAt < STALE_MS) {
                _state.value = WeatherState.Ready(cached)
                return@launch
            }
            _state.value = WeatherState.Loading(cached)
            val fresh = runCatching { fetch(place) }.getOrNull()
            _state.value = if (fresh != null) {
                writeCache(fresh)
                WeatherState.Ready(fresh)
            } else {
                WeatherState.Failed(cached)
            }
        }
    }

    /** The chosen place, or the first saved one when the choice was deleted. */
    private suspend fun activePlace(): Place? {
        settings.settings.value.activePlaceId?.let { id -> places.get(id)?.let { return it } }
        return places.first()?.also { settings.setActivePlace(it.id) }
    }

    private suspend fun fetch(place: Place): Weather = withContext(Dispatchers.IO) {
        val url = URL(
            String.format(
                Locale.US,
                "https://api.open-meteo.com/v1/forecast?latitude=%.2f&longitude=%.2f" +
                    "&current=temperature_2m,apparent_temperature,weather_code,is_day" +
                    "&daily=temperature_2m_max,temperature_2m_min&timezone=auto&forecast_days=1",
                place.latitude, place.longitude,
            ),
        )
        val json = JSONObject(httpGet(url))
        val current = json.getJSONObject("current")
        val daily = json.getJSONObject("daily")
        Weather(
            placeId = place.id,
            tempC = current.getDouble("temperature_2m"),
            feelsC = current.getDouble("apparent_temperature"),
            highC = daily.getJSONArray("temperature_2m_max").getDouble(0),
            lowC = daily.getJSONArray("temperature_2m_min").getDouble(0),
            condition = WeatherCondition.fromCode(current.getInt("weather_code")),
            isDay = current.optInt("is_day", 1) == 1,
            southernHemisphere = place.latitude < 0,
            fetchedAt = System.currentTimeMillis(),
        )
    }

    private fun readCache(): Weather? {
        if (!prefs.contains("placeId")) return null
        return runCatching {
            Weather(
                placeId = prefs.getLong("placeId", -1),
                tempC = prefs.getFloat("temp", 0f).toDouble(),
                feelsC = prefs.getFloat("feels", 0f).toDouble(),
                highC = prefs.getFloat("high", 0f).toDouble(),
                lowC = prefs.getFloat("low", 0f).toDouble(),
                condition = WeatherCondition.valueOf(prefs.getString("condition", null)!!),
                isDay = prefs.getBoolean("isDay", true),
                southernHemisphere = prefs.getBoolean("south", false),
                fetchedAt = prefs.getLong("fetchedAt", 0),
            )
        }.getOrNull()
    }

    private fun writeCache(w: Weather) = prefs.edit {
        putLong("placeId", w.placeId)
        putFloat("temp", w.tempC.toFloat())
        putFloat("feels", w.feelsC.toFloat())
        putFloat("high", w.highC.toFloat())
        putFloat("low", w.lowC.toFloat())
        putString("condition", w.condition.name)
        putBoolean("isDay", w.isDay)
        putBoolean("south", w.southernHemisphere)
        putLong("fetchedAt", w.fetchedAt)
    }

    private companion object {
        const val STALE_MS = 30 * 60 * 1000L
    }
}
