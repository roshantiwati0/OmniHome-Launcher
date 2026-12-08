package com.omnihome.launcher.ui.widgets

import android.graphics.Typeface
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.*
import com.omnihome.launcher.services.OmniNotificationListenerService
import com.omnihome.launcher.ui.theme.LocalOmniTokens
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JavaTextStyle
import java.time.temporal.ChronoUnit
import java.util.Calendar
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

val LocalWidgetAccent = compositionLocalOf { Color(0xFF22D3EE) }

fun widgetFontFamily(font: WidgetFont): FontFamily = when (font) {
    WidgetFont.DEFAULT -> FontFamily.Default
    WidgetFont.ROUNDED -> runCatching { FontFamily(Typeface.create("sans-serif-rounded", Typeface.NORMAL)) }
        .getOrDefault(FontFamily.Default)
    WidgetFont.SERIF -> FontFamily.Serif
    WidgetFont.MONO -> FontFamily.Monospace
    WidgetFont.CONDENSED -> runCatching { FontFamily(Typeface.create("sans-serif-condensed", Typeface.NORMAL)) }
        .getOrDefault(FontFamily.Default)
    WidgetFont.CURSIVE -> FontFamily.Cursive
}

@Composable
fun widgetBackground(style: WidgetStyle, shape: androidx.compose.ui.graphics.Shape): Modifier {
    val tokens = LocalOmniTokens.current
    val a = style.opacity.coerceIn(0f, 1f)
    return when (style.background) {
        WidgetBackground.GLASS -> Modifier
            .background(tokens.glassSurface.copy(alpha = tokens.glassSurface.alpha * a))
            .border(1.dp, tokens.glassStroke, shape)
        WidgetBackground.SOLID -> Modifier.background(Color(style.colorA).copy(alpha = a))
        WidgetBackground.GRADIENT -> Modifier.background(
            Brush.linearGradient(listOf(Color(style.colorA).copy(alpha = a), Color(style.colorB).copy(alpha = a)))
        )
        WidgetBackground.PHOTO -> Modifier.background(Color(0xFF111827))
        WidgetBackground.CLEAR -> Modifier
    }
}

/** The card every built-in widget sits in. Colours, font and background come from the widget's style. */
@Composable
fun WidgetFrame(
    style: WidgetStyle,
    modifier: Modifier = Modifier,
    corner: Dp = 22.dp,
    contentPadding: Dp = 14.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(corner)
    Box(
        modifier = modifier
            .clip(shape)
            .then(widgetBackground(style, shape))
    ) {
        if (style.background == WidgetBackground.PHOTO && style.backgroundPhotoUri != null) {
            AsyncImage(
                model = style.backgroundPhotoUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.28f)))
        }
        CompositionLocalProvider(
            LocalContentColor provides Color(style.textColor),
            LocalTextStyle provides LocalTextStyle.current.copy(fontFamily = widgetFontFamily(style.font)),
            LocalWidgetAccent provides Color(style.accentColor)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
                content = content
            )
        }
    }
}

/** Draws whichever kind of widget this instance is. */
@Composable
fun WidgetView(widget: WidgetInstance, vm: MainViewModel, modifier: Modifier = Modifier) {
    val externalId = widget.appWidgetId
    val widgyId = widget.widgyId
    when {
        externalId != null -> ExternalAndroidWidget(externalId, vm.appWidgetManager, vm.appWidgetHost, modifier)
        widgyId != null -> {
            val settings by vm.settings.collectAsState()
            val telemetry by vm.telemetry.collectAsState()
            val media by vm.mediaState.collectAsState()
            val config = settings.customWidgyConfigs.firstOrNull { it.id == widgyId }
            if (config != null) {
                WidgyWidgetCanvas(
                    config = config,
                    telemetry = telemetry,
                    media = media,
                    onTapAction = { action, pkg -> vm.runWidgetAction(action, pkg) },
                    modifier = modifier
                )
            } else {
                WidgetFrame(WidgetStyle(), modifier) {
                    Text("This design was deleted", fontSize = 12.sp, modifier = Modifier.align(Alignment.Center))
                }
            }
        }
        widget.readyKind != null -> ReadyWidget(widget, vm, modifier)
    }
}

/** Height a widget wants when it sits in a vertical list instead of a grid. */
fun WidgetInstance.listHeight(configs: List<WidgyWidgetConfig>): Dp {
    if (appWidgetId != null) return 170.dp
    if (widgyId != null) return ((configs.firstOrNull { it.id == widgyId }?.spanRows ?: 2) * 78).dp
    return when (readyKind) {
        ReadyWidgetKind.SEARCH_BAR -> 62.dp
        ReadyWidgetKind.MONTH_CALENDAR -> 290.dp
        ReadyWidgetKind.WEATHER_WEEK -> 270.dp
        ReadyWidgetKind.NOTES_TODO -> 220.dp
        ReadyWidgetKind.WORLD_CLOCK -> 190.dp
        ReadyWidgetKind.PHOTO_SLIDESHOW -> 200.dp
        ReadyWidgetKind.NEXT_EVENT, ReadyWidgetKind.SYSTEM_MONITOR -> 120.dp
        else -> 156.dp
    }
}

@Composable
fun ReadyWidget(widget: WidgetInstance, vm: MainViewModel, modifier: Modifier = Modifier) {
    val kind = widget.readyKind ?: return
    val t by vm.telemetry.collectAsState()
    when (kind) {
        ReadyWidgetKind.SEARCH_BAR -> SearchBarWidget(widget.style, modifier) { vm.setSearchOpen(true) }
        ReadyWidgetKind.PHOTO_SLIDESHOW -> WidgetFrame(widget.style, modifier, contentPadding = 0.dp) {
            PhotoWidget(widget) { vm.setEditingWidget(widget.id) }
        }
        else -> WidgetFrame(widget.style, modifier) {
            when (kind) {
                ReadyWidgetKind.DIGITAL_CLOCK -> DigitalClockWidget(t)
                ReadyWidgetKind.FLIP_CLOCK -> FlipClockWidget(t)
                ReadyWidgetKind.ANALOG_CLOCK -> AnalogClockWidget()
                ReadyWidgetKind.WORD_CLOCK -> WordClockWidget(t)
                ReadyWidgetKind.WORLD_CLOCK -> WorldClockWidget(t, widget)
                ReadyWidgetKind.DATE -> DateWidget(t)
                ReadyWidgetKind.MONTH_CALENDAR -> MonthCalendarWidget(t)
                ReadyWidgetKind.CALENDAR_COUNTDOWN -> CountdownWidget(t, widget)
                ReadyWidgetKind.NEXT_EVENT -> NextEventWidget(t, vm)
                ReadyWidgetKind.WEATHER_HOURLY -> WeatherWidget(t, vm)
                ReadyWidgetKind.WEATHER_WEEK -> WeatherWeekWidget(t, vm)
                ReadyWidgetKind.DUAL_BATTERY -> BatteryWidget(t, vm)
                ReadyWidgetKind.STEP_RINGS -> StepsWidget(t, vm)
                ReadyWidgetKind.MUSIC_VISUALIZER -> NowPlayingWidget(vm)
                ReadyWidgetKind.SYSTEM_MONITOR -> SystemMonitorWidget(t)
                ReadyWidgetKind.NOTES_TODO -> TodoWidget(vm)
                ReadyWidgetKind.NOTE -> NoteWidget(widget, vm)
                ReadyWidgetKind.QUOTE -> QuoteWidget(t, widget)
                else -> Unit
            }
        }
    }
}

// ------------------------------------------------------------------ search

@Composable
private fun SearchBarWidget(style: WidgetStyle, modifier: Modifier, onClick: () -> Unit) {
    val shape = CircleShape
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 52.dp)
                .fillMaxHeight()
                .clip(shape)
                .then(widgetBackground(style, shape))
                .clickable(onClick = onClick)
                .padding(horizontal = 18.dp)
        ) {
            Icon(Icons.Rounded.Search, null, tint = Color(style.textColor), modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Text(
                "Search apps, contacts and web",
                color = Color(style.textColor).copy(alpha = 0.78f),
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontFamily = widgetFontFamily(style.font)
            )
        }
    }
}

// ------------------------------------------------------------------ clocks

@Composable
private fun DigitalClockWidget(t: SystemTelemetry) {
    val fg = LocalContentColor.current
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val big = minOf(maxWidth.value / 3.4f, maxHeight.value * 0.5f).coerceIn(26f, 76f)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(t.timeText, fontSize = big.sp, lineHeight = (big * 1.05f).sp, fontWeight = FontWeight.Light, maxLines = 1)
                if (t.amPm.isNotBlank()) {
                    Text(
                        t.amPm,
                        fontSize = (big * 0.28f).sp,
                        color = fg.copy(alpha = 0.8f),
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(start = 4.dp, bottom = (big * 0.16f).dp)
                    )
                }
            }
            Text(t.dateText, fontSize = 13.sp, color = fg.copy(alpha = 0.82f), maxLines = 1)
        }
    }
}

@Composable
private fun FlipClockWidget(t: SystemTelemetry) {
    val fg = LocalContentColor.current
    val parts = t.timeText.split(":")
    val hh = parts.getOrNull(0)?.padStart(2, '0') ?: "--"
    val mm = parts.getOrNull(1) ?: "--"
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val cardH = minOf(maxHeight * 0.8f, maxWidth * 0.42f)
        val font = (cardH.value * 0.62f).sp
        val roomForDate = maxHeight > 110.dp
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf(hh, mm).forEach { digits ->
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(width = cardH * 1.05f, height = cardH)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xE6101114))
                    ) {
                        Text(digits, fontSize = font, fontWeight = FontWeight.Bold, color = fg, maxLines = 1)
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(1.5.dp)
                                .background(Color(0xFF000000))
                        )
                    }
                }
            }
            if (t.amPm.isNotBlank() && roomForDate) {
                Text(
                    "${t.amPm}  •  ${t.dateText}",
                    fontSize = 11.sp,
                    color = fg.copy(alpha = 0.75f),
                    maxLines = 1,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun AnalogClockWidget() {
    val fg = LocalContentColor.current
    val accent = LocalWidgetAccent.current
    // the shared clock only ticks once a minute, so the second hand keeps its own time
    val now by produceState(initialValue = Calendar.getInstance()) {
        while (true) {
            value = Calendar.getInstance()
            delay(1000)
        }
    }
    Canvas(Modifier.fillMaxSize()) {
        val r = size.minDimension / 2f
        val c = Offset(size.width / 2f, size.height / 2f)
        drawCircle(fg.copy(alpha = 0.10f), radius = r, center = c)
        drawCircle(fg.copy(alpha = 0.35f), radius = r, center = c, style = Stroke(1.5.dp.toPx()))
        for (i in 0 until 12) {
            val ang = Math.toRadians(i * 30.0)
            val inner = if (i % 3 == 0) 0.82f else 0.9f
            drawLine(
                color = fg.copy(alpha = if (i % 3 == 0) 0.9f else 0.5f),
                start = Offset(c.x + (r * inner * cos(ang)).toFloat(), c.y + (r * inner * sin(ang)).toFloat()),
                end = Offset(c.x + (r * 0.96f * cos(ang)).toFloat(), c.y + (r * 0.96f * sin(ang)).toFloat()),
                strokeWidth = (if (i % 3 == 0) 2.5f else 1.5f).dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        val h = now.get(Calendar.HOUR)
        val m = now.get(Calendar.MINUTE)
        val s = now.get(Calendar.SECOND)
        val hAng = Math.toRadians((h + m / 60.0) * 30.0 - 90.0)
        val mAng = Math.toRadians((m + s / 60.0) * 6.0 - 90.0)
        val sAng = Math.toRadians(s * 6.0 - 90.0)
        drawLine(fg, c, Offset(c.x + (r * 0.5f * cos(hAng)).toFloat(), c.y + (r * 0.5f * sin(hAng)).toFloat()), 4.dp.toPx(), StrokeCap.Round)
        drawLine(fg, c, Offset(c.x + (r * 0.76f * cos(mAng)).toFloat(), c.y + (r * 0.76f * sin(mAng)).toFloat()), 2.5.dp.toPx(), StrokeCap.Round)
        drawLine(accent, c, Offset(c.x + (r * 0.84f * cos(sAng)).toFloat(), c.y + (r * 0.84f * sin(sAng)).toFloat()), 1.2.dp.toPx(), StrokeCap.Round)
        drawCircle(accent, radius = 3.dp.toPx(), center = c)
    }
}

private val hourWords = listOf(
    "twelve", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven"
)

fun timeInWords(hours24: Int, minutes: Int): String {
    val rounded = ((minutes + 2) / 5) * 5
    val h = (hours24 + if (rounded > 30) 1 else 0) % 12
    val hour = hourWords[h]
    return when (rounded % 60) {
        0 -> "$hour o'clock"
        5 -> "five past $hour"
        10 -> "ten past $hour"
        15 -> "quarter past $hour"
        20 -> "twenty past $hour"
        25 -> "twenty-five past $hour"
        30 -> "half past $hour"
        35 -> "twenty-five to $hour"
        40 -> "twenty to $hour"
        45 -> "quarter to $hour"
        50 -> "ten to $hour"
        else -> "five to $hour"
    }
}

@Composable
private fun WordClockWidget(t: SystemTelemetry) {
    val fg = LocalContentColor.current
    val accent = LocalWidgetAccent.current
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
        Text("It's", fontSize = 15.sp, color = fg.copy(alpha = 0.7f))
        Text(
            timeInWords(t.hours, t.minutes),
            fontSize = 26.sp,
            lineHeight = 30.sp,
            fontWeight = FontWeight.SemiBold,
            color = accent
        )
        Text(t.dateText, fontSize = 12.sp, color = fg.copy(alpha = 0.7f), modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun WorldClockWidget(t: SystemTelemetry, widget: WidgetInstance) {
    val fg = LocalContentColor.current
    val zones = widget.timeZoneIds.ifEmpty { listOf("America/New_York", "Europe/London", "Asia/Dubai", "Asia/Tokyo") }
    val rows = remember(t.minutes, t.hours, zones) {
        val fmt = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
        zones.mapNotNull { id ->
            runCatching {
                val z = ZonedDateTime.now(ZoneId.of(id))
                Triple(id.substringAfterLast("/").replace("_", " "), z.format(fmt), z.dayOfWeek.getDisplayName(JavaTextStyle.SHORT, Locale.getDefault()))
            }.getOrNull()
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val fit = ((maxHeight.value - 22f) / 30f).toInt().coerceAtLeast(1)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("World clock", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = fg.copy(alpha = 0.7f))
            rows.take(fit).forEach { (city, time, day) ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(city, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(day, fontSize = 11.sp, color = fg.copy(alpha = 0.6f), modifier = Modifier.padding(end = 8.dp))
                    Text(time, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- calendar

@Composable
private fun DateWidget(t: SystemTelemetry) {
    val fg = LocalContentColor.current
    val accent = LocalWidgetAccent.current
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val big = minOf(maxWidth.value * 0.45f, maxHeight.value * 0.5f).coerceIn(30f, 84f)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(t.dayOfWeek.uppercase(), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = accent, maxLines = 1)
            Text(t.dayOfMonth.toString(), fontSize = big.sp, lineHeight = (big * 1.05f).sp, fontWeight = FontWeight.Light)
            Text(t.monthName, fontSize = 13.sp, color = fg.copy(alpha = 0.8f), maxLines = 1)
        }
    }
}

@Composable
private fun MonthCalendarWidget(t: SystemTelemetry) {
    val fg = LocalContentColor.current
    val accent = LocalWidgetAccent.current
    val today = remember(t.dayOfMonth, t.monthName) { LocalDate.now() }
    val month = remember(today) { YearMonth.from(today) }
    val lead = month.atDay(1).dayOfWeek.value % 7 // Sunday first
    val cells: List<Int?> = remember(month) {
        val list = MutableList<Int?>(lead) { null }
        for (d in 1..month.lengthOfMonth()) list.add(d)
        while (list.size % 7 != 0) list.add(null)
        list
    }
    Column(Modifier.fillMaxSize()) {
        Text(
            "${today.month.getDisplayName(JavaTextStyle.FULL, Locale.getDefault())} ${today.year}".uppercase(),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = accent,
            maxLines = 1
        )
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            listOf("S", "M", "T", "W", "T", "F", "S").forEach { d ->
                Text(d, fontSize = 10.sp, color = fg.copy(alpha = 0.55f), textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
                week.forEach { day ->
                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        if (day != null) {
                            val isToday = day == today.dayOfMonth
                            if (isToday) {
                                Box(
                                    Modifier
                                        .fillMaxHeight(0.92f)
                                        .aspectRatio(1f)
                                        .clip(CircleShape)
                                        .background(accent)
                                )
                            }
                            Text(
                                day.toString(),
                                fontSize = 11.sp,
                                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                                color = if (isToday) Color.Black else fg,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CountdownWidget(t: SystemTelemetry, widget: WidgetInstance) {
    val fg = LocalContentColor.current
    val accent = LocalWidgetAccent.current
    val today = remember(t.dayOfMonth, t.monthName) { LocalDate.now() }
    val target = if (widget.targetEpochDay > 0L) LocalDate.ofEpochDay(widget.targetEpochDay) else LocalDate.of(today.year + 1, 1, 1)
    val days = ChronoUnit.DAYS.between(today, target)
    val title = widget.title.ifBlank { if (widget.targetEpochDay > 0L) "the day" else "New Year" }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
        Text(kotlin.math.abs(days).toString(), fontSize = 46.sp, lineHeight = 48.sp, fontWeight = FontWeight.Bold, color = accent)
        Text(
            when {
                days == 0L -> "$title is today"
                days > 0 -> "days until $title"
                else -> "days since $title"
            },
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            target.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())),
            fontSize = 11.sp,
            color = fg.copy(alpha = 0.65f)
        )
    }
}

@Composable
private fun NextEventWidget(t: SystemTelemetry, vm: MainViewModel) {
    val fg = LocalContentColor.current
    val accent = LocalWidgetAccent.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxSize()
            .clickable {
                if (t.calendarPermission) vm.openCalendarApp() else vm.requestPermission("calendar")
            }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(accent.copy(alpha = 0.22f))
        ) { Icon(Icons.Rounded.Event, null, tint = accent, modifier = Modifier.size(22.dp)) }
        Spacer(Modifier.width(12.dp))
        Column {
            Text("UP NEXT", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = fg.copy(alpha = 0.6f))
            Text(
                if (t.calendarPermission) t.nextCalendarEvent.ifBlank { "No upcoming events" } else "Tap to show your calendar",
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ----------------------------------------------------------------- weather

fun weatherIcon(code: Int): ImageVector = when (code) {
    0, 1 -> Icons.Rounded.WbSunny
    2 -> Icons.Rounded.WbCloudy
    3 -> Icons.Rounded.Cloud
    45, 48 -> Icons.Rounded.BlurOn
    in 51..67, in 80..82 -> Icons.Rounded.Opacity
    in 71..77, 85, 86 -> Icons.Rounded.AcUnit
    in 95..99 -> Icons.Rounded.FlashOn
    else -> Icons.Rounded.Cloud
}

@Composable
private fun WeatherSetup(vm: MainViewModel) {
    val fg = LocalContentColor.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .clickable { vm.requestPermission("location") }
    ) {
        Icon(Icons.Rounded.LocationOn, null, tint = fg, modifier = Modifier.size(26.dp))
        Text("Weather", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
        Text("Tap to allow location", fontSize = 12.sp, color = fg.copy(alpha = 0.75f), textAlign = TextAlign.Center)
    }
}

@Composable
private fun WeatherWidget(t: SystemTelemetry, vm: MainViewModel) {
    if (!t.weatherLoaded) {
        WeatherSetup(vm)
        return
    }
    val fg = LocalContentColor.current
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .clickable { vm.telemetryProvider.refreshWeatherAsync(force = true) }
    ) {
        val showHourly = maxHeight > 118.dp && maxWidth > 200.dp && t.weatherHourly.isNotEmpty()
        val hourCount = if (maxWidth > 300.dp) 6 else 5
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(
                        t.weatherPlace.ifBlank { "My location" },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text("${t.weatherTempC}°", fontSize = 40.sp, lineHeight = 42.sp, fontWeight = FontWeight.Light)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Icon(weatherIcon(t.weatherCode), null, tint = fg, modifier = Modifier.size(26.dp))
                    Text(t.weatherCondition, fontSize = 12.sp, color = fg.copy(alpha = 0.85f), maxLines = 1)
                    t.weatherDaily.firstOrNull()?.let {
                        Text("H:${it.maxC}°  L:${it.minC}°", fontSize = 11.sp, color = fg.copy(alpha = 0.7f), maxLines = 1)
                    }
                }
            }
            if (showHourly) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    t.weatherHourly.take(hourCount).forEach { (label, temp) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(label, fontSize = 10.sp, color = fg.copy(alpha = 0.7f), maxLines = 1)
                            Text("$temp°", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeatherWeekWidget(t: SystemTelemetry, vm: MainViewModel) {
    if (!t.weatherLoaded) {
        WeatherSetup(vm)
        return
    }
    val fg = LocalContentColor.current
    val accent = LocalWidgetAccent.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val fit = ((maxHeight.value - 30f) / 27f).toInt().coerceIn(1, 7)
        val days = t.weatherDaily.take(fit)
        val lo = days.minOfOrNull { it.minC } ?: 0
        val hi = (days.maxOfOrNull { it.maxC } ?: 1).coerceAtLeast(lo + 1)
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(weatherIcon(t.weatherCode), null, tint = fg, modifier = Modifier.size(18.dp))
                Text(
                    "  ${t.weatherTempC}°  ${t.weatherCondition}  •  ${t.weatherPlace}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            days.forEach { d ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(d.label, fontSize = 13.sp, modifier = Modifier.width(46.dp), maxLines = 1)
                    Icon(weatherIcon(d.code), null, tint = fg.copy(alpha = 0.9f), modifier = Modifier.size(16.dp))
                    Text("${d.minC}°", fontSize = 12.sp, color = fg.copy(alpha = 0.65f), textAlign = TextAlign.End, modifier = Modifier.width(34.dp))
                    Box(
                        Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(fg.copy(alpha = 0.16f))
                    ) {
                        val start = (d.minC - lo).toFloat() / (hi - lo)
                        val end = (d.maxC - lo).toFloat() / (hi - lo)
                        Row(Modifier.fillMaxSize()) {
                            if (start > 0.001f) Spacer(Modifier.weight(start))
                            Box(
                                Modifier
                                    .weight((end - start).coerceAtLeast(0.08f))
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(accent)
                            )
                            if (1f - end > 0.001f) Spacer(Modifier.weight(1f - end))
                        }
                    }
                    Text("${d.maxC}°", fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.width(30.dp))
                }
            }
        }
    }
}

// ------------------------------------------------------------ rings & bars

@Composable
private fun Ring(
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier,
    stroke: Dp = 7.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val track = LocalContentColor.current.copy(alpha = 0.16f)
    Box(contentAlignment = Alignment.Center, modifier = modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val s = stroke.toPx()
            val d = size.minDimension - s
            val topLeft = Offset((size.width - d) / 2f, (size.height - d) / 2f)
            drawArc(track, 0f, 360f, false, topLeft, Size(d, d), style = Stroke(s))
            drawArc(color, -90f, 360f * fraction.coerceIn(0f, 1f), false, topLeft, Size(d, d), style = Stroke(s, cap = StrokeCap.Round))
        }
        content()
    }
}

@Composable
private fun BatteryWidget(t: SystemTelemetry, vm: MainViewModel) {
    val fg = LocalContentColor.current
    val phoneColor = if (t.batteryPercent <= 20 && !t.isCharging) Color(0xFFFF453A) else Color(0xFF34C759)
    val btPercent = t.bluetoothBatteryPercent
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val ring = minOf(maxHeight - 22.dp, (maxWidth - 24.dp) / 2).coerceIn(44.dp, 96.dp)
        Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Ring(t.batteryPercent / 100f, phoneColor, Modifier.size(ring)) {
                    Icon(
                        if (t.isCharging) Icons.Rounded.FlashOn else Icons.Rounded.PhoneAndroid,
                        null,
                        tint = fg,
                        modifier = Modifier.size(ring * 0.36f)
                    )
                }
                Text("${t.batteryPercent}%", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 3.dp))
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.clickable { vm.requestPermission("bluetooth") }
            ) {
                Ring((btPercent ?: 0) / 100f, Color(0xFF0A84FF), Modifier.size(ring)) {
                    Icon(Icons.Rounded.Headphones, null, tint = fg.copy(alpha = if (btPercent == null) 0.4f else 1f), modifier = Modifier.size(ring * 0.36f))
                }
                Text(
                    when {
                        btPercent != null -> "$btPercent%"
                        t.bluetoothDeviceName.isNotBlank() -> t.bluetoothDeviceName
                        else -> "No device"
                    },
                    fontSize = if (btPercent != null) 14.sp else 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = fg.copy(alpha = if (btPercent == null) 0.6f else 1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun StepsWidget(t: SystemTelemetry, vm: MainViewModel) {
    val fg = LocalContentColor.current
    val accent = LocalWidgetAccent.current
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .clickable { vm.requestPermission("steps") },
        contentAlignment = Alignment.Center
    ) {
        val ring = minOf(maxHeight, maxWidth * 0.5f).coerceIn(56.dp, 120.dp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Ring(t.stepsToday.toFloat() / t.stepGoal.coerceAtLeast(1), accent, Modifier.size(ring), stroke = 9.dp) {
                Icon(Icons.Rounded.DirectionsWalk, null, tint = fg, modifier = Modifier.size(ring * 0.36f))
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text("%,d".format(t.stepsToday), fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Text("of %,d steps".format(t.stepGoal), fontSize = 12.sp, color = fg.copy(alpha = 0.7f))
            }
        }
    }
}

@Composable
private fun NowPlayingWidget(vm: MainViewModel) {
    val fg = LocalContentColor.current
    val accent = LocalWidgetAccent.current
    val media by vm.mediaState.collectAsState()
    val connected by OmniNotificationListenerService.connected.collectAsState()
    if (!connected) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .clickable { vm.requestPermission("notification_access") }
        ) {
            Icon(Icons.Rounded.MusicNote, null, tint = fg, modifier = Modifier.size(26.dp))
            Text("Now playing", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text("Tap to allow notification access", fontSize = 12.sp, color = fg.copy(alpha = 0.75f), textAlign = TextAlign.Center)
        }
        return
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val art = minOf(maxHeight, 84.dp)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxSize()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(art)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.25f))
                    .clickable { media.packageName?.let { vm.launchPackage(it) } }
            ) {
                val artwork = media.artwork
                if (artwork != null) {
                    Image(artwork, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Icon(Icons.Rounded.MusicNote, null, tint = fg, modifier = Modifier.size(art * 0.45f))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(media.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(media.artist.ifBlank { if (media.hasSession) "" else "Start music in any app" }, fontSize = 12.sp, color = fg.copy(alpha = 0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (media.durationMs > 0L) {
                    Box(
                        Modifier
                            .padding(top = 6.dp)
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(fg.copy(alpha = 0.18f))
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth((media.positionMs.toFloat() / media.durationMs).coerceIn(0f, 1f))
                                .fillMaxHeight()
                                .background(accent)
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                    MediaButton(Icons.Rounded.SkipPrevious, fg) { OmniNotificationListenerService.skipPrevious() }
                    MediaButton(if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, fg, big = true) {
                        OmniNotificationListenerService.togglePlayPause()
                    }
                    MediaButton(Icons.Rounded.SkipNext, fg) { OmniNotificationListenerService.skipNext() }
                }
            }
        }
    }
}

@Composable
private fun MediaButton(icon: ImageVector, tint: Color, big: Boolean = false, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(if (big) 40.dp else 36.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) { Icon(icon, null, tint = tint, modifier = Modifier.size(if (big) 30.dp else 24.dp)) }
}

@Composable
private fun BoxScope.PhotoWidget(widget: WidgetInstance, onPick: () -> Unit) {
    val uris = widget.photoUris
    if (uris.isEmpty()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .clickable(onClick = onPick)
                .padding(12.dp)
        ) {
            Icon(Icons.Rounded.Photo, null, modifier = Modifier.size(28.dp))
            Text("Tap to choose photos", fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
        }
        return
    }
    var index by remember(uris) { mutableIntStateOf(0) }
    LaunchedEffect(uris) {
        while (uris.size > 1) {
            delay(7000)
            index = (index + 1) % uris.size
        }
    }
    Crossfade(targetState = index, animationSpec = tween(900), label = "photo") { i ->
        AsyncImage(
            model = uris[i.coerceIn(0, uris.lastIndex)],
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
    if (widget.text.isNotBlank()) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x99000000)))))
        Text(
            widget.text,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp)
        )
    }
}

@Composable
private fun MeterRow(label: String, percent: Int, summary: String, color: Color) {
    val fg = LocalContentColor.current
    Column {
        Row(Modifier.fillMaxWidth()) {
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(summary, fontSize = 11.sp, color = fg.copy(alpha = 0.7f), maxLines = 1)
        }
        Box(
            Modifier
                .padding(top = 4.dp)
                .fillMaxWidth()
                .height(7.dp)
                .clip(CircleShape)
                .background(fg.copy(alpha = 0.16f))
        ) {
            Box(
                Modifier
                    .fillMaxWidth((percent / 100f).coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

@Composable
private fun SystemMonitorWidget(t: SystemTelemetry) {
    val fg = LocalContentColor.current
    val accent = LocalWidgetAccent.current
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
        MeterRow("Memory", t.ramUsedPercent, t.ramSummary, accent)
        MeterRow("Storage", t.storageUsedPercent, t.storageSummary, Color(0xFFFF9F0A))
        if (t.networkLabel.isNotBlank()) {
            Text(t.networkLabel, fontSize = 11.sp, color = fg.copy(alpha = 0.7f), maxLines = 1)
        }
    }
}

// ------------------------------------------------------------ notes & text

@Composable
fun TextEntryDialog(
    title: String,
    initial: String,
    singleLine: Boolean,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var value by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                singleLine = singleLine,
                maxLines = if (singleLine) 1 else 6,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = { TextButton(onClick = { onSave(value) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun TodoWidget(vm: MainViewModel) {
    val fg = LocalContentColor.current
    val accent = LocalWidgetAccent.current
    val settings by vm.settings.collectAsState()
    var adding by remember { mutableStateOf(false) }
    val items = settings.todoItems
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val fit = ((maxHeight.value - 30f) / 28f).toInt().coerceAtLeast(1)
        Column(Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("To-do", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = accent, modifier = Modifier.weight(1f))
                Text("${items.count { !it.done }} left", fontSize = 11.sp, color = fg.copy(alpha = 0.6f))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.25f))
                        .clickable { adding = true }
                ) { Icon(Icons.Rounded.Add, "Add", tint = fg, modifier = Modifier.size(18.dp)) }
            }
            if (items.isEmpty()) {
                Text("Nothing to do. Tap + to add.", fontSize = 12.sp, color = fg.copy(alpha = 0.65f), modifier = Modifier.padding(top = 8.dp))
            }
            items.sortedBy { it.done }.take(fit).forEach { item ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .clickable { vm.toggleTodo(item.id) }
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(if (item.done) accent else Color.Transparent)
                            .border(1.5.dp, if (item.done) accent else fg.copy(alpha = 0.6f), CircleShape)
                    ) {
                        if (item.done) Icon(Icons.Rounded.Check, null, tint = Color.Black, modifier = Modifier.size(13.dp))
                    }
                    Text(
                        item.text,
                        fontSize = 13.sp,
                        color = fg.copy(alpha = if (item.done) 0.5f else 1f),
                        textDecoration = if (item.done) TextDecoration.LineThrough else null,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 8.dp)
                    )
                    if (item.done) {
                        Icon(
                            Icons.Rounded.Close,
                            "Delete",
                            tint = fg.copy(alpha = 0.6f),
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .clickable { vm.deleteTodo(item.id) }
                                .padding(3.dp)
                        )
                    }
                }
            }
        }
    }
    if (adding) {
        TextEntryDialog("New to-do", "", singleLine = true, onDismiss = { adding = false }) {
            vm.addTodo(it)
            adding = false
        }
    }
}

@Composable
private fun NoteWidget(widget: WidgetInstance, vm: MainViewModel) {
    val fg = LocalContentColor.current
    var editing by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxSize()
            .clickable { editing = true }
    ) {
        Text(widget.title.ifBlank { "Note" }, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = LocalWidgetAccent.current)
        Text(
            widget.text.ifBlank { "Tap to write a note" },
            fontSize = 14.sp,
            lineHeight = 19.sp,
            color = fg.copy(alpha = if (widget.text.isBlank()) 0.6f else 1f),
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
    if (editing) {
        TextEntryDialog("Note", widget.text, singleLine = false, onDismiss = { editing = false }) {
            vm.updateWidget(widget.copy(text = it))
            editing = false
        }
    }
}

private val builtInQuotes = listOf(
    "The best way out is always through." to "Robert Frost",
    "Well begun is half done." to "Aristotle",
    "Simplicity is the ultimate sophistication." to "Leonardo da Vinci",
    "What we think, we become." to "Buddha",
    "It always seems impossible until it is done." to "Nelson Mandela",
    "Action is the foundational key to all success." to "Pablo Picasso",
    "The journey of a thousand miles begins with one step." to "Lao Tzu",
    "Whatever you are, be a good one." to "Abraham Lincoln",
    "Little by little, one travels far." to "J. R. R. Tolkien",
    "Dream big. Start small. Act now." to "Robin Sharma",
    "Stay hungry, stay foolish." to "Stewart Brand",
    "He who has a why can bear almost any how." to "Friedrich Nietzsche"
)

@Composable
private fun QuoteWidget(t: SystemTelemetry, widget: WidgetInstance) {
    val fg = LocalContentColor.current
    val (text, author) = if (widget.text.isNotBlank()) widget.text to widget.title
    else builtInQuotes[(t.dayOfMonth + t.monthName.length) % builtInQuotes.size]
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
        Icon(Icons.Rounded.FormatQuote, null, tint = LocalWidgetAccent.current, modifier = Modifier.size(22.dp))
        Text(text, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium, fontStyle = FontStyle.Italic, overflow = TextOverflow.Ellipsis)
        if (author.isNotBlank()) {
            Text("— $author", fontSize = 11.sp, color = fg.copy(alpha = 0.7f), modifier = Modifier.padding(top = 4.dp))
        }
    }
}
