package com.omnihome.launcher.ui.widgets

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.data.model.*
import com.omnihome.launcher.services.OmniNotificationListenerService
import com.omnihome.launcher.ui.theme.LocalOmniTokens
import com.omnihome.launcher.ui.theme.omniGlassCard
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ReadyMadeWidgetCard(
    kind: ReadyWidgetKind,
    telemetry: SystemTelemetry,
    media: MediaPlaybackState,
    settings: LauncherSettings,
    onToggleTodo: (String) -> Unit,
    onAddTodo: (String) -> Unit,
    onOpenMediaApp: (String?) -> Unit,
    onEditNote: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalOmniTokens.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .omniGlassCard(24.dp, 0.65f)
            .padding(14.dp)
    ) {
        when (kind) {
            ReadyWidgetKind.FLIP_CLOCK -> FlipClockWidget(telemetry)
            ReadyWidgetKind.ANALOG_CLOCK -> AnalogClockWidget(telemetry, tokens.accent)
            ReadyWidgetKind.WORD_CLOCK -> WordClockWidget(telemetry, tokens.accentSecondary)
            ReadyWidgetKind.WEATHER_HOURLY -> WeatherHourlyWidget(telemetry)
            ReadyWidgetKind.DUAL_BATTERY -> DualBatteryWidget(telemetry)
            ReadyWidgetKind.STEP_RINGS -> StepActivityWidget(telemetry, tokens.accentSecondary)
            ReadyWidgetKind.MUSIC_VISUALIZER -> MusicVisualizerWidget(media, tokens.accent, onOpenMediaApp)
            ReadyWidgetKind.PHOTO_SLIDESHOW -> PhotoMemoriesWidget(telemetry)
            ReadyWidgetKind.CALENDAR_COUNTDOWN -> CalendarCountdownWidget(telemetry, settings)
            ReadyWidgetKind.SYSTEM_MONITOR -> SystemMonitorWidget(telemetry, tokens.accent)
            ReadyWidgetKind.NOTES_TODO -> NotesTodoWidget(settings, onToggleTodo, onAddTodo, onEditNote)
        }
    }
}

@Composable
private fun FlipClockWidget(telemetry: SystemTelemetry) {
    val parts = telemetry.timeText.split(":")
    val hh = parts.getOrElse(0) { "09" }
    val mm = parts.getOrElse(1) { "41" }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            FlipDigitBox(hh)
            Text(":", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
            FlipDigitBox(mm)
        }
        Spacer(Modifier.height(8.dp))
        Text("${telemetry.dateText} • ${telemetry.weatherTempC}°C", color = Color(0xFFCBD5E1), fontSize = 12.sp)
    }
}

@Composable
private fun FlipDigitBox(value: String) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(width = 72.dp, height = 74.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xD90A0D16))
    ) {
        Text(value, color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Bold)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color(0x44FFFFFF))
        )
    }
}

@Composable
private fun AnalogClockWidget(telemetry: SystemTelemetry, accent: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Canvas(modifier = Modifier.size(92.dp)) {
            val r = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(Color(0x22FFFFFF), radius = r, center = center)
            drawCircle(Color(0x44FFFFFF), radius = r, center = center, style = Stroke(2.dp.toPx()))

            val hourAngle = Math.toRadians(((telemetry.hours % 12) + telemetry.minutes / 60f) * 30.0 - 90.0)
            val minAngle = Math.toRadians(telemetry.minutes * 6.0 - 90.0)
            val secAngle = Math.toRadians(telemetry.seconds * 6.0 - 90.0)

            drawLine(
                color = Color.White,
                start = center,
                end = Offset(center.x + (r * 0.5f * cos(hourAngle)).toFloat(), center.y + (r * 0.5f * sin(hourAngle)).toFloat()),
                strokeWidth = 4.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color(0xFFE2E8F0),
                start = center,
                end = Offset(center.x + (r * 0.72f * cos(minAngle)).toFloat(), center.y + (r * 0.72f * sin(minAngle)).toFloat()),
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = accent,
                start = center,
                end = Offset(center.x + (r * 0.82f * cos(secAngle)).toFloat(), center.y + (r * 0.82f * sin(secAngle)).toFloat()),
                strokeWidth = 1.5.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(accent, radius = 4.dp.toPx(), center = center)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(telemetry.timeText, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Light)
            Text(telemetry.dateText, color = Color(0xFF94A3B8), fontSize = 13.sp)
            Text("${telemetry.weatherTempC}°C ${telemetry.weatherCondition}", color = accent, fontSize = 12.sp)
        }
    }
}

@Composable
private fun WordClockWidget(telemetry: SystemTelemetry, accent: Color) {
    val hourWords = listOf(
        "Twelve", "One", "Two", "Three", "Four", "Five",
        "Six", "Seven", "Eight", "Nine", "Ten", "Eleven"
    )
    val hWord = hourWords[telemetry.hours % 12]
    val phrase = when {
        telemetry.minutes < 5 -> "It is $hWord O'Clock"
        telemetry.minutes < 20 -> "Quarter past $hWord"
        telemetry.minutes < 40 -> "Half past $hWord"
        else -> "Nearly ${hourWords[(telemetry.hours + 1) % 12]}"
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("WORD CLOCK", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Text(phrase, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
        Text(telemetry.dateText, color = Color(0xFF94A3B8), fontSize = 12.sp)
    }
}

@Composable
private fun WeatherHourlyWidget(telemetry: SystemTelemetry) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Rounded.WbSunny, null, tint = Color(0xFFFACC15), modifier = Modifier.size(34.dp))
                Column {
                    Text("${telemetry.weatherTempC}°C", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    Text(telemetry.weatherCondition, color = Color(0xFFCBD5E1), fontSize = 12.sp)
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(telemetry.timeText, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Text(telemetry.dateText, color = Color(0xFF94A3B8), fontSize = 11.sp)
            }
        }
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            telemetry.weatherHourly.forEach { (hour, temp) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(hour, color = Color(0xFF94A3B8), fontSize = 11.sp)
                    Spacer(Modifier.height(2.dp))
                    Text("${temp}°", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun DualBatteryWidget(telemetry: SystemTelemetry) {
    Row(
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        RingMetric(
            progress = telemetry.batteryPercent / 100f,
            centerText = "${telemetry.batteryPercent}%",
            label = if (telemetry.isCharging) "Charging" else "Phone",
            color = Color(0xFF4ADE80)
        )
        RingMetric(
            progress = (telemetry.bluetoothBatteryPercent ?: 0) / 100f,
            centerText = telemetry.bluetoothBatteryPercent?.let { "$it%" } ?: "--",
            label = telemetry.bluetoothDeviceName,
            color = Color(0xFF38BDF8)
        )
    }
}

@Composable
private fun StepActivityWidget(telemetry: SystemTelemetry, accent: Color) {
    val pct = (telemetry.stepsToday.toFloat() / telemetry.stepGoal.coerceAtLeast(1)).coerceIn(0f, 1f)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        RingMetric(
            progress = pct,
            centerText = "${telemetry.stepsToday}",
            label = "Steps",
            color = accent
        )
        Column(horizontalAlignment = Alignment.End) {
            Text("Daily Goal", color = Color(0xFF94A3B8), fontSize = 11.sp)
            Text("${telemetry.stepGoal} steps", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text("${(pct * 100).toInt()}% done", color = Color(0xFF4ADE80), fontSize = 12.sp)
        }
    }
}

@Composable
fun RingMetric(
    progress: Float,
    centerText: String,
    label: String,
    color: Color,
    sizeDp: Int = 68
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(sizeDp.dp)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 7.dp.toPx()
                drawArc(
                    color = Color(0x28FFFFFF),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(stroke)
                )
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = 360f * progress.coerceIn(0f, 1f),
                    useCenter = false,
                    style = Stroke(stroke, cap = StrokeCap.Round)
                )
            }
            Text(centerText, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(4.dp))
        Text(label, color = Color(0xFFCBD5E1), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun MusicVisualizerWidget(
    media: MediaPlaybackState,
    accent: Color,
    onOpenMediaApp: (String?) -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "musicViz")
    val phase by infinite.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(450), RepeatMode.Reverse),
        label = "viz"
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpenMediaApp(media.packageName) }
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.linearGradient(listOf(accent, Color(0xFFEC4899))))
            ) {
                Icon(Icons.Rounded.MusicNote, null, tint = Color.White)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(media.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(media.artist, color = Color(0xFF94A3B8), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf(0.4f, 0.9f, 0.6f, 1f).forEachIndexed { idx, f ->
                    val mult = if (media.isPlaying) (if (idx % 2 == 0) phase else 1.3f - phase) else 0.35f
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height((6f + 16f * f * mult).dp)
                            .clip(CircleShape)
                            .background(Color(0xFF22D3EE))
                    )
                }
            }
        }
        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            IconButton(onClick = { OmniNotificationListenerService.skipPrevious() }) {
                Icon(Icons.Rounded.SkipPrevious, null, tint = Color.White)
            }
            IconButton(
                onClick = { OmniNotificationListenerService.togglePlayPause() },
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(0x28FFFFFF))
            ) {
                Icon(if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = Color.White)
            }
            IconButton(onClick = { OmniNotificationListenerService.skipNext() }) {
                Icon(Icons.Rounded.SkipNext, null, tint = Color.White)
            }
        }
    }
}

@Composable
private fun PhotoMemoriesWidget(telemetry: SystemTelemetry) {
    val gradients = listOf(
        listOf(Color(0xFF6366F1), Color(0xFFEC4899), Color(0xFFF59E0B)),
        listOf(Color(0xFF0EA5E9), Color(0xFF2DD4BF), Color(0xFF1E1B4B)),
        listOf(Color(0xFF8B5CF6), Color(0xFFFB7185), Color(0xFF0F172A))
    )
    val active = gradients[(telemetry.minutes / 1) % gradients.size]
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(104.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(active))
            .padding(14.dp)
    ) {
        Column(modifier = Modifier.align(Alignment.BottomStart)) {
            Text("Memories", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text("${telemetry.dateText} • Auto Slideshow", color = Color(0xE6FFFFFF), fontSize = 11.sp)
        }
        Icon(
            Icons.Rounded.PhotoLibrary,
            null,
            tint = Color(0xCCFFFFFF),
            modifier = Modifier.align(Alignment.TopEnd)
        )
    }
}

@Composable
private fun CalendarCountdownWidget(telemetry: SystemTelemetry, settings: LauncherSettings) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.CalendarToday, null, tint = Color(0xFFFB7185), modifier = Modifier.size(16.dp))
                Text("Upcoming & Countdown", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0x33FB7185))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text("${settings.countdownEpochDaysOffset}d to ${settings.countdownTitle}", color = Color(0xFFFDA4AF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
        Text(telemetry.nextCalendarEvent, color = Color(0xFFE2E8F0), fontSize = 13.sp)
    }
}

@Composable
private fun SystemMonitorWidget(telemetry: SystemTelemetry, accent: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("System Telemetry", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Text(telemetry.networkSpeedLabel, color = Color(0xFF4ADE80), fontSize = 11.sp)
        }
        MetricBar("RAM • ${telemetry.ramSummary}", telemetry.ramUsedPercent / 100f, accent)
        MetricBar("Storage • ${telemetry.storageSummary}", telemetry.storageUsedPercent / 100f, Color(0xFF22D3EE))
    }
}

@Composable
private fun MetricBar(label: String, fraction: Float, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(label, color = Color(0xFFCBD5E1), fontSize = 11.sp)
            Text("${(fraction * 100).toInt()}%", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(CircleShape)
                .background(Color(0x28FFFFFF))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

@Composable
private fun NotesTodoWidget(
    settings: LauncherSettings,
    onToggleTodo: (String) -> Unit,
    onAddTodo: (String) -> Unit,
    onEditNote: (String) -> Unit
) {
    var adding by remember { mutableStateOf(false) }
    var newTask by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Notes & To-Do", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            IconButton(onClick = { adding = !adding }, modifier = Modifier.size(26.dp)) {
                Icon(Icons.Rounded.Add, "Add task", tint = Color(0xFF22D3EE))
            }
        }
        if (adding) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = newTask,
                    onValueChange = { newTask = it },
                    placeholder = { Text("New task...", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = {
                    onAddTodo(newTask)
                    newTask = ""
                    adding = false
                }) {
                    Icon(Icons.Rounded.Check, null, tint = Color(0xFF4ADE80))
                }
            }
        }
        settings.todoItems.take(4).forEach { item ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleTodo(item.id) }
                    .padding(vertical = 2.dp)
            ) {
                Icon(
                    if (item.done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    null,
                    tint = if (item.done) Color(0xFF4ADE80) else Color(0xFF94A3B8),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = item.text,
                    color = if (item.done) Color(0xFF94A3B8) else Color.White,
                    fontSize = 12.sp,
                    textDecoration = if (item.done) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
