package com.omnihome.launcher.ui.studio

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.data.model.LayoutSeeder
import com.omnihome.launcher.data.model.MediaPlaybackState
import com.omnihome.launcher.data.model.SystemTelemetry
import com.omnihome.launcher.data.model.WidgyLayer
import com.omnihome.launcher.data.model.WidgyLayerType
import com.omnihome.launcher.data.model.WidgyShape
import com.omnihome.launcher.data.model.WidgyWidgetConfig
import com.omnihome.launcher.ui.components.ClickRow
import com.omnihome.launcher.ui.components.SwatchColors
import com.omnihome.launcher.ui.components.SwatchRow

// ------------------------------------------------------------------ editor state

/**
 * Everything the editor is working on: the design, what is selected, and the undo history.
 * All edits go through [commit] so every one of them can be undone.
 */
class WidgyEditorState(initial: WidgyWidgetConfig) {
    var draft by mutableStateOf(initial)
        private set
    var selectedId by mutableStateOf(initial.layers.lastOrNull()?.id)
    var multiMode by mutableStateOf(false)
    var multi by mutableStateOf<Set<String>>(emptySet())

    /** True while the dark look is the one being edited. */
    var editDark by mutableStateOf(false)
    var snap by mutableStateOf(true)
    var zoom by mutableFloatStateOf(1f)
    var showGrid by mutableStateOf(false)
    /** The size of the widget on the canvas in pixels, so a position can be typed exactly. */
    var canvasSizePx by mutableStateOf(IntSize.Zero)
    var panMode by mutableStateOf(false)
    var copiedStyle by mutableStateOf<WidgyLayer?>(null)

    var undoStack by mutableStateOf<List<WidgyWidgetConfig>>(emptyList())
        private set
    var redoStack by mutableStateOf<List<WidgyWidgetConfig>>(emptyList())
        private set

    private var saved: WidgyWidgetConfig = initial
    private var lastKey: String? = null
    private var lastTime = 0L
    private var gestureCount = 0

    /** The look on the canvas: the dark one when it exists and is being edited. */
    val look: WidgyWidgetConfig get() = if (editDark) (draft.darkVariant ?: draft) else draft
    val layers: List<WidgyLayer> get() = look.layers
    val selected: WidgyLayer? get() = layers.firstOrNull { it.id == selectedId }
    val dirty: Boolean get() = draft != saved

    fun markSaved() {
        saved = draft
    }

    /**
     * Replaces the design. Edits with the same [key] made shortly after each other
     * (a slider being dragged) count as one undo step.
     */
    fun commit(new: WidgyWidgetConfig, key: String? = null) {
        if (new == draft) return
        val now = SystemClock.uptimeMillis()
        val sameRun = key != null && key == lastKey && (key.startsWith("gesture") || now - lastTime < 900L)
        if (!sameRun) undoStack = (undoStack + draft).takeLast(80)
        redoStack = emptyList()
        lastKey = key
        lastTime = now
        draft = new
    }

    /** A new key for one finger drag on the canvas, so the whole drag is one undo step. */
    fun newGestureKey(): String {
        gestureCount++
        return "gesture$gestureCount"
    }

    fun editLook(key: String? = null, transform: (WidgyWidgetConfig) -> WidgyWidgetConfig) {
        val darkLook = draft.darkVariant
        commit(if (editDark && darkLook != null) draft.copy(darkVariant = transform(darkLook)) else transform(draft), key)
    }

    fun editLayer(id: String, key: String? = null, transform: (WidgyLayer) -> WidgyLayer) {
        editLook(key) { c -> c.copy(layers = c.layers.map { if (it.id == id) transform(it) else it }) }
    }

    fun editLayers(ids: Set<String>, key: String? = null, transform: (WidgyLayer) -> WidgyLayer) {
        editLook(key) { c -> c.copy(layers = c.layers.map { if (it.id in ids) transform(it) else it }) }
    }

    fun setLayers(layers: List<WidgyLayer>) = editLook { it.copy(layers = layers) }

    fun addLayer(layer: WidgyLayer) {
        setLayers(layers + layer)
        selectedId = layer.id
    }

    fun duplicate(ids: Set<String>) {
        val groupIds = HashMap<String, String>()
        val copies = layers.filter { it.id in ids }.map { layer ->
            layer.copy(
                id = LayoutSeeder.newId("l"),
                name = (layer.name + " copy").take(30),
                groupId = layer.groupId?.let { old -> groupIds.getOrPut(old) { LayoutSeeder.newId("g") } },
                xFraction = (layer.xFraction + 0.06f).coerceAtMost(1f),
                yFraction = (layer.yFraction + 0.06f).coerceAtMost(1f)
            )
        }
        if (copies.isEmpty()) return
        setLayers(layers + copies)
        selectedId = copies.last().id
    }

    fun delete(ids: Set<String>) {
        setLayers(layers.filterNot { it.id in ids })
        val current = selectedId
        if (current != null && current in ids) selectedId = null
        multi = multi - ids
    }

    /** Moves a layer in the drawing order. [to] is its new place, 0 is the very back. */
    fun reorder(id: String, to: Int) {
        val list = layers.toMutableList()
        val from = list.indexOfFirst { it.id == id }
        if (from < 0) return
        val item = list.removeAt(from)
        list.add(to.coerceIn(0, list.size), item)
        setLayers(list)
    }

    fun undo() {
        val previous = undoStack.lastOrNull() ?: return
        undoStack = undoStack.dropLast(1)
        redoStack = redoStack + draft
        draft = previous
        lastKey = null
        if (draft.darkVariant == null) editDark = false
    }

    fun redo() {
        val next = redoStack.lastOrNull() ?: return
        redoStack = redoStack.dropLast(1)
        undoStack = undoStack + draft
        draft = next
        lastKey = null
        if (draft.darkVariant == null) editDark = false
    }

    fun copyLayerStyle(layer: WidgyLayer) {
        copiedStyle = layer
    }

    fun pasteLayerStyle(ids: Set<String>) {
        val src = copiedStyle ?: return
        editLayers(ids) { target -> target.withPastedStyle(src) }
    }
}

private fun WidgyLayer.withPastedStyle(src: WidgyLayer): WidgyLayer {
    var next = copy(
        colorHex = src.colorHex,
        accentHex = src.accentHex,
        gradientEndHex = src.gradientEndHex,
        gradientAngle = src.gradientAngle,
        cornerRadiusDp = src.cornerRadiusDp,
        opacity = src.opacity,
        strokeWidthDp = src.strokeWidthDp,
        strokeHex = src.strokeHex,
        shadowRadiusDp = src.shadowRadiusDp,
        shadowHex = src.shadowHex,
        shadowDxDp = src.shadowDxDp,
        shadowDyDp = src.shadowDyDp,
        blend = src.blend,
        blurDp = src.blurDp
    )
    if (type == WidgyLayerType.TEXT && src.type == WidgyLayerType.TEXT) {
        next = next.copy(
            fontSizeSp = src.fontSizeSp,
            font = src.font,
            bold = src.bold,
            fontWeight = src.fontWeight,
            italic = src.italic,
            underline = src.underline,
            letterSpacingSp = src.letterSpacingSp,
            lineSpacing = src.lineSpacing,
            textAlign = src.textAlign,
            textCase = src.textCase,
            maxLines = src.maxLines,
            autoShrink = src.autoShrink
        )
    }
    if (type == WidgyLayerType.PHOTO) {
        next = next.copy(
            imageFilter = src.imageFilter,
            shape = if (src.shape != WidgyShape.LINE) src.shape else next.shape
        )
    }
    if (type == WidgyLayerType.RING_PROGRESS || type == WidgyLayerType.ARC_PROGRESS || type == WidgyLayerType.BAR_PROGRESS) {
        next = next.copy(
            trackHex = src.trackHex,
            thickness = src.thickness,
            roundCaps = src.roundCaps,
            showValue = src.showValue,
            arcStart = src.arcStart,
            arcSweep = src.arcSweep
        )
    }
    if (type == WidgyLayerType.BAR_CHART) {
        next = next.copy(chartStyle = src.chartStyle)
    }
    if (type == WidgyLayerType.ANALOG_CLOCK) {
        next = next.copy(
            trackHex = src.trackHex,
            clockFace = src.clockFace,
            clockTicks = src.clockTicks,
            clockSeconds = src.clockSeconds
        )
    }
    return next
}

// ------------------------------------------------------------------ small pieces

@Composable
fun StudioPill(text: String, filled: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    Text(
        text,
        color = when {
            !enabled -> Color(0x66FFFFFF)
            filled -> Color.Black
            else -> Color.White
        },
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        modifier = Modifier
            .clip(CircleShape)
            .background(if (filled && enabled) Color.White else Color(0x29FFFFFF))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}

@Composable
fun StudioIconButton(icon: ImageVector, description: String, tint: Color = Color.White, enabled: Boolean = true, onClick: () -> Unit) {
    Icon(
        icon, description, tint = if (enabled) tint else tint.copy(alpha = 0.3f),
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(8.dp)
    )
}

/** A row of pills that scrolls sideways. */
@Composable
fun StudioPillRow(content: @Composable () -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) { content() }
}

@Composable
fun StudioHint(text: String) {
    Text(text, color = Color(0xFF94A3B8), fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
}

fun colorHexText(value: Long): String = "#" + "%08X".format(value and 0xFFFFFFFFL)

private fun parseColorHex(text: String): Long? {
    val clean = text.trim().removePrefix("#")
    return when (clean.length) {
        6 -> clean.toLongOrNull(16)?.let { it or 0xFF000000L }
        8 -> clean.toLongOrNull(16)
        else -> null
    }
}

/**
 * Colour chooser: the usual swatches, the colours of the current wallpaper,
 * and "Custom" for any colour and see-through level.
 */
@Composable
fun StudioColorRow(title: String, selected: Long, extra: List<Long> = emptyList(), onPick: (Long) -> Unit) {
    var custom by remember { mutableStateOf(false) }
    val colors = remember(selected, extra) {
        val all = (SwatchColors + extra).distinct()
        if (selected in all) all else listOf(selected) + all
    }
    SwatchRow(title, selected, colors, onPick)
    ClickRow("Custom colour", value = colorHexText(selected)) { custom = true }
    if (custom) {
        ColorDialog(title, selected, onDismiss = { custom = false }) {
            onPick(it)
            custom = false
        }
    }
}

@Composable
private fun ColorDialog(title: String, initial: Long, onDismiss: () -> Unit, onPick: (Long) -> Unit) {
    var value by remember { mutableStateOf(initial and 0xFFFFFFFFL) }
    var hex by remember { mutableStateOf(colorHexText(initial)) }
    fun channel(shift: Int): Float = ((value shr shift) and 0xFFL).toFloat()
    fun setChannel(shift: Int, v: Float) {
        val cleared = value and (0xFFL shl shift).inv()
        value = (cleared or (v.toLong().coerceIn(0L, 255L) shl shift)) and 0xFFFFFFFFL
        hex = colorHexText(value)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontSize = 18.sp) },
        text = {
            Column {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF808080))
                        .background(Color(value))
                        .border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(12.dp))
                )
                OutlinedTextField(
                    value = hex,
                    onValueChange = { typed ->
                        hex = typed.take(9)
                        parseColorHex(typed)?.let { value = it }
                    },
                    label = { Text("Hex code, like #FF8800") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                )
                listOf("Red" to 16, "Green" to 8, "Blue" to 0, "Solid" to 24).forEach { (name, shift) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(name, fontSize = 13.sp, modifier = Modifier.size(width = 48.dp, height = 20.dp))
                        Slider(
                            value = channel(shift),
                            onValueChange = { setChannel(shift, it) },
                            valueRange = 0f..255f,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onPick(value) }) { Text("Use colour") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/** Choose the picture of an icon layer. Closes on Back like every dialog. */
@Composable
fun IconPickerDialog(
    current: String,
    telemetry: SystemTelemetry,
    media: MediaPlaybackState,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit
) {
    val names = remember { widgyLiveIcons.map { it.first } + widgyIcons.map { it.first } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose an icon", fontSize = 18.sp) },
        text = {
            Column {
                Text("The first three change by themselves: weather, player, battery.", fontSize = 12.sp, lineHeight = 16.sp)
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(48.dp),
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .heightIn(max = 340.dp)
                ) {
                    items(names, key = { it }) { name ->
                        val active = name == current
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .padding(3.dp)
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) Color(0xFF0A84FF) else Color(0x1F808080))
                                .clickable { onPick(name) }
                        ) {
                            Icon(widgyIconFor(name, telemetry, media), widgyIconTitle(name), modifier = Modifier.size(24.dp))
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
