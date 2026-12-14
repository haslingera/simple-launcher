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
import android.text.format.DateFormat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToInt

data class HourForecast(val label: String, val temperature: Int, val code: Int = 3, val isDay: Boolean = true)
data class DayForecast(val label: String, val description: String, val high: Int, val low: Int, val code: Int = 3)

data class Weather(
    val temperature: Int,
    val unit: String,
    val description: String,
    val code: Int,
    val isDay: Boolean,
    val place: String?,
    val fetchedAt: Long,
    /** The next hours, starting with "Now". */
    val hours: List<HourForecast> = emptyList(),
    /** Today and the following days. */
    val days: List<DayForecast> = emptyList(),
)

/**
 * Current weather and a short forecast from Open-Meteo (free, no API key), for the device's
 * coarse location. The last response is cached so the home screen shows something instantly.
 */
class WeatherRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences("weather", Context.MODE_PRIVATE)

    fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    fun cached(): Weather? {
        val json = prefs.getString("json", null) ?: return null
        return parse(
            json,
            fahrenheit = prefs.getBoolean("f", false),
            place = prefs.getString("place", null),
            at = prefs.getLong("at", 0),
        )
    }

    suspend fun fetch(): Weather? = withContext(Dispatchers.IO) {
        val location = currentLocation() ?: return@withContext null
        val fahrenheit = Locale.getDefault().country in setOf("US", "LR", "MM", "BS", "BZ", "KY", "PW")
        val url = URL(
            "https://api.open-meteo.com/v1/forecast" +
                "?latitude=%.3f&longitude=%.3f".format(Locale.US, location.latitude, location.longitude) +
                "&current=temperature_2m,weather_code,is_day" +
                "&hourly=temperature_2m,weather_code,is_day" +
                "&daily=weather_code,temperature_2m_max,temperature_2m_min" +
                "&forecast_days=6&timezone=auto" +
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

        val place = placeName(location)
        val at = System.currentTimeMillis()
        val weather = parse(json, fahrenheit, place, at) ?: return@withContext null
        prefs.edit()
            .putString("json", json)
            .putBoolean("f", fahrenheit)
            .putString("place", place)
            .putLong("at", at)
            .apply()
        weather
    }

    private fun parse(json: String, fahrenheit: Boolean, place: String?, at: Long): Weather? = runCatching {
        val root = JSONObject(json)
        val current = root.getJSONObject("current")
        val code = current.getInt("weather_code")
        val isDay = current.optInt("is_day", 1) == 1
        val locale = Locale.getDefault()

        // Hours: from the current hour on (times are local, "2026-12-10T14:00").
        val hours = mutableListOf<HourForecast>()
        root.optJSONObject("hourly")?.let { h ->
            val times = h.getJSONArray("time")
            val temps = h.getJSONArray("temperature_2m")
            // Older cached readings have no codes per hour: those show the current weather.
            val hourCodes = h.optJSONArray("weather_code")
            val hourDay = h.optJSONArray("is_day")
            val nowHour = current.getString("time").take(13) // "2026-12-10T13"
            val hourFormat = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "j"), locale)
            var first = -1
            for (i in 0 until times.length()) if (times.getString(i).take(13) >= nowHour) { first = i; break }
            if (first >= 0) for (i in first until minOf(first + 6, times.length())) {
                val label = if (i == first) context.getString(R.string.weather_now) else LocalDateTime.parse(times.getString(i)).format(hourFormat)
                val isNow = i == first
                hours += HourForecast(
                    label = label,
                    temperature = if (isNow) current.getDouble("temperature_2m").roundToInt() else temps.getDouble(i).roundToInt(),
                    code = if (isNow || hourCodes == null) current.getInt("weather_code") else hourCodes.getInt(i),
                    isDay = if (isNow || hourDay == null) current.optInt("is_day", 1) == 1 else hourDay.getInt(i) == 1,
                )
            }
        }

        val days = mutableListOf<DayForecast>()
        root.optJSONObject("daily")?.let { d ->
            val dates = d.getJSONArray("time")
            val codes = d.getJSONArray("weather_code")
            val highs = d.getJSONArray("temperature_2m_max")
            val lows = d.getJSONArray("temperature_2m_min")
            for (i in 0 until minOf(5, dates.length())) {
                val date = LocalDate.parse(dates.getString(i))
                val label = if (i == 0) context.getString(R.string.weather_today) else date.dayOfWeek.getDisplayName(TextStyle.FULL, locale)
                days += DayForecast(
                    label = label.replaceFirstChar { it.titlecase(locale) },
                    description = describe(codes.getInt(i), true).replaceFirstChar { it.titlecase(locale) },
                    high = highs.getDouble(i).roundToInt(),
                    low = lows.getDouble(i).roundToInt(),
                    code = codes.getInt(i),
                )
            }
        }

        Weather(
            temperature = current.getDouble("temperature_2m").roundToInt(),
            unit = if (fahrenheit) "°F" else "°C",
            description = describe(code, isDay),
            code = code,
            isDay = isDay,
            place = place,
            fetchedAt = at,
            hours = hours,
            days = days,
        )
    }.getOrNull()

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
    private fun describe(code: Int, isDay: Boolean): String = weatherText(code, isDay)?.let(context::getString).orEmpty()
}

/** The words for a WMO weather code (as used by Open-Meteo), or null for an unknown code. */
fun weatherText(code: Int, isDay: Boolean): Int? = when (code) {
    0 -> if (isDay) R.string.weather_sunny else R.string.weather_clear
    1 -> if (isDay) R.string.weather_mostly_sunny else R.string.weather_mostly_clear
    2 -> R.string.weather_partly_cloudy
    3 -> R.string.weather_overcast
    45, 48 -> R.string.weather_foggy
    51, 53, 55 -> R.string.weather_drizzle
    56, 57 -> R.string.weather_icy_drizzle
    61 -> R.string.weather_light_rain
    63 -> R.string.weather_rain
    65 -> R.string.weather_heavy_rain
    66, 67 -> R.string.weather_freezing_rain
    71 -> R.string.weather_light_snow
    73 -> R.string.weather_snow
    75 -> R.string.weather_heavy_snow
    77 -> R.string.weather_snow_grains
    80, 81 -> R.string.weather_rain_showers
    82 -> R.string.weather_heavy_showers
    85, 86 -> R.string.weather_snow_showers
    95 -> R.string.weather_thunderstorm
    96, 99 -> R.string.weather_hailstorm
    else -> null
}
