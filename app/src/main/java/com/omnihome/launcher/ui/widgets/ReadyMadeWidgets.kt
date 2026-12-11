package com.omnihome.launcher.ui.widgets

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Paint
import android.graphics.Typeface
import android.hardware.Sensor
import android.hardware.SensorManager
import android.net.Uri
import android.os.Build
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.*
import com.omnihome.launcher.services.OmniNotificationListenerService
import com.omnihome.launcher.ui.components.LocalOmniMotion
import com.omnihome.launcher.ui.components.OmniMotion
import com.omnihome.launcher.ui.look.DotMatrixTimeText
import com.omnihome.launcher.ui.look.omniLiquidGlass
import com.omnihome.launcher.ui.theme.LocalOmniLiquidGlass
import com.omnihome.launcher.ui.theme.LocalOmniTokens
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JavaTextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.IsoFields
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

val LocalWidgetAccent = compositionLocalOf { Color(0xFF22D3EE) }
val LocalWidgetFont = compositionLocalOf { WidgetFont.DEFAULT }
val LocalWidgetTextAlign = compositionLocalOf { WidgyTextAlign.CENTER }
val LocalWidgetDefaultCornerDp = compositionLocalOf<Dp?> { null }

internal fun widgetHorizontalAlignment(align: WidgyTextAlign): Alignment.Horizontal = when (align) {
    WidgyTextAlign.LEFT -> Alignment.Start
    WidgyTextAlign.CENTER -> Alignment.CenterHorizontally
    WidgyTextAlign.RIGHT -> Alignment.End
}

internal fun widgetBoxAlignment(align: WidgyTextAlign): Alignment = when (align) {
    WidgyTextAlign.LEFT -> Alignment.CenterStart
    WidgyTextAlign.CENTER -> Alignment.Center
    WidgyTextAlign.RIGHT -> Alignment.CenterEnd
}

internal fun widgetTextAlign(align: WidgyTextAlign): TextAlign = when (align) {
    WidgyTextAlign.LEFT -> TextAlign.Start
    WidgyTextAlign.CENTER -> TextAlign.Center
    WidgyTextAlign.RIGHT -> TextAlign.End
}

private fun systemFont(name: String): FontFamily =
    runCatching { FontFamily(Typeface.create(name, Typeface.NORMAL)) }.getOrDefault(FontFamily.Default)

fun widgetFontFamily(font: WidgetFont): FontFamily = when (font) {
    WidgetFont.DEFAULT -> FontFamily.Default
    WidgetFont.ROUNDED -> systemFont("sans-serif-rounded")
    WidgetFont.SERIF -> FontFamily.Serif
    WidgetFont.MONO -> FontFamily.Monospace
    WidgetFont.CONDENSED -> systemFont("sans-serif-condensed")
    WidgetFont.CURSIVE -> FontFamily.Cursive
    WidgetFont.LIGHT -> systemFont("sans-serif-light")
    WidgetFont.THIN -> systemFont("sans-serif-thin")
    WidgetFont.BLACK -> systemFont("sans-serif-black")
    WidgetFont.CASUAL -> systemFont("casual")
    WidgetFont.SMALL_CAPS -> systemFont("sans-serif-smallcaps")
    WidgetFont.SERIF_MONO -> systemFont("serif-monospace")
    WidgetFont.DOT_MATRIX -> FontFamily.Monospace
}

@Composable
fun widgetBackground(style: WidgetStyle, shape: androidx.compose.ui.graphics.Shape): Modifier {
    val tokens = LocalOmniTokens.current
    val liquid = LocalOmniLiquidGlass.current
    val a = style.opacity.coerceIn(0f, 1f)
    return when (style.background) {
        WidgetBackground.GLASS -> Modifier.omniLiquidGlass(
            shape = shape,
            tokens = tokens,
            liquidGlass = liquid,
            surfaceAlpha = (tokens.glassSurface.alpha * a).coerceIn(0.08f, 0.92f)
        )
        WidgetBackground.SOLID -> Modifier.background(Color(style.colorA).copy(alpha = a))
        WidgetBackground.GRADIENT -> {
            val from = Color(style.colorA).copy(alpha = a)
            val to = Color(style.colorB).copy(alpha = a)
            val angle = style.gradientAngle
            Modifier.drawBehind {
                val rad = Math.toRadians(angle.toDouble())
                val cx = size.width / 2f
                val cy = size.height / 2f
                val half = ((abs(cos(rad)) * size.width + abs(sin(rad)) * size.height) / 2.0).toFloat()
                val dx = (cos(rad) * half).toFloat()
                val dy = (sin(rad) * half).toFloat()
                drawRect(
                    Brush.linearGradient(
                        colors = listOf(from, to),
                        start = Offset(cx - dx, cy - dy),
                        end = Offset(cx + dx, cy + dy)
                    )
                )
            }
        }
        WidgetBackground.PHOTO -> Modifier.background(Color(0xFF111827))
        WidgetBackground.CLEAR -> Modifier
    }
}

/** The card every built-in widget sits in. Colours, font, border and background come from the widget's style. */
@Composable
fun WidgetFrame(
    style: WidgetStyle,
    modifier: Modifier = Modifier,
    corner: Dp = Dp.Unspecified,
    contentPadding: Dp = 14.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val defaultCorner = LocalWidgetDefaultCornerDp.current
    val resolvedCorner = if (corner != Dp.Unspecified) {
        corner
    } else if (style.cornerRadiusDp == 22f && defaultCorner != null) {
        defaultCorner
    } else {
        style.cornerRadiusDp.coerceIn(0f, 60f).dp
    }
    val shape = RoundedCornerShape(resolvedCorner)
    val density = LocalDensity.current
    val textShadow = if (style.textShadow) {
        Shadow(
            color = Color(0xB3000000),
            offset = Offset(0f, with(density) { 1.5.dp.toPx() }),
            blurRadius = with(density) { 4.dp.toPx() }
        )
    } else null
    Box(
        modifier = modifier
            .clip(shape)
            .then(widgetBackground(style, shape))
    ) {
        if (style.background == WidgetBackground.PHOTO && style.backgroundPhotoUri != null) {
            val blurModifier = if (style.photoBlurDp > 0.5f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Modifier.blur(style.photoBlurDp.dp)
            } else Modifier
            val fallbackDim = if (style.photoBlurDp > 0.5f && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                (style.photoBlurDp / 120f).coerceIn(0f, 0.2f)
            } else 0f
            AsyncImage(
                model = style.backgroundPhotoUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .then(blurModifier)
            )
            Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = (style.photoDim + fallbackDim).coerceIn(0f, 0.9f))))
        }
        if (style.tintStrength > 0.01f) {
            Box(Modifier.matchParentSize().background(Color(style.tintColor).copy(alpha = style.tintStrength.coerceIn(0f, 0.9f))))
        }
        if (style.borderWidthDp > 0.1f) {
            Box(Modifier.matchParentSize().border(style.borderWidthDp.dp, Color(style.borderColor), shape))
        }
        CompositionLocalProvider(
            LocalContentColor provides Color(style.textColor),
            LocalTextStyle provides LocalTextStyle.current.copy(
                fontFamily = widgetFontFamily(style.font),
                shadow = textShadow,
                textAlign = widgetTextAlign(style.textAlign)
            ),
            LocalWidgetAccent provides Color(style.accentColor),
            LocalWidgetFont provides style.font,
            LocalWidgetTextAlign provides style.textAlign,
            LocalDensity provides Density(density.density, density.fontScale * style.textScale.coerceIn(0.6f, 1.6f))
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
        ReadyWidgetKind.NOTES_TODO, ReadyWidgetKind.AGENDA -> 220.dp
        ReadyWidgetKind.WORLD_CLOCK -> 190.dp
        ReadyWidgetKind.PHOTO_SLIDESHOW -> 200.dp
        ReadyWidgetKind.WEATHER_DETAILS, ReadyWidgetKind.SUN_TIMES -> 180.dp
        ReadyWidgetKind.NEXT_EVENT, ReadyWidgetKind.SYSTEM_MONITOR -> 120.dp
        ReadyWidgetKind.BLANK -> 80.dp
        else -> 156.dp
    }
}

@Composable
fun ReadyWidget(widget: WidgetInstance, vm: MainViewModel, modifier: Modifier = Modifier) {
    val t by vm.telemetry.collectAsState()
    val context = LocalContext.current
    // a timed/weather widget shows another design while its rule matches
    val w = if (widget.timedRules.isEmpty()) widget else widget.activeDesign(t.hours * 60 + t.minutes, isoDayOfWeekNow(), t)
    val kind = w.readyKind ?: return
    val timedActive = w !== widget
    val openEditor = { vm.setEditingWidget(widget.id) }
    val hasUrl = w.tapUrl.isNotBlank()
    val hasShortcut = !w.tapShortcutPkg.isNullOrBlank() && !w.tapShortcutId.isNullOrBlank()
    val hasTapOverride = hasUrl || hasShortcut || w.tapAction != GestureAction.NONE
    Box(modifier) {
        when (kind) {
            ReadyWidgetKind.SEARCH_BAR -> SearchBarWidget(w.style, Modifier.fillMaxSize()) { vm.setSearchOpen(true) }
            ReadyWidgetKind.BLANK -> BlankWidget(w)
            ReadyWidgetKind.PHOTO_SLIDESHOW -> WidgetFrame(w.style, Modifier.fillMaxSize(), contentPadding = 0.dp) {
                PhotoWidget(w, t, openEditor)
            }
            else -> WidgetFrame(w.style, Modifier.fillMaxSize()) {
                when (kind) {
                    ReadyWidgetKind.DIGITAL_CLOCK -> DigitalClockWidget(t, w.variant)
                    ReadyWidgetKind.FLIP_CLOCK -> FlipClockWidget(t)
                    ReadyWidgetKind.ANALOG_CLOCK -> AnalogFace(w.variant, showSeconds = w.optBool("seconds", true))
                    ReadyWidgetKind.WORD_CLOCK -> WordClockWidget(t)
                    ReadyWidgetKind.WORLD_CLOCK -> WorldClockWidget(t, w)
                    ReadyWidgetKind.DATE -> DateWidget(t, w.variant)
                    ReadyWidgetKind.MONTH_CALENDAR -> MonthCalendarWidget(t, w, vm)
                    ReadyWidgetKind.CALENDAR_COUNTDOWN -> CountdownWidget(t, w)
                    ReadyWidgetKind.NEXT_EVENT -> NextEventWidget(t, vm)
                    ReadyWidgetKind.WEATHER_HOURLY -> WeatherWidget(t, w, vm)
                    ReadyWidgetKind.WEATHER_WEEK -> WeatherWeekWidget(t, w, vm)
                    ReadyWidgetKind.DUAL_BATTERY -> BatteryWidget(t, w.variant, vm)
                    ReadyWidgetKind.STEP_RINGS -> StepsWidget(t, w, vm)
                    ReadyWidgetKind.MUSIC_VISUALIZER -> NowPlayingWidget(w.variant, vm)
                    ReadyWidgetKind.SYSTEM_MONITOR -> SystemMonitorWidget(t)
                    ReadyWidgetKind.NOTES_TODO -> TodoWidget(w, vm)
                    ReadyWidgetKind.NOTE -> NoteWidget(w, timedActive, openEditor) { vm.updateWidget(widget.copy(text = it)) }
                    ReadyWidgetKind.QUOTE -> QuoteWidget(t, w)
                    ReadyWidgetKind.SUN_TIMES -> SunTimesWidget(t, w, vm)
                    ReadyWidgetKind.MOON_PHASE -> MoonPhaseWidget(t)
                    ReadyWidgetKind.WEATHER_DETAILS -> WeatherDetailsWidget(t, w, vm)
                    ReadyWidgetKind.AGENDA -> AgendaWidget(t, w, vm)
                    ReadyWidgetKind.TIME_PROGRESS -> TimeProgressWidget(t, w.variant)
                    ReadyWidgetKind.ACTIVITY_RINGS -> ActivityRingsWidget(t, w, vm)
                    ReadyWidgetKind.CUSTOM_TEXT -> CustomTextWidget(w, openEditor)
                    else -> Unit
                }
            }
        }
        if (hasTapOverride) {
            // a tap action takes the whole widget, so taps no longer reach the buttons inside it
            val defaultCorner = LocalWidgetDefaultCornerDp.current
            val tapCorner = if (w.style.cornerRadiusDp == 22f && defaultCorner != null) {
                defaultCorner
            } else {
                w.style.cornerRadiusDp.coerceIn(0f, 60f).dp
            }
            Box(
                Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(tapCorner))
                    .clickable {
                        when {
                            hasUrl -> {
                                val trimmed = w.tapUrl.trim()
                                val url = if (trimmed.contains(":")) trimmed else "https://$trimmed"
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }.onFailure { vm.showToast("Could not open link") }
                            }
                            hasShortcut -> {
                                val pkg = w.tapShortcutPkg ?: return@clickable
                                val sid = w.tapShortcutId ?: return@clickable
                                vm.startShortcut(ShortcutEntry(packageName = pkg, id = sid, label = "", icon = null))
                            }
                            else -> vm.runWidgetAction(w.tapAction, w.tapPackage)
                        }
                    }
            )
        }
    }
}

/** A short message with an icon, used when a widget has nothing real to show yet. */
@Composable
internal fun WidgetHint(icon: ImageVector, title: String, hint: String, onClick: (() -> Unit)? = null) {
    val fg = LocalContentColor.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(26.dp))
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
        Text(hint, fontSize = 12.sp, lineHeight = 15.sp, color = fg.copy(alpha = 0.75f), textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
}

/** The current time, refreshed every second. The shared clock only ticks when the minute changes. */
@Composable
internal fun rememberSecondTicker(zone: ZoneId? = null): State<ZonedDateTime> {
    val z = zone ?: ZoneId.systemDefault()
    return produceState(initialValue = ZonedDateTime.now(z), z) {
        while (true) {
            value = ZonedDateTime.now(z)
            delay(1000L - (System.currentTimeMillis() % 1000L) + 10L)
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
                .then(if (style.borderWidthDp > 0.1f) Modifier.border(style.borderWidthDp.dp, Color(style.borderColor), shape) else Modifier)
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
                fontFamily = widgetFontFamily(style.font),
                style = if (style.textShadow) {
                    LocalTextStyle.current.copy(
                        shadow = Shadow(
                            color = Color(0xB3000000),
                            offset = Offset(0f, with(LocalDensity.current) { 1.5.dp.toPx() }),
                            blurRadius = with(LocalDensity.current) { 4.dp.toPx() }
                        )
                    )
                } else LocalTextStyle.current
            )
        }
    }
}

// ------------------------------------------------------------------ clocks

@Composable
private fun DigitalClockWidget(t: SystemTelemetry, variant: Int) {
    val fg = LocalContentColor.current
    val accent = LocalWidgetAccent.current
    val align = LocalWidgetTextAlign.current
    val hAlign = widgetHorizontalAlignment(align)
    val isDotMatrix = LocalWidgetFont.current == WidgetFont.DOT_MATRIX
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = widgetBoxAlignment(align)) {
        val w = maxWidth.value
        val h = maxHeight.value
        if (isDotMatrix && variant != 3) {
            val dotDp = (minOf(w / 28f, h / 11f)).coerceIn(3f, 9f).dp
            Column(horizontalAlignment = hAlign) {
                DotMatrixTimeText(
                    text = t.timeText,
                    dotSize = dotDp,
                    color = fg
                )
                if (variant != 4) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        listOf(t.amPm, t.dateText).filter { it.isNotBlank() }.joinToString("  •  "),
                        fontSize = 11.sp,
                        color = accent,
                        maxLines = 1
                    )
                }
            }
            return@BoxWithConstraints
        }
        when (variant) {
            1 -> {
                val parts = t.timeText.split(":")
                val big = minOf(w * 0.5f, h * 0.4f).coerceIn(24f, 92f)
                Column(horizontalAlignment = hAlign) {
                    Text(parts.getOrNull(0) ?: "--", fontSize = big.sp, lineHeight = (big * 0.98f).sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(parts.getOrNull(1) ?: "--", fontSize = big.sp, lineHeight = (big * 0.98f).sp, fontWeight = FontWeight.Light, color = accent, maxLines = 1)
                }
            }
            2 -> {
                val big = minOf(w / 3.2f, h * 0.48f).coerceIn(26f, 80f)
                Column(horizontalAlignment = hAlign) {
                    Text(t.dayOfWeek.uppercase(), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = accent, maxLines = 1)
                    Text(t.timeText, fontSize = big.sp, lineHeight = (big * 1.05f).sp, fontWeight = FontWeight.Black, maxLines = 1)
                    Text(
                        listOf(t.amPm, "${t.dayOfMonth} ${t.monthName}").filter { it.isNotBlank() }.joinToString("  •  "),
                        fontSize = 12.sp, color = fg.copy(alpha = 0.8f), maxLines = 1
                    )
                }
            }
            3 -> {
                val now by rememberSecondTicker()
                val is24 = t.amPm.isBlank()
                val text = remember(now, is24) {
                    now.format(DateTimeFormatter.ofPattern(if (is24) "HH:mm:ss" else "h:mm:ss", Locale.getDefault()))
                }
                val big = minOf(w / 4.8f, h * 0.45f).coerceIn(20f, 64f)
                Column(horizontalAlignment = hAlign) {
                    Text(text, fontSize = big.sp, lineHeight = (big * 1.05f).sp, fontWeight = FontWeight.Medium, maxLines = 1)
                    Text(
                        listOf(t.amPm, t.dateText).filter { it.isNotBlank() }.joinToString("  •  "),
                        fontSize = 12.sp, color = fg.copy(alpha = 0.8f), maxLines = 1
                    )
                }
            }
            4 -> {
                val big = minOf(w / 2.9f, h * 0.62f).coerceIn(26f, 110f)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(t.timeText, fontSize = big.sp, lineHeight = (big * 1.05f).sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    if (t.amPm.isNotBlank()) {
                        Text(t.amPm, fontSize = (big * 0.24f).sp, color = accent, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp, bottom = (big * 0.16f).dp))
                    }
                }
            }
            5 -> {
                DotMatrixClockContent(timeText = t.timeText, amPm = t.amPm, dateText = t.dateText, fg = fg, accent = accent)
            }
            else -> {
                val big = minOf(w / 3.4f, h * 0.5f).coerceIn(26f, 76f)
                Column(horizontalAlignment = hAlign) {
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
    }
}

private val DotMatrixGlyphs: Map<Char, IntArray> = mapOf(
    '0' to intArrayOf(0b01110, 0b10001, 0b10011, 0b10101, 0b11001, 0b10001, 0b01110),
    '1' to intArrayOf(0b00100, 0b01100, 0b00100, 0b00100, 0b00100, 0b00100, 0b01110),
    '2' to intArrayOf(0b01110, 0b10001, 0b00001, 0b00110, 0b01000, 0b10000, 0b11111),
    '3' to intArrayOf(0b11110, 0b00001, 0b00001, 0b01110, 0b00001, 0b00001, 0b11110),
    '4' to intArrayOf(0b00010, 0b00110, 0b01010, 0b10010, 0b11111, 0b00010, 0b00010),
    '5' to intArrayOf(0b11111, 0b10000, 0b11110, 0b00001, 0b00001, 0b10001, 0b01110),
    '6' to intArrayOf(0b01110, 0b10000, 0b10000, 0b11110, 0b10001, 0b10001, 0b01110),
    '7' to intArrayOf(0b11111, 0b00001, 0b00010, 0b00100, 0b01000, 0b01000, 0b01000),
    '8' to intArrayOf(0b01110, 0b10001, 0b10001, 0b01110, 0b10001, 0b10001, 0b01110),
    '9' to intArrayOf(0b01110, 0b10001, 0b10001, 0b01111, 0b00001, 0b00001, 0b01110),
    ':' to intArrayOf(0b00000, 0b00100, 0b00100, 0b00000, 0b00100, 0b00100, 0b00000),
    '-' to intArrayOf(0b00000, 0b00000, 0b00000, 0b01110, 0b00000, 0b00000, 0b00000)
)

@Composable
private fun DotMatrixClockContent(
    timeText: String,
    amPm: String,
    dateText: String,
    fg: Color,
    accent: Color
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxSize()
    ) {
        val chars = timeText.trim()
        Canvas(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .weight(1f, fill = false)
                .heightIn(min = 40.dp, max = 96.dp)
        ) {
            if (chars.isEmpty()) return@Canvas
            val colsPerChar = 5
            val gapCols = 1
            val totalCols = chars.length * colsPerChar + (chars.length - 1) * gapCols
            val step = minOf(size.width / totalCols.coerceAtLeast(1), size.height / 7f)
            val radius = step * 0.36f
            val totalW = totalCols * step
            val totalH = 7f * step
            val startX = (size.width - totalW) / 2f
            val startY = (size.height - totalH) / 2f
            var colOffset = 0
            chars.forEach { ch ->
                val mask = DotMatrixGlyphs[ch] ?: IntArray(7)
                val isColon = ch == ':'
                for (r in 0 until 7) {
                    for (c in 0 until colsPerChar) {
                        val lit = (mask[r] and (1 shl (colsPerChar - 1 - c))) != 0
                        val dotColor = when {
                            lit && isColon -> accent
                            lit -> fg
                            else -> fg.copy(alpha = 0.12f)
                        }
                        drawCircle(
                            color = dotColor,
                            radius = radius,
                            center = Offset(
                                startX + (colOffset + c + 0.5f) * step,
                                startY + (r + 0.5f) * step
                            )
                        )
                    }
                }
                colOffset += colsPerChar + gapCols
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            listOf(amPm, dateText).filter { it.isNotBlank() }.joinToString("  •  "),
            fontSize = 11.sp,
            color = fg.copy(alpha = 0.78f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FlipClockWidget(t: SystemTelemetry) {
    val fg = LocalContentColor.current
    val parts = t.timeText.split(":")
    val hh = parts.getOrNull(0)?.padStart(2, '0') ?: "--"
    val mm = parts.getOrNull(1)?.padStart(2, '0') ?: "--"
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val cardH = minOf(maxHeight * 0.8f, maxWidth * 0.42f)
        val cardW = cardH * 1.05f
        val font = (cardH.value * 0.62f).sp
        val roomForDate = maxHeight > 110.dp
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FlipClockCard(digits = hh, cardW = cardW, cardH = cardH, fontSize = font, fg = fg)
                FlipClockCard(digits = mm, cardW = cardW, cardH = cardH, fontSize = font, fg = fg)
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
private fun FlipClockHalf(
    digits: String,
    fontSize: TextUnit,
    fg: Color,
    cardColor: Color,
    shape: Shape,
    shadeAlpha: Float = 0f,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .clip(shape)
            .background(cardColor)
    ) {
        Text(digits, fontSize = fontSize, fontWeight = FontWeight.Bold, color = fg, maxLines = 1)
        if (shadeAlpha > 0.005f) {
            Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = shadeAlpha.coerceIn(0f, 0.7f))))
        }
    }
}

@Composable
private fun FlipClockCard(
    digits: String,
    cardW: Dp,
    cardH: Dp,
    fontSize: TextUnit,
    fg: Color
) {
    val motion = LocalOmniMotion.current
    val cornerPx = with(LocalDensity.current) { 14.dp.toPx() }
    val cardColor = Color(0xE6101114)

    var currentDigits by remember { mutableStateOf(digits) }
    var previousDigits by remember { mutableStateOf(digits) }
    val flipAnim = remember { Animatable(1f) }

    LaunchedEffect(digits, motion.reduceMotion) {
        if (digits != currentDigits) {
            previousDigits = currentDigits
            currentDigits = digits
            if (motion.reduceMotion) {
                flipAnim.snapTo(1f)
            } else {
                flipAnim.snapTo(0f)
                flipAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = OmniMotion.durationMs(motion, 480),
                        easing = FastOutSlowInEasing
                    )
                )
            }
        }
    }

    val topHalfShape = remember(cornerPx) {
        GenericShape { size, _ ->
            addRoundRect(
                RoundRect(
                    left = 0f,
                    top = 0f,
                    right = size.width,
                    bottom = size.height / 2f,
                    topLeftCornerRadius = CornerRadius(cornerPx, cornerPx),
                    topRightCornerRadius = CornerRadius(cornerPx, cornerPx)
                )
            )
        }
    }
    val bottomHalfShape = remember(cornerPx) {
        GenericShape { size, _ ->
            addRoundRect(
                RoundRect(
                    left = 0f,
                    top = size.height / 2f,
                    right = size.width,
                    bottom = size.height,
                    bottomLeftCornerRadius = CornerRadius(cornerPx, cornerPx),
                    bottomRightCornerRadius = CornerRadius(cornerPx, cornerPx)
                )
            )
        }
    }

    val progress = flipAnim.value
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(width = cardW, height = cardH)
    ) {
        // Static top shows the incoming value; static bottom holds the outgoing value until phase 2 finishes
        FlipClockHalf(currentDigits, fontSize, fg, cardColor, topHalfShape)
        FlipClockHalf(if (progress < 1f) previousDigits else currentDigits, fontSize, fg, cardColor, bottomHalfShape)

        if (progress < 1f) {
            if (progress <= 0.5f) {
                val phase = (progress * 2f).coerceIn(0f, 1f)
                FlipClockHalf(
                    digits = previousDigits,
                    fontSize = fontSize,
                    fg = fg,
                    cardColor = cardColor,
                    shape = topHalfShape,
                    shadeAlpha = 0.38f * phase,
                    modifier = Modifier.graphicsLayer {
                        rotationX = -90f * phase
                        cameraDistance = 12f * density
                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                    }
                )
            } else {
                val phase = ((progress - 0.5f) * 2f).coerceIn(0f, 1f)
                FlipClockHalf(
                    digits = currentDigits,
                    fontSize = fontSize,
                    fg = fg,
                    cardColor = cardColor,
                    shape = bottomHalfShape,
                    shadeAlpha = 0.38f * (1f - phase),
                    modifier = Modifier.graphicsLayer {
                        rotationX = 90f * (1f - phase)
                        cameraDistance = 12f * density
                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                    }
                )
            }
        }

        Box(
            Modifier
                .fillMaxWidth()
                .height(1.5.dp)
                .background(Color(0xFF000000))
        )
    }
}

private val romanNumerals = listOf("XII", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI")

/**
 * An analog clock in one of six faces: 0 classic, 1 minimal, 2 numbers, 3 roman, 4 dots, 5 bold.
 * With a [zone] it shows the time of that place.
 */
@Composable
internal fun AnalogFace(
    variant: Int,
    modifier: Modifier = Modifier.fillMaxSize(),
    zone: ZoneId? = null,
    showSeconds: Boolean = true
) {
    val fg = LocalContentColor.current
    val accent = LocalWidgetAccent.current
    val now by rememberSecondTicker(zone)
    Canvas(modifier) {
        val r = size.minDimension / 2f
        val c = Offset(size.width / 2f, size.height / 2f)
        fun point(angleDeg: Double, radius: Float): Offset {
            val a = Math.toRadians(angleDeg)
            return Offset(c.x + (radius * cos(a)).toFloat(), c.y + (radius * sin(a)).toFloat())
        }

        fun numerals(labels: List<String>, step: Int, sizeFactor: Float) {
            val paint = Paint().apply {
                isAntiAlias = true
                color = fg.toArgb()
                textAlign = Paint.Align.CENTER
                textSize = r * sizeFactor
                typeface = Typeface.DEFAULT_BOLD
            }
            drawIntoCanvas { canvas ->
                labels.forEachIndexed { i, label ->
                    if (i % step == 0) {
                        val p = point(i * 30.0 - 90.0, r * 0.76f)
                        canvas.nativeCanvas.drawText(label, p.x, p.y - (paint.ascent() + paint.descent()) / 2f, paint)
                    }
                }
            }
        }

        fun ticks(everyHour: Boolean, long: Float, short: Float) {
            for (i in 0 until 12) {
                val main = i % 3 == 0
                if (!main && !everyHour) continue
                val ang = i * 30.0 - 90.0
                drawLine(
                    color = fg.copy(alpha = if (main) 0.9f else 0.5f),
                    start = point(ang, r * (if (main) long else short)),
                    end = point(ang, r * 0.96f),
                    strokeWidth = (if (main) 2.5f else 1.5f).dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        when (variant) {
            1 -> drawCircle(fg.copy(alpha = 0.9f), radius = 2.5.dp.toPx(), center = point(-90.0, r * 0.9f))
            2 -> {
                drawCircle(fg.copy(alpha = 0.10f), radius = r, center = c)
                numerals((0 until 12).map { if (it == 0) "12" else it.toString() }, 1, 0.2f)
            }
            3 -> {
                drawCircle(fg.copy(alpha = 0.35f), radius = r, center = c, style = Stroke(1.5.dp.toPx()))
                numerals(romanNumerals, 3, 0.2f)
                for (i in 0 until 12) {
                    if (i % 3 != 0) drawCircle(fg.copy(alpha = 0.55f), radius = 1.6.dp.toPx(), center = point(i * 30.0 - 90.0, r * 0.82f))
                }
            }
            4 -> for (i in 0 until 12) {
                val main = i % 3 == 0
                drawCircle(
                    if (main) accent else fg.copy(alpha = 0.6f),
                    radius = (if (main) 3.4f else 2f).dp.toPx(),
                    center = point(i * 30.0 - 90.0, r * 0.9f)
                )
            }
            5 -> {
                drawCircle(fg.copy(alpha = 0.14f), radius = r, center = c)
                for (i in 0 until 4) {
                    val ang = i * 90.0 - 90.0
                    drawLine(fg, point(ang, r * 0.74f), point(ang, r * 0.92f), 5.dp.toPx(), StrokeCap.Round)
                }
            }
            else -> {
                drawCircle(fg.copy(alpha = 0.10f), radius = r, center = c)
                drawCircle(fg.copy(alpha = 0.35f), radius = r, center = c, style = Stroke(1.5.dp.toPx()))
                ticks(everyHour = true, long = 0.82f, short = 0.9f)
            }
        }

        val h = now.hour % 12
        val m = now.minute
        val s = now.second
        val bold = variant == 5
        val hourLen = if (variant == 2 || variant == 3) 0.44f else 0.5f
        val minuteLen = if (variant == 2 || variant == 3) 0.62f else 0.76f
        drawLine(fg, c, point((h + m / 60.0) * 30.0 - 90.0, r * hourLen), (if (bold) 7f else 4f).dp.toPx(), StrokeCap.Round)
        drawLine(
            if (bold) accent else fg, c, point((m + s / 60.0) * 6.0 - 90.0, r * minuteLen),
            (if (bold) 5f else 2.5f).dp.toPx(), StrokeCap.Round
        )
        if (showSeconds) {
            drawLine(accent, c, point(s * 6.0 - 90.0, r * 0.84f), 1.2.dp.toPx(), StrokeCap.Round)
        }
        drawCircle(accent, radius = (if (bold) 4.5f else 3f).dp.toPx(), center = c)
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
    val hAlign = widgetHorizontalAlignment(LocalWidgetTextAlign.current)
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = hAlign) {
        Text("It's", fontSize = 15.sp, color = fg.copy(alpha = 0.7f), modifier = Modifier.fillMaxWidth())
        Text(
            timeInWords(t.hours, t.minutes),
            fontSize = 26.sp,
            lineHeight = 30.sp,
            fontWeight = FontWeight.SemiBold,
            color = accent,
            modifier = Modifier.fillMaxWidth()
        )
        Text(t.dateText, fontSize = 12.sp, color = fg.copy(alpha = 0.7f), modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
    }
}

fun zoneCityName(zoneId: String): String = zoneId.substringAfterLast("/").replace("_", " ")

private class ZoneRow(val zone: ZoneId, val city: String, val time: String, val day: String)

@Composable
private fun WorldClockWidget(t: SystemTelemetry, widget: WidgetInstance) {
    val fg = LocalContentColor.current
    val zones = widget.timeZoneIds.ifEmpty { listOf("America/New_York", "Europe/London", "Asia/Dubai", "Asia/Tokyo") }
    val is24 = t.amPm.isBlank()
    val rows = remember(t.minutes, t.hours, zones, is24) {
        val fmt = DateTimeFormatter.ofPattern(if (is24) "HH:mm" else "h:mm a", Locale.getDefault())
        zones.mapNotNull { id ->
            runCatching {
                val zone = ZoneId.of(id)
                val z = ZonedDateTime.now(zone)
                ZoneRow(zone, zoneCityName(id), z.format(fmt), z.dayOfWeek.getDisplayName(JavaTextStyle.SHORT, Locale.getDefault()))
            }.getOrNull()
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val boxW = maxWidth
        val boxH = maxHeight
        if (widget.variant == 1) {
            val count = rows.size.coerceAtMost(if (boxW > 280.dp) 4 else if (boxW > 190.dp) 3 else 2).coerceAtLeast(1)
            val dial = minOf(boxH - 38.dp, (boxW - 12.dp) / count).coerceIn(34.dp, 110.dp)
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxSize()
            ) {
                rows.take(count).forEach { row ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        AnalogFace(0, Modifier.size(dial), zone = row.zone, showSeconds = false)
                        Text(row.city, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp).widthIn(max = dial + 10.dp))
                        Text(row.time, fontSize = 10.sp, color = fg.copy(alpha = 0.7f), maxLines = 1)
                    }
                }
            }
        } else {
            val fit = ((boxH.value - 22f) / 30f).toInt().coerceAtLeast(1)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("World clock", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = fg.copy(alpha = 0.7f))
                rows.take(fit).forEach { row ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(row.city, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text(row.day, fontSize = 11.sp, color = fg.copy(alpha = 0.6f), modifier = Modifier.padding(end = 8.dp))
                        Text(row.time, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- calendar

@Composable
private fun DateWidget(t: SystemTelemetry, variant: Int) {
    val fg = LocalContentColor.current
    val accent = LocalWidgetAccent.current
    val align = LocalWidgetTextAlign.current
    val hAlign = widgetHorizontalAlignment(align)
    val today = remember(t.dayOfMonth, t.monthName) { LocalDate.now() }
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = widgetBoxAlignment(align)) {
        val w = maxWidth.value
        val h = maxHeight.value
        when (variant) {
            1 -> Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.Center, horizontalAlignment = hAlign) {
                Text(t.dayOfWeek, fontSize = 26.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${t.dayOfMonth} ${t.monthName}", fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(today.year.toString(), fontSize = 13.sp, color = fg.copy(alpha = 0.7f))
            }
            2 -> {
                val start = today.minusDays((today.dayOfWeek.value - 1).toLong())
                Column(Modifier.fillMaxWidth()) {
                    Text(
                        "${t.monthName} ${today.year}".uppercase(),
                        fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accent, maxLines = 1,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    Row(Modifier.fillMaxWidth()) {
                        for (i in 0 until 7) {
                            val d = start.plusDays(i.toLong())
                            val isToday = d == today
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                                Text(
                                    d.dayOfWeek.getDisplayName(JavaTextStyle.NARROW, Locale.getDefault()),
                                    fontSize = 11.sp, color = fg.copy(alpha = 0.6f), maxLines = 1
                                )
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .padding(top = 4.dp)
                                        .size(minOf(w / 7f - 4f, 34f).coerceAtLeast(18f).dp)
                                        .clip(CircleShape)
                                        .background(if (isToday) accent else Color.Transparent)
                                ) {
                                    Text(
                                        d.dayOfMonth.toString(),
                                        fontSize = 13.sp,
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
            3 -> {
                val week = today.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.Center, horizontalAlignment = hAlign) {
                    Text("DAY", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accent)
                    Text(today.dayOfYear.toString(), fontSize = minOf(h * 0.36f, 56f).coerceAtLeast(26f).sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text("of ${today.lengthOfYear()}  •  week $week", fontSize = 12.sp, color = fg.copy(alpha = 0.75f), maxLines = 1)
                    ProgressLine(today.dayOfYear.toFloat() / today.lengthOfYear(), accent, Modifier.padding(top = 8.dp))
                }
            }
            else -> {
                val big = minOf(w * 0.45f, h * 0.5f).coerceIn(30f, 84f)
                Column(horizontalAlignment = hAlign) {
                    Text(t.dayOfWeek.uppercase(), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = accent, maxLines = 1)
                    Text(t.dayOfMonth.toString(), fontSize = big.sp, lineHeight = (big * 1.05f).sp, fontWeight = FontWeight.Light)
                    Text(t.monthName, fontSize = 13.sp, color = fg.copy(alpha = 0.8f), maxLines = 1)
                }
            }
        }
    }
}

/** A thin rounded progress bar. */
@Composable
internal fun ProgressLine(fraction: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 6.dp) {
    val track = LocalContentColor.current.copy(alpha = 0.16f)
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(track)
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .fillMaxHeight()
                .clip(CircleShape)
                .background(color)
        )
    }
}

@Composable
private fun MonthCalendarWidget(t: SystemTelemetry, widget: WidgetInstance, vm: MainViewModel) {
    val fg = LocalContentColor.current
    val accent = LocalWidgetAccent.current
    val context = LocalContext.current
    val mondayFirst = widget.optBool("monday")
    val showEvents = widget.optBool("events")
    val today = remember(t.dayOfMonth, t.monthName) { LocalDate.now() }
    val month = remember(today) { YearMonth.from(today) }
    val cells: List<Int?> = remember(month, mondayFirst) {
        val first = month.atDay(1).dayOfWeek.value // Monday = 1
        val lead = if (mondayFirst) first - 1 else first % 7
        val list = MutableList<Int?>(lead) { null }
        for (d in 1..month.lengthOfMonth()) list.add(d)
        while (list.size % 7 != 0) list.add(null)
        list
    }
    val eventDays by produceState(initialValue = emptySet<Int>(), month, showEvents, t.calendarPermission, t.hours) {
        value = if (!showEvents || !t.calendarPermission) emptySet() else {
            val zone = ZoneId.systemDefault()
            val from = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val to = month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
            WidgetLiveData.loadEvents(context, from, to, 400)
                .map { it.startDay() }
                .filter { YearMonth.from(it) == month }
                .map { it.dayOfMonth }
                .toSet()
        }
    }
    val headers = if (mondayFirst) listOf("M", "T", "W", "T", "F", "S", "S") else listOf("S", "M", "T", "W", "T", "F", "S")
    Column(
        Modifier
            .fillMaxSize()
            .clickable {
                if (showEvents && !t.calendarPermission) vm.requestPermission("calendar") else vm.openCalendarApp()
            }
    ) {
        Text(
            "${today.month.getDisplayName(JavaTextStyle.FULL, Locale.getDefault())} ${today.year}".uppercase(),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = accent,
            maxLines = 1
        )
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            headers.forEach { d ->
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
                            if (day in eventDays) {
                                Box(
                                    Modifier
                                        .align(Alignment.BottomCenter)
                                        .size(4.dp)
                                        .clip(CircleShape)
                                        .background(if (isToday) Color.Black else accent)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The day a countdown runs to. A yearly one moves on to its next anniversary once the day has passed. */
fun WidgetInstance.countdownTarget(today: LocalDate): LocalDate {
    val base = if (targetEpochDay > 0L) LocalDate.ofEpochDay(targetEpochDay) else LocalDate.of(today.year + 1, 1, 1)
    if (!optBool("yearly") || !base.isBefore(today)) return base
    val thisYear = base.withYear(today.year)
    return if (thisYear.isBefore(today)) base.withYear(today.year + 1) else thisYear
}

@Composable
private fun CountdownWidget(t: SystemTelemetry, widget: WidgetInstance) {
    val fg = LocalContentColor.current
    val accent = LocalWidgetAccent.current
    val hAlign = widgetHorizontalAlignment(LocalWidgetTextAlign.current)
    val today = remember(t.dayOfMonth, t.monthName) { LocalDate.now() }
    val target = widget.countdownTarget(today)
    val days = ChronoUnit.DAYS.between(today, target)
    val title = widget.title.ifBlank { if (widget.targetEpochDay > 0L) "the day" else "New Year" }
    val caption = when {
        days == 0L -> "$title is today"
        days > 0 -> "until $title"
        else -> "since $title"
    }
    val dateLine = target.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()))
    when (widget.variant) {
        1 -> {
            val parts = remember(t.minutes, t.hours, target) {
                val at = target.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                val minutes = abs(at - System.currentTimeMillis()) / 60_000L
                Triple(minutes / 1440L, (minutes / 60L) % 24L, minutes % 60L)
            }
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = hAlign) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(parts.first to "days", parts.second to "hours", parts.third to "min").forEach { (value, unit) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(value.toString(), fontSize = 30.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, color = accent, maxLines = 1)
                            Text(unit, fontSize = 10.sp, color = fg.copy(alpha = 0.65f))
                        }
                    }
                }
                Text(caption, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
                Text(dateLine, fontSize = 11.sp, color = fg.copy(alpha = 0.65f), modifier = Modifier.fillMaxWidth())
            }
        }
        2 -> {
            val from = widget.opt("from").toLongOrNull()?.let { LocalDate.ofEpochDay(it) }
                ?: if (widget.targetEpochDay > 0L) today else LocalDate.of(today.year, 1, 1)
            val total = ChronoUnit.DAYS.between(from, target).coerceAtLeast(1L)
            val done = ChronoUnit.DAYS.between(from, today).coerceIn(0L, total)
            BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val ring = minOf(maxHeight, maxWidth * 0.5f).coerceIn(56.dp, 120.dp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Ring(done.toFloat() / total, accent, Modifier.size(ring), stroke = 8.dp) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(abs(days).toString(), fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text("days", fontSize = 9.sp, color = fg.copy(alpha = 0.65f))
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(caption, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        Text(dateLine, fontSize = 11.sp, color = fg.copy(alpha = 0.65f))
                    }
                }
            }
        }
        else -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = hAlign) {
            Text(abs(days).toString(), fontSize = 46.sp, lineHeight = 48.sp, fontWeight = FontWeight.Bold, color = accent, modifier = Modifier.fillMaxWidth())
            Text(
                if (days == 0L) caption else "days $caption",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
            Text(dateLine, fontSize = 11.sp, color = fg.copy(alpha = 0.65f), modifier = Modifier.fillMaxWidth())
        }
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
internal fun WeatherSetup(vm: MainViewModel) {
    WidgetHint(Icons.Rounded.LocationOn, "Weather", "Tap to allow location") { vm.requestPermission("location") }
}

@Composable
private fun WeatherWidget(t: SystemTelemetry, widget: WidgetInstance, vm: MainViewModel) {
    val cityQuery = widget.opt("city", "").trim()
    var citySnap by remember(cityQuery) {
        mutableStateOf<com.omnihome.launcher.providers.SystemTelemetryProvider.CityWeatherSnapshot?>(null)
    }
    LaunchedEffect(cityQuery) {
        if (cityQuery.isNotEmpty()) {
            citySnap = vm.fetchCityWeather(cityQuery)
        } else {
            citySnap = null
        }
    }
    val snap = citySnap
    val effectiveTemp = snap?.tempC ?: t.weatherTempC
    val effectiveCode = snap?.code ?: t.weatherCode
    val effectiveCond = snap?.condition ?: t.weatherCondition
    val effectivePlace = snap?.place ?: t.weatherPlace
    val ready = snap != null || t.weatherLoaded
    if (!ready) {
        WeatherSetup(vm)
        return
    }
    val fg = LocalContentColor.current
    val context = LocalContext.current
    val f = widget.optBool("fahrenheit")
    val extras by WidgetLiveData.weather.collectAsState()
    if (widget.variant == 2) {
        LaunchedEffect(t.hours, t.weatherTempC) { WidgetLiveData.refreshWeather(context) }
    }
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .clickable {
                vm.telemetryProvider.refreshWeatherAsync(force = true)
                WidgetLiveData.refreshWeather(context, force = true)
            }
    ) {
        val boxW = maxWidth
        val boxH = maxHeight
        when (widget.variant) {
            1 -> Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(weatherIcon(effectiveCode), null, tint = fg, modifier = Modifier.size(minOf(boxH * 0.3f, 44.dp)))
                Text(tempText(effectiveTemp, f), fontSize = 38.sp, lineHeight = 40.sp, fontWeight = FontWeight.Light, maxLines = 1)
                Text(effectiveCond, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(
                        t.weatherDaily.firstOrNull()?.takeIf { snap == null }?.let { "H:${tempText(it.maxC, f)} L:${tempText(it.minC, f)}" },
                        effectivePlace.takeIf { it.isNotBlank() }
                    ).joinToString("  •  "),
                    fontSize = 11.sp, color = fg.copy(alpha = 0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            2 -> {
                val count = ((boxW.value) / 46f).toInt().coerceIn(3, 8)
                val showRain = boxH > 120.dp
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Icon(weatherIcon(effectiveCode), null, tint = fg, modifier = Modifier.size(20.dp))
                        Text(
                            "  ${tempText(effectiveTemp, f)}  $effectiveCond",
                            fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(effectivePlace, fontSize = 11.sp, color = fg.copy(alpha = 0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (extras.hourly.isEmpty()) {
                        Text("Loading the next hours…", fontSize = 12.sp, color = fg.copy(alpha = 0.7f))
                    } else {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            extras.hourly.take(count).forEach { hour ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(hour.label, fontSize = 10.sp, color = fg.copy(alpha = 0.7f), maxLines = 1)
                                    Icon(weatherIcon(hour.code), null, tint = fg, modifier = Modifier.padding(vertical = 3.dp).size(18.dp))
                                    Text(tempText(hour.tempC, f), fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                                    if (showRain) {
                                        Text("${hour.rainPercent}%", fontSize = 9.sp, color = LocalWidgetAccent.current, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            else -> {
                val showHourly = boxH > 118.dp && boxW > 200.dp && snap == null && t.weatherHourly.isNotEmpty()
                val hourCount = if (boxW > 300.dp) 6 else 5
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                effectivePlace.ifBlank { "My location" },
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(tempText(effectiveTemp, f), fontSize = 40.sp, lineHeight = 42.sp, fontWeight = FontWeight.Light)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Icon(weatherIcon(effectiveCode), null, tint = fg, modifier = Modifier.size(26.dp))
                            Text(effectiveCond, fontSize = 12.sp, color = fg.copy(alpha = 0.85f), maxLines = 1)
                            if (snap == null) {
                                t.weatherDaily.firstOrNull()?.let {
                                    Text("H:${tempText(it.maxC, f)}  L:${tempText(it.minC, f)}", fontSize = 11.sp, color = fg.copy(alpha = 0.7f), maxLines = 1)
                                }
                            }
                        }
                    }
                    if (showHourly) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            t.weatherHourly.take(hourCount).forEach { (label, temp) ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(label, fontSize = 10.sp, color = fg.copy(alpha = 0.7f), maxLines = 1)
                                    Text(tempText(temp, f), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeatherWeekWidget(t: SystemTelemetry, widget: WidgetInstance, vm: MainViewModel) {
    if (!t.weatherLoaded) {
        WeatherSetup(vm)
        return
    }
    val fg = LocalContentColor.current
    val accent = LocalWidgetAccent.current
    val f = widget.optBool("fahrenheit")
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val fit = ((maxHeight.value - 30f) / 27f).toInt().coerceIn(1, 7)
        val days = t.weatherDaily.take(fit)
        val lo = days.minOfOrNull { it.minC } ?: 0
        val hi = (days.maxOfOrNull { it.maxC } ?: 1).coerceAtLeast(lo + 1)
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(weatherIcon(t.weatherCode), null, tint = fg, modifier = Modifier.size(18.dp))
                Text(
                    "  ${tempText(t.weatherTempC, f)}  ${t.weatherCondition}  •  ${t.weatherPlace}",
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
                    Text(tempText(d.minC, f), fontSize = 12.sp, color = fg.copy(alpha = 0.65f), textAlign = TextAlign.End, modifier = Modifier.width(36.dp), maxLines = 1)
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
                    Text(tempText(d.maxC, f), fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.width(34.dp), maxLines = 1)
                }
            }
        }
    }
}

// ------------------------------------------------------------ rings & bars

@Composable
internal fun Ring(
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
private fun BatteryWidget(t: SystemTelemetry, variant: Int, vm: MainViewModel) {
    val fg = LocalContentColor.current
    val phoneColor = if (t.batteryPercent <= 20 && !t.isCharging) Color(0xFFFF453A) else Color(0xFF34C759)
    val btPercent = t.bluetoothBatteryPercent
    val state = if (t.isCharging) "Charging" else "On battery"
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val boxW = maxWidth
        val boxH = maxHeight
        when (variant) {
            1 -> {
                val ring = minOf(boxH, boxW).coerceIn(48.dp, 150.dp)
                Ring(t.batteryPercent / 100f, phoneColor, Modifier.size(ring), stroke = 9.dp) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${t.batteryPercent}%", fontSize = (ring.value * 0.22f).sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        if (ring > 90.dp) Text(state, fontSize = 10.sp, color = fg.copy(alpha = 0.7f), maxLines = 1)
                    }
                }
            }
            2 -> Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.Center) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (t.isCharging) Icons.Rounded.FlashOn else Icons.Rounded.PhoneAndroid, null, tint = fg, modifier = Modifier.size(18.dp))
                    Text("  Battery", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1)
                    Text("${t.batteryPercent}%", fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                ProgressLine(t.batteryPercent / 100f, phoneColor, Modifier.padding(top = 8.dp), height = 12.dp)
                Text(state, fontSize = 11.sp, color = fg.copy(alpha = 0.7f), modifier = Modifier.padding(top = 6.dp), maxLines = 1)
                if (btPercent != null && boxH > 110.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                        Icon(Icons.Rounded.Headphones, null, tint = fg, modifier = Modifier.size(16.dp))
                        Text("  ${t.bluetoothDeviceName.ifBlank { "Earbuds" }}", fontSize = 12.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("$btPercent%", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                    ProgressLine(btPercent / 100f, Color(0xFF0A84FF), Modifier.padding(top = 5.dp))
                }
            }
            3 -> {
                val big = minOf(boxW.value / 2.6f, boxH.value * 0.55f).coerceIn(28f, 96f)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(t.batteryPercent.toString(), fontSize = big.sp, lineHeight = (big * 1.05f).sp, fontWeight = FontWeight.Bold, color = phoneColor, maxLines = 1)
                        Text("%", fontSize = (big * 0.4f).sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = (big * 0.14f).dp))
                    }
                    Text(state, fontSize = 12.sp, color = fg.copy(alpha = 0.75f), maxLines = 1)
                }
            }
            else -> {
                val ring = minOf(boxH - 22.dp, (boxW - 24.dp) / 2).coerceIn(44.dp, 96.dp)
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
    }
}

/** 0 = steps are being counted, 1 = the permission is missing, 2 = the phone has no step sensor. */
@Composable
internal fun rememberStepSource(): Int {
    val context = LocalContext.current
    fun check(): Int {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        return when {
            sm?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) == null -> 2
            context.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED -> 1
            else -> 0
        }
    }
    val source by produceState(initialValue = check()) {
        while (value == 1) {
            delay(3000)
            value = check()
        }
    }
    return source
}

/** Shows why there are no steps, or returns true when real steps can be drawn. */
@Composable
internal fun stepsAvailable(vm: MainViewModel): Boolean {
    return when (rememberStepSource()) {
        1 -> {
            WidgetHint(Icons.Rounded.DirectionsWalk, "Steps", "Tap to allow step counting") { vm.requestPermission("steps") }
            false
        }
        2 -> {
            WidgetHint(Icons.Rounded.DirectionsWalk, "Steps", "This phone has no step sensor")
            false
        }
        else -> true
    }
}

@Composable
private fun StepsWidget(t: SystemTelemetry, widget: WidgetInstance, vm: MainViewModel) {
    if (!stepsAvailable(vm)) return
    val fg = LocalContentColor.current
    val accent = LocalWidgetAccent.current
    val goal = widget.optInt("goal", t.stepGoal).coerceAtLeast(1)
    val fraction = t.stepsToday.toFloat() / goal
    val km = t.stepsToday * 0.000762
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val boxW = maxWidth
        val boxH = maxHeight
        when (widget.variant) {
            1 -> Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.Center) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.DirectionsWalk, null, tint = accent, modifier = Modifier.size(20.dp))
                    Text("  Steps", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text("${(fraction * 100).toInt().coerceAtMost(999)}%", fontSize = 12.sp, color = fg.copy(alpha = 0.7f))
                }
                Text("%,d".format(t.stepsToday), fontSize = 28.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                ProgressLine(fraction, accent, Modifier.padding(top = 4.dp), height = 9.dp)
                Text("Goal %,d  •  about %.1f km".format(goal, km), fontSize = 11.sp, color = fg.copy(alpha = 0.7f), modifier = Modifier.padding(top = 5.dp), maxLines = 1)
            }
            2 -> {
                val big = minOf(boxW.value / 3.6f, boxH.value * 0.45f).coerceIn(26f, 72f)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("%,d".format(t.stepsToday), fontSize = big.sp, lineHeight = (big * 1.05f).sp, fontWeight = FontWeight.Bold, color = accent, maxLines = 1)
                    Text("steps today", fontSize = 13.sp, maxLines = 1)
                    Text("about %.1f km".format(km), fontSize = 11.sp, color = fg.copy(alpha = 0.7f), maxLines = 1)
                }
            }
            3 -> {
                val days = t.stepHistory.takeLast(7)
                val peak = maxOf(goal, days.maxOfOrNull { it.second } ?: 1)
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("7-day steps", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text("%,d today".format(t.stepsToday), fontSize = 11.sp, color = accent, fontWeight = FontWeight.Medium)
                    }
                    if (days.isEmpty()) {
                        Text("Daily totals appear here as days are recorded.", fontSize = 11.sp, color = fg.copy(alpha = 0.65f))
                    } else {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.Bottom,
                            modifier = Modifier.fillMaxWidth().height(54.dp)
                        ) {
                            days.forEachIndexed { idx, (_, count) ->
                                val barFrac = (count.toFloat() / peak).coerceIn(0.08f, 1f)
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.55f)
                                            .weight(1f),
                                        contentAlignment = Alignment.BottomCenter
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .fillMaxHeight(barFrac)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(if (idx == days.lastIndex) accent else fg.copy(alpha = 0.35f))
                                        )
                                    }
                                    Text(
                                        "${count / 1000}k",
                                        fontSize = 9.sp,
                                        color = fg.copy(alpha = 0.6f),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
            else -> {
                val ring = minOf(boxH, boxW * 0.5f).coerceIn(56.dp, 120.dp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Ring(fraction, accent, Modifier.size(ring), stroke = 9.dp) {
                        Icon(Icons.Rounded.DirectionsWalk, null, tint = fg, modifier = Modifier.size(ring * 0.36f))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text("%,d".format(t.stepsToday), fontSize = 26.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text("of %,d steps".format(goal), fontSize = 12.sp, color = fg.copy(alpha = 0.7f), maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun NowPlayingWidget(variant: Int, vm: MainViewModel) {
    val fg = LocalContentColor.current
    val accent = LocalWidgetAccent.current
    val media by vm.mediaState.collectAsState()
    val connected by OmniNotificationListenerService.connected.collectAsState()
    if (!connected) {
        WidgetHint(Icons.Rounded.MusicNote, "Now playing", "Tap to allow notification access") { vm.requestPermission("notification_access") }
        return
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val boxW = maxWidth
        val boxH = maxHeight
        if (variant == 1) {
            val art = minOf(boxH - 74.dp, boxW).coerceIn(40.dp, 220.dp)
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxSize()) {
                if (boxH > 150.dp) {
                    MediaArt(media, accent, fg, art) { media.packageName?.let { vm.launchPackage(it) } }
                }
                Text(media.title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                Text(
                    media.artist.ifBlank { if (media.hasSession) "" else "Start music in any app" },
                    fontSize = 11.sp, color = fg.copy(alpha = 0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                MediaButtons(media.isPlaying, fg)
            }
        } else {
            val art = minOf(boxH, 84.dp)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxSize()) {
                MediaArt(media, accent, fg, art) { media.packageName?.let { vm.launchPackage(it) } }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(media.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(media.artist.ifBlank { if (media.hasSession) "" else "Start music in any app" }, fontSize = 12.sp, color = fg.copy(alpha = 0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (media.durationMs > 0L) {
                        ProgressLine(media.positionMs.toFloat() / media.durationMs, accent, Modifier.padding(top = 6.dp), height = 3.dp)
                    }
                    MediaButtons(media.isPlaying, fg)
                }
            }
        }
    }
}

@Composable
private fun MediaArt(media: MediaPlaybackState, accent: Color, fg: Color, size: Dp, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(accent.copy(alpha = 0.25f))
            .clickable(onClick = onClick)
    ) {
        val artwork = media.artwork
        if (artwork != null) {
            Image(artwork, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Icon(Icons.Rounded.MusicNote, null, tint = fg, modifier = Modifier.size(size * 0.45f))
        }
    }
}

@Composable
private fun MediaButtons(isPlaying: Boolean, fg: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
        MediaButton(Icons.Rounded.SkipPrevious, fg) { OmniNotificationListenerService.skipPrevious() }
        MediaButton(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, fg, big = true) {
            OmniNotificationListenerService.togglePlayPause()
        }
        MediaButton(Icons.Rounded.SkipNext, fg) { OmniNotificationListenerService.skipNext() }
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
private fun BoxScope.PhotoWidget(widget: WidgetInstance, t: SystemTelemetry, onPick: () -> Unit) {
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
    val seconds = widget.optInt("interval", 7).coerceIn(2, 3600)
    val shuffle = widget.optBool("shuffle")
    val fit = widget.optBool("fit")
    val overlay = widget.opt("overlay", "caption")
    var index by remember(uris) { mutableIntStateOf(0) }
    LaunchedEffect(uris, seconds, shuffle) {
        while (uris.size > 1) {
            delay(seconds * 1000L)
            index = if (shuffle) {
                var next = (0 until uris.size).random()
                if (next == index) next = (next + 1) % uris.size
                next
            } else (index + 1) % uris.size
        }
    }
    Crossfade(targetState = index, animationSpec = tween(900), label = "photo") { i ->
        AsyncImage(
            model = uris[i.coerceIn(0, uris.lastIndex)],
            contentDescription = null,
            contentScale = if (fit) ContentScale.Fit else ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .clickable(enabled = uris.size > 1) { index = (index + 1) % uris.size }
        )
    }
    val showTime = overlay == "time" || overlay == "both"
    val showDate = overlay == "date" || overlay == "both"
    val caption = if (overlay == "caption") widget.text else ""
    if (showTime || showDate || caption.isNotBlank()) {
        val align = LocalWidgetTextAlign.current
        val bottomAlign = when (align) {
            WidgyTextAlign.LEFT -> Alignment.BottomStart
            WidgyTextAlign.CENTER -> Alignment.BottomCenter
            WidgyTextAlign.RIGHT -> Alignment.BottomEnd
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x99000000)))))
        Column(
            horizontalAlignment = widgetHorizontalAlignment(align),
            modifier = Modifier
                .align(bottomAlign)
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            if (showTime) {
                Text(
                    listOf(t.timeText, t.amPm).filter { it.isNotBlank() }.joinToString(" "),
                    fontSize = 30.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (showDate) Text("${t.dayOfWeek}, ${t.dayOfMonth} ${t.monthName}", fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, modifier = Modifier.fillMaxWidth())
            if (caption.isNotBlank()) Text(caption, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth())
        }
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
        ProgressLine(percent / 100f, color, Modifier.padding(top = 4.dp), height = 7.dp)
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

/** "Today", "Tomorrow" or a short date for a task's due day. */
fun dueLabel(dueEpochDay: Long, today: LocalDate = LocalDate.now()): String {
    val diff = dueEpochDay - today.toEpochDay()
    return when {
        diff == 0L -> "Today"
        diff == 1L -> "Tomorrow"
        diff == -1L -> "Yesterday"
        else -> LocalDate.ofEpochDay(dueEpochDay).format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()))
    }
}

@Composable
private fun TodoWidget(widget: WidgetInstance, vm: MainViewModel) {
    val fg = LocalContentColor.current
    val accent = LocalWidgetAccent.current
    val settings by vm.settings.collectAsState()
    var adding by remember { mutableStateOf(false) }
    val hideDone = widget.optBool("hideDone")
    val listId = widget.opt("listId", "").trim()
    val todayDay = LocalDate.now().toEpochDay()
    val items = remember(settings.todoItems, listId) {
        if (listId.isEmpty()) settings.todoItems else settings.todoItems.filter { it.listId == listId }
    }
    val shown = items.filter { !hideDone || !it.done }
        .sortedWith(compareBy({ it.done }, { if (it.dueEpochDay > 0L) it.dueEpochDay else Long.MAX_VALUE }))
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val fit = ((maxHeight.value - 30f) / 28f).toInt().coerceAtLeast(1)
        Column(Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(widget.title.ifBlank { "To-do" }, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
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
            if (shown.isEmpty()) {
                Text(
                    if (items.isEmpty()) "Nothing to do. Tap + to add." else "All done.",
                    fontSize = 12.sp, color = fg.copy(alpha = 0.65f), modifier = Modifier.padding(top = 8.dp)
                )
            }
            shown.take(fit).forEach { item ->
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
                    if (item.dueEpochDay > 0L && !item.done) {
                        Text(
                            dueLabel(item.dueEpochDay),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (item.dueEpochDay < todayDay) Color(0xFFFF6B6B) else fg.copy(alpha = 0.65f),
                            maxLines = 1,
                            modifier = Modifier.padding(start = 6.dp)
                        )
                    }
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
            vm.addTodoToList(it, listId = listId)
            adding = false
        }
    }
}

@Composable
private fun NoteWidget(widget: WidgetInstance, timedActive: Boolean, openEditor: () -> Unit, onSave: (String) -> Unit) {
    val fg = LocalContentColor.current
    val hAlign = widgetHorizontalAlignment(LocalWidgetTextAlign.current)
    var editing by remember { mutableStateOf(false) }
    Column(
        horizontalAlignment = hAlign,
        modifier = Modifier
            .fillMaxSize()
            // a timed design keeps its own text, which is changed in the editor
            .clickable { if (timedActive) openEditor() else editing = true }
    ) {
        Text(widget.title.ifBlank { "Note" }, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = LocalWidgetAccent.current, modifier = Modifier.fillMaxWidth())
        Text(
            widget.text.ifBlank { "Tap to write a note" },
            fontSize = 14.sp,
            lineHeight = 19.sp,
            color = fg.copy(alpha = if (widget.text.isBlank()) 0.6f else 1f),
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
        )
    }
    if (editing) {
        TextEntryDialog("Note", widget.text, singleLine = false, onDismiss = { editing = false }) {
            onSave(it)
            editing = false
        }
    }
}

private val builtInQuotes = listOf(
    "The best way out is always through." to "Robert Frost",
    "Well begun is half done." to "Aristotle",
    "The journey of a thousand miles begins with one step." to "Lao Tzu",
    "It does not matter how slowly you go as long as you do not stop." to "Confucius",
    "Waste no more time arguing about what a good man should be. Be one." to "Marcus Aurelius",
    "While we wait for life, life passes." to "Seneca",
    "He who has a why to live can bear almost any how." to "Friedrich Nietzsche",
    "Lost time is never found again." to "Benjamin Franklin",
    "Well done is better than well said." to "Benjamin Franklin",
    "Energy and persistence conquer all things." to "Benjamin Franklin",
    "Little strokes fell great oaks." to "Benjamin Franklin",
    "Our life is frittered away by detail. Simplify, simplify." to "Henry David Thoreau",
    "Do what you can, with what you have, where you are." to "Theodore Roosevelt",
    "The only way to have a friend is to be one." to "Ralph Waldo Emerson",
    "Nothing great was ever achieved without enthusiasm." to "Ralph Waldo Emerson",
    "To thine own self be true." to "William Shakespeare",
    "Fortune favours the bold." to "Virgil",
    "Patience is bitter, but its fruit is sweet." to "Jean-Jacques Rousseau",
    "No act of kindness, no matter how small, is ever wasted." to "Aesop",
    "Begin, be bold, and venture to be wise." to "Horace",
    "The harder the conflict, the more glorious the triumph." to "Thomas Paine",
    "A smooth sea never made a skilled sailor." to "Proverb",
    "Fall seven times, stand up eight." to "Proverb"
)

@Composable
private fun QuoteWidget(t: SystemTelemetry, widget: WidgetInstance) {
    val fg = LocalContentColor.current
    val hAlign = widgetHorizontalAlignment(LocalWidgetTextAlign.current)
    val today = remember(t.dayOfMonth, t.monthName) { LocalDate.now() }
    val turn = today.dayOfYear + if (widget.opt("every") == "hour") t.hours else 0
    // several lines of your own text rotate like the built-in quotes do
    val own = widget.text.lines().map { it.trim() }.filter { it.isNotEmpty() }
    val (text, author) = when {
        own.size > 1 -> own[turn % own.size] to widget.title
        own.size == 1 -> own[0] to widget.title
        else -> builtInQuotes[turn % builtInQuotes.size]
    }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = hAlign) {
        Icon(Icons.Rounded.FormatQuote, null, tint = LocalWidgetAccent.current, modifier = Modifier.size(22.dp))
        Text(text, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium, fontStyle = FontStyle.Italic, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth())
        if (author.isNotBlank()) {
            Text("— $author", fontSize = 11.sp, color = fg.copy(alpha = 0.7f), modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
        }
    }
}
