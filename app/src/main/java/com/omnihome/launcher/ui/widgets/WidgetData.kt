package com.omnihome.launcher.ui.widgets

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import android.text.format.DateFormat
import com.omnihome.launcher.data.model.LayoutSeeder
import com.omnihome.launcher.data.model.ReadyWidgetKind
import com.omnihome.launcher.data.model.SystemTelemetry
import com.omnihome.launcher.data.model.WidgetInstance
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.util.Calendar
import java.util.Locale
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

// ------------------------------------------------------------ small options

fun WidgetInstance.opt(key: String, default: String = ""): String = options[key] ?: default

fun WidgetInstance.optBool(key: String, default: Boolean = false): Boolean =
    options[key]?.let { it == "1" } ?: default

fun WidgetInstance.optInt(key: String, default: Int): Int = options[key]?.toIntOrNull() ?: default

fun WidgetInstance.withOpt(key: String, value: String): WidgetInstance = copy(options = options + (key to value))

fun WidgetInstance.withOpt(key: String, value: Boolean): WidgetInstance = withOpt(key, if (value) "1" else "0")

/** Names of the designs a kind of widget can be drawn in. One name means there is nothing to choose. */
fun ReadyWidgetKind.variantNames(): List<String> = when (this) {
    ReadyWidgetKind.DIGITAL_CLOCK -> listOf("Classic", "Stacked", "Bold", "With seconds", "Time only", "Dot matrix")
    ReadyWidgetKind.ANALOG_CLOCK -> listOf("Classic", "Minimal", "Numbers", "Roman", "Dots", "Bold")
    ReadyWidgetKind.WORLD_CLOCK -> listOf("List", "Dials")
    ReadyWidgetKind.DATE -> listOf("Day card", "Long date", "Week strip", "Day of year")
    ReadyWidgetKind.CALENDAR_COUNTDOWN -> listOf("Days", "Days, hours, minutes", "Progress ring")
    ReadyWidgetKind.WEATHER_HOURLY -> listOf("Now and hours", "Now only", "Hour by hour")
    ReadyWidgetKind.DUAL_BATTERY -> listOf("Phone and earbuds", "Phone ring", "Bar", "Big number")
    ReadyWidgetKind.STEP_RINGS -> listOf("Ring", "Bar", "Big number", "Weekly")
    ReadyWidgetKind.MUSIC_VISUALIZER -> listOf("Row", "Cover")
    ReadyWidgetKind.SUN_TIMES -> listOf("Arc", "Times")
    ReadyWidgetKind.TIME_PROGRESS -> listOf("Bars", "Rings")
    else -> listOf("Standard")
}

// ------------------------------------------------------------ timed widgets

/**
 * Whether a weather rule matches the latest weather telemetry.
 * Supported rules: "rain", "clear", "cloudy", "cold", "hot".
 */
fun weatherRuleMatches(rule: String, telemetry: SystemTelemetry?): Boolean {
    if (telemetry == null || !telemetry.weatherLoaded) return false
    val code = telemetry.weatherCode
    return when (rule.lowercase(Locale.US)) {
        "rain" -> code in 51..67 || code in 80..82 || code in 95..99
        "clear" -> code == 0 || code == 1
        "cloudy" -> code == 2 || code == 3 || code == 45 || code == 48
        "cold" -> telemetry.weatherTempC <= 10
        "hot" -> telemetry.weatherTempC >= 30
        else -> false
    }
}

/**
 * The design to draw right now: the widget itself, or the first enabled schedule/weather rule whose condition matches.
 * [isoDay] is 1 for Monday … 7 for Sunday.
 */
fun WidgetInstance.activeDesign(
    minuteOfDay: Int,
    isoDay: Int,
    telemetry: SystemTelemetry? = null
): WidgetInstance {
    if (timedRules.isEmpty()) return this
    val yesterday = if (isoDay == 1) 7 else isoDay - 1
    val rule = timedRules.firstOrNull { r ->
        if (!r.enabled) return@firstOrNull false
        val weatherKind = r.weatherRule.lowercase(Locale.US)
        if (weatherKind.isNotBlank() && weatherKind != "time") {
            return@firstOrNull (r.days.isEmpty() || isoDay in r.days) && weatherRuleMatches(weatherKind, telemetry)
        }
        if (r.startMinute == r.endMinute) return@firstOrNull false
        if (r.startMinute < r.endMinute) {
            minuteOfDay >= r.startMinute && minuteOfDay < r.endMinute && (r.days.isEmpty() || isoDay in r.days)
        } else {
            // runs over midnight: the part after midnight belongs to the day it started on
            (minuteOfDay >= r.startMinute && (r.days.isEmpty() || isoDay in r.days)) ||
                (minuteOfDay < r.endMinute && (r.days.isEmpty() || yesterday in r.days))
        }
    } ?: return this
    return rule.widget.copy(id = id, timedRules = emptyList())
}

fun isoDayOfWeekNow(): Int {
    val d = Calendar.getInstance().get(Calendar.DAY_OF_WEEK) // Sunday = 1
    return if (d == Calendar.SUNDAY) 7 else d - 1
}

fun minuteLabel(context: Context, minuteOfDay: Int): String {
    val h = (minuteOfDay / 60) % 24
    val m = minuteOfDay % 60
    return if (DateFormat.is24HourFormat(context)) String.format(Locale.US, "%02d:%02d", h, m)
    else String.format(Locale.US, "%d:%02d %s", if (h % 12 == 0) 12 else h % 12, m, if (h < 12) "AM" else "PM")
}

// ---------------------------------------------------------------- astronomy

class SunTimes(
    val firstLight: Long?,
    val sunrise: Long,
    val solarNoon: Long,
    val sunset: Long,
    val lastLight: Long?,
    /** End of the morning golden hour and start of the evening one. */
    val goldenMorningEnd: Long?,
    val goldenEveningStart: Long?
) {
    val dayLengthMinutes: Int get() = ((sunset - sunrise) / 60_000L).toInt()
}

private fun rad(deg: Double) = deg * PI / 180.0
private fun deg(rad: Double) = rad * 180.0 / PI
private fun julianToMillis(jd: Double): Long = ((jd - 2440587.5) * 86_400_000.0).toLong()

/**
 * Sunrise, sunset and twilight for one day, worked out on the phone with the sunrise equation.
 * Returns null where the sun does not rise or set that day (polar day or night).
 */
fun computeSunTimes(date: LocalDate, lat: Double, lon: Double, zone: ZoneId = ZoneId.systemDefault()): SunTimes? {
    fun forDay(n0: Double): Triple<Double, Double, Double> {
        val jStar = n0 - lon / 360.0
        val m = ((357.5291 + 0.98560028 * jStar) % 360.0 + 360.0) % 360.0
        val c = 1.9148 * sin(rad(m)) + 0.02 * sin(rad(2 * m)) + 0.0003 * sin(rad(3 * m))
        val lambda = ((m + c + 180.0 + 102.9372) % 360.0 + 360.0) % 360.0
        val transit = 2451545.0 + jStar + 0.0053 * sin(rad(m)) - 0.0069 * sin(rad(2 * lambda))
        val sinDec = sin(rad(lambda)) * sin(rad(23.4397))
        return Triple(transit, sinDec, cos(asin(sinDec)))
    }

    var n = (date.toEpochDay() + 2440588L - 2451545L).toDouble() + 0.0008
    var day = forDay(n)
    // far from Greenwich the nearest solar noon can fall on the neighbouring date
    repeat(2) {
        val local = Instant.ofEpochMilli(julianToMillis(day.first)).atZone(zone).toLocalDate()
        if (local.isBefore(date)) { n += 1.0; day = forDay(n) } else if (local.isAfter(date)) { n -= 1.0; day = forDay(n) }
    }
    val (transit, sinDec, cosDec) = day

    fun hourAngle(altitudeDeg: Double): Double? {
        val cosW = (sin(rad(altitudeDeg)) - sin(rad(lat)) * sinDec) / (cos(rad(lat)) * cosDec)
        if (cosW < -1.0 || cosW > 1.0) return null
        return deg(acos(cosW))
    }

    val w0 = hourAngle(-0.833) ?: return null
    val civil = hourAngle(-6.0)
    val golden = hourAngle(6.0)
    return SunTimes(
        firstLight = civil?.let { julianToMillis(transit - it / 360.0) },
        sunrise = julianToMillis(transit - w0 / 360.0),
        solarNoon = julianToMillis(transit),
        sunset = julianToMillis(transit + w0 / 360.0),
        lastLight = civil?.let { julianToMillis(transit + it / 360.0) },
        goldenMorningEnd = golden?.let { julianToMillis(transit - it / 360.0) },
        goldenEveningStart = golden?.let { julianToMillis(transit + it / 360.0) }
    )
}

class MoonInfo(
    /** 0 = new moon, 0.5 = full moon, 1 = new moon again. */
    val phase: Double,
    val illuminationPercent: Int,
    val ageDays: Double,
    val name: String,
    val daysToFull: Double,
    val daysToNew: Double
)

private const val SYNODIC_MONTH = 29.530588853

/** Moon phase from the mean lunar cycle. Good to a few hours, needs no network and no location. */
fun computeMoon(atMillis: Long = System.currentTimeMillis()): MoonInfo {
    val jd = atMillis / 86_400_000.0 + 2440587.5
    val age = (((jd - 2451550.26) % SYNODIC_MONTH) + SYNODIC_MONTH) % SYNODIC_MONTH
    val phase = age / SYNODIC_MONTH
    val lit = (1.0 - cos(2.0 * PI * phase)) / 2.0
    val name = when {
        phase < 0.03 || phase >= 0.97 -> "New moon"
        phase < 0.22 -> "Waxing crescent"
        phase < 0.28 -> "First quarter"
        phase < 0.47 -> "Waxing gibbous"
        phase < 0.53 -> "Full moon"
        phase < 0.72 -> "Waning gibbous"
        phase < 0.78 -> "Last quarter"
        else -> "Waning crescent"
    }
    val toFull = ((SYNODIC_MONTH / 2.0 - age) % SYNODIC_MONTH + SYNODIC_MONTH) % SYNODIC_MONTH
    val toNew = (SYNODIC_MONTH - age) % SYNODIC_MONTH
    return MoonInfo(phase, Math.round(lit * 100.0).toInt(), age, name, toFull, toNew)
}

const val DEFAULT_MOON_LAT = 28.6139
const val DEFAULT_MOON_LON = 77.2090

/** Local moonrise and moonset timestamps in epoch milliseconds for one calendar day, or null when absent. */
data class MoonTimes(
    val moonrise: Long?,
    val moonset: Long?
)

/** Returns telemetry lat/lon when available, otherwise falls back to New Delhi coordinates. */
fun moonLocation(context: Context): Triple<Double, Double, Boolean> =
    WidgetLiveData.location(context)?.let { Triple(it.first, it.second, false) }
        ?: Triple(DEFAULT_MOON_LAT, DEFAULT_MOON_LON, true)

/**
 * Computes offline local Moonrise and Moonset for [date] at ([lat], [lon]) using low-precision lunar ephemeris
 * with parallax, semi-diameter, and atmospheric refraction horizon correction.
 */
fun computeMoonTimes(date: LocalDate, lat: Double, lon: Double, zone: ZoneId = ZoneId.systemDefault()): MoonTimes {
    val clampedLat = lat.coerceIn(-89.9, 89.9)
    val latRad = rad(clampedLat)
    val sinLat = sin(latRad)
    val cosLat = cos(latRad)

    fun altitudeDelta(millis: Long): Double {
        val jd = millis / 86_400_000.0 + 2440587.5
        val d = jd - 2451545.0
        val t = d / 36525.0
        val l0 = 218.3164477 + 481267.88123421 * t
        val capD = rad(((297.8501921 + 445267.1114034 * t) % 360.0 + 360.0) % 360.0)
        val ms = rad(((357.5291092 + 35999.0502909 * t) % 360.0 + 360.0) % 360.0)
        val mm = rad(((134.9633964 + 477198.8675055 * t) % 360.0 + 360.0) % 360.0)
        val f = rad(((93.2720950 + 483202.0175233 * t) % 360.0 + 360.0) % 360.0)

        val lambdaDeg = ((l0 +
            6.289 * sin(mm) +
            1.274 * sin(2.0 * capD - mm) +
            0.658 * sin(2.0 * capD) +
            0.214 * sin(2.0 * mm) -
            0.186 * sin(ms) -
            0.114 * sin(2.0 * f)) % 360.0 + 360.0) % 360.0
        val betaDeg = 5.128 * sin(f) +
            0.280 * sin(mm + f) +
            0.277 * sin(mm - f) +
            0.173 * sin(2.0 * capD - f)
        val parallaxDeg = 0.9507 +
            0.0518 * cos(mm) +
            0.0095 * cos(2.0 * capD - mm) +
            0.0078 * cos(2.0 * capD) +
            0.0028 * cos(2.0 * mm)

        val eps = rad(23.4393 - 0.0130 * t)
        val lam = rad(lambdaDeg)
        val bet = rad(betaDeg)
        val sinDec = (sin(bet) * cos(eps) + cos(bet) * sin(eps) * sin(lam)).coerceIn(-1.0, 1.0)
        val dec = asin(sinDec)
        val raDeg = ((deg(atan2(sin(lam) * cos(eps) - tan(bet) * sin(eps), cos(lam))) % 360.0) + 360.0) % 360.0

        val gmstDeg = ((280.46061837 + 360.98564736629 * d + 0.000387933 * t * t) % 360.0 + 360.0) % 360.0
        val hourAngle = rad(gmstDeg + lon - raDeg)
        val sinAlt = (sinLat * sin(dec) + cosLat * cos(dec) * cos(hourAngle)).coerceIn(-1.0, 1.0)
        val altDeg = deg(asin(sinAlt))
        val targetAltDeg = 0.7275 * parallaxDeg - 0.5667
        return altDeg - targetAltDeg
    }

    val startMs = date.atStartOfDay(zone).toInstant().toEpochMilli()
    val endMs = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    val stepMs = 15 * 60_000L
    var rise: Long? = null
    var set: Long? = null
    var t0 = startMs
    var f0 = altitudeDelta(t0)
    while (t0 < endMs) {
        val t1 = minOf(t0 + stepMs, endMs)
        val f1 = altitudeDelta(t1)
        if (f0 < 0.0 && f1 >= 0.0 && rise == null) {
            var lo = t0
            var hi = t1
            repeat(14) {
                val mid = (lo + hi) / 2L
                if (altitudeDelta(mid) < 0.0) lo = mid else hi = mid
            }
            rise = (lo + hi) / 2L
        } else if (f0 >= 0.0 && f1 < 0.0 && set == null) {
            var lo = t0
            var hi = t1
            repeat(14) {
                val mid = (lo + hi) / 2L
                if (altitudeDelta(mid) >= 0.0) lo = mid else hi = mid
            }
            set = (lo + hi) / 2L
        }
        if (rise != null && set != null) break
        t0 = t1
        f0 = f1
    }
    return MoonTimes(rise, set)
}

// ------------------------------------------------------ live data for widgets

class HourPoint(val label: String, val tempC: Int, val code: Int, val rainPercent: Int)

data class WeatherExtras(
    val loaded: Boolean = false,
    val feelsLikeC: Int = 0,
    val humidityPercent: Int = 0,
    val windKmh: Int = 0,
    val windDirection: Int = 0,
    val pressureHpa: Int = 0,
    val uvIndex: Int = 0,
    val rainChancePercent: Int = 0,
    val hourly: List<HourPoint> = emptyList(),
    /** Null when the air quality service has no reading for this place. */
    val usAqi: Int? = null,
    val pm25: Int? = null
)

class CalEvent(val title: String, val begin: Long, val end: Long, val allDay: Boolean, val color: Int) {
    /** The local day the event starts on. All-day events are stored at midnight UTC. */
    fun startDay(): LocalDate =
        if (allDay) Instant.ofEpochMilli(begin).atZone(ZoneOffset.UTC).toLocalDate()
        else Instant.ofEpochMilli(begin).atZone(ZoneId.systemDefault()).toLocalDate()
}

/** Extra facts some widgets need that the shared telemetry does not carry. */
object WidgetLiveData {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _weather = MutableStateFlow(WeatherExtras())
    val weather: StateFlow<WeatherExtras> = _weather.asStateFlow()

    @Volatile
    private var lastFetch = 0L

    /** Last place the launcher saw the phone at, or null when location was never allowed. */
    fun location(context: Context): Pair<Double, Double>? {
        val prefs = context.applicationContext.getSharedPreferences("omni_telemetry", Context.MODE_PRIVATE)
        if (!prefs.contains("lat") || !prefs.contains("lon")) return null
        return prefs.getFloat("lat", 0f).toDouble() to prefs.getFloat("lon", 0f).toDouble()
    }

    fun refreshWeather(context: Context, force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastFetch < 20 * 60_000L) return
        val place = location(context) ?: return
        lastFetch = now
        val is24 = DateFormat.is24HourFormat(context)
        scope.launch {
            runCatching {
                val (lat, lon) = place
                val root = JSONObject(
                    httpGet(
                        "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                            "&current=relative_humidity_2m,apparent_temperature,wind_speed_10m,wind_direction_10m,surface_pressure" +
                            "&hourly=temperature_2m,weather_code,precipitation_probability" +
                            "&daily=uv_index_max,precipitation_probability_max&forecast_days=2&timezone=auto"
                    )
                )
                val current = root.getJSONObject("current")
                val hourlyJson = root.getJSONObject("hourly")
                val temps = hourlyJson.getJSONArray("temperature_2m")
                val codes = hourlyJson.getJSONArray("weather_code")
                val rain = hourlyJson.optJSONArray("precipitation_probability")
                val hourNow = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                val hours = (0 until 12).mapNotNull { i ->
                    val idx = hourNow + i
                    if (idx >= temps.length() || idx >= codes.length()) return@mapNotNull null
                    val h = idx % 24
                    val label = when {
                        i == 0 -> "Now"
                        is24 -> String.format(Locale.US, "%02d", h)
                        else -> "${if (h % 12 == 0) 12 else h % 12}${if (h < 12) "am" else "pm"}"
                    }
                    HourPoint(
                        label = label,
                        tempC = Math.round(temps.optDouble(idx, 0.0)).toInt(),
                        code = codes.optInt(idx, 0),
                        rainPercent = if (rain != null && idx < rain.length() && !rain.isNull(idx)) rain.optInt(idx, 0) else 0
                    )
                }
                val daily = root.getJSONObject("daily")
                val uv = daily.optJSONArray("uv_index_max")
                val rainMax = daily.optJSONArray("precipitation_probability_max")
                var next = WeatherExtras(
                    loaded = true,
                    feelsLikeC = Math.round(current.optDouble("apparent_temperature", 0.0)).toInt(),
                    humidityPercent = Math.round(current.optDouble("relative_humidity_2m", 0.0)).toInt(),
                    windKmh = Math.round(current.optDouble("wind_speed_10m", 0.0)).toInt(),
                    windDirection = Math.round(current.optDouble("wind_direction_10m", 0.0)).toInt(),
                    pressureHpa = Math.round(current.optDouble("surface_pressure", 0.0)).toInt(),
                    uvIndex = if (uv != null && uv.length() > 0 && !uv.isNull(0)) Math.round(uv.optDouble(0, 0.0)).toInt() else 0,
                    rainChancePercent = if (rainMax != null && rainMax.length() > 0 && !rainMax.isNull(0)) rainMax.optInt(0, 0) else 0,
                    hourly = hours,
                    usAqi = _weather.value.usAqi,
                    pm25 = _weather.value.pm25
                )
                _weather.value = next
                // air quality lives on a second address and is missing for some places
                runCatching {
                    val air = JSONObject(
                        httpGet(
                            "https://air-quality-api.open-meteo.com/v1/air-quality?latitude=$lat&longitude=$lon" +
                                "&current=us_aqi,pm2_5&timezone=auto"
                        )
                    ).getJSONObject("current")
                    next = next.copy(
                        usAqi = if (air.isNull("us_aqi")) null else Math.round(air.optDouble("us_aqi", 0.0)).toInt(),
                        pm25 = if (air.isNull("pm2_5")) null else Math.round(air.optDouble("pm2_5", 0.0)).toInt()
                    )
                    _weather.value = next
                }
            }.onFailure { lastFetch = 0L }
        }
    }

    private fun httpGet(address: String): String {
        val conn = (URL(address).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 15000
        }
        return try {
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    fun hasCalendarPermission(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    /** Calendar events that touch the given span, soonest first. Empty without the calendar permission. */
    suspend fun loadEvents(context: Context, fromMillis: Long, toMillis: Long, limit: Int): List<CalEvent> =
        withContext(Dispatchers.IO) {
            if (!hasCalendarPermission(context)) return@withContext emptyList()
            runCatching {
                val uri = CalendarContract.Instances.CONTENT_URI.buildUpon()
                    .appendPath(fromMillis.toString())
                    .appendPath(toMillis.toString())
                    .build()
                val out = ArrayList<CalEvent>()
                context.contentResolver.query(
                    uri,
                    arrayOf(
                        CalendarContract.Instances.TITLE,
                        CalendarContract.Instances.BEGIN,
                        CalendarContract.Instances.END,
                        CalendarContract.Instances.ALL_DAY,
                        CalendarContract.Instances.DISPLAY_COLOR
                    ),
                    null, null,
                    "${CalendarContract.Instances.BEGIN} ASC"
                )?.use { c ->
                    while (c.moveToNext() && out.size < limit) {
                        out.add(
                            CalEvent(
                                title = c.getString(0)?.takeIf { it.isNotBlank() } ?: "Event",
                                begin = c.getLong(1),
                                end = c.getLong(2),
                                allDay = c.getInt(3) == 1,
                                color = c.getInt(4)
                            )
                        )
                    }
                }
                out
            }.getOrDefault(emptyList())
        }
}

fun millisToClock(context: Context, millis: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    val z: ZonedDateTime = Instant.ofEpochMilli(millis).atZone(zone)
    return minuteLabel(context, z.hour * 60 + z.minute)
}

fun tempText(celsius: Int, fahrenheit: Boolean): String =
    if (fahrenheit) "${Math.round(celsius * 9.0 / 5.0 + 32.0).toInt()}°" else "$celsius°"

fun compassPoint(degrees: Int): String =
    listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")[(((degrees % 360 + 360) % 360 + 22) / 45) % 8]

fun aqiLabel(aqi: Int): String = when {
    aqi <= 50 -> "Good"
    aqi <= 100 -> "Moderate"
    aqi <= 150 -> "Unhealthy for sensitive people"
    aqi <= 200 -> "Unhealthy"
    aqi <= 300 -> "Very unhealthy"
    else -> "Hazardous"
}

// ------------------------------------------------------ single-widget share

private const val WIDGET_CODE_PREFIX = "OMNIB1:"

private val widgetShareJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = false
    coerceInputValues = true
}

private fun WidgetInstance.withoutLocalFiles(): WidgetInstance = copy(
    id = "",
    photoUris = emptyList(),
    style = style.copy(backgroundPhotoUri = null),
    timedRules = timedRules.map { it.copy(widget = it.widget.withoutLocalFiles()) }
)

/** Encodes a ready-made widget into an OMNIB1: share code (gzip + URL-safe base64 JSON). */
fun encodeWidgetCode(widget: WidgetInstance): String {
    val json = widgetShareJson.encodeToString(widget.withoutLocalFiles())
    val bytes = ByteArrayOutputStream()
    GZIPOutputStream(bytes).use { it.write(json.toByteArray(Charsets.UTF_8)) }
    return WIDGET_CODE_PREFIX + java.util.Base64.getUrlEncoder().encodeToString(bytes.toByteArray())
}

/** Decodes an OMNIB1: share code (or raw widget JSON) into a fresh built-in WidgetInstance. */
fun decodeWidgetCode(raw: String): WidgetInstance? {
    val text = raw.trim()
    if (text.isEmpty()) return null
    val json = if (text.contains(WIDGET_CODE_PREFIX)) {
        val body = text.substringAfter(WIDGET_CODE_PREFIX).takeWhile { !it.isWhitespace() }
        runCatching {
            val packed = java.util.Base64.getUrlDecoder().decode(body)
            GZIPInputStream(ByteArrayInputStream(packed)).use { String(it.readBytes().take(400_000).toByteArray(), Charsets.UTF_8) }
        }.getOrNull() ?: return null
    } else if (text.startsWith("{")) {
        text
    } else {
        return null
    }
    val parsed = runCatching { widgetShareJson.decodeFromString<WidgetInstance>(json) }.getOrNull() ?: return null
    if (parsed.readyKind == null || parsed.appWidgetId != null || parsed.widgyId != null) return null
    return parsed.copy(
        id = LayoutSeeder.newId("w"),
        timedRules = parsed.timedRules.map { rule ->
            rule.copy(
                id = LayoutSeeder.newId("r"),
                widget = rule.widget.copy(id = "", timedRules = emptyList())
            )
        }
    )
}
