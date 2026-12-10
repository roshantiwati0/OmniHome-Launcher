package com.omnihome.launcher.ui.studio

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.omnihome.launcher.data.model.*
import com.omnihome.launcher.ui.components.ChoiceRow
import com.omnihome.launcher.ui.components.ClickRow
import com.omnihome.launcher.ui.components.SectionCard
import com.omnihome.launcher.ui.components.SliderRow
import com.omnihome.launcher.ui.components.SwitchRow
import com.omnihome.launcher.ui.widgets.widgyImageFilterLabel
import com.omnihome.launcher.ui.widgets.widgyImageFilters
import com.omnihome.launcher.ui.widgets.widgyProgressSources
import com.omnihome.launcher.ui.widgets.widgyTokenGroups
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val weightChoices = listOf(0, 100, 300, 400, 500, 600, 700, 900)

private fun weightName(weight: Int): String = when (weight) {
    0 -> "Default"
    100 -> "Thin"
    300 -> "Light"
    400 -> "Regular"
    500 -> "Medium"
    600 -> "Semibold"
    700 -> "Bold"
    900 -> "Black"
    else -> "$weight"
}

private fun WidgyLayerType.isProgress() =
    this == WidgyLayerType.RING_PROGRESS || this == WidgyLayerType.ARC_PROGRESS || this == WidgyLayerType.BAR_PROGRESS

/** Second colour and direction of a gradient; off means one plain colour. */
@Composable
private fun GradientControls(
    end: Long?,
    angle: Float,
    fallbackEnd: Long,
    extra: List<Long>,
    onEnd: (Long?) -> Unit,
    onAngle: (Float) -> Unit
) {
    SwitchRow("Gradient", end != null, "Blend into a second colour") { on -> onEnd(if (on) fallbackEnd else null) }
    if (end != null) {
        StudioColorRow("Second colour", end, extra) { onEnd(it) }
        SliderRow("Direction", "${angle.toInt()}°", angle, 0f..360f, onChange = onAngle)
    }
}

/** What the layer is and what it shows: its name, text, data source, shape, icon or photo. */
@Composable
fun LayerContentSection(
    state: WidgyEditorState,
    layer: WidgyLayer,
    telemetry: SystemTelemetry,
    onPickPhoto: () -> Unit,
    onPickIcon: () -> Unit
) {
    val id = layer.id
    SectionCard(layer.type.title) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = layer.name,
                onValueChange = { v -> state.editLayer(id, "$id:name") { it.copy(name = v.take(30)) } },
                label = { Text("Layer name") }, singleLine = true, modifier = Modifier.fillMaxWidth()
            )
        }
        when (layer.type) {
            WidgyLayerType.TEXT -> TextContent(state, layer)

            WidgyLayerType.RING_PROGRESS, WidgyLayerType.ARC_PROGRESS, WidgyLayerType.BAR_PROGRESS ->
                ChoiceRow("Follows", widgyProgressSources.map { it.first }, layer.progressDataTag, { tag ->
                    widgyProgressSources.firstOrNull { it.first == tag }?.second ?: tag
                }) { tag -> state.editLayer(id) { it.copy(progressDataTag = tag) } }

            WidgyLayerType.SHAPE -> {
                ChoiceRow("Shape", WidgyShape.entries, layer.shape, { it.title }) { s -> state.editLayer(id) { it.copy(shape = s) } }
                if (layer.shape == WidgyShape.POLYGON || layer.shape == WidgyShape.STAR) {
                    SliderRow(
                        if (layer.shape == WidgyShape.STAR) "Points" else "Sides", "${layer.shapeSides}",
                        layer.shapeSides.toFloat(), 3f..12f, steps = 8
                    ) { v -> state.editLayer(id, "$id:sides") { it.copy(shapeSides = v.toInt()) } }
                }
                if (layer.shape == WidgyShape.STAR) {
                    SliderRow("Point depth", "${(layer.starInset * 100).toInt()}%", layer.starInset, 0.1f..0.95f) { v ->
                        state.editLayer(id, "$id:inset") { it.copy(starInset = v) }
                    }
                }
            }

            WidgyLayerType.ICON -> ClickRow("Icon", value = widgyIconTitle(layer.iconName), onClick = onPickIcon)

            WidgyLayerType.PHOTO -> {
                ChoiceRow("Picture", WidgyPhotoSource.entries, layer.photoSource, { it.title }) { s ->
                    state.editLayer(id) { it.copy(photoSource = s) }
                }
                if (layer.photoSource == WidgyPhotoSource.FILE) {
                    ClickRow("Choose photo", if (layer.photoUri == null) "No photo yet" else "Photo chosen", onClick = onPickPhoto)
                } else {
                    StudioHint("Shows the cover of the song that is playing. Needs notification access.")
                }
                SwitchRow("Show the whole picture", layer.photoFit, "Off fills the frame and crops the rest") { on ->
                    state.editLayer(id) { it.copy(photoFit = on) }
                }
                ChoiceRow("Cut to shape", WidgyShape.entries.filter { it != WidgyShape.LINE }, layer.shape, { it.title }) { s ->
                    state.editLayer(id) { it.copy(shape = s) }
                }
                ChoiceRow(
                    "Filter",
                    widgyImageFilters.map { it.first },
                    layer.imageFilter,
                    { widgyImageFilterLabel(it) }
                ) { f ->
                    state.editLayer(id) { it.copy(imageFilter = f) }
                }
            }

            WidgyLayerType.BAR_CHART -> {
                ChoiceRow("Shows", WidgyChartSource.entries, layer.chartSource, { it.title }) { s ->
                    state.editLayer(id) { it.copy(chartSource = s) }
                }
                ChoiceRow("Style", WidgyChartStyle.entries, layer.chartStyle, { it.title }) { s ->
                    state.editLayer(id) { it.copy(chartStyle = s) }
                }
                if (layer.chartSource == WidgyChartSource.STEPS_WEEK) {
                    if (telemetry.stepHistory.all { it.second <= 0 }) {
                        StudioHint("Draws your recorded 7-day step history once steps are counted.")
                    }
                } else if (!telemetry.weatherLoaded) {
                    StudioHint("The chart draws real forecast temperatures. It stays empty until the weather has loaded.")
                }
            }

            WidgyLayerType.ANALOG_CLOCK -> {
                SwitchRow("Clock face", layer.clockFace) { on -> state.editLayer(id) { it.copy(clockFace = on) } }
                SwitchRow("Hour marks", layer.clockTicks) { on -> state.editLayer(id) { it.copy(clockTicks = on) } }
                SwitchRow("Seconds hand", layer.clockSeconds) { on -> state.editLayer(id) { it.copy(clockSeconds = on) } }
            }

            WidgyLayerType.TAP_AREA ->
                StudioHint("An invisible button. Place it over anything, then choose what it does under \"When tapped\".")
        }
    }
}

/** The words of a text layer, with live values put in where the cursor is. */
@Composable
private fun TextContent(state: WidgyEditorState, layer: WidgyLayer) {
    val id = layer.id
    var field by remember(id) { mutableStateOf(TextFieldValue(layer.text, TextRange(layer.text.length))) }
    var group by remember { mutableIntStateOf(0) }
    // undo, redo or a change made elsewhere: show the real text again
    LaunchedEffect(layer.text) {
        if (field.text != layer.text) field = TextFieldValue(layer.text, TextRange(layer.text.length))
    }
    Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 4.dp)) {
        OutlinedTextField(
            value = field,
            onValueChange = { v ->
                field = v
                state.editLayer(id, "$id:text") { it.copy(text = v.text) }
            },
            label = { Text("Text") }, maxLines = 4, modifier = Modifier.fillMaxWidth()
        )
    }
    StudioHint("Live values: pick a kind, then tap one to put it where the cursor is.")
    ChoiceRow(null, widgyTokenGroups.indices.toList(), group, { widgyTokenGroups[it].first }) { group = it }
    StudioPillRow {
        widgyTokenGroups[group.coerceIn(0, widgyTokenGroups.lastIndex)].second.forEach { (tag, title) ->
            StudioPill(title) {
                val length = field.text.length
                val from = field.selection.min.coerceIn(0, length)
                val to = field.selection.max.coerceIn(from, length)
                val newText = field.text.replaceRange(from, to, tag)
                field = TextFieldValue(newText, TextRange(from + tag.length))
                state.editLayer(id) { it.copy(text = newText) }
            }
        }
    }
}

/** How the layer looks: size, colours, gradient, outline, shadow, turn, see-through, blend. */
@Composable
fun LayerLookSection(state: WidgyEditorState, layer: WidgyLayer, wallpaper: List<Long>) {
    val id = layer.id
    val type = layer.type
    val isText = type == WidgyLayerType.TEXT
    SectionCard("Look") {
        val copied = state.copiedStyle
        StudioPillRow {
            StudioPill("Copy style") { state.copyLayerStyle(layer) }
            StudioPill("Paste style", enabled = copied != null) { state.pasteLayerStyle(setOf(id)) }
        }
        if (copied != null) {
            StudioHint("Copied style: ${copied.name}")
        }
        if (isText) {
            TextLook(state, layer, wallpaper)
        } else {
            SliderRow("Width", "${(layer.widthFraction * 100).toInt()}%", layer.widthFraction, 0.005f..1f) { v ->
                state.editLayer(id, "$id:w") { it.copy(widthFraction = v) }
            }
            SliderRow("Height", "${(layer.heightFraction * 100).toInt()}%", layer.heightFraction, 0.005f..1f) { v ->
                state.editLayer(id, "$id:h") { it.copy(heightFraction = v) }
            }
            if (type != WidgyLayerType.TAP_AREA) {
                StudioColorRow(if (type == WidgyLayerType.ANALOG_CLOCK) "Minute and seconds hand" else "Colour", layer.accentHex, wallpaper) { c ->
                    state.editLayer(id) { it.copy(accentHex = c) }
                }
            }
            if (type == WidgyLayerType.SHAPE || type == WidgyLayerType.BAR_CHART || type.isProgress()) {
                GradientControls(
                    layer.gradientEndHex, layer.gradientAngle, 0xFFEC4899, wallpaper,
                    onEnd = { c -> state.editLayer(id) { it.copy(gradientEndHex = c) } },
                    onAngle = { a -> state.editLayer(id, "$id:ga") { it.copy(gradientAngle = a) } }
                )
            }
            if (type.isProgress()) ProgressLook(state, layer, wallpaper)
            if (type == WidgyLayerType.ANALOG_CLOCK) {
                StudioColorRow("Hour hand and marks", layer.colorHex, wallpaper) { c -> state.editLayer(id) { it.copy(colorHex = c) } }
                if (layer.clockFace) {
                    StudioColorRow("Face", layer.trackHex, wallpaper) { c -> state.editLayer(id) { it.copy(trackHex = c) } }
                }
            }
            val rectLike = layer.shape == WidgyShape.RECTANGLE
            if ((type == WidgyLayerType.SHAPE || type == WidgyLayerType.PHOTO) && rectLike ||
                (type == WidgyLayerType.BAR_PROGRESS && !layer.roundCaps)
            ) {
                SliderRow("Round corners", "${layer.cornerRadiusDp.toInt()}", layer.cornerRadiusDp, 0f..80f) { v ->
                    state.editLayer(id, "$id:corner") { it.copy(cornerRadiusDp = v) }
                }
            }
            if (type == WidgyLayerType.SHAPE && layer.shape == WidgyShape.LINE) {
                SwitchRow("Round ends", layer.roundCaps) { on -> state.editLayer(id) { it.copy(roundCaps = on) } }
            }
            val canOutline = (type == WidgyLayerType.SHAPE && layer.shape != WidgyShape.LINE) ||
                type == WidgyLayerType.PHOTO || type == WidgyLayerType.ANALOG_CLOCK
            if (canOutline) {
                SliderRow("Outline", if (layer.strokeWidthDp <= 0f) "Off" else "%.1f".format(layer.strokeWidthDp), layer.strokeWidthDp, 0f..12f) { v ->
                    state.editLayer(id, "$id:stroke") { it.copy(strokeWidthDp = if (v < 0.25f) 0f else v) }
                }
                if (layer.strokeWidthDp > 0f) {
                    StudioColorRow("Outline colour", layer.strokeHex, wallpaper) { c -> state.editLayer(id) { it.copy(strokeHex = c) } }
                }
            }
        }
        if (isText || (type == WidgyLayerType.SHAPE && layer.shape != WidgyShape.LINE)) ShadowControls(state, layer, wallpaper)
        SliderRow("Turn", "${layer.rotation.toInt()}°", layer.rotation, -180f..180f) { v ->
            state.editLayer(id, "$id:rot") { it.copy(rotation = v) }
        }
        SliderRow("See-through", "${(layer.opacity * 100).toInt()}%", layer.opacity, 0.05f..1f) { v ->
            state.editLayer(id, "$id:alpha") { it.copy(opacity = v) }
        }
        if (type != WidgyLayerType.TAP_AREA) {
            SliderRow(
                "Blur",
                if (layer.blurDp < 0.5f) "Off" else "${layer.blurDp.toInt()} dp",
                layer.blurDp,
                0f..24f
            ) { v ->
                state.editLayer(id, "$id:blur") { it.copy(blurDp = if (v < 0.5f) 0f else v) }
            }
            if (layer.blurDp >= 0.5f && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                StudioHint("Gaussian blur requires Android 12 or newer; softer fade applied here.")
            }
            ChoiceRow("Mix with layers below", WidgyBlend.entries, layer.blend, { it.title }) { b ->
                state.editLayer(id) { it.copy(blend = b) }
            }
        }
    }
}

@Composable
private fun TextLook(state: WidgyEditorState, layer: WidgyLayer, wallpaper: List<Long>) {
    val id = layer.id
    SliderRow("Text size", "${layer.fontSizeSp.toInt()}", layer.fontSizeSp, 6f..120f) { v ->
        state.editLayer(id, "$id:size") { it.copy(fontSizeSp = v) }
    }
    ChoiceRow("Font", WidgetFont.entries, layer.font, { it.title }) { f -> state.editLayer(id) { it.copy(font = f) } }
    ChoiceRow("Weight", weightChoices, layer.fontWeight, { weightName(it) }) { w -> state.editLayer(id) { it.copy(fontWeight = w) } }
    if (layer.fontWeight == 0) {
        SwitchRow("Bold", layer.bold) { b -> state.editLayer(id) { it.copy(bold = b) } }
    }
    SwitchRow("Italic", layer.italic) { b -> state.editLayer(id) { it.copy(italic = b) } }
    SwitchRow("Underline", layer.underline) { b -> state.editLayer(id) { it.copy(underline = b) } }
    SwitchRow("Auto-shrink to fit", layer.autoShrink, "Shrinks text when a live value gets too wide") { b ->
        state.editLayer(id) { it.copy(autoShrink = b) }
    }
    ChoiceRow("Line up", WidgyTextAlign.entries, layer.textAlign, { it.title }) { a -> state.editLayer(id) { it.copy(textAlign = a) } }
    ChoiceRow("Letters", WidgyTextCase.entries, layer.textCase, { it.title }) { c -> state.editLayer(id) { it.copy(textCase = c) } }
    SliderRow("Letter spacing", "%.1f".format(layer.letterSpacingSp), layer.letterSpacingSp, -2f..20f) { v ->
        state.editLayer(id, "$id:spacing") { it.copy(letterSpacingSp = v) }
    }
    SliderRow("Lines", "${layer.maxLines}", layer.maxLines.toFloat(), 1f..6f, steps = 4) { v ->
        state.editLayer(id, "$id:lines") { it.copy(maxLines = v.toInt().coerceIn(1, 6)) }
    }
    if (layer.maxLines > 1) {
        SliderRow("Line height", "%.1f".format(layer.lineSpacing), layer.lineSpacing, 0.8f..2.5f) { v ->
            state.editLayer(id, "$id:lh") { it.copy(lineSpacing = v) }
        }
    }
    StudioColorRow("Colour", layer.colorHex, wallpaper) { c -> state.editLayer(id) { it.copy(colorHex = c) } }
    GradientControls(
        layer.gradientEndHex, layer.gradientAngle, 0xFF22D3EE, wallpaper,
        onEnd = { c -> state.editLayer(id) { it.copy(gradientEndHex = c) } },
        onAngle = { a -> state.editLayer(id, "$id:ga") { it.copy(gradientAngle = a) } }
    )
}

@Composable
private fun ProgressLook(state: WidgyEditorState, layer: WidgyLayer, wallpaper: List<Long>) {
    val id = layer.id
    val round = layer.type != WidgyLayerType.BAR_PROGRESS
    StudioColorRow("Empty part", layer.trackHex, wallpaper) { c -> state.editLayer(id) { it.copy(trackHex = c) } }
    SwitchRow("Round ends", layer.roundCaps) { on -> state.editLayer(id) { it.copy(roundCaps = on) } }
    if (round) {
        SliderRow("Thickness", "${(layer.thickness * 100).toInt()}%", layer.thickness, 0.02f..0.5f) { v ->
            state.editLayer(id, "$id:thick") { it.copy(thickness = v) }
        }
        SwitchRow("Show the number", layer.showValue) { on -> state.editLayer(id) { it.copy(showValue = on) } }
        if (layer.showValue) {
            StudioColorRow("Number colour", layer.colorHex, wallpaper) { c -> state.editLayer(id) { it.copy(colorHex = c) } }
        }
    } else {
        StudioHint("Make the bar taller than it is wide and it fills from the bottom up.")
    }
    if (layer.type == WidgyLayerType.ARC_PROGRESS) {
        SliderRow("Starts at", "${layer.arcStart.toInt()}°", layer.arcStart, 0f..360f) { v ->
            state.editLayer(id, "$id:as") { it.copy(arcStart = v) }
        }
        SliderRow("Length", "${layer.arcSweep.toInt()}°", layer.arcSweep, 10f..360f) { v ->
            state.editLayer(id, "$id:sw") { it.copy(arcSweep = v) }
        }
    }
}

@Composable
private fun ShadowControls(state: WidgyEditorState, layer: WidgyLayer, wallpaper: List<Long>) {
    val id = layer.id
    SliderRow("Shadow", if (layer.shadowRadiusDp <= 0f) "Off" else "${layer.shadowRadiusDp.toInt()}", layer.shadowRadiusDp, 0f..24f) { v ->
        state.editLayer(id, "$id:sh") { it.copy(shadowRadiusDp = if (v < 0.5f) 0f else v) }
    }
    if (layer.shadowRadiusDp > 0f) {
        StudioColorRow("Shadow colour", layer.shadowHex, wallpaper) { c -> state.editLayer(id) { it.copy(shadowHex = c) } }
        SliderRow("Shadow sideways", "${layer.shadowDxDp.toInt()}", layer.shadowDxDp, -16f..16f) { v ->
            state.editLayer(id, "$id:shx") { it.copy(shadowDxDp = v) }
        }
        SliderRow("Shadow down", "${layer.shadowDyDp.toInt()}", layer.shadowDyDp, -16f..16f) { v ->
            state.editLayer(id, "$id:shy") { it.copy(shadowDyDp = v) }
        }
    }
}

/** Where the layer sits: sliders, one-tap line-up with the widget, and small nudges. */
@Composable
fun LayerPositionSection(state: WidgyEditorState, layer: WidgyLayer) {
    val id = layer.id
    val isText = layer.type == WidgyLayerType.TEXT
    fun lineUpX(which: Int) = state.editLayer(id) { l ->
        if (isText) l.copy(
            xFraction = when (which) { 0 -> 0.06f; 1 -> 0.5f; else -> 0.94f },
            textAlign = when (which) { 0 -> WidgyTextAlign.LEFT; 1 -> WidgyTextAlign.CENTER; else -> WidgyTextAlign.RIGHT }
        ) else l.copy(xFraction = when (which) { 0 -> l.widthFraction / 2f; 1 -> 0.5f; else -> 1f - l.widthFraction / 2f }.coerceIn(0f, 1f))
    }
    fun lineUpY(which: Int) = state.editLayer(id) { l ->
        val half = if (isText) 0.16f else l.heightFraction / 2f
        l.copy(yFraction = when (which) { 0 -> half; 1 -> 0.5f; else -> 1f - half }.coerceIn(0f, 1f))
    }
    fun nudge(dx: Float, dy: Float) = state.editLayer(id, "$id:nudge") { l ->
        l.copy(xFraction = (l.xFraction + dx).coerceIn(0f, 1f), yFraction = (l.yFraction + dy).coerceIn(0f, 1f))
    }
    SectionCard("Position") {
        SliderRow("Left to right", "${(layer.xFraction * 100).toInt()}%", layer.xFraction, 0f..1f) { v ->
            state.editLayer(id, "$id:x") { it.copy(xFraction = v) }
        }
        SliderRow("Top to bottom", "${(layer.yFraction * 100).toInt()}%", layer.yFraction, 0f..1f) { v ->
            state.editLayer(id, "$id:y") { it.copy(yFraction = v) }
        }
        StudioHint("Exact % coordinates" + if (!isText) " & size" else "")
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp)
        ) {
            PercentNumberField("X (xPct)", layer.xFraction, 0f, 100f, id, Modifier.weight(1f)) { v ->
                state.editLayer(id, "$id:xpct") { it.copy(xFraction = v) }
            }
            PercentNumberField("Y (yPct)", layer.yFraction, 0f, 100f, id, Modifier.weight(1f)) { v ->
                state.editLayer(id, "$id:ypct") { it.copy(yFraction = v) }
            }
        }
        if (!isText) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                PercentNumberField("Width (wPct)", layer.widthFraction, 0.5f, 100f, id, Modifier.weight(1f)) { v ->
                    state.editLayer(id, "$id:wpct") { it.copy(widthFraction = v) }
                }
                PercentNumberField("Height (hPct)", layer.heightFraction, 0.5f, 100f, id, Modifier.weight(1f)) { v ->
                    state.editLayer(id, "$id:hpct") { it.copy(heightFraction = v) }
                }
            }
        }
        StudioHint("Line up with the widget")
        StudioPillRow {
            StudioPill("Left") { lineUpX(0) }
            StudioPill("Centre") { lineUpX(1) }
            StudioPill("Right") { lineUpX(2) }
            StudioPill("Top") { lineUpY(0) }
            StudioPill("Middle") { lineUpY(1) }
            StudioPill("Bottom") { lineUpY(2) }
        }
        StudioHint("Move a tiny step")
        StudioPillRow {
            StudioPill("← Left") { nudge(-0.005f, 0f) }
            StudioPill("Right →") { nudge(0.005f, 0f) }
            StudioPill("↑ Up") { nudge(0f, -0.005f) }
            StudioPill("↓ Down") { nudge(0f, 0.005f) }
        }
    }
}

@Composable
private fun PercentNumberField(
    label: String,
    fraction: Float,
    minPct: Float,
    maxPct: Float,
    layerId: String,
    modifier: Modifier = Modifier,
    onCommit: (Float) -> Unit
) {
    val focusManager = LocalFocusManager.current
    fun fmt(f: Float): String {
        val pct = (f * 100f).coerceIn(minPct, maxPct)
        val rounded = pct.roundToInt()
        return if (abs(pct - rounded) < 0.05f) rounded.toString()
        else String.format(Locale.US, "%.1f", pct)
    }
    var focused by remember(layerId) { mutableStateOf(false) }
    var text by remember(layerId) { mutableStateOf(fmt(fraction)) }
    LaunchedEffect(fraction, focused) {
        if (!focused) text = fmt(fraction)
    }
    OutlinedTextField(
        value = text,
        onValueChange = { raw ->
            val sb = StringBuilder()
            var dotSeen = false
            for (c in raw) {
                if (c.isDigit()) sb.append(c)
                else if (c == '.' && !dotSeen) {
                    sb.append(c)
                    dotSeen = true
                }
            }
            val clean = sb.toString().take(6)
            text = clean
            if (clean.isNotEmpty() && !clean.endsWith('.')) {
                clean.toFloatOrNull()?.let { v ->
                    onCommit(v.coerceIn(minPct, maxPct) / 100f)
                }
            }
        },
        label = { Text(label) },
        suffix = { Text("%") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = {
            text = fmt(fraction)
            focusManager.clearFocus()
        }),
        modifier = modifier.onFocusChanged { fs ->
            focused = fs.isFocused
            if (!fs.isFocused) text = fmt(fraction)
        }
    )
}

/** When the layer shows, and whether it can be moved on the preview. */
@Composable
fun LayerRulesSection(state: WidgyEditorState, layer: WidgyLayer) {
    val id = layer.id
    SectionCard("Show and lock") {
        ChoiceRow("Show only when", WidgyCondition.entries, layer.visibleWhen, { it.title }) { c ->
            state.editLayer(id) { it.copy(visibleWhen = c) }
        }
        if (layer.visibleWhen != WidgyCondition.ALWAYS) {
            StudioHint("While you edit, the selected layer always shows so you can see it.")
        }
        SwitchRow("Visible", layer.visible) { on -> state.editLayer(id) { it.copy(visible = on) } }
        SwitchRow("Locked", layer.locked, "A locked layer cannot be moved by a finger on the preview") { on ->
            state.editLayer(id) { it.copy(locked = on) }
        }
        if (layer.groupId != null) {
            ClickRow("Take out of its group", "Grouped layers move together") { state.editLayer(id) { it.copy(groupId = null) } }
        }
    }
}

/** What a tap on the layer does: a launcher action, an app, a link or a music button. */
@Composable
fun LayerTapSection(state: WidgyEditorState, layer: WidgyLayer, appName: String?, onPickApp: () -> Unit) {
    val id = layer.id
    SectionCard("When tapped") {
        ChoiceRow(null, WidgyTapExtra.entries, layer.tapExtra, { it.title }) { extra ->
            state.editLayer(id) { it.copy(tapExtra = extra) }
        }
        when (layer.tapExtra) {
            WidgyTapExtra.NONE -> {
                ChoiceRow(null, GestureAction.entries, layer.tapAction, { it.title }) { action ->
                    state.editLayer(id) { it.copy(tapAction = action) }
                    if (action == GestureAction.OPEN_APP) onPickApp()
                }
                if (layer.tapAction == GestureAction.OPEN_APP) {
                    ClickRow("App", value = appName ?: "Choose", onClick = onPickApp)
                }
            }
            WidgyTapExtra.LINK -> Column(Modifier.padding(12.dp)) {
                OutlinedTextField(
                    value = layer.tapUrl,
                    onValueChange = { v -> state.editLayer(id, "$id:url") { it.copy(tapUrl = v.take(400)) } },
                    label = { Text("Link, like example.com or tel:123") },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
            }
            else -> StudioHint("Works with the music app that is playing.")
        }
    }
}
