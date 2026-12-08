package com.omnihome.launcher.ui.home.wave

import android.app.AlarmManager
import android.content.Context
import android.text.format.DateFormat
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.WidgetMenuRequest
import com.omnihome.launcher.data.model.AppEntry
import com.omnihome.launcher.data.model.LauncherSettings
import com.omnihome.launcher.data.model.MediaPlaybackState
import com.omnihome.launcher.data.model.SystemTelemetry
import com.omnihome.launcher.data.model.WaveAlign
import com.omnihome.launcher.data.model.WaveIconLook
import com.omnihome.launcher.data.model.WidgetInstance
import com.omnihome.launcher.services.OmniNotificationListenerService
import com.omnihome.launcher.ui.components.AppIconImage
import com.omnihome.launcher.ui.components.BoundsHolder
import com.omnihome.launcher.ui.components.LabelShadow
import com.omnihome.launcher.ui.components.longPressOverChildren
import com.omnihome.launcher.ui.home.WidgetColumn
import com.omnihome.launcher.ui.theme.LocalOmniTokens
import com.omnihome.launcher.ui.widgets.WidgetView
import com.omnihome.launcher.ui.widgets.listHeight
import com.omnihome.launcher.ui.widgets.weatherIcon
import com.omnihome.launcher.ui.widgets.widgetFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** The look of the Wave list, worked out once from the settings. */
class WaveLook(
    val font: FontFamily,
    val scale: Float,
    val accent: Color,
    val right: Boolean,
    val iconFilter: ColorFilter?,
    val rowGap: Dp
) {
    val shadow: TextStyle = TextStyle(shadow = LabelShadow, fontFamily = font)
    fun sp(base: Float): TextUnit = (base * scale).sp
}

/** A highlight colour that can still be read on top of a wallpaper. */
private fun readable(color: Color): Color =
    if (color.luminance() < 0.35f) lerp(color, Color.White, 0.55f) else color

fun waveIconFilter(look: WaveIconLook, accent: Color): ColorFilter? = when (look) {
    WaveIconLook.ORIGINAL -> null
    WaveIconLook.MONO -> ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
    WaveIconLook.TINTED -> {
        // brightness of the picture, painted in the highlight colour
        val c = readable(accent)
        val k = 1.15f
        ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    0.213f * c.red * k, 0.715f * c.red * k, 0.072f * c.red * k, 0f, 0f,
                    0.213f * c.green * k, 0.715f * c.green * k, 0.072f * c.green * k, 0f, 0f,
                    0.213f * c.blue * k, 0.715f * c.blue * k, 0.072f * c.blue * k, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }
}

@Composable
fun rememberWaveLook(settings: LauncherSettings): WaveLook {
    val cfg = settings.wave
    val themeAccent = LocalOmniTokens.current.accent
    return remember(cfg.font, cfg.textSizePercent, cfg.align, cfg.iconLook, cfg.rowSpacingDp, cfg.accentHighlights, themeAccent) {
        WaveLook(
            font = widgetFontFamily(cfg.font),
            scale = cfg.textSizePercent.coerceIn(70, 150) / 100f,
            accent = if (cfg.accentHighlights) readable(themeAccent) else Color.White,
            right = cfg.align == WaveAlign.RIGHT,
            iconFilter = waveIconFilter(cfg.iconLook, themeAccent),
            rowGap = cfg.rowSpacingDp.coerceIn(2, 20).dp
        )
    }
}

/** App picture for the Wave list: the normal one, or grey / tinted when the user chose that. */
@Composable
fun WaveIcon(app: AppEntry, size: Dp, shape: Shape, filter: ColorFilter?, modifier: Modifier = Modifier) {
    val bmp = app.icon
    if (bmp == null || filter == null) {
        AppIconImage(app, size, shape, modifier)
    } else {
        Image(
            bitmap = bmp,
            contentDescription = app.displayName,
            contentScale = if (app.iconPreShaped) ContentScale.Fit else ContentScale.Crop,
            colorFilter = filter,
            modifier = modifier
                .size(size)
                .then(if (app.iconPreShaped) Modifier else Modifier.clip(shape))
        )
    }
}

private fun nextAlarmText(context: Context): String? = runCatching {
    val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return null
    val at = manager.nextAlarmClock?.triggerTime ?: return null
    val now = System.currentTimeMillis()
    if (at <= now) return null
    val time = DateFormat.getTimeFormat(context).format(Date(at))
    if (at - now < 24L * 60L * 60L * 1000L) time
    else SimpleDateFormat("EEE", Locale.getDefault()).format(Date(at)) + " " + time
}.getOrNull()

/** The block at the top of the Wave home: date, clock, weather, battery, next alarm, next event. */
@Composable
fun WaveHeader(t: SystemTelemetry, settings: LauncherSettings, look: WaveLook, vm: MainViewModel) {
    val cfg = settings.wave
    val context = LocalContext.current
    val plain = remember { MutableInteractionSource() }
    val soft = Color(0xD9FFFFFF)
    val alarm = remember(t.hours, t.minutes, cfg.showAlarm) { if (cfg.showAlarm) nextAlarmText(context) else null }
    Column(
        horizontalAlignment = if (look.right) Alignment.End else Alignment.Start,
        modifier = Modifier.fillMaxWidth()
    ) {
        if (cfg.showDate) {
            Text(
                "${t.dayOfWeek}, ${t.dayOfMonth} ${t.monthName}",
                color = Color.White, fontSize = look.sp(16f), fontWeight = FontWeight.Medium, style = look.shadow,
                modifier = Modifier.clickable(interactionSource = plain, indication = null) { vm.openCalendarApp() }
            )
        }
        if (cfg.showClock) {
            Row(
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier.clickable(interactionSource = plain, indication = null) { vm.openClockApp() }
            ) {
                Text(
                    t.timeText, color = Color.White, fontSize = look.sp(52f), lineHeight = look.sp(56f),
                    fontWeight = FontWeight.Light, style = look.shadow
                )
                if (t.amPm.isNotBlank()) {
                    Text(
                        t.amPm, color = Color.White, fontSize = look.sp(15f), style = look.shadow,
                        modifier = Modifier.padding(start = 5.dp, bottom = 10.dp)
                    )
                }
            }
        }
        if (cfg.showWeather || cfg.showBattery) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (cfg.showWeather) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable(interactionSource = plain, indication = null) {
                            if (t.weatherLoaded) vm.telemetryProvider.refreshWeatherAsync(force = true) else vm.requestPermission("location")
                        }
                    ) {
                        if (t.weatherLoaded) {
                            Icon(weatherIcon(t.weatherCode), null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Text(
                                "  ${t.weatherTempC}° ${t.weatherCondition}", color = Color.White, fontSize = look.sp(14f),
                                style = look.shadow, maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Text("Tap for weather", color = soft, fontSize = look.sp(14f), style = look.shadow)
                        }
                    }
                }
                if (cfg.showWeather && cfg.showBattery) {
                    Text("   •   ", color = soft, fontSize = look.sp(14f), style = look.shadow)
                }
                if (cfg.showBattery) {
                    Text(
                        "${t.batteryPercent}%" + if (t.isCharging) " charging" else "",
                        color = if (!t.isCharging && t.batteryPercent <= 15) Color(0xFFFF8A80) else soft,
                        fontSize = look.sp(14f), style = look.shadow, maxLines = 1
                    )
                }
            }
        }
        if (alarm != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(top = 3.dp)
                    .clickable(interactionSource = plain, indication = null) { vm.openClockApp() }
            ) {
                Icon(Icons.Rounded.Alarm, null, tint = soft, modifier = Modifier.size(15.dp))
                Text("  $alarm", color = soft, fontSize = look.sp(14f), style = look.shadow, maxLines = 1)
            }
        }
        if (cfg.showCalendar) {
            if (!t.calendarPermission) {
                Text(
                    "Tap to show your next event", color = soft, fontSize = look.sp(14f), style = look.shadow,
                    modifier = Modifier
                        .padding(top = 3.dp)
                        .clickable(interactionSource = plain, indication = null) { vm.requestPermission("calendar") }
                )
            } else if (t.nextCalendarEvent.isNotBlank() && t.nextCalendarEvent != "No upcoming events") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(top = 3.dp)
                        .clickable(interactionSource = plain, indication = null) { vm.openCalendarApp() }
                ) {
                    Icon(Icons.Rounded.Event, null, tint = soft, modifier = Modifier.size(15.dp))
                    Text(
                        "  ${t.nextCalendarEvent}", color = soft, fontSize = look.sp(14f), style = look.shadow,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/** What is playing right now, with previous, play or pause, and next. */
@Composable
fun WaveMediaStrip(media: MediaPlaybackState, look: WaveLook, vm: MainViewModel, modifier: Modifier = Modifier) {
    if (!media.hasSession) return
    val plain = remember { MutableInteractionSource() }
    val open = { media.packageName?.let { vm.launchPackage(it) } }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier.fillMaxWidth()) {
        val art = media.artwork
        if (art != null) {
            Image(
                bitmap = art,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(interactionSource = plain, indication = null) { open() }
            )
            Spacer(Modifier.width(10.dp))
        }
        Column(
            Modifier
                .weight(1f)
                .padding(end = 6.dp)
                .clickable(interactionSource = plain, indication = null) { open() }
        ) {
            Text(
                media.title, color = Color.White, fontSize = look.sp(14f), fontWeight = FontWeight.Medium,
                style = look.shadow, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            if (media.artist.isNotBlank()) {
                Text(
                    media.artist, color = Color(0xCCFFFFFF), fontSize = look.sp(12f),
                    style = look.shadow, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
        Icon(
            Icons.Rounded.SkipPrevious, "Previous", tint = Color.White,
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .clickable { OmniNotificationListenerService.skipPrevious() }
                .padding(5.dp)
        )
        Icon(
            if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play or pause", tint = Color.White,
            modifier = Modifier
                .padding(horizontal = 2.dp)
                .size(36.dp)
                .clip(CircleShape)
                .background(Color(0x33FFFFFF))
                .clickable { OmniNotificationListenerService.togglePlayPause() }
                .padding(6.dp)
        )
        Icon(
            Icons.Rounded.SkipNext, "Next", tint = Color.White,
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .clickable { OmniNotificationListenerService.skipNext() }
                .padding(5.dp)
        )
    }
}

fun waveWidgetName(widget: WidgetInstance, settings: LauncherSettings): String {
    val kind = widget.readyKind
    val widgyId = widget.widgyId
    return when {
        kind != null -> kind.title
        widgyId != null -> settings.customWidgyConfigs.firstOrNull { it.id == widgyId }?.name ?: "Custom widget"
        else -> "App widget"
    }
}

/**
 * The widgets above the favourites. Several widgets share one place:
 * swipe sideways to go through them. Long press opens the widget menu.
 */
@Composable
fun WaveWidgetStack(widgetIds: List<String>, settings: LauncherSettings, vm: MainViewModel, modifier: Modifier = Modifier) {
    val widgets = widgetIds.mapNotNull { id -> settings.widgets.firstOrNull { it.id == id } }
    if (widgets.isEmpty()) return
    if (widgets.size == 1 || !settings.wave.widgetStack) {
        WidgetColumn(widgets.take(2).map { it.id }, settings, vm, modifier)
        return
    }
    val haptics = LocalHapticFeedback.current
    val pager = rememberPagerState(pageCount = { widgets.size })
    val tallest = widgets.maxOf { it.listHeight(settings.customWidgyConfigs).value }.coerceIn(60f, 210f)
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        HorizontalPager(
            state = pager,
            pageSpacing = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(tallest.dp)
        ) { index ->
            val widget = widgets.getOrNull(index)
            if (widget != null) {
                key(widget.id) {
                    val bounds = remember { BoundsHolder() }
                    Box(
                        Modifier
                            .fillMaxSize()
                            .onGloballyPositioned { bounds.rect = it.boundsInRoot() }
                            .longPressOverChildren(widget.id) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                vm.showWidgetMenu(WidgetMenuRequest(widget.id, bounds.rect))
                            }
                    ) {
                        WidgetView(widget, vm, Modifier.fillMaxSize())
                    }
                }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(top = 7.dp)
        ) {
            widgets.forEachIndexed { i, _ ->
                Box(
                    Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (i == pager.currentPage) Color.White else Color(0x66FFFFFF))
                )
            }
        }
    }
}
