package dev.simplelauncher

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToInt

data class Weather(
    val temperature: Int,
    val unit: String,
    val description: String,
    val place: String?,
    val fetchedAt: Long,
)

/**
 * Current weather from Open-Meteo (free, no API key), for the device's coarse location.
 * The last result is cached so the home screen shows something instantly.
 */
class WeatherRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences("weather", Context.MODE_PRIVATE)

    fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    fun cached(): Weather? {
        if (!prefs.contains("temp")) return null
        return Weather(
            temperature = prefs.getInt("temp", 0),
            unit = prefs.getString("unit", "°") ?: "°",
            description = prefs.getString("desc", "") ?: "",
            place = prefs.getString("place", null),
            fetchedAt = prefs.getLong("at", 0),
        )
    }

    suspend fun fetch(): Weather? = withContext(Dispatchers.IO) {
        val location = currentLocation() ?: return@withContext null
        val fahrenheit = Locale.getDefault().country in setOf("US", "LR", "MM", "BS", "BZ", "KY", "PW")
        val url = URL(
            "https://api.open-meteo.com/v1/forecast" +
                "?latitude=%.3f&longitude=%.3f".format(Locale.US, location.latitude, location.longitude) +
                "&current=temperature_2m,weather_code,is_day" +
                (if (fahrenheit) "&temperature_unit=fahrenheit" else "")
        )
        val json = runCatching {
            val conn = url.openConnection() as HttpURLConnection
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            try {
                conn.inputStream.bufferedReader().use { it.readText() }
            } finally {
                conn.disconnect()
            }
        }.getOrNull() ?: return@withContext null

        val current = runCatching { JSONObject(json).getJSONObject("current") }.getOrNull()
            ?: return@withContext null
        val weather = Weather(
            temperature = current.getDouble("temperature_2m").roundToInt(),
            unit = if (fahrenheit) "°F" else "°C",
            description = describe(current.getInt("weather_code"), current.optInt("is_day", 1) == 1),
            place = placeName(location),
            fetchedAt = System.currentTimeMillis(),
        )
        prefs.edit()
            .putInt("temp", weather.temperature)
            .putString("unit", weather.unit)
            .putString("desc", weather.description)
            .putString("place", weather.place)
            .putLong("at", weather.fetchedAt)
            .apply()
        weather
    }

    @SuppressLint("MissingPermission")
    private suspend fun currentLocation(): Location? {
        if (!hasLocationPermission()) return null
        val lm = context.getSystemService(LocationManager::class.java) ?: return null
        val providers = listOf(
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER,
            LocationManager.GPS_PROVIDER,
        ).filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }

        val lastKnown = providers
            .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
        if (lastKnown != null && System.currentTimeMillis() - lastKnown.time < 3 * 60 * 60 * 1000) {
            return lastKnown
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val provider = providers.firstOrNull { it != LocationManager.PASSIVE_PROVIDER }
            if (provider != null) {
                val fresh = withTimeoutOrNull(15_000) {
                    suspendCancellableCoroutine<Location?> { cont ->
                        val signal = android.os.CancellationSignal()
                        cont.invokeOnCancellation { signal.cancel() }
                        lm.getCurrentLocation(provider, signal, context.mainExecutor) { cont.resume(it) }
                    }
                }
                if (fresh != null) return fresh
            }
        }
        return lastKnown
    }

    @Suppress("DEPRECATION")
    private fun placeName(location: Location): String? = runCatching {
        if (!Geocoder.isPresent()) return null
        Geocoder(context, Locale.getDefault())
            .getFromLocation(location.latitude, location.longitude, 1)
            ?.firstOrNull()
            ?.let { it.locality ?: it.subAdminArea ?: it.adminArea }
    }.getOrNull()

    /** WMO weather interpretation codes, as used by Open-Meteo. */
    private fun describe(code: Int, isDay: Boolean): String = when (code) {
        0 -> if (isDay) "sunny" else "clear"
        1 -> if (isDay) "mostly sunny" else "mostly clear"
        2 -> "partly cloudy"
        3 -> "overcast"
        45, 48 -> "foggy"
        51, 53, 55 -> "drizzle"
        56, 57 -> "freezing drizzle"
        61 -> "light rain"
        63 -> "rain"
        65 -> "heavy rain"
        66, 67 -> "freezing rain"
        71 -> "light snow"
        73 -> "snow"
        75 -> "heavy snow"
        77 -> "snow grains"
        80, 81 -> "rain showers"
        82 -> "heavy showers"
        85, 86 -> "snow showers"
        95 -> "thunderstorm"
        96, 99 -> "thunderstorm with hail"
        else -> ""
    }
}
