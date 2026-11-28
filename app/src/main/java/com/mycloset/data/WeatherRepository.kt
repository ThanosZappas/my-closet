package com.mycloset.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.location.LocationManagerCompat
import com.mycloset.data.model.TemperatureBand
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.coroutines.resume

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
    val tempC: Double,
    val feelsC: Double,
    val highC: Double,
    val lowC: Double,
    val condition: WeatherCondition,
    val isDay: Boolean,
    val place: String?,
    val southernHemisphere: Boolean,
    val fetchedAt: Long,
) {
    val band: TemperatureBand get() = TemperatureBand.forCelsius(tempC)
}

sealed interface WeatherState {
    data object Off : WeatherState
    data object NeedsPermission : WeatherState
    data class Loading(val last: Weather?) : WeatherState
    data class Ready(val weather: Weather) : WeatherState
    data class Failed(val last: Weather?, val noLocation: Boolean) : WeatherState
}

/**
 * Optional live weather from Open-Meteo (free, no key). Only runs when the user turned it on;
 * sends coordinates rounded to ~1 km, and caches the last reading for offline starts.
 */
class WeatherRepository(
    private val context: Context,
    private val settings: SettingsRepository,
    private val scope: CoroutineScope,
) {
    private val prefs = context.getSharedPreferences("weather", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow<WeatherState>(WeatherState.Off)
    val state: StateFlow<WeatherState> = _state.asStateFlow()
    private var job: Job? = null

    fun hasPermission(): Boolean = ContextCompat.checkSelfPermission(
        context, Manifest.permission.ACCESS_COARSE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED

    fun refresh(force: Boolean = false) {
        if (!settings.settings.value.weatherEnabled) {
            _state.value = WeatherState.Off
            return
        }
        if (!hasPermission()) {
            _state.value = WeatherState.NeedsPermission
            return
        }
        val cached = readCache()
        if (!force && cached != null && System.currentTimeMillis() - cached.fetchedAt < STALE_MS) {
            _state.value = WeatherState.Ready(cached)
            return
        }
        if (job?.isActive == true) return
        _state.value = WeatherState.Loading(cached)
        job = scope.launch {
            val location = runCatching { currentLocation() }.getOrNull()
            if (location == null) {
                _state.value = WeatherState.Failed(cached, noLocation = true)
                return@launch
            }
            val fresh = runCatching { fetch(location) }.getOrNull()
            _state.value = if (fresh != null) {
                writeCache(fresh)
                WeatherState.Ready(fresh)
            } else {
                WeatherState.Failed(cached, noLocation = false)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun currentLocation(): Location? {
        val lm = context.getSystemService(LocationManager::class.java) ?: return null
        val providers = listOf(
            LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER, LocationManager.PASSIVE_PROVIDER,
        ).filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }
        val last = providers.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
        if (last != null && System.currentTimeMillis() - last.time < STALE_MS) return last
        val provider = providers.firstOrNull { it != LocationManager.PASSIVE_PROVIDER } ?: return last
        val fresh = withTimeoutOrNull(15_000) {
            suspendCancellableCoroutine<Location?> { cont ->
                val signal = CancellationSignal()
                cont.invokeOnCancellation { signal.cancel() }
                LocationManagerCompat.getCurrentLocation(
                    lm, provider, signal, ContextCompat.getMainExecutor(context),
                ) { location -> if (cont.isActive) cont.resume(location) }
            }
        }
        return fresh ?: last
    }

    private suspend fun fetch(location: Location): Weather = withContext(Dispatchers.IO) {
        val lat = location.latitude
        val lon = location.longitude
        val url = URL(
            String.format(
                Locale.US,
                "https://api.open-meteo.com/v1/forecast?latitude=%.2f&longitude=%.2f" +
                    "&current=temperature_2m,apparent_temperature,weather_code,is_day" +
                    "&daily=temperature_2m_max,temperature_2m_min&timezone=auto&forecast_days=1",
                lat, lon,
            ),
        )
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("Accept", "application/json")
        }
        val body = try {
            check(conn.responseCode == 200) { "HTTP ${conn.responseCode}" }
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
        val json = JSONObject(body)
        val current = json.getJSONObject("current")
        val daily = json.getJSONObject("daily")
        Weather(
            tempC = current.getDouble("temperature_2m"),
            feelsC = current.getDouble("apparent_temperature"),
            highC = daily.getJSONArray("temperature_2m_max").getDouble(0),
            lowC = daily.getJSONArray("temperature_2m_min").getDouble(0),
            condition = WeatherCondition.fromCode(current.getInt("weather_code")),
            isDay = current.optInt("is_day", 1) == 1,
            place = placeName(lat, lon),
            southernHemisphere = lat < 0,
            fetchedAt = System.currentTimeMillis(),
        )
    }

    private fun placeName(lat: Double, lon: Double): String? = runCatching {
        if (!Geocoder.isPresent()) return null
        @Suppress("DEPRECATION")
        Geocoder(context).getFromLocation(lat, lon, 1)?.firstOrNull()
            ?.let { it.locality ?: it.subAdminArea ?: it.adminArea }
    }.getOrNull()

    private fun readCache(): Weather? {
        if (!prefs.contains("fetchedAt")) return null
        return runCatching {
            Weather(
                tempC = prefs.getFloat("temp", 0f).toDouble(),
                feelsC = prefs.getFloat("feels", 0f).toDouble(),
                highC = prefs.getFloat("high", 0f).toDouble(),
                lowC = prefs.getFloat("low", 0f).toDouble(),
                condition = WeatherCondition.valueOf(prefs.getString("condition", null)!!),
                isDay = prefs.getBoolean("isDay", true),
                place = prefs.getString("place", null),
                southernHemisphere = prefs.getBoolean("south", false),
                fetchedAt = prefs.getLong("fetchedAt", 0),
            )
        }.getOrNull()
    }

    private fun writeCache(w: Weather) = prefs.edit {
        putFloat("temp", w.tempC.toFloat())
        putFloat("feels", w.feelsC.toFloat())
        putFloat("high", w.highC.toFloat())
        putFloat("low", w.lowC.toFloat())
        putString("condition", w.condition.name)
        putBoolean("isDay", w.isDay)
        putString("place", w.place)
        putBoolean("south", w.southernHemisphere)
        putLong("fetchedAt", w.fetchedAt)
    }

    private companion object {
        const val STALE_MS = 30 * 60 * 1000L
    }
}
