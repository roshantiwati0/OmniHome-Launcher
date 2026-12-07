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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.data.model.*
import kotlin.math.cos
import kotlin.math.sin

/**
 * High-FPS Compose Canvas renderer for Widgy-style DIY custom widgets.
 * Supports live system data tags, glass/transparent crop backgrounds, and tap actions.
 */
@Composable
fun WidgyWidgetCanvas(
    config: WidgyWidgetConfig,
    telemetry: SystemTelemetry,
    media: MediaPlaybackState,
    onTapAction: (GestureAction, String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(config.cornerRadiusDp.dp)
    val bgModifier = when (config.backgroundStyle) {
        WidgyBackgroundStyle.GLASS -> Modifier
            .clip(shape)
            .background(Color(config.bgColorHex).copy(alpha = config.backgroundOpacity.coerceIn(0.1f, 0.95f)))
            .border(1.dp, Color(0x36FFFFFF), shape)
        WidgyBackgroundStyle.TRANSPARENT_CROP -> Modifier
            .clip(shape)
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, Color(0x45FFFFFF), shape)
        WidgyBackgroundStyle.SOLID -> Modifier
            .clip(shape)
            .background(Color(config.bgColorHex))
        WidgyBackgroundStyle.GRADIENT -> Modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(Color(config.bgColorHex), Color(config.bgGradientEndHex))
                )
            )
            .border(1.dp, Color(0x28FFFFFF), shape)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height((config.spanRows * 76).dp)
            .then(bgModifier)
            .clickable { onTapAction(config.tapAction, config.tapPackage) }
    ) {
        val w = maxWidth
        val h = maxHeight

        config.layers.filter { it.visible }.forEach { layer ->
            val xOff = (w * layer.xFraction)
            val yOff = (h * layer.yFraction)

            when (layer.type) {
                WidgyLayerType.TEXT -> {
                    val resolved = resolveWidgyTags(layer.text, telemetry, media)
                    Box(
                        modifier = Modifier
                            .offset(x = xOff - 60.dp, y = yOff - 16.dp)
                            .widthIn(min = 120.dp)
                            .clickable(enabled = layer.tapAction != GestureAction.NONE) {
                                onTapAction(layer.tapAction, layer.tapPackage)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = resolved,
                            color = Color(layer.colorHex),
                            fontSize = layer.fontSizeSp.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                WidgyLayerType.SHAPE -> {
                    val boxW = w * layer.widthFraction
                    val boxH = h * layer.heightFraction
                    Box(
                        modifier = Modifier
                            .offset(x = xOff - boxW / 2, y = yOff - boxH / 2)
                            .size(boxW, boxH)
                            .clip(RoundedCornerShape(layer.cornerRadiusDp.dp))
                            .background(Color(layer.accentHex).copy(alpha = 0.3f))
                            .border(1.dp, Color(layer.accentHex).copy(alpha = 0.6f), RoundedCornerShape(layer.cornerRadiusDp.dp))
                    )
                }

                WidgyLayerType.RING_PROGRESS -> {
                    val ringSize = (minOf(w, h) * layer.widthFraction * 1.6f).coerceAtLeast(42.dp)
                    val pct = resolveProgressFraction(layer.progressDataTag, telemetry)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .offset(x = xOff - ringSize / 2, y = yOff - ringSize / 2)
                            .size(ringSize)
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val stroke = 6.dp.toPx()
                            drawArc(
                                color = Color(0x28FFFFFF),
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(stroke)
                            )
                            drawArc(
                                color = Color(layer.accentHex),
                                startAngle = -90f,
                                sweepAngle = 360f * pct,
                                useCenter = false,
                                style = Stroke(stroke, cap = StrokeCap.Round)
                            )
                        }
                        Text(
                            text = "${(pct * 100).toInt()}%",
                            color = Color(layer.colorHex),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                WidgyLayerType.BAR_PROGRESS -> {
                    val barW = w * layer.widthFraction
                    val barH = (h * layer.heightFraction).coerceAtLeast(8.dp)
                    val pct = resolveProgressFraction(layer.progressDataTag, telemetry)
                    Box(
                        modifier = Modifier
                            .offset(x = xOff - barW / 2, y = yOff - barH / 2)
                            .size(barW, barH)
                            .clip(CircleShape)
                            .background(Color(0x28FFFFFF))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(pct)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(Color(layer.accentHex))
                        )
                    }
                }

                WidgyLayerType.ANALOG_CLOCK -> {
                    val clockSize = (minOf(w, h) * layer.widthFraction * 1.7f).coerceAtLeast(52.dp)
                    Canvas(
                        modifier = Modifier
                            .offset(x = xOff - clockSize / 2, y = yOff - clockSize / 2)
                            .size(clockSize)
                    ) {
                        val r = size.minDimension / 2f
                        val c = Offset(size.width / 2f, size.height / 2f)
                        drawCircle(Color(0x20FFFFFF), radius = r, center = c)
                        val hAng = Math.toRadians(((telemetry.hours % 12) + telemetry.minutes / 60f) * 30.0 - 90.0)
                        val mAng = Math.toRadians(telemetry.minutes * 6.0 - 90.0)
                        drawLine(Color(layer.colorHex), c, Offset(c.x + (r * 0.5f * cos(hAng)).toFloat(), c.y + (r * 0.5f * sin(hAng)).toFloat()), 3.dp.toPx(), StrokeCap.Round)
                        drawLine(Color(layer.accentHex), c, Offset(c.x + (r * 0.78f * cos(mAng)).toFloat(), c.y + (r * 0.78f * sin(mAng)).toFloat()), 2.dp.toPx(), StrokeCap.Round)
                    }
                }

                WidgyLayerType.BAR_CHART -> {
                    val chartW = w * layer.widthFraction
                    val chartH = (h * layer.heightFraction).coerceAtLeast(28.dp)
                    val samples = telemetry.weatherHourly.map { ((it.second + 10) / 50f).coerceIn(0.2f, 1f) }
                    Canvas(
                        modifier = Modifier
                            .offset(x = xOff - chartW / 2, y = yOff - chartH / 2)
                            .size(chartW, chartH)
                    ) {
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
                    val photoSize = (minOf(w, h) * layer.widthFraction * 1.5f).coerceAtLeast(40.dp)
                    Box(
                        modifier = Modifier
                            .offset(x = xOff - photoSize / 2, y = yOff - photoSize / 2)
                            .size(photoSize)
                            .clip(RoundedCornerShape(layer.cornerRadiusDp.dp))
                            .background(Brush.linearGradient(listOf(Color(layer.accentHex), Color(0xFFEC4899))))
                    )
                }
            }
        }
    }
}

fun resolveWidgyTags(template: String, telemetry: SystemTelemetry, media: MediaPlaybackState): String {
    return template
        .replace("{time}", telemetry.timeText)
        .replace("{date}", telemetry.dateText)
        .replace("{battery}", "${telemetry.batteryPercent}%")
        .replace("{charging}", if (telemetry.isCharging) "Charging" else "On Battery")
        .replace("{steps}", "${telemetry.stepsToday}")
        .replace("{ram}", "${telemetry.ramUsedPercent}%")
        .replace("{storage}", "${telemetry.storageUsedPercent}%")
        .replace("{weather}", "${telemetry.weatherTempC}°C ${telemetry.weatherCondition}")
        .replace("{song}", media.title)
        .replace("{artist}", media.artist)
        .replace("{next_event}", telemetry.nextCalendarEvent)
}

fun resolveProgressFraction(tag: String, telemetry: SystemTelemetry): Float = when (tag.trim().lowercase()) {
    "{battery}" -> telemetry.batteryPercent / 100f
    "{steps}" -> (telemetry.stepsToday.toFloat() / telemetry.stepGoal.coerceAtLeast(1)).coerceIn(0f, 1f)
    "{ram}" -> telemetry.ramUsedPercent / 100f
    "{storage}" -> telemetry.storageUsedPercent / 100f
    else -> 0.65f
}
