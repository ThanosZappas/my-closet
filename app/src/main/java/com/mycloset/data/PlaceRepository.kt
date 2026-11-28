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
import androidx.core.location.LocationManagerCompat
import com.mycloset.data.db.PlaceDao
import com.mycloset.data.db.PlaceEntity
import com.mycloset.data.model.Place
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToLong

/** A city from the geocoding search, or the phone's own approximate position. */
data class PlaceCandidate(val name: String, val detail: String?, val latitude: Double, val longitude: Double)

/**
 * Saved weather places. A place is stored once, so weather never needs the phone's location
 * again: either from a one-off approximate fix or from a city search (Open-Meteo geocoding,
 * free, no key, no location permission).
 */
class PlaceRepository(private val context: Context, private val dao: PlaceDao) {

    val places: Flow<List<Place>> = dao.observeAll().map { list -> list.map { it.toPlace() } }

    suspend fun get(id: Long): Place? = dao.get(id)?.toPlace()

    suspend fun first(): Place? = dao.first()?.toPlace()

    suspend fun add(candidate: PlaceCandidate, name: String): Long = dao.insert(
        PlaceEntity(
            name = name.trim().ifEmpty { candidate.name },
            detail = candidate.detail,
            latitude = candidate.latitude.roundTo2(),
            longitude = candidate.longitude.roundTo2(),
            createdAt = System.currentTimeMillis(),
        ),
    )

    suspend fun rename(id: Long, name: String) = dao.rename(id, name.trim())

    suspend fun delete(id: Long) = dao.delete(id)

    suspend fun search(query: String): List<PlaceCandidate> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.length < 2) return@withContext emptyList()
        val language = if (Locale.getDefault().language == "el") "el" else "en"
        val url = URL(
            "https://geocoding-api.open-meteo.com/v1/search?count=8&format=json" +
                "&language=$language&name=" + URLEncoder.encode(q, "UTF-8"),
        )
        val body = httpGet(url)
        val results = JSONObject(body).optJSONArray("results") ?: return@withContext emptyList()
        (0 until results.length()).map { i ->
            val r = results.getJSONObject(i)
            val detail = listOfNotNull(
                r.optString("admin1").takeIf { it.isNotBlank() },
                r.optString("country").takeIf { it.isNotBlank() },
            ).joinToString(", ").ifBlank { null }
            PlaceCandidate(r.getString("name"), detail, r.getDouble("latitude"), r.getDouble("longitude"))
        }
    }

    fun hasLocationPermission(): Boolean = ContextCompat.checkSelfPermission(
        context, Manifest.permission.ACCESS_COARSE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED

    /** One approximate fix, named after the town when the phone can tell. Null if unavailable. */
    suspend fun currentLocation(): PlaceCandidate? {
        val location = runCatching { locate() }.getOrNull() ?: return null
        val address = withContext(Dispatchers.IO) {
            runCatching {
                if (!Geocoder.isPresent()) null
                else @Suppress("DEPRECATION") Geocoder(context).getFromLocation(location.latitude, location.longitude, 1)?.firstOrNull()
            }.getOrNull()
        }
        val town = address?.let { it.locality ?: it.subAdminArea ?: it.adminArea }
        val detail = address?.let { listOfNotNull(it.adminArea, it.countryName).distinct().joinToString(", ") }?.ifBlank { null }
        return PlaceCandidate(town ?: "", detail, location.latitude, location.longitude)
    }

    @SuppressLint("MissingPermission")
    private suspend fun locate(): Location? {
        if (!hasLocationPermission()) return null
        val lm = context.getSystemService(LocationManager::class.java) ?: return null
        val providers = listOf(
            LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER, LocationManager.PASSIVE_PROVIDER,
        ).filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }
        val last = providers.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }
        if (last != null && System.currentTimeMillis() - last.time < 30 * 60 * 1000L) return last
        val provider = providers.firstOrNull { it != LocationManager.PASSIVE_PROVIDER } ?: return last
        val fresh = withTimeoutOrNull(15_000) {
            suspendCancellableCoroutine<Location?> { cont ->
                val signal = CancellationSignal()
                cont.invokeOnCancellation { signal.cancel() }
                LocationManagerCompat.getCurrentLocation(lm, provider, signal, ContextCompat.getMainExecutor(context)) {
                    if (cont.isActive) cont.resume(it)
                }
            }
        }
        return fresh ?: last
    }

    private fun PlaceEntity.toPlace() = Place(id, name, detail, latitude, longitude)

    private fun Double.roundTo2(): Double = (this * 100).roundToLong() / 100.0
}

internal fun httpGet(url: URL): String {
    val conn = (url.openConnection() as HttpURLConnection).apply {
        connectTimeout = 10_000
        readTimeout = 10_000
        setRequestProperty("Accept", "application/json")
    }
    try {
        check(conn.responseCode == 200) { "HTTP ${conn.responseCode}" }
        return conn.inputStream.bufferedReader().use { it.readText() }
    } finally {
        conn.disconnect()
    }
}
