package com.omnihome.launcher.ui.studio

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.*
import com.omnihome.launcher.ui.components.AppPickerDialog
import com.omnihome.launcher.ui.components.ChoiceRow
import com.omnihome.launcher.ui.components.ClickRow
import com.omnihome.launcher.ui.components.FullSheet
import com.omnihome.launcher.ui.components.PillTabs
import com.omnihome.launcher.ui.components.SectionCard
import com.omnihome.launcher.ui.components.SliderRow
import com.omnihome.launcher.ui.components.SwatchRow
import com.omnihome.launcher.ui.components.SwitchRow
import com.omnihome.launcher.ui.widgets.WidgyWidgetCanvas
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.hypot

private val studioJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    prettyPrint = true
    coerceInputValues = true
}

private val liveTags = listOf(
    "{time}", "{date}", "{day}", "{battery}", "{charging}", "{steps}", "{ram}", "{storage}",
    "{weather}", "{temp}", "{place}", "{song}", "{artist}", "{next_event}"
)

private val progressTags = listOf("{battery}", "{steps}", "{ram}", "{storage}", "{day}")

private fun progressTagName(tag: String) = when (tag) {
    "{battery}" -> "Battery"
    "{steps}" -> "Steps"
    "{ram}" -> "RAM"
    "{storage}" -> "Storage"
    "{day}" -> "Day gone"
    else -> tag
}

private fun blankWidgy(number: Int) = WidgyWidgetConfig(
    id = LayoutSeeder.newId("widgy"),
    name = "My widget $number",
    layers = listOf(
        WidgyLayer(LayoutSeeder.newId("l"), "Time", WidgyLayerType.TEXT, xFraction = 0.5f, yFraction = 0.42f, text = "{time}", fontSizeSp = 36f),
        WidgyLayer(
            LayoutSeeder.newId("l"), "Date", WidgyLayerType.TEXT, xFraction = 0.5f, yFraction = 0.72f,
            text = "{day}, {date}", fontSizeSp = 13f, bold = false, colorHex = 0xFFCBD5E1
        )
    )
)

private fun starterDesigns(): List<WidgyWidgetConfig> = listOf(
    WidgyWidgetConfig(
        id = "starter_rings", name = "Three rings", spanCols = 4, spanRows = 2,
        backgroundStyle = WidgyBackgroundStyle.SOLID, bgColorHex = 0xFF0B0B0F,
        layers = listOf(
            WidgyLayer("a", "Battery", WidgyLayerType.RING_PROGRESS, xFraction = 0.2f, yFraction = 0.45f, widthFraction = 0.24f, heightFraction = 0.5f, progressDataTag = "{battery}", accentHex = 0xFF34C759),
            WidgyLayer("b", "Steps", WidgyLayerType.RING_PROGRESS, xFraction = 0.5f, yFraction = 0.45f, widthFraction = 0.24f, heightFraction = 0.5f, progressDataTag = "{steps}", accentHex = 0xFFFF9500),
            WidgyLayer("c", "Storage", WidgyLayerType.RING_PROGRESS, xFraction = 0.8f, yFraction = 0.45f, widthFraction = 0.24f, heightFraction = 0.5f, progressDataTag = "{storage}", accentHex = 0xFF0A84FF),
            WidgyLayer("d", "Battery text", WidgyLayerType.TEXT, xFraction = 0.2f, yFraction = 0.86f, text = "{battery}", fontSizeSp = 12f, bold = false),
            WidgyLayer("e", "Steps text", WidgyLayerType.TEXT, xFraction = 0.5f, yFraction = 0.86f, text = "{steps} steps", fontSizeSp = 12f, bold = false),
            WidgyLayer("f", "Storage text", WidgyLayerType.TEXT, xFraction = 0.8f, yFraction = 0.86f, text = "{storage} used", fontSizeSp = 12f, bold = false)
        )
    ),
    WidgyWidgetConfig(
        id = "starter_big_time", name = "Big time", spanCols = 4, spanRows = 2,
        backgroundStyle = WidgyBackgroundStyle.GRADIENT, bgColorHex = 0xFFEC4899, bgGradientEndHex = 0xFF8B5CF6,
        layers = listOf(
            WidgyLayer("a", "Time", WidgyLayerType.TEXT, xFraction = 0.5f, yFraction = 0.4f, text = "{time}", fontSizeSp = 46f, font = WidgetFont.ROUNDED),
            WidgyLayer("b", "Day", WidgyLayerType.TEXT, xFraction = 0.5f, yFraction = 0.72f, text = "{day}  •  {temp}", fontSizeSp = 14f, bold = false),
            WidgyLayer("c", "Day bar", WidgyLayerType.BAR_PROGRESS, xFraction = 0.5f, yFraction = 0.9f, widthFraction = 0.8f, heightFraction = 0.05f, progressDataTag = "{day}", accentHex = 0xFFFFFFFF)
        )
    ),
    WidgyWidgetConfig(
        id = "starter_music", name = "Song card", spanCols = 4, spanRows = 2,
        backgroundStyle = WidgyBackgroundStyle.GLASS,
        layers = listOf(
            WidgyLayer("a", "Clock", WidgyLayerType.ANALOG_CLOCK, xFraction = 0.2f, yFraction = 0.5f, widthFraction = 0.3f, heightFraction = 0.66f, accentHex = 0xFFFF3B30),
            WidgyLayer("b", "Song", WidgyLayerType.TEXT, xFraction = 0.65f, yFraction = 0.36f, text = "{song}", fontSizeSp = 17f),
            WidgyLayer("c", "Artist", WidgyLayerType.TEXT, xFraction = 0.65f, yFraction = 0.6f, text = "{artist}", fontSizeSp = 12f, bold = false, colorHex = 0xFFCBD5E1)
        )
    )
)

/** Layer-by-layer widget designer: place text, rings, bars, clocks, shapes and photos, then add it to home. */
@Composable
fun WidgetStudioScreen(vm: MainViewModel, settings: LauncherSettings) {
    var editing by remember { mutableStateOf<WidgyWidgetConfig?>(null) }
    var importing by remember { mutableStateOf(false) }
    val current = editing
    // Back in the editor returns to the list of designs, not all the way home
    BackHandler(enabled = current != null) { editing = null }

    if (current == null) {
        FullSheet(
            title = "Widget studio",
            subtitle = "Design your own widgets, layer by layer",
            onClose = { vm.setStudioOpen(false) }
        ) {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item(key = "actions") {
                    SectionCard {
                        ClickRow("New blank widget", "Start with a clock and a date") {
                            editing = blankWidgy(settings.customWidgyConfigs.size + 1)
                        }
                        ClickRow("Paste a shared design", "Import a design someone copied for you") { importing = true }
                        ClickRow("Ready-made widgets", "Clocks, weather, calendar, photos and more") {
                            vm.setStudioOpen(false)
                            vm.openWidgetPicker(false)
                        }
                    }
                }
                if (settings.customWidgyConfigs.isNotEmpty()) {
                    item(key = "mine_title") { StudioHeading("Your designs") }
                    items(settings.customWidgyConfigs, key = { "mine_" + it.id }) { config ->
                        DesignCard(config, vm, "Tap to edit") { editing = config }
                    }
                }
                item(key = "starter_title") { StudioHeading("Start from a design") }
                items(starterDesigns(), key = { it.id }) { config ->
                    DesignCard(config, vm, "Tap to make it yours") {
                        editing = config.copy(id = LayoutSeeder.newId("widgy"))
                    }
                }
            }
        }
    } else {
        WidgyEditor(
            initial = current,
            vm = vm,
            settings = settings,
            onBack = { editing = null }
        )
    }

    if (importing) {
        var raw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { importing = false },
            title = { Text("Paste design") },
            text = {
                OutlinedTextField(
                    value = raw, onValueChange = { raw = it },
                    label = { Text("Design text") }, maxLines = 8, modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val parsed = runCatching { studioJson.decodeFromString<WidgyWidgetConfig>(raw.trim()) }.getOrNull()
                    if (parsed == null || parsed.layers.isEmpty()) {
                        vm.showToast("That is not a widget design")
                    } else {
                        editing = parsed.copy(id = LayoutSeeder.newId("widgy"))
                    }
                    importing = false
                }) { Text("Import") }
            },
            dismissButton = { TextButton(onClick = { importing = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun StudioHeading(text: String) {
    Text(text, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 4.dp))
}

@Composable
private fun DesignCard(config: WidgyWidgetConfig, vm: MainViewModel, hint: String, onClick: () -> Unit) {
    val telemetry by vm.telemetry.collectAsState()
    val media by vm.mediaState.collectAsState()
    Column {
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF1E1B4B), Color(0xFF0C3642))))
                .padding(12.dp)
        ) {
            WidgyWidgetCanvas(
                config = config.copy(tapAction = GestureAction.NONE),
                telemetry = telemetry,
                media = media,
                onTapAction = { _, _ -> },
                modifier = Modifier
                    .fillMaxWidth()
                    .height((config.spanRows.coerceIn(1, 4) * 78).dp)
            )
            Box(
                Modifier
                    .matchParentSize()
                    .clickable(onClick = onClick)
            )
        }
        Row(Modifier.padding(start = 6.dp, top = 6.dp, end = 6.dp)) {
            Text(config.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(hint, color = Color(0xFF94A3B8), fontSize = 12.sp)
        }
    }
}

@Composable
private fun PillButton(text: String, filled: Boolean = false, onClick: () -> Unit) {
    Text(
        text,
        color = if (filled) Color.Black else Color.White,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        modifier = Modifier
            .clip(CircleShape)
            .background(if (filled) Color.White else Color(0x29FFFFFF))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}

@Composable
private fun SmallIcon(icon: ImageVector, tint: Color = Color.White, onClick: () -> Unit) {
    Icon(
        icon, null, tint = tint,
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .padding(8.dp)
    )
}

@Composable
private fun WidgyEditor(initial: WidgyWidgetConfig, vm: MainViewModel, settings: LauncherSettings, onBack: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val telemetry by vm.telemetry.collectAsState()
    val media by vm.mediaState.collectAsState()
    val apps by vm.apps.collectAsState()

    var draft by remember(initial.id) { mutableStateOf(initial) }
    var selectedId by remember(initial.id) { mutableStateOf(initial.layers.lastOrNull()?.id) }
    var tab by remember { mutableIntStateOf(0) }
    var pickAppFor by remember { mutableStateOf<String?>(null) } // "widget" or a layer id
    val selected = draft.layers.firstOrNull { it.id == selectedId }
    val alreadySaved = settings.customWidgyConfigs.any { it.id == draft.id }
    val maxCols = if (settings.homeMode == HomeMode.IOS) settings.ios.columns else settings.nova.columns

    fun updateLayer(id: String, transform: (WidgyLayer) -> WidgyLayer) {
        draft = draft.copy(layers = draft.layers.map { if (it.id == id) transform(it) else it })
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val id = selectedId
        if (uri != null && id != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            updateLayer(id) { it.copy(photoUri = uri.toString()) }
        }
    }

    FullSheet(
        title = draft.name.ifBlank { "Widget" },
        subtitle = "Drag a layer on the preview to move it",
        onClose = onBack
    ) {
        // ---------------------------------------------------------- preview
        val latestDraft by rememberUpdatedState(draft)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF312E81), Color(0xFF0E7490), Color(0xFF9D174D))))
                .padding(14.dp)
        ) {
            Box(
                Modifier
                    .fillMaxWidth((draft.spanCols.toFloat() / maxCols).coerceIn(0.4f, 1f))
                    .height((draft.spanRows.coerceIn(1, 4) * 76).dp.coerceAtMost(230.dp))
            ) {
                WidgyWidgetCanvas(
                    config = draft.copy(tapAction = GestureAction.NONE),
                    telemetry = telemetry,
                    media = media,
                    onTapAction = { _, _ -> },
                    modifier = Modifier.fillMaxSize(),
                    selectedLayerId = selectedId
                )
                // touch layer: tap picks the nearest layer, drag moves it
                Box(
                    Modifier
                        .matchParentSize()
                        .pointerInput(initial.id) {
                            fun nearest(pos: Offset): String? = latestDraft.layers
                                .filter { it.visible }
                                .minByOrNull { hypot(it.xFraction * size.width - pos.x, it.yFraction * size.height - pos.y) }
                                ?.id
                            detectTapGestures { pos ->
                                nearest(pos)?.let {
                                    selectedId = it
                                    tab = 1
                                }
                            }
                        }
                        .pointerInput(initial.id) {
                            var dragId: String? = null
                            detectDragGestures(
                                onDragStart = { pos ->
                                    dragId = latestDraft.layers
                                        .filter { it.visible }
                                        .minByOrNull { hypot(it.xFraction * size.width - pos.x, it.yFraction * size.height - pos.y) }
                                        ?.id
                                    dragId?.let { selectedId = it }
                                },
                                onDrag = { change, delta ->
                                    change.consume()
                                    val id = dragId
                                    if (id != null) {
                                        updateLayer(id) {
                                            it.copy(
                                                xFraction = (it.xFraction + delta.x / size.width).coerceIn(0f, 1f),
                                                yFraction = (it.yFraction + delta.y / size.height).coerceIn(0f, 1f)
                                            )
                                        }
                                    }
                                }
                            )
                        }
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            PillButton("Save & add to home", filled = true) {
                vm.saveWidgy(draft, true)
                vm.setStudioOpen(false)
            }
            PillButton("Save") {
                vm.saveWidgy(draft, false)
                onBack()
            }
            PillButton("Copy to share") {
                clipboard.setText(AnnotatedString(studioJson.encodeToString(draft)))
                vm.showToast("Design copied. Paste it in any chat to share.")
            }
            if (alreadySaved) {
                PillButton("Delete") {
                    vm.deleteWidgy(draft.id)
                    onBack()
                }
            }
        }

        PillTabs(listOf("Layers", "Selected layer", "Widget"), tab) { tab = it }

        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            when (tab) {
                // -------------------------------------------------- layers
                0 -> {
                    SectionCard("Add a layer") {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            WidgyLayerType.entries.forEach { type ->
                                PillButton("+ ${type.title}") {
                                    val layer = WidgyLayer(
                                        id = LayoutSeeder.newId("l"),
                                        name = type.title,
                                        type = type,
                                        text = if (type == WidgyLayerType.TEXT) "Text" else "{time}",
                                        widthFraction = if (type == WidgyLayerType.BAR_PROGRESS) 0.7f else 0.3f,
                                        heightFraction = when (type) {
                                            WidgyLayerType.BAR_PROGRESS -> 0.07f
                                            WidgyLayerType.BAR_CHART -> 0.4f
                                            else -> 0.5f
                                        }
                                    )
                                    draft = draft.copy(layers = draft.layers + layer)
                                    selectedId = layer.id
                                    tab = 1
                                }
                            }
                        }
                    }
                    SectionCard("Layers, top one is drawn last") {
                        if (draft.layers.isEmpty()) {
                            Text("No layers yet. Add one above.", color = Color(0xFF94A3B8), fontSize = 13.sp, modifier = Modifier.padding(16.dp))
                        }
                        draft.layers.asReversed().forEach { layer ->
                            val index = draft.layers.indexOf(layer)
                            val isSelected = layer.id == selectedId
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (isSelected) Color(0x330A84FF) else Color.Transparent)
                                    .clickable {
                                        selectedId = layer.id
                                        tab = 1
                                    }
                                    .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(layer.name, color = Color.White, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(layer.type.title, color = Color(0xFF94A3B8), fontSize = 11.sp)
                                }
                                SmallIcon(if (layer.visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff) {
                                    updateLayer(layer.id) { it.copy(visible = !it.visible) }
                                }
                                SmallIcon(Icons.Rounded.ArrowUpward) {
                                    if (index < draft.layers.lastIndex) {
                                        val list = draft.layers.toMutableList()
                                        list.removeAt(index)
                                        list.add(index + 1, layer)
                                        draft = draft.copy(layers = list)
                                    }
                                }
                                SmallIcon(Icons.Rounded.ArrowDownward) {
                                    if (index > 0) {
                                        val list = draft.layers.toMutableList()
                                        list.removeAt(index)
                                        list.add(index - 1, layer)
                                        draft = draft.copy(layers = list)
                                    }
                                }
                                SmallIcon(Icons.Rounded.ContentCopy) {
                                    val copy = layer.copy(
                                        id = LayoutSeeder.newId("l"),
                                        name = layer.name + " copy",
                                        xFraction = (layer.xFraction + 0.06f).coerceAtMost(1f),
                                        yFraction = (layer.yFraction + 0.06f).coerceAtMost(1f)
                                    )
                                    draft = draft.copy(layers = draft.layers + copy)
                                    selectedId = copy.id
                                }
                                SmallIcon(Icons.Rounded.DeleteOutline, Color(0xFFFF6B6B)) {
                                    draft = draft.copy(layers = draft.layers.filterNot { it.id == layer.id })
                                    if (selectedId == layer.id) selectedId = null
                                }
                            }
                        }
                    }
                }

                // ------------------------------------------ selected layer
                1 -> if (selected == null) {
                    Text(
                        "Tap a layer on the preview, or pick one in Layers.",
                        color = Color(0xFF94A3B8), fontSize = 14.sp, modifier = Modifier.padding(8.dp)
                    )
                } else {
                    val layer = selected
                    val isText = layer.type == WidgyLayerType.TEXT
                    SectionCard(layer.type.title) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = layer.name, onValueChange = { v -> updateLayer(layer.id) { it.copy(name = v.take(30)) } },
                                label = { Text("Layer name") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                            )
                            if (isText) {
                                OutlinedTextField(
                                    value = layer.text, onValueChange = { v -> updateLayer(layer.id) { it.copy(text = v) } },
                                    label = { Text("Text") }, maxLines = 3, modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        if (isText) {
                            Text("Live values, tap to insert", color = Color(0xFF94A3B8), fontSize = 12.sp, modifier = Modifier.padding(start = 16.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                liveTags.forEach { tag ->
                                    PillButton(tag.trim('{', '}').replace("_", " ")) {
                                        updateLayer(layer.id) { it.copy(text = (it.text.trimEnd() + " " + tag).trim()) }
                                    }
                                }
                            }
                        }
                        if (layer.type == WidgyLayerType.RING_PROGRESS || layer.type == WidgyLayerType.BAR_PROGRESS) {
                            ChoiceRow("Shows", progressTags, layer.progressDataTag, { progressTagName(it) }) { tag ->
                                updateLayer(layer.id) { it.copy(progressDataTag = tag) }
                            }
                        }
                        if (layer.type == WidgyLayerType.PHOTO) {
                            ClickRow("Choose photo", if (layer.photoUri == null) "No photo yet" else "Photo chosen") {
                                photoPicker.launch(arrayOf("image/*"))
                            }
                        }
                    }

                    SectionCard("Look") {
                        if (isText) {
                            SliderRow("Text size", "${layer.fontSizeSp.toInt()}", layer.fontSizeSp, 8f..72f) { v ->
                                updateLayer(layer.id) { it.copy(fontSizeSp = v) }
                            }
                            ChoiceRow("Font", WidgetFont.entries, layer.font, { it.title }) { f ->
                                updateLayer(layer.id) { it.copy(font = f) }
                            }
                            SwitchRow("Bold", layer.bold) { b -> updateLayer(layer.id) { it.copy(bold = b) } }
                            SwatchRow("Colour", layer.colorHex) { c -> updateLayer(layer.id) { it.copy(colorHex = c) } }
                        } else {
                            SliderRow("Width", "${(layer.widthFraction * 100).toInt()}%", layer.widthFraction, 0.04f..1f) { v ->
                                updateLayer(layer.id) { it.copy(widthFraction = v) }
                            }
                            SliderRow("Height", "${(layer.heightFraction * 100).toInt()}%", layer.heightFraction, 0.03f..1f) { v ->
                                updateLayer(layer.id) { it.copy(heightFraction = v) }
                            }
                            SwatchRow("Colour", layer.accentHex) { c -> updateLayer(layer.id) { it.copy(accentHex = c) } }
                            if (layer.type == WidgyLayerType.ANALOG_CLOCK) {
                                SwatchRow("Hands and numbers", layer.colorHex) { c -> updateLayer(layer.id) { it.copy(colorHex = c) } }
                            }
                            if (layer.type == WidgyLayerType.SHAPE || layer.type == WidgyLayerType.PHOTO) {
                                SliderRow("Round corners", "${layer.cornerRadiusDp.toInt()}", layer.cornerRadiusDp, 0f..80f) { v ->
                                    updateLayer(layer.id) { it.copy(cornerRadiusDp = v) }
                                }
                            }
                        }
                        SliderRow("Turn", "${layer.rotation.toInt()}°", layer.rotation, -180f..180f) { v ->
                            updateLayer(layer.id) { it.copy(rotation = v) }
                        }
                        SliderRow("See-through", "${(layer.opacity * 100).toInt()}%", layer.opacity, 0.05f..1f) { v ->
                            updateLayer(layer.id) { it.copy(opacity = v) }
                        }
                    }

                    SectionCard("Position") {
                        SliderRow("Left to right", "${(layer.xFraction * 100).toInt()}%", layer.xFraction, 0f..1f) { v ->
                            updateLayer(layer.id) { it.copy(xFraction = v) }
                        }
                        SliderRow("Top to bottom", "${(layer.yFraction * 100).toInt()}%", layer.yFraction, 0f..1f) { v ->
                            updateLayer(layer.id) { it.copy(yFraction = v) }
                        }
                    }

                    SectionCard("When tapped") {
                        ChoiceRow(null, GestureAction.entries, layer.tapAction, { it.title }) { action ->
                            updateLayer(layer.id) { it.copy(tapAction = action) }
                            if (action == GestureAction.OPEN_APP) pickAppFor = layer.id
                        }
                        if (layer.tapAction == GestureAction.OPEN_APP) {
                            ClickRow("App", value = apps.firstOrNull { it.packageName == layer.tapPackage }?.displayName ?: "Choose") {
                                pickAppFor = layer.id
                            }
                        }
                    }
                }

                // -------------------------------------------------- widget
                else -> {
                    SectionCard("Name and size") {
                        Column(Modifier.padding(12.dp)) {
                            OutlinedTextField(
                                value = draft.name, onValueChange = { draft = draft.copy(name = it.take(40)) },
                                label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                            )
                        }
                        ChoiceRow("Width in cells", (1..maxCols).toList(), draft.spanCols.coerceIn(1, maxCols), { "$it" }) {
                            draft = draft.copy(spanCols = it)
                        }
                        ChoiceRow("Height in cells", (1..4).toList(), draft.spanRows.coerceIn(1, 4), { "$it" }) {
                            draft = draft.copy(spanRows = it)
                        }
                    }
                    SectionCard("Background") {
                        ChoiceRow(null, WidgyBackgroundStyle.entries, draft.backgroundStyle, { it.title }) {
                            draft = draft.copy(backgroundStyle = it)
                        }
                        if (draft.backgroundStyle != WidgyBackgroundStyle.TRANSPARENT_CROP) {
                            SwatchRow("Colour", draft.bgColorHex) { draft = draft.copy(bgColorHex = it) }
                        }
                        if (draft.backgroundStyle == WidgyBackgroundStyle.GRADIENT) {
                            SwatchRow("Second colour", draft.bgGradientEndHex) { draft = draft.copy(bgGradientEndHex = it) }
                        }
                        if (draft.backgroundStyle == WidgyBackgroundStyle.GLASS) {
                            SliderRow("Glass strength", "${(draft.backgroundOpacity * 100).toInt()}%", draft.backgroundOpacity, 0.05f..0.95f) {
                                draft = draft.copy(backgroundOpacity = it)
                            }
                        }
                        SliderRow("Round corners", "${draft.cornerRadiusDp.toInt()}", draft.cornerRadiusDp, 0f..44f) {
                            draft = draft.copy(cornerRadiusDp = it)
                        }
                    }
                    SectionCard("When the widget is tapped") {
                        ChoiceRow(null, GestureAction.entries, draft.tapAction, { it.title }) { action ->
                            draft = draft.copy(tapAction = action)
                            if (action == GestureAction.OPEN_APP) pickAppFor = "widget"
                        }
                        if (draft.tapAction == GestureAction.OPEN_APP) {
                            ClickRow("App", value = apps.firstOrNull { it.packageName == draft.tapPackage }?.displayName ?: "Choose") {
                                pickAppFor = "widget"
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(30.dp))
        }
    }

    val target = pickAppFor
    if (target != null) {
        AppPickerDialog(
            title = "Open which app?",
            apps = apps.filterNot { it.isHidden },
            vm = vm,
            onDismiss = { pickAppFor = null },
            onPick = { app ->
                if (target == "widget") draft = draft.copy(tapPackage = app.packageName)
                else updateLayer(target) { it.copy(tapPackage = app.packageName) }
                pickAppFor = null
            }
        )
    }
}
