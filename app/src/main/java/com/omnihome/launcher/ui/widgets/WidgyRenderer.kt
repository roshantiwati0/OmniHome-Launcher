package com.omnihome.launcher.ui.widgets

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.omnihome.launcher.data.model.*
import kotlin.math.cos
import kotlin.math.sin

/**
 * Draws a layer-by-layer custom widget (the Widgy-style designer output).
 * The size comes from [modifier]; every layer is placed as a fraction of that size.
 */
@Composable
fun WidgyWidgetCanvas(
    config: WidgyWidgetConfig,
    telemetry: SystemTelemetry,
    media: MediaPlaybackState,
    onTapAction: (GestureAction, String?) -> Unit,
    modifier: Modifier = Modifier,
    selectedLayerId: String? = null
) {
    val shape = RoundedCornerShape(config.cornerRadiusDp.dp)
    val bgModifier = when (config.backgroundStyle) {
        WidgyBackgroundStyle.GLASS -> Modifier
            .background(Color(config.bgColorHex).copy(alpha = config.backgroundOpacity.coerceIn(0.05f, 0.95f)))
            .border(1.dp, Color(0x36FFFFFF), shape)
        WidgyBackgroundStyle.TRANSPARENT_CROP -> Modifier
        WidgyBackgroundStyle.SOLID -> Modifier.background(Color(config.bgColorHex))
        WidgyBackgroundStyle.GRADIENT -> Modifier.background(
            Brush.linearGradient(listOf(Color(config.bgColorHex), Color(config.bgGradientEndHex)))
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .clip(shape)
            .then(bgModifier)
            .then(
                if (config.tapAction != GestureAction.NONE) Modifier.clickable { onTapAction(config.tapAction, config.tapPackage) }
                else Modifier
            )
    ) {
        val w = maxWidth
        val h = maxHeight

        config.layers.filter { it.visible }.forEach { layer ->
            val boxW: Dp = (w * layer.widthFraction).coerceAtLeast(8.dp)
            val boxH: Dp = (h * layer.heightFraction).coerceAtLeast(6.dp)
            val isText = layer.type == WidgyLayerType.TEXT
            // text is centred on its point and may be as wide as the widget
            val layerW = if (isText) w else boxW
            val layerH = if (isText) (layer.fontSizeSp * 1.5f).dp else boxH
            val base = Modifier
                .offset(x = w * layer.xFraction - layerW / 2, y = h * layer.yFraction - layerH / 2)
                .size(layerW, layerH)
                .graphicsLayer {
                    rotationZ = layer.rotation
                    alpha = layer.opacity.coerceIn(0f, 1f)
                }
                .then(
                    if (layer.id == selectedLayerId && !isText) Modifier.border(1.dp, Color(0xFFFFD60A), RoundedCornerShape(4.dp))
                    else Modifier
                )
                .then(
                    if (layer.tapAction != GestureAction.NONE) Modifier.clickable { onTapAction(layer.tapAction, layer.tapPackage) }
                    else Modifier
                )

            when (layer.type) {
                WidgyLayerType.TEXT -> Box(base, contentAlignment = Alignment.Center) {
                    Text(
                        text = resolveWidgyTags(layer.text, telemetry, media),
                        color = Color(layer.colorHex),
                        fontSize = layer.fontSizeSp.sp,
                        lineHeight = (layer.fontSizeSp * 1.2f).sp,
                        fontWeight = if (layer.bold) FontWeight.SemiBold else FontWeight.Normal,
                        fontFamily = widgetFontFamily(layer.font),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                WidgyLayerType.SHAPE -> Box(
                    base
                        .clip(RoundedCornerShape(layer.cornerRadiusDp.dp))
                        .background(Color(layer.accentHex))
                )

                WidgyLayerType.RING_PROGRESS -> {
                    val pct = resolveProgressFraction(layer.progressDataTag, telemetry)
                    Box(base, contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxSize()) {
                            val stroke = (size.minDimension * 0.12f).coerceAtLeast(3.dp.toPx())
                            val d = size.minDimension - stroke
                            val tl = Offset((size.width - d) / 2f, (size.height - d) / 2f)
                            drawArc(Color(0x30FFFFFF), 0f, 360f, false, tl, Size(d, d), style = Stroke(stroke))
                            drawArc(Color(layer.accentHex), -90f, 360f * pct, false, tl, Size(d, d), style = Stroke(stroke, cap = StrokeCap.Round))
                        }
                        Text(
                            text = "${(pct * 100).toInt()}%",
                            color = Color(layer.colorHex),
                            fontSize = (minOf(boxW, boxH).value * 0.24f).coerceIn(8f, 22f).sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = widgetFontFamily(layer.font)
                        )
                    }
                }

                WidgyLayerType.BAR_PROGRESS -> {
                    val pct = resolveProgressFraction(layer.progressDataTag, telemetry)
                    Box(
                        base
                            .clip(CircleShape)
                            .background(Color(0x30FFFFFF))
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(pct.coerceIn(0f, 1f))
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(Color(layer.accentHex))
                        )
                    }
                }

                WidgyLayerType.ANALOG_CLOCK -> Canvas(base) {
                    val r = size.minDimension / 2f
                    val c = Offset(size.width / 2f, size.height / 2f)
                    drawCircle(Color(0x22FFFFFF), radius = r, center = c)
                    val hAng = Math.toRadians(((telemetry.hours % 12) + telemetry.minutes / 60f) * 30.0 - 90.0)
                    val mAng = Math.toRadians(telemetry.minutes * 6.0 - 90.0)
                    drawLine(Color(layer.colorHex), c, Offset(c.x + (r * 0.5f * cos(hAng)).toFloat(), c.y + (r * 0.5f * sin(hAng)).toFloat()), 3.dp.toPx(), StrokeCap.Round)
                    drawLine(Color(layer.accentHex), c, Offset(c.x + (r * 0.78f * cos(mAng)).toFloat(), c.y + (r * 0.78f * sin(mAng)).toFloat()), 2.dp.toPx(), StrokeCap.Round)
                }

                WidgyLayerType.BAR_CHART -> {
                    val temps = telemetry.weatherHourly.map { it.second }
                    val lo = temps.minOrNull() ?: 0
                    val hi = (temps.maxOrNull() ?: 1).coerceAtLeast(lo + 1)
                    val samples = if (temps.isEmpty()) listOf(0.4f, 0.7f, 0.55f, 0.9f, 0.6f)
                    else temps.map { 0.25f + 0.75f * (it - lo) / (hi - lo).toFloat() }
                    Canvas(base) {
                        val count = samples.size.coerceAtLeast(1)
                        val barWidth = size.width / (count * 1.6f)
                        samples.forEachIndexed { idx, frac ->
                            val bh = size.height * frac
                            drawRoundRect(
                                color = Color(layer.accentHex),
                                topLeft = Offset(idx * (barWidth * 1.6f), size.height - bh),
                                size = Size(barWidth, bh),
                                cornerRadius = CornerRadius(6f, 6f)
                            )
                        }
                    }
                }

                WidgyLayerType.PHOTO -> {
                    val photoShape = RoundedCornerShape(layer.cornerRadiusDp.dp)
                    if (layer.photoUri != null) {
                        AsyncImage(
                            model = layer.photoUri,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = base.clip(photoShape)
                        )
                    } else {
                        Box(
                            base
                                .clip(photoShape)
                                .background(Brush.linearGradient(listOf(Color(layer.accentHex), Color(0xFFEC4899))))
                        )
                    }
                }
            }
        }
    }
}

fun resolveWidgyTags(template: String, telemetry: SystemTelemetry, media: MediaPlaybackState): String {
    val time = if (telemetry.amPm.isBlank()) telemetry.timeText else "${telemetry.timeText} ${telemetry.amPm}"
    val weather = if (telemetry.weatherLoaded) "${telemetry.weatherTempC}° ${telemetry.weatherCondition}" else "--°"
    return template
        .replace("{time}", time)
        .replace("{date}", telemetry.dateText)
        .replace("{day}", telemetry.dayOfWeek)
        .replace("{battery}", "${telemetry.batteryPercent}%")
        .replace("{charging}", if (telemetry.isCharging) "Charging" else "On battery")
        .replace("{steps}", "${telemetry.stepsToday}")
        .replace("{ram}", "${telemetry.ramUsedPercent}%")
        .replace("{storage}", "${telemetry.storageUsedPercent}%")
        .replace("{weather}", weather)
        .replace("{temp}", if (telemetry.weatherLoaded) "${telemetry.weatherTempC}°" else "--°")
        .replace("{place}", telemetry.weatherPlace)
        .replace("{song}", media.title)
        .replace("{artist}", media.artist)
        .replace("{next_event}", telemetry.nextCalendarEvent)
}

fun resolveProgressFraction(tag: String, telemetry: SystemTelemetry): Float = when (tag.trim().lowercase()) {
    "{battery}" -> telemetry.batteryPercent / 100f
    "{steps}" -> (telemetry.stepsToday.toFloat() / telemetry.stepGoal.coerceAtLeast(1)).coerceIn(0f, 1f)
    "{ram}" -> telemetry.ramUsedPercent / 100f
    "{storage}" -> telemetry.storageUsedPercent / 100f
    "{day}" -> (telemetry.hours * 60 + telemetry.minutes) / 1440f
    else -> 0f
}
