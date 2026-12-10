package com.omnihome.launcher.ui.widgets

import android.text.format.DateFormat
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.*
import com.omnihome.launcher.ui.components.ChoiceRow
import com.omnihome.launcher.ui.components.ClickRow
import com.omnihome.launcher.ui.components.SectionCard
import com.omnihome.launcher.ui.components.ShortcutRow
import com.omnihome.launcher.ui.components.SliderRow
import com.omnihome.launcher.ui.components.SwatchColors
import com.omnihome.launcher.ui.components.SwitchRow
import java.time.ZoneId
import java.time.ZonedDateTime

// ------------------------------------------------------------ looks gallery

class StylePreset(val name: String, val group: String, val style: WidgetStyle)

private fun solid(bg: Long, text: Long = 0xFFFFFFFF, accent: Long = 0xFF22D3EE, font: WidgetFont = WidgetFont.DEFAULT) =
    WidgetStyle(background = WidgetBackground.SOLID, colorA = bg, textColor = text, accentColor = accent, font = font)

private fun gradient(a: Long, b: Long, accent: Long, text: Long = 0xFFFFFFFF, angle: Int = 45, font: WidgetFont = WidgetFont.DEFAULT) =
    WidgetStyle(background = WidgetBackground.GRADIENT, colorA = a, colorB = b, textColor = text, accentColor = accent, gradientAngle = angle, font = font)

/** Ready-made looks, grouped the way a theme gallery is. */
val widgetStyleGallery: List<StylePreset> = listOf(
    StylePreset("Glass", "Basic", WidgetStyle()),
    StylePreset("Clear", "Basic", WidgetStyle(background = WidgetBackground.CLEAR)),
    StylePreset("Midnight", "Basic", solid(0xFF0B0B0F, accent = 0xFF0A84FF)),
    StylePreset("Paper", "Basic", solid(0xFFF5F5F0, text = 0xFF111111, accent = 0xFFFF3B30)),
    StylePreset("Mono", "Basic", solid(0xFF1C1C1E, accent = 0xFFFFD60A, font = WidgetFont.MONO)),
    StylePreset("Serif", "Basic", solid(0xFF2B2118, text = 0xFFF5E6D3, accent = 0xFFE0A458, font = WidgetFont.SERIF)),

    StylePreset("Sunset", "Gradient", gradient(0xFFFF5E62, 0xFFFF9966, 0xFFFFF3B0)),
    StylePreset("Ocean", "Gradient", gradient(0xFF2563EB, 0xFF38BDF8, 0xFFBAE6FD)),
    StylePreset("Forest", "Gradient", gradient(0xFF134E4A, 0xFF22C55E, 0xFFBBF7D0)),
    StylePreset("Candy", "Gradient", gradient(0xFFEC4899, 0xFF8B5CF6, 0xFFFDE68A)),
    StylePreset("Dusk", "Gradient", gradient(0xFF1E1B4B, 0xFF9D174D, 0xFFFBCFE8, angle = 90)),
    StylePreset("Ember", "Gradient", gradient(0xFF7F1D1D, 0xFFF59E0B, 0xFFFEF3C7, angle = 90)),
    StylePreset("Aurora", "Gradient", gradient(0xFF0F766E, 0xFF6366F1, 0xFFA7F3D0, angle = 0)),
    StylePreset("Steel", "Gradient", gradient(0xFF334155, 0xFF0F172A, 0xFF7DD3FC, angle = 90)),

    StylePreset("Blush", "Pastel", solid(0xFFFCE7F3, text = 0xFF831843, accent = 0xFFDB2777, font = WidgetFont.ROUNDED)),
    StylePreset("Mint", "Pastel", solid(0xFFD1FAE5, text = 0xFF064E3B, accent = 0xFF059669, font = WidgetFont.ROUNDED)),
    StylePreset("Sky", "Pastel", solid(0xFFDBEAFE, text = 0xFF1E3A8A, accent = 0xFF2563EB, font = WidgetFont.ROUNDED)),
    StylePreset("Butter", "Pastel", solid(0xFFFEF9C3, text = 0xFF713F12, accent = 0xFFCA8A04, font = WidgetFont.ROUNDED)),
    StylePreset("Lilac", "Pastel", solid(0xFFEDE9FE, text = 0xFF4C1D95, accent = 0xFF7C3AED, font = WidgetFont.ROUNDED)),
    StylePreset("Peach", "Pastel", gradient(0xFFFFEDD5, 0xFFFBCFE8, 0xFFEA580C, text = 0xFF7C2D12, font = WidgetFont.CASUAL)),

    StylePreset("Neon green", "Neon", solid(0xFF050505, text = 0xFF39FF14, accent = 0xFF39FF14, font = WidgetFont.MONO)
        .copy(borderWidthDp = 1.5f, borderColor = 0xFF39FF14)),
    StylePreset("Neon pink", "Neon", solid(0xFF0A0010, text = 0xFFFFFFFF, accent = 0xFFFF2D95)
        .copy(borderWidthDp = 1.5f, borderColor = 0xFFFF2D95)),
    StylePreset("Neon blue", "Neon", solid(0xFF00060F, text = 0xFFE0F2FE, accent = 0xFF00E5FF, font = WidgetFont.CONDENSED)
        .copy(borderWidthDp = 1.5f, borderColor = 0xFF00E5FF)),
    StylePreset("Amber", "Neon", solid(0xFF0C0A00, text = 0xFFFFB000, accent = 0xFFFFD60A, font = WidgetFont.SERIF_MONO)),

    StylePreset("Outline", "Minimal", WidgetStyle(background = WidgetBackground.CLEAR, borderWidthDp = 1.5f, borderColor = 0xFFFFFFFF)),
    StylePreset("Thin", "Minimal", WidgetStyle(background = WidgetBackground.CLEAR, font = WidgetFont.THIN)),
    StylePreset("Ink", "Minimal", solid(0xFFFFFFFF, text = 0xFF000000, accent = 0xFF000000, font = WidgetFont.SERIF).copy(cornerRadiusDp = 6f)),
    StylePreset("Block", "Minimal", solid(0xFF000000, text = 0xFFFFFFFF, accent = 0xFFFF3B30, font = WidgetFont.BLACK).copy(cornerRadiusDp = 0f)),
    StylePreset("Note", "Minimal", solid(0xFFFDE68A, text = 0xFF422006, accent = 0xFFB45309, font = WidgetFont.CURSIVE).copy(cornerRadiusDp = 8f))
)

private fun sameLook(a: WidgetStyle, b: WidgetStyle): Boolean =
    a.copy(backgroundPhotoUri = null, opacity = 1f) == b.copy(backgroundPhotoUri = null, opacity = 1f)

@Composable
private fun StyleSwatch(name: String, style: WidgetStyle, active: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick)) {
        val swatch = when (style.background) {
            WidgetBackground.GRADIENT -> Brush.linearGradient(listOf(Color(style.colorA), Color(style.colorB)))
            WidgetBackground.SOLID -> Brush.linearGradient(listOf(Color(style.colorA), Color(style.colorA)))
            WidgetBackground.PHOTO -> Brush.linearGradient(listOf(Color(0xFF374151), Color(0xFF111827)))
            else -> Brush.linearGradient(listOf(Color(0x40FFFFFF), Color(0x1AFFFFFF)))
        }
        val shape = RoundedCornerShape((style.cornerRadiusDp * 0.6f).coerceIn(0f, 24f).dp)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(52.dp)
                .clip(shape)
                .background(swatch)
                .border(
                    if (active) 2.5.dp else if (style.borderWidthDp > 0f) 1.5.dp else 1.dp,
                    if (active) Color(0xFF0A84FF) else if (style.borderWidthDp > 0f) Color(style.borderColor) else Color(0x40FFFFFF),
                    shape
                )
        ) {
            Text("Aa", color = Color(style.textColor), fontSize = 16.sp, fontWeight = FontWeight.Bold, fontFamily = widgetFontFamily(style.font))
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(5.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(Color(style.accentColor))
            )
        }
        Text(name, color = Color(0xFFCBD5E1), fontSize = 11.sp, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
    }
}

/** The gallery of looks: groups on top, swatches under them. "Mine" holds the looks the user saved. */
@Composable
fun StyleGallery(selected: WidgetStyle, saved: List<WidgetStyle>, onPick: (WidgetStyle) -> Unit) {
    val groups = remember(saved.isNotEmpty()) {
        listOf("All") + (if (saved.isNotEmpty()) listOf("Mine") else emptyList()) + widgetStyleGallery.map { it.group }.distinct()
    }
    var group by remember { mutableStateOf("All") }
    val current = if (group in groups) group else "All"
    ChoiceRow(null, groups, current, { it }) { group = it }
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        if (current == "Mine" || current == "All") {
            saved.forEachIndexed { i, style ->
                StyleSwatch("Mine ${i + 1}", style, sameLook(selected, style)) { onPick(style) }
            }
        }
        if (current != "Mine") {
            widgetStyleGallery.filter { current == "All" || it.group == current }.forEach { preset ->
                StyleSwatch(preset.name, preset.style, sameLook(selected, preset.style)) { onPick(preset.style) }
            }
        }
    }
}

// ------------------------------------------------------------ colour picker

/** The usual swatches plus a first circle that opens a full colour picker. */
@Composable
fun ColourRow(title: String, selected: Long, onPick: (Long) -> Unit) {
    var custom by remember { mutableStateOf(false) }
    Column(Modifier.padding(vertical = 8.dp)) {
        Text(title, color = Color.White, fontSize = 15.sp, modifier = Modifier.padding(start = 16.dp, bottom = 8.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.sweepGradient(
                            listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
                        )
                    )
                    .border(1.dp, Color(0x88FFFFFF), CircleShape)
                    .clickable { custom = true }
            ) { Text("+", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
            val all = if (selected in SwatchColors) SwatchColors else listOf(selected) + SwatchColors
            all.forEach { c ->
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(c))
                        .border(if (c == selected) 3.dp else 1.dp, if (c == selected) Color(0xFF0A84FF) else Color(0x55FFFFFF), CircleShape)
                        .clickable { onPick(c) }
                )
            }
        }
    }
    if (custom) {
        ColourDialog(selected, onDismiss = { custom = false }) {
            onPick(it)
            custom = false
        }
    }
}

@Composable
private fun ColourDialog(initial: Long, onDismiss: () -> Unit, onPick: (Long) -> Unit) {
    val start = remember {
        FloatArray(3).also { android.graphics.Color.colorToHSV(initial.toInt(), it) }
    }
    var hue by remember { mutableFloatStateOf(start[0].coerceIn(0f, 360f)) }
    var saturation by remember { mutableFloatStateOf(start[1].coerceIn(0f, 1f)) }
    var brightness by remember { mutableFloatStateOf(start[2].coerceIn(0f, 1f)) }
    val color = Color.hsv(hue.coerceIn(0f, 360f), saturation.coerceIn(0f, 1f), brightness.coerceIn(0f, 1f))
    val argb = color.toArgb().toLong() and 0xFFFFFFFFL
    var hex by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pick a colour") },
        text = {
            Column {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(color)
                        .border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(14.dp))
                )
                Text("Colour", fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
                Slider(value = hue, onValueChange = { hue = it; hex = "" }, valueRange = 0f..360f)
                Text("Strength", fontSize = 12.sp)
                Slider(value = saturation, onValueChange = { saturation = it; hex = "" }, valueRange = 0f..1f)
                Text("Brightness", fontSize = 12.sp)
                Slider(value = brightness, onValueChange = { brightness = it; hex = "" }, valueRange = 0f..1f)
                OutlinedTextField(
                    value = hex,
                    onValueChange = { typed ->
                        val clean = typed.trim().removePrefix("#").filter { it.isLetterOrDigit() }.take(6)
                        hex = clean
                        if (clean.length == 6) {
                            clean.toLongOrNull(16)?.let { rgb ->
                                val hsv = FloatArray(3)
                                android.graphics.Color.colorToHSV((0xFF000000L or rgb).toInt(), hsv)
                                hue = hsv[0].coerceIn(0f, 360f)
                                saturation = hsv[1].coerceIn(0f, 1f)
                                brightness = hsv[2].coerceIn(0f, 1f)
                            }
                        }
                    },
                    label = { Text("Hex code, now #%06X".format(argb and 0xFFFFFFL)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = { TextButton(onClick = { onPick(argb) }) { Text("Use") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// ------------------------------------------------------------- look section

/**
 * Everything about how a widget looks. [onChange] saves at once, [onStage] only updates the preview
 * while a slider moves and [onSave] stores it when the finger lifts.
 */
@Composable
fun WidgetLookSection(
    style: WidgetStyle,
    settings: LauncherSettings,
    vm: MainViewModel,
    onChange: (WidgetStyle) -> Unit,
    onStage: (WidgetStyle) -> Unit,
    onSave: () -> Unit,
    onPickPhoto: () -> Unit
) {
    val saved = settings.savedWidgetStyles
    val isSaved = saved.any { sameLook(it, style) }
    SectionCard("Looks gallery") {
        StyleGallery(style, saved) { onChange(it.copy(backgroundPhotoUri = it.backgroundPhotoUri ?: style.backgroundPhotoUri)) }
        if (isSaved) {
            ClickRow("Remove this look from Mine") {
                vm.updateSettings { s -> s.copy(savedWidgetStyles = s.savedWidgetStyles.filterNot { sameLook(it, style) }) }
            }
        } else {
            ClickRow("Save this look", "Keeps it under Mine for other widgets") {
                vm.updateSettings { s -> s.copy(savedWidgetStyles = (s.savedWidgetStyles + style).takeLast(24)) }
                vm.showToast("Look saved")
            }
        }
        ClickRow("Use this look on all widgets", "Changes every built-in widget on every page") {
            vm.updateSettings { s ->
                s.copy(widgets = s.widgets.map { w ->
                    val rules = w.timedRules
                    if (w.readyKind != null) w.copy(style = style, timedRules = rules) else w
                })
            }
            vm.showToast("Look used on all widgets")
        }
    }

    SectionCard("Background") {
        ChoiceRow(null, WidgetBackground.entries, style.background, { it.title }) {
            if (it == WidgetBackground.PHOTO && style.backgroundPhotoUri == null) onPickPhoto()
            else onChange(style.copy(background = it))
        }
        if (style.background == WidgetBackground.PHOTO) {
            ClickRow("Change photo") { onPickPhoto() }
            SliderRow("Darken photo", "${(style.photoDim * 100).toInt()}%", style.photoDim, 0f..0.8f, onFinished = onSave) {
                onStage(style.copy(photoDim = it))
            }
            SliderRow(
                "Blur photo", if (style.photoBlurDp < 0.5f) "Off" else "${style.photoBlurDp.toInt()}",
                style.photoBlurDp, 0f..24f, onFinished = onSave
            ) { onStage(style.copy(photoBlurDp = it)) }
            if (android.os.Build.VERSION.SDK_INT < 31) {
                Text(
                    "Blur needs Android 12 or newer.",
                    color = Color(0xFF94A3B8), fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }
        }
        if (style.background == WidgetBackground.SOLID || style.background == WidgetBackground.GRADIENT) {
            ColourRow("Colour", style.colorA) { onChange(style.copy(colorA = it)) }
        }
        if (style.background == WidgetBackground.GRADIENT) {
            ColourRow("Second colour", style.colorB) { onChange(style.copy(colorB = it)) }
            SliderRow("Direction", "${style.gradientAngle}°", style.gradientAngle.toFloat(), 0f..360f, steps = 23, onFinished = onSave) {
                onStage(style.copy(gradientAngle = it.toInt()))
            }
        }
        if (style.background != WidgetBackground.CLEAR && style.background != WidgetBackground.PHOTO) {
            SliderRow("See-through", "${(style.opacity * 100).toInt()}%", style.opacity, 0.15f..1f, onFinished = onSave) {
                onStage(style.copy(opacity = it))
            }
        }
        SliderRow(
            "Colour tint", if (style.tintStrength < 0.02f) "Off" else "${(style.tintStrength * 100).toInt()}%",
            style.tintStrength, 0f..0.8f, onFinished = onSave
        ) { onStage(style.copy(tintStrength = it)) }
        if (style.tintStrength >= 0.02f) {
            ColourRow("Tint colour", style.tintColor) { onChange(style.copy(tintColor = it)) }
        }
    }

    SectionCard("Shape and border") {
        SliderRow("Round corners", "${style.cornerRadiusDp.toInt()}", style.cornerRadiusDp, 0f..48f, onFinished = onSave) {
            onStage(style.copy(cornerRadiusDp = it))
        }
        SliderRow(
            "Border", if (style.borderWidthDp < 0.1f) "Off" else "%.1f".format(style.borderWidthDp),
            style.borderWidthDp, 0f..6f, onFinished = onSave
        ) { onStage(style.copy(borderWidthDp = it)) }
        if (style.borderWidthDp >= 0.1f) {
            ColourRow("Border colour", style.borderColor) { onChange(style.copy(borderColor = it)) }
        }
    }

    SectionCard("Text") {
        ColourRow("Text colour", style.textColor) { onChange(style.copy(textColor = it)) }
        ColourRow("Highlight colour", style.accentColor) { onChange(style.copy(accentColor = it)) }
        ChoiceRow("Font", WidgetFont.entries, style.font, { it.title }) { onChange(style.copy(font = it)) }
        ChoiceRow("Text alignment", WidgyTextAlign.entries, style.textAlign, { it.title }) { onChange(style.copy(textAlign = it)) }
        SwitchRow("Text shadow", style.textShadow, "Adds a drop shadow so text stays readable over photos") {
            onChange(style.copy(textShadow = it))
        }
        SliderRow("Text size", "${(style.textScale * 100).toInt()}%", style.textScale, 0.7f..1.4f, onFinished = onSave) {
            onStage(style.copy(textScale = it))
        }
    }
}

// ----------------------------------------------------------- timed widgets

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MinutePickerDialog(initialMinute: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val context = LocalContext.current
    val state = rememberTimePickerState(
        initialHour = (initialMinute / 60) % 24,
        initialMinute = initialMinute % 60,
        is24Hour = DateFormat.is24HourFormat(context)
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { TimePicker(state = state) },
        confirmButton = { TextButton(onClick = { onPick(state.hour * 60 + state.minute) }) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

private val dayLetters = listOf("M", "T", "W", "T", "F", "S", "S")

private val weatherRuleChoices = listOf(
    "time" to "Time schedule",
    "rain" to "Rain",
    "clear" to "Clear",
    "cloudy" to "Cloudy",
    "cold" to "Cold (≤10°C)",
    "hot" to "Hot (≥30°C)"
)

/**
 * The schedule or weather rule of a timed widget: a list of other designs with a trigger condition.
 * [onChange] gets the whole widget back with the changed list, [onEditDesign] opens one design in the editor.
 */
@Composable
fun TimedWidgetSection(
    widget: WidgetInstance,
    onChange: (WidgetInstance) -> Unit,
    onEditDesign: (String) -> Unit
) {
    val context = LocalContext.current
    var timeFor by remember { mutableStateOf<Pair<String, Boolean>?>(null) }

    fun update(ruleId: String, transform: (TimedWidgetRule) -> TimedWidgetRule) {
        onChange(widget.copy(timedRules = widget.timedRules.map { if (it.id == ruleId) transform(it) else it }))
    }

    Text(
        "A timed widget changes into another design by itself by schedule or weather, for example a dark clock at night " +
            "or a rain view when it rains. Outside these rules it shows its main design; the first matching rule wins.",
        color = Color(0xFF94A3B8), fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(horizontal = 8.dp)
    )

    widget.timedRules.forEachIndexed { index, rule ->
        val condition = rule.weatherRule.ifBlank { "time" }
        val isTimeRule = condition == "time"
        val condLabel = weatherRuleChoices.firstOrNull { it.first == condition }?.second ?: condition
        SectionCard("Rule ${index + 1}  •  $condLabel") {
            SwitchRow("On", rule.enabled) { on -> update(rule.id) { it.copy(enabled = on) } }
            ChoiceRow(
                "Switch when",
                weatherRuleChoices.map { it.first },
                condition,
                { key -> weatherRuleChoices.firstOrNull { it.first == key }?.second ?: key }
            ) { chosen -> update(rule.id) { it.copy(weatherRule = chosen) } }
            if (isTimeRule) {
                ClickRow("Starts", value = minuteLabel(context, rule.startMinute)) { timeFor = rule.id to true }
                ClickRow(
                    "Ends",
                    subtitle = if (rule.endMinute <= rule.startMinute) "The next day" else null,
                    value = minuteLabel(context, rule.endMinute)
                ) { timeFor = rule.id to false }
            } else {
                Text(
                    "Active whenever current weather matches (location access is required for weather).",
                    color = Color(0xFF94A3B8), fontSize = 12.sp, lineHeight = 16.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                dayLetters.forEachIndexed { i, letter ->
                    val day = i + 1
                    val on = rule.days.isEmpty() || day in rule.days
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(if (on) Color(0xFF0A84FF) else Color(0x1FFFFFFF))
                            .clickable {
                                val current = if (rule.days.isEmpty()) (1..7).toList() else rule.days
                                val next = if (day in current) current - day else (current + day).sorted()
                                // every day and no day both mean "every day"
                                update(rule.id) { it.copy(days = if (next.size == 7 || next.isEmpty()) emptyList() else next) }
                            }
                    ) { Text(letter, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
                }
            }
            ClickRow("Edit this design", rule.widget.readyKind?.title ?: "Widget") { onEditDesign(rule.id) }
            ClickRow("Remove", titleColor = Color(0xFFFF6B6B)) {
                onChange(widget.copy(timedRules = widget.timedRules.filterNot { it.id == rule.id }))
            }
        }
    }

    SectionCard {
        ClickRow("Add a timed design", "Starts as a dark copy of this widget. Change its type and look as you like.") {
            val copy = widget.copy(
                timedRules = emptyList(),
                style = widget.style.copy(background = WidgetBackground.SOLID, colorA = 0xFF0B0B0F, textColor = 0xFFFFFFFF, opacity = 1f)
            )
            onChange(widget.copy(timedRules = widget.timedRules + TimedWidgetRule(id = LayoutSeeder.newId("r"), widget = copy)))
        }
    }

    val picking = timeFor
    val pickedRule = widget.timedRules.firstOrNull { it.id == picking?.first }
    if (picking != null && pickedRule != null) {
        MinutePickerDialog(
            initialMinute = if (picking.second) pickedRule.startMinute else pickedRule.endMinute,
            onDismiss = { timeFor = null }
        ) { minute ->
            update(pickedRule.id) { if (picking.second) it.copy(startMinute = minute) else it.copy(endMinute = minute) }
            timeFor = null
        }
    }
}

// ---------------------------------------------------------------- tap action

@Composable
fun WidgetTapSection(
    widget: WidgetInstance,
    appLabel: String?,
    shortcutLabel: String? = null,
    onChange: (WidgetInstance) -> Unit,
    onChooseApp: () -> Unit,
    onChooseShortcut: () -> Unit = {}
) {
    var mode by remember(widget.id) {
        mutableStateOf(
            when {
                widget.tapUrl.isNotBlank() -> "url"
                !widget.tapShortcutPkg.isNullOrBlank() && !widget.tapShortcutId.isNullOrBlank() -> "shortcut"
                else -> "action"
            }
        )
    }
    LaunchedEffect(widget.tapUrl, widget.tapShortcutPkg, widget.tapShortcutId, widget.tapAction) {
        when {
            widget.tapUrl.isNotBlank() -> mode = "url"
            !widget.tapShortcutPkg.isNullOrBlank() && !widget.tapShortcutId.isNullOrBlank() -> mode = "shortcut"
            widget.tapAction != GestureAction.NONE -> mode = "action"
        }
    }

    Text(
        "Choose what one tap on the widget does. With \"Nothing\" the widget keeps its own taps, " +
            "such as ticking a task or skipping a song.",
        color = Color(0xFF94A3B8), fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(horizontal = 8.dp)
    )
    SectionCard("When you tap the widget") {
        @Composable
        fun tapRadioRow(title: String, active: Boolean, onClick: () -> Unit) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onClick)
                    .padding(horizontal = 16.dp, vertical = 11.dp)
            ) {
                Box(
                    Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(if (active) Color(0xFF0A84FF) else Color.Transparent)
                        .border(1.5.dp, if (active) Color(0xFF0A84FF) else Color(0xFF64748B), CircleShape)
                )
                Text(title, color = Color.White, fontSize = 15.sp, modifier = Modifier.padding(start = 14.dp))
            }
        }

        tapRadioRow("Open web URL", mode == "url") {
            mode = "url"
            onChange(
                widget.copy(
                    tapAction = GestureAction.NONE,
                    tapPackage = null,
                    tapShortcutPkg = null,
                    tapShortcutId = null
                )
            )
        }
        tapRadioRow("Open app shortcut", mode == "shortcut") {
            mode = "shortcut"
            if (widget.tapShortcutPkg.isNullOrBlank() || widget.tapShortcutId.isNullOrBlank()) {
                onChooseShortcut()
            } else {
                onChange(
                    widget.copy(
                        tapAction = GestureAction.NONE,
                        tapPackage = null,
                        tapUrl = ""
                    )
                )
            }
        }
        GestureAction.entries.forEach { action ->
            val active = mode == "action" && widget.tapAction == action
            tapRadioRow(action.title, active) {
                mode = "action"
                if (action == GestureAction.OPEN_APP && widget.tapPackage == null) {
                    onChooseApp()
                } else {
                    onChange(
                        widget.copy(
                            tapAction = action,
                            tapUrl = "",
                            tapShortcutPkg = null,
                            tapShortcutId = null
                        )
                    )
                }
            }
        }
    }
    when {
        mode == "url" -> SectionCard("Web URL") {
            Column(Modifier.padding(12.dp)) {
                OutlinedTextField(
                    value = widget.tapUrl,
                    onValueChange = { url ->
                        onChange(
                            widget.copy(
                                tapAction = GestureAction.NONE,
                                tapPackage = null,
                                tapShortcutPkg = null,
                                tapShortcutId = null,
                                tapUrl = url.take(400)
                            )
                        )
                    },
                    label = { Text("Web URL, like https://example.com") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        mode == "shortcut" -> SectionCard("App shortcut") {
            ClickRow("Shortcut to open", value = shortcutLabel ?: "Choose") { onChooseShortcut() }
        }
        widget.tapAction == GestureAction.OPEN_APP -> SectionCard {
            ClickRow("App to open", value = appLabel ?: "Choose") { onChooseApp() }
        }
    }
}

/** Lists an app's shortcuts loaded via [MainViewModel.loadShortcuts]. */
@Composable
fun ShortcutChooser(
    app: AppEntry,
    vm: MainViewModel,
    modifier: Modifier = Modifier,
    onChooseAnotherApp: () -> Unit,
    onPick: (ShortcutEntry) -> Unit
) {
    val canRead = remember { vm.canReadShortcuts() }
    val shortcuts by produceState<List<ShortcutEntry>?>(initialValue = null, app.packageName, canRead) {
        value = if (canRead) vm.loadShortcuts(app) else emptyList()
    }
    Column(modifier.fillMaxSize()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            Text(
                app.displayName,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onChooseAnotherApp) { Text("Change app") }
        }
        val list = shortcuts
        when {
            !canRead -> Text(
                "Set OmniHome as your default home app to read app shortcuts.",
                color = Color(0xFF94A3B8),
                fontSize = 14.sp,
                modifier = Modifier.padding(24.dp)
            )
            list == null -> Text(
                "Loading shortcuts…",
                color = Color(0xFF94A3B8),
                fontSize = 14.sp,
                modifier = Modifier.padding(24.dp)
            )
            list.isEmpty() -> Text(
                "${app.displayName} has no shortcuts available.",
                color = Color(0xFF94A3B8),
                fontSize = 14.sp,
                modifier = Modifier.padding(24.dp)
            )
            else -> LazyColumn(contentPadding = PaddingValues(bottom = 40.dp), modifier = Modifier.fillMaxSize()) {
                items(list, key = { "${it.packageName}:${it.id}" }) { shortcut ->
                    ShortcutRow(shortcut) { onPick(shortcut) }
                }
            }
        }
    }
}

/** A searchable list of the installed apps. */
@Composable
fun AppChooser(vm: MainViewModel, modifier: Modifier = Modifier, onPick: (AppEntry) -> Unit) {
    val apps by vm.apps.collectAsState()
    var query by remember { mutableStateOf("") }
    val shown = remember(apps, query) {
        apps.filter { !it.isHidden && (query.isBlank() || it.displayName.contains(query.trim(), ignoreCase = true)) }
            .sortedBy { it.displayName.lowercase() }
    }
    Column(modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            label = { Text("Search apps") }, singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        )
        LazyColumn(contentPadding = PaddingValues(bottom = 40.dp), modifier = Modifier.fillMaxSize()) {
            items(shown, key = { it.key }) { entry ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPick(entry) }
                        .padding(horizontal = 20.dp, vertical = 9.dp)
                ) {
                    val icon = entry.icon
                    if (icon != null) {
                        Image(
                            bitmap = icon, contentDescription = null,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                    } else {
                        Box(Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(Color(0x1FFFFFFF)))
                    }
                    Text(
                        entry.displayName, color = Color.White, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 14.dp)
                    )
                }
            }
        }
    }
}

/** Every city the phone knows a time zone for, with a search box. Tap to add or remove. */
@Composable
fun CityChooser(chosen: List<String>, modifier: Modifier = Modifier, onToggle: (String) -> Unit) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    val all = remember {
        ZoneId.getAvailableZoneIds()
            .filter { it.contains("/") && !it.startsWith("Etc/") && !it.startsWith("SystemV/") }
            .sortedBy { zoneCityName(it).lowercase() }
    }
    val shown = remember(query, all) {
        val q = query.trim().replace(" ", "_")
        if (q.isEmpty()) all else all.filter { it.contains(q, ignoreCase = true) }
    }
    Column(modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            label = { Text("Search a city or region") }, singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        )
        if (shown.isEmpty()) {
            Text("No city with that name.", color = Color(0xFF94A3B8), fontSize = 14.sp, modifier = Modifier.padding(24.dp))
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 40.dp), modifier = Modifier.fillMaxSize()) {
            items(shown, key = { it }) { zone ->
                val on = zone in chosen
                val time = remember(zone) {
                    runCatching {
                        val z = ZonedDateTime.now(ZoneId.of(zone))
                        minuteLabel(context, z.hour * 60 + z.minute)
                    }.getOrDefault("")
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggle(zone) }
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    Box(
                        Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(if (on) Color(0xFF0A84FF) else Color.Transparent)
                            .border(1.5.dp, if (on) Color(0xFF0A84FF) else Color(0xFF64748B), CircleShape)
                    )
                    Column(
                        Modifier
                            .weight(1f)
                            .padding(start = 14.dp)
                    ) {
                        Text(zoneCityName(zone), color = Color.White, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(zone.substringBeforeLast("/").replace("_", " "), color = Color(0xFF94A3B8), fontSize = 12.sp, maxLines = 1)
                    }
                    Text(time, color = Color(0xFF94A3B8), fontSize = 13.sp)
                }
            }
        }
    }
}
