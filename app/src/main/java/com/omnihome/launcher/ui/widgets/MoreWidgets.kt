package com.omnihome.launcher.ui.widgets

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Umbrella
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.SystemTelemetry
import com.omnihome.launcher.data.model.WidgetInstance
import com.omnihome.launcher.data.model.WidgyTextAlign
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

// ---------------------------------------------------------------- astronomy

private fun spanText(millis: Long): String {
    val minutes = (millis / 60_000L).coerceAtLeast(0L)
    return if (minutes >= 60L) "${minutes / 60L} h ${minutes % 60L} min" else "$minutes min"
}

@Composable
internal fun SunTimesWidget(t: SystemTelemetry, widget: WidgetInstance, vm: MainViewModel) {
    val context = LocalContext.current
    val fg = LocalContentColor.current
    val accent = LocalWidgetAccent.current
    val place = remember(t.weatherLoaded, t.hours) { WidgetLiveData.location(context) }
    if (place == null) {
        WidgetHint(Icons.Rounded.WbSunny, "Sunrise & sunset", "Tap to allow location") { vm.requestPermission("location") }
        return
    }
    val today = remember(t.dayOfMonth, t.monthName) { LocalDate.now() }
    val sun = remember(place, today) { computeSunTimes(today, place.first, place.second) }
    if (sun == null) {
        WidgetHint(Icons.Rounded.WbSunny, "Sunrise & sunset", "The sun does not rise or set here today")
        return
    }
    val now = remember(t.minutes, t.hours) { System.currentTimeMillis() }
    val headline = remember(now, sun) {
        when {
            now < sun.sunrise -> "Sunrise in ${spanText(sun.sunrise - now)}"
            now < sun.sunset -> "Sunset in ${spanText(sun.sunset - now)}"
            else -> {
                val next = computeSunTimes(today.plusDays(1), place.first, place.second)
                if (next != null) "Sunrise in ${spanText(next.sunrise - now)}" else "The sun has set"
            }
        }
    }
    val rise = millisToClock(context, sun.sunrise)
    val set = millisToClock(context, sun.sunset)
    val dayLength = "${sun.dayLengthMinutes / 60} h ${sun.dayLengthMinutes % 60} min"

    if (widget.variant == 1) {
        val rows = listOfNotNull(
            sun.firstLight?.let { "First light" to millisToClock(context, it) },
            "Sunrise" to rise,
            sun.goldenMorningEnd?.let { "Golden hour ends" to millisToClock(context, it) },
            "Solar noon" to millisToClock(context, sun.solarNoon),
            sun.goldenEveningStart?.let { "Golden hour starts" to millisToClock(context, it) },
            "Sunset" to set,
            sun.lastLight?.let { "Last light" to millisToClock(context, it) },
            "Day length" to dayLength
        )
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val fit = (maxHeight.value / 21f).toInt().coerceAtLeast(2)
            // with little room keep the two lines people look for first
            val shown = if (fit >= rows.size) rows else rows.filter { it.first == "Sunrise" || it.first == "Sunset" || it.first == "Day length" }.take(fit)
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
                shown.forEach { (label, value) ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(label, fontSize = 12.sp, color = fg.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text(value, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (label == "Sunrise" || label == "Sunset") accent else fg, maxLines = 1)
                    }
                }
            }
        }
        return
    }

    val fraction = ((now - sun.sunrise).toFloat() / (sun.sunset - sun.sunrise).coerceAtLeast(1L)).takeIf { it in 0f..1f }
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(if (fraction != null) Icons.Rounded.WbSunny else Icons.Rounded.NightsStay, null, tint = accent, modifier = Modifier.size(18.dp))
            Text("  $headline", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Canvas(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(vertical = 4.dp)
        ) {
            val pad = 8.dp.toPx()
            val baseY = size.height - pad
            val rx = (size.width - 2f * pad) / 2f
            val ry = (size.height - 2f * pad).coerceIn(1f, rx.coerceAtLeast(1f))
            val cx = size.width / 2f
            drawLine(fg.copy(alpha = 0.3f), Offset(0f, baseY), Offset(size.width, baseY), 1.dp.toPx())
            val topLeft = Offset(cx - rx, baseY - ry)
            val oval = Size(2f * rx, 2f * ry)
            drawArc(
                fg.copy(alpha = 0.3f), 180f, 180f, false, topLeft, oval,
                style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 6.dp.toPx())))
            )
            if (fraction != null) {
                drawArc(accent, 180f, 180f * fraction, false, topLeft, oval, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                val a = PI * fraction
                val spot = Offset(cx - (rx * cos(a)).toFloat(), baseY - (ry * sin(a)).toFloat())
                drawCircle(accent.copy(alpha = 0.3f), radius = 10.dp.toPx(), center = spot)
                drawCircle(accent, radius = 5.5.dp.toPx(), center = spot)
            }
        }
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text("Sunrise", fontSize = 10.sp, color = fg.copy(alpha = 0.65f), maxLines = 1)
                Text(rise, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("Sunset", fontSize = 10.sp, color = fg.copy(alpha = 0.65f), maxLines = 1)
                Text(set, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
    }
}

/** The moon as it looks tonight. [phase] runs 0 (new) to 0.5 (full) to 1 (new). */
@Composable
internal fun MoonDisc(phase: Double, southern: Boolean, modifier: Modifier = Modifier) {
    val fg = LocalContentColor.current
    Canvas(modifier) {
        val r = size.minDimension / 2f
        val c = Offset(size.width / 2f, size.height / 2f)
        drawCircle(fg.copy(alpha = 0.14f), radius = r, center = c)
        // seen from the north the lit edge grows from the right; south of the equator it is mirrored
        val litRight = (phase < 0.5) != southern
        val half = Path().apply {
            arcTo(Rect(c.x - r, c.y - r, c.x + r, c.y + r), if (litRight) -90f else 90f, 180f, true)
            close()
        }
        val halfWidth = (r * abs(cos(2.0 * PI * phase))).toFloat()
        val middle = Path().apply { addOval(Rect(c.x - halfWidth, c.y - r, c.x + halfWidth, c.y + r)) }
        val gibbous = phase > 0.25 && phase < 0.75
        val lit = Path.combine(if (gibbous) PathOperation.Union else PathOperation.Difference, half, middle)
        drawPath(lit, fg)
    }
}

private fun daysText(days: Double): String {
    val whole = Math.round(days).toInt()
    return when {
        whole <= 0 -> "today"
        whole == 1 -> "tomorrow"
        else -> "in $whole days"
    }
}

@Composable
internal fun MoonPhaseWidget(t: SystemTelemetry) {
    val context = LocalContext.current
    val fg = LocalContentColor.current
    val accent = LocalWidgetAccent.current
    val align = LocalWidgetTextAlign.current
    val today = remember(t.dayOfMonth, t.monthName) { LocalDate.now() }
    val moon = remember(t.hours, t.dayOfMonth) { computeMoon() }
    val loc = remember(t.weatherLoaded) { moonLocation(context) }
    val southern = loc.first < 0.0
    val moonTimes = remember(today, loc) { computeMoonTimes(today, loc.first, loc.second) }
    val riseText = moonTimes.moonrise?.let { millisToClock(context, it) } ?: "--"
    val setText = moonTimes.moonset?.let { millisToClock(context, it) } ?: "--"
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val boxW = maxWidth
        val boxH = maxHeight
        if (boxW > 210.dp) {
            val disc = minOf(boxH, boxW * 0.36f).coerceIn(40.dp, 124.dp)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                MoonDisc(moon.phase, southern, Modifier.size(disc))
                Spacer(Modifier.width(14.dp))
                Column(horizontalAlignment = widgetHorizontalAlignment(align), modifier = Modifier.weight(1f)) {
                    Text(
                        moon.name,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "${moon.illuminationPercent}% lit  •  day ${moon.ageDays.toInt() + 1}",
                        fontSize = 12.sp,
                        maxLines = 1,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "Rise $riseText  •  Set $setText",
                        fontSize = 11.sp,
                        color = fg.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp)
                    )
                    if (boxH > 96.dp) {
                        Text(
                            "Full ${daysText(moon.daysToFull)}  •  New ${daysText(moon.daysToNew)}",
                            fontSize = 10.sp,
                            color = fg.copy(alpha = 0.65f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        } else {
            val disc = minOf(boxH - 52.dp, boxW * 0.65f).coerceIn(32.dp, 110.dp)
            Column(horizontalAlignment = widgetHorizontalAlignment(align), modifier = Modifier.fillMaxWidth()) {
                MoonDisc(moon.phase, southern, Modifier.size(disc).align(Alignment.CenterHorizontally))
                Text(
                    moon.name,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                )
                Text(
                    "${moon.illuminationPercent}% lit",
                    fontSize = 11.sp,
                    color = fg.copy(alpha = 0.72f),
                    maxLines = 1,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Rise $riseText • Set $setText",
                    fontSize = 10.sp,
                    color = fg.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

// ------------------------------------------------------------------ weather

private class Fact(val icon: ImageVector, val label: String, val value: String)

@Composable
internal fun WeatherDetailsWidget(t: SystemTelemetry, widget: WidgetInstance, vm: MainViewModel) {
    if (!t.weatherLoaded) {
        WeatherSetup(vm)
        return
    }
    val context = LocalContext.current
    val fg = LocalContentColor.current
    val accent = LocalWidgetAccent.current
    val f = widget.optBool("fahrenheit")
    val extras by WidgetLiveData.weather.collectAsState()
    LaunchedEffect(t.hours, t.weatherTempC) { WidgetLiveData.refreshWeather(context) }
    if (!extras.loaded) {
        WidgetHint(Icons.Rounded.Cloud, "Weather details", "Loading. Tap to try again.") { WidgetLiveData.refreshWeather(context, force = true) }
        return
    }
    val wind = if (f) "${Math.round(extras.windKmh * 0.621).toInt()} mph" else "${extras.windKmh} km/h"
    val facts = listOfNotNull(
        Fact(Icons.Rounded.Thermostat, "Feels like", tempText(extras.feelsLikeC, f)),
        Fact(Icons.Rounded.WaterDrop, "Humidity", "${extras.humidityPercent}%"),
        Fact(Icons.Rounded.Air, "Wind", "$wind ${compassPoint(extras.windDirection)}"),
        Fact(Icons.Rounded.Umbrella, "Rain today", "${extras.rainChancePercent}%"),
        Fact(Icons.Rounded.WbSunny, "UV index", extras.uvIndex.toString()),
        extras.usAqi?.let { Fact(Icons.Rounded.Grain, "Air quality", "$it ${aqiLabel(it).substringBefore(" ")}") },
        Fact(Icons.Rounded.Speed, "Pressure", "${extras.pressureHpa} hPa")
    )
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .clickable {
                vm.telemetryProvider.refreshWeatherAsync(force = true)
                WidgetLiveData.refreshWeather(context, force = true)
            }
    ) {
        val cols = if (maxWidth > 290.dp) 3 else 2
        val rows = ((maxHeight.value - 24f) / 38f).toInt().coerceIn(1, 4)
        Column(Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(weatherIcon(t.weatherCode), null, tint = fg, modifier = Modifier.size(18.dp))
                Text(
                    "  ${tempText(t.weatherTempC, f)}  ${t.weatherCondition}  •  ${t.weatherPlace}",
                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            facts.take(cols * rows).chunked(cols).forEach { line ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    line.forEach { fact ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(fact.icon, null, tint = accent, modifier = Modifier.size(16.dp))
                            Column(Modifier.padding(start = 6.dp)) {
                                Text(fact.label, fontSize = 10.sp, color = fg.copy(alpha = 0.65f), maxLines = 1)
                                Text(fact.value, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    repeat(cols - line.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

// ----------------------------------------------------------------- calendar

@Composable
internal fun AgendaWidget(t: SystemTelemetry, widget: WidgetInstance, vm: MainViewModel) {
    val context = LocalContext.current
    val fg = LocalContentColor.current
    val accent = LocalWidgetAccent.current
    if (!t.calendarPermission) {
        WidgetHint(Icons.Rounded.Event, "Agenda", "Tap to show your calendar") { vm.requestPermission("calendar") }
        return
    }
    val days = widget.optInt("days", 7).coerceIn(1, 60)
    val events by produceState<List<CalEvent>?>(initialValue = null, t.hours, days) {
        val now = System.currentTimeMillis()
        value = WidgetLiveData.loadEvents(context, now, now + days * 86_400_000L, 20)
    }
    val today = remember(t.dayOfMonth, t.monthName) { LocalDate.now() }
    val dayFormat = remember { DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()) }
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .clickable { vm.openCalendarApp() }
    ) {
        val fit = ((maxHeight.value - 22f) / 36f).toInt().coerceAtLeast(1)
        val list = events
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(widget.title.ifBlank { "Agenda" }.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accent, maxLines = 1, modifier = Modifier.weight(1f))
                if (list != null && list.size > fit) Text("+${list.size - fit} more", fontSize = 10.sp, color = fg.copy(alpha = 0.6f))
            }
            when {
                list == null -> Text("Reading your calendar…", fontSize = 12.sp, color = fg.copy(alpha = 0.7f), modifier = Modifier.padding(top = 8.dp))
                list.isEmpty() -> Text(
                    if (days == 1) "Nothing planned for today." else "Nothing planned for the next $days days.",
                    fontSize = 12.sp, color = fg.copy(alpha = 0.7f), modifier = Modifier.padding(top = 8.dp)
                )
                else -> list.take(fit).forEach { event ->
                    val day = event.startDay()
                    val dayLabel = when (day) {
                        today -> "Today"
                        today.plusDays(1) -> "Tomorrow"
                        else -> if (day.isBefore(today)) "Now" else day.format(dayFormat)
                    }
                    val time = if (event.allDay) "all day" else millisToClock(context, event.begin)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(36.dp)
                    ) {
                        Box(
                            Modifier
                                .size(width = 4.dp, height = 26.dp)
                                .clip(CircleShape)
                                .background(Color(event.color).copy(alpha = 1f))
                        )
                        Column(Modifier.padding(start = 8.dp)) {
                            Text(event.title, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("$dayLabel  •  $time", fontSize = 10.sp, color = fg.copy(alpha = 0.65f), maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TimeProgressWidget(t: SystemTelemetry, variant: Int) {
    val fg = LocalContentColor.current
    val accent = LocalWidgetAccent.current
    val parts = remember(t.minutes, t.hours, t.dayOfMonth) {
        val today = LocalDate.now()
        val dayFraction = (t.hours * 60 + t.minutes) / 1440f
        listOf(
            "Day" to dayFraction,
            "Week" to ((today.dayOfWeek.value - 1) + dayFraction) / 7f,
            "Month" to ((today.dayOfMonth - 1) + dayFraction) / today.lengthOfMonth(),
            "Year" to ((today.dayOfYear - 1) + dayFraction) / today.lengthOfYear()
        )
    }
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val boxW = maxWidth
        val boxH = maxHeight
        if (variant == 1) {
            val count = (boxW.value / 64f).toInt().coerceIn(2, 4)
            val shown = if (count >= 4) parts else listOf(parts[0], parts[3]) + (if (count == 3) listOf(parts[2]) else emptyList())
            val ring = minOf(boxH - 22.dp, (boxW - 8.dp) / shown.size - 6.dp).coerceIn(34.dp, 96.dp)
            Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                shown.forEach { (label, fraction) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Ring(fraction, accent, Modifier.size(ring), stroke = 6.dp) {
                            Text("${(fraction * 100).toInt()}%", fontSize = (ring.value * 0.2f).coerceAtLeast(9f).sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                        Text(label, fontSize = 11.sp, color = fg.copy(alpha = 0.75f), maxLines = 1, modifier = Modifier.padding(top = 3.dp))
                    }
                }
            }
        } else {
            val fit = (boxH.value / 30f).toInt().coerceIn(1, 4)
            val shown = if (fit >= 4) parts else listOf(parts[3], parts[0], parts[2]).take(fit)
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
                shown.forEach { (label, fraction) ->
                    Column {
                        Row(Modifier.fillMaxWidth()) {
                            Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1)
                            Text("${(fraction * 100).toInt()}%", fontSize = 11.sp, color = fg.copy(alpha = 0.7f), maxLines = 1)
                        }
                        ProgressLine(fraction, accent, Modifier.padding(top = 3.dp))
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------- health

@Composable
internal fun ActivityRingsWidget(t: SystemTelemetry, widget: WidgetInstance, vm: MainViewModel) {
    if (!stepsAvailable(vm)) return
    val fg = LocalContentColor.current
    val accent = LocalWidgetAccent.current
    val stepGoal = widget.optInt("goal", t.stepGoal).coerceAtLeast(1)
    val kmGoal = widget.optInt("kmGoal", 5).coerceAtLeast(1)
    val kcalGoal = widget.optInt("kcalGoal", 300).coerceAtLeast(1)
    // the phone only counts steps; distance and energy are worked out from them
    val km = t.stepsToday * 0.000762
    val kcal = t.stepsToday * 0.04
    val green = Color(0xFF34C759)
    val orange = Color(0xFFFF9F0A)
    val rings = listOf(
        t.stepsToday.toFloat() / stepGoal to accent,
        (km / kmGoal).toFloat() to green,
        (kcal / kcalGoal).toFloat() to orange
    )
    val track = fg.copy(alpha = 0.14f)
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val boxW = maxWidth
        val boxH = maxHeight
        val wide = boxW > 200.dp
        val disc = (if (wide) minOf(boxH, boxW * 0.45f) else minOf(boxH - 20.dp, boxW)).coerceIn(48.dp, 150.dp)
        val discView: @Composable () -> Unit = {
            Canvas(Modifier.size(disc)) {
                val stroke = size.minDimension * 0.11f
                rings.forEachIndexed { i, (fraction, color) ->
                    val inset = stroke / 2f + i * stroke * 1.22f
                    val d = size.minDimension - 2f * inset
                    if (d > 0f) {
                        val topLeft = Offset((size.width - d) / 2f, (size.height - d) / 2f)
                        drawArc(track, 0f, 360f, false, topLeft, Size(d, d), style = Stroke(stroke))
                        drawArc(color, -90f, 360f * fraction.coerceIn(0f, 1f), false, topLeft, Size(d, d), style = Stroke(stroke, cap = StrokeCap.Round))
                    }
                }
            }
        }
        if (wide) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                discView()
                Spacer(Modifier.width(14.dp))
                Column {
                    Text("%,d steps".format(t.stepsToday), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = accent, maxLines = 1)
                    Text("%.1f km".format(km), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = green, maxLines = 1)
                    Text("%d kcal".format(Math.round(kcal).toInt()), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = orange, maxLines = 1)
                    if (boxH > 96.dp) {
                        Text("km and kcal are estimated from steps", fontSize = 9.sp, lineHeight = 11.sp, color = fg.copy(alpha = 0.6f), maxLines = 2)
                    }
                }
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                discView()
                Text("%,d steps".format(t.stepsToday), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(top = 3.dp))
            }
        }
    }
}

// --------------------------------------------------------------- text, space

@Composable
internal fun CustomTextWidget(widget: WidgetInstance, openEditor: () -> Unit) {
    val fg = LocalContentColor.current
    if (widget.text.isBlank() && widget.title.isBlank()) {
        WidgetHint(Icons.Rounded.TextFields, "Your text", "Tap to write", openEditor)
        return
    }
    val align = if ("align" in widget.options) {
        when (widget.opt("align", "center")) {
            "left" -> TextAlign.Start
            "right" -> TextAlign.End
            else -> TextAlign.Center
        }
    } else {
        widgetTextAlign(LocalWidgetTextAlign.current)
    }
    val size = widget.optInt("size", 20).coerceIn(10, 60)
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
        if (widget.title.isNotBlank()) {
            Text(
                widget.title, fontSize = (size * 0.6f).coerceAtLeast(10f).sp, fontWeight = FontWeight.Bold,
                color = LocalWidgetAccent.current, textAlign = align, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Text(
            widget.text, fontSize = size.sp, lineHeight = (size * 1.25f).sp, fontWeight = FontWeight.Medium,
            color = fg, textAlign = align, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** An empty spacer. It only shows an outline in the widget list, never on the home screen. */
@Composable
internal fun BlankWidget(widget: WidgetInstance) {
    if (!widget.id.startsWith("preview_")) return
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(18.dp))
    ) {
        Text("Empty space that keeps icons apart", color = Color(0xFF94A3B8), fontSize = 12.sp)
    }
}
