package com.omnihome.launcher.ui.studio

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.data.model.*
import com.omnihome.launcher.data.repository.IconPackInfo
import com.omnihome.launcher.ui.theme.BuiltInThemePacks
import com.omnihome.launcher.ui.theme.LocalOmniTokens
import com.omnihome.launcher.ui.theme.omniGlassCard
import com.omnihome.launcher.ui.widgets.ReadyMadeWidgetCard
import com.omnihome.launcher.ui.widgets.WidgyWidgetCanvas
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

@Composable
fun WidgetStudioScreen(
    settings: LauncherSettings,
    telemetry: SystemTelemetry,
    media: MediaPlaybackState,
    iconPacks: List<IconPackInfo>,
    onAddReadyWidget: (ReadyWidgetKind) -> Unit,
    onLaunchExternalWidgetPicker: () -> Unit,
    onSaveWidgy: (WidgyWidgetConfig, Boolean) -> Unit,
    onApplyThemePack: (ThemePack) -> Unit,
    onSelectIconPack: (String?) -> Unit,
    onChangeIconShape: (IconShape) -> Unit,
    onChangeThemeStyle: (ThemeStyle) -> Unit,
    onChangeBlurIntensity: (Float) -> Unit,
    onToggleTodo: (String) -> Unit,
    onAddTodo: (String) -> Unit,
    onTapAction: (GestureAction, String?) -> Unit,
    onShowToast: (String) -> Unit,
    onClose: () -> Unit
) {
    val tokens = LocalOmniTokens.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Ready Widgets", "DIY Widgy Editor", "Theme & Icons")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xF5070A12))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Column {
                Text("OmniHome Studio", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("Color Widgets • Widgetsmith • Widgy • Themes (100% Free)", color = tokens.textSecondary, fontSize = 11.sp)
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, "Close", tint = Color.White)
            }
        }

        // Tabs
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            tabs.forEachIndexed { idx, title ->
                val active = selectedTab == idx
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (active) tokens.accent else Color(0x1EFFFFFF))
                        .clickable { selectedTab = idx }
                        .padding(vertical = 10.dp)
                ) {
                    Text(title, color = Color.White, fontSize = 12.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        when (selectedTab) {
            0 -> ReadyWidgetsGalleryTab(
                settings = settings,
                telemetry = telemetry,
                media = media,
                onAddReadyWidget = onAddReadyWidget,
                onLaunchExternalWidgetPicker = onLaunchExternalWidgetPicker,
                onToggleTodo = onToggleTodo,
                onAddTodo = onAddTodo
            )
            1 -> DiyWidgyEditorTab(
                existingTemplates = settings.customWidgyConfigs,
                telemetry = telemetry,
                media = media,
                onSaveWidgy = onSaveWidgy,
                onTapAction = onTapAction,
                onShowToast = onShowToast
            )
            2 -> ThemePacksAndIconsTab(
                settings = settings,
                iconPacks = iconPacks,
                onApplyThemePack = onApplyThemePack,
                onSelectIconPack = onSelectIconPack,
                onChangeIconShape = onChangeIconShape,
                onChangeThemeStyle = onChangeThemeStyle,
                onChangeBlurIntensity = onChangeBlurIntensity
            )
        }
    }
}

@Composable
private fun ReadyWidgetsGalleryTab(
    settings: LauncherSettings,
    telemetry: SystemTelemetry,
    media: MediaPlaybackState,
    onAddReadyWidget: (ReadyWidgetKind) -> Unit,
    onLaunchExternalWidgetPicker: () -> Unit,
    onToggleTodo: (String) -> Unit,
    onAddTodo: (String) -> Unit
) {
    val tokens = LocalOmniTokens.current
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .omniGlassCard(20.dp, 0.7f)
                    .clickable(onClick = onLaunchExternalWidgetPicker)
                    .padding(14.dp)
            ) {
                Column {
                    Text("Add System / 3rd-Party Android Widget", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text("WhatsApp, Spotify, Google, Calendar, etc. via AppWidgetHost", color = tokens.textSecondary, fontSize = 11.sp)
                }
                Icon(Icons.Rounded.AddCircle, null, tint = tokens.accentSecondary)
            }
        }

        items(ReadyWidgetKind.entries) { kind ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("${kind.title} (${kind.category})", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    FilledTonalButton(onClick = { onAddReadyWidget(kind) }) {
                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add to Home", fontSize = 12.sp)
                    }
                }
                ReadyMadeWidgetCard(
                    kind = kind,
                    telemetry = telemetry,
                    media = media,
                    settings = settings,
                    onToggleTodo = onToggleTodo,
                    onAddTodo = onAddTodo,
                    onOpenMediaApp = {},
                    onEditNote = {}
                )
            }
        }
    }
}

@Composable
private fun DiyWidgyEditorTab(
    existingTemplates: List<WidgyWidgetConfig>,
    telemetry: SystemTelemetry,
    media: MediaPlaybackState,
    onSaveWidgy: (WidgyWidgetConfig, Boolean) -> Unit,
    onTapAction: (GestureAction, String?) -> Unit,
    onShowToast: (String) -> Unit
) {
    val tokens = LocalOmniTokens.current
    val clipboard = LocalClipboardManager.current
    val jsonCodec = remember { Json { ignoreUnknownKeys = true; prettyPrint = true } }

    var draft by remember {
        mutableStateOf(
            existingTemplates.firstOrNull() ?: defaultWidgyTemplates().first().copy(
                id = "widgy_${UUID.randomUUID().toString().take(6)}"
            )
        )
    }
    var selectedLayerId by remember { mutableStateOf(draft.layers.firstOrNull()?.id) }
    var showImportDialog by remember { mutableStateOf(false) }

    val selectedLayer = draft.layers.firstOrNull { it.id == selectedLayerId }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Live Canvas Preview
        item {
            Text("Live Widgy Preview", color = tokens.textSecondary, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(tokens.wallpaperBrush)
                    .padding(14.dp)
            ) {
                WidgyWidgetCanvas(
                    config = draft,
                    telemetry = telemetry,
                    media = media,
                    onTapAction = onTapAction
                )
            }
        }

        // Actions Row: Save, New, Export JSON, Import JSON
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                Button(onClick = { onSaveWidgy(draft, true) }) {
                    Icon(Icons.Rounded.Check, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Save & Add Home")
                }
                OutlinedButton(onClick = {
                    val fresh = WidgyWidgetConfig(
                        id = "widgy_${UUID.randomUUID().toString().take(6)}",
                        name = "Custom Widgy ${existingTemplates.size + 1}",
                        layers = listOf(
                            WidgyLayer("l1", "Clock", WidgyLayerType.TEXT, xFraction = 0.5f, yFraction = 0.4f, text = "{time}", fontSizeSp = 34f)
                        )
                    )
                    draft = fresh
                    selectedLayerId = "l1"
                }) {
                    Text("New Blank")
                }
                OutlinedButton(onClick = {
                    clipboard.setText(AnnotatedString(jsonCodec.encodeToString(draft)))
                    onShowToast("Widgy JSON copied to clipboard")
                }) {
                    Text("Export JSON")
                }
                OutlinedButton(onClick = { showImportDialog = true }) {
                    Text("Import JSON")
                }
            }
        }

        // Widget Name & Background Style
        item {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .omniGlassCard(20.dp, 0.7f)
                    .padding(14.dp)
            ) {
                OutlinedTextField(
                    value = draft.name,
                    onValueChange = { draft = draft.copy(name = it) },
                    label = { Text("Widget Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Background Style", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    WidgyBackgroundStyle.entries.forEach { bg ->
                        FilterChip(
                            selected = draft.backgroundStyle == bg,
                            onClick = { draft = draft.copy(backgroundStyle = bg) },
                            label = { Text(bg.title, fontSize = 11.sp) }
                        )
                    }
                }
                Text("Blur: ${draft.blurStrength.toInt()}  |  Opacity: ${(draft.backgroundOpacity * 100).toInt()}%  |  Radius: ${draft.cornerRadiusDp.toInt()}dp", color = tokens.textSecondary, fontSize = 11.sp)
                Slider(value = draft.blurStrength, onValueChange = { draft = draft.copy(blurStrength = it) }, valueRange = 0f..40f)
                Slider(value = draft.backgroundOpacity, onValueChange = { draft = draft.copy(backgroundOpacity = it) }, valueRange = 0.05f..0.95f)
                Slider(value = draft.cornerRadiusDp, onValueChange = { draft = draft.copy(cornerRadiusDp = it) }, valueRange = 4f..36f)
            }
        }

        // Layers Manager
        item {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .omniGlassCard(20.dp, 0.7f)
                    .padding(14.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Layers (${draft.layers.size})", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        WidgyLayerType.entries.forEach { lt ->
                            AssistChip(
                                onClick = {
                                    val newLayer = WidgyLayer(
                                        id = "l_${UUID.randomUUID().toString().take(5)}",
                                        name = lt.title,
                                        type = lt
                                    )
                                    draft = draft.copy(layers = draft.layers + newLayer)
                                    selectedLayerId = newLayer.id
                                },
                                label = { Text("+ ${lt.title.substringBefore(" ")}", fontSize = 10.sp) }
                            )
                        }
                    }
                }

                draft.layers.forEach { layer ->
                    val isSel = layer.id == selectedLayerId
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSel) tokens.accent.copy(alpha = 0.35f) else Color(0x18FFFFFF))
                            .clickable { selectedLayerId = layer.id }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text("${layer.name} (${layer.type.title})", color = Color.White, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        IconButton(
                            onClick = {
                                draft = draft.copy(layers = draft.layers.map {
                                    if (it.id == layer.id) it.copy(visible = !it.visible) else it
                                })
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(if (layer.visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                        IconButton(
                            onClick = {
                                draft = draft.copy(layers = draft.layers.filterNot { it.id == layer.id })
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, null, tint = Color(0xFFFB7185), modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // Selected Layer Inspector
        if (selectedLayer != null) {
            item {
                fun updateSelected(transform: (WidgyLayer) -> WidgyLayer) {
                    draft = draft.copy(layers = draft.layers.map {
                        if (it.id == selectedLayer.id) transform(it) else it
                    })
                }
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .omniGlassCard(20.dp, 0.7f)
                        .padding(14.dp)
                ) {
                    Text("Edit Layer: ${selectedLayer.name}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    if (selectedLayer.type == WidgyLayerType.TEXT) {
                        OutlinedTextField(
                            value = selectedLayer.text,
                            onValueChange = { v -> updateSelected { it.copy(text = v) } },
                            label = { Text("Text or Live Tag") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            listOf("{time}", "{date}", "{battery}", "{steps}", "{ram}", "{weather}", "{song}", "{next_event}").forEach { tag ->
                                AssistChip(
                                    onClick = { updateSelected { it.copy(text = it.text + " $tag") } },
                                    label = { Text(tag, fontSize = 10.sp) }
                                )
                            }
                        }
                        Text("Font Size: ${selectedLayer.fontSizeSp.toInt()}sp", color = tokens.textSecondary, fontSize = 11.sp)
                        Slider(value = selectedLayer.fontSizeSp, onValueChange = { v -> updateSelected { it.copy(fontSizeSp = v) } }, valueRange = 10f..48f)
                    }

                    if (selectedLayer.type == WidgyLayerType.RING_PROGRESS || selectedLayer.type == WidgyLayerType.BAR_PROGRESS) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("{battery}", "{steps}", "{ram}", "{storage}").forEach { tag ->
                                FilterChip(
                                    selected = selectedLayer.progressDataTag == tag,
                                    onClick = { updateSelected { it.copy(progressDataTag = tag) } },
                                    label = { Text(tag, fontSize = 10.sp) }
                                )
                            }
                        }
                    }

                    Text("Position X: ${(selectedLayer.xFraction * 100).toInt()}%  |  Y: ${(selectedLayer.yFraction * 100).toInt()}%", color = tokens.textSecondary, fontSize = 11.sp)
                    Slider(value = selectedLayer.xFraction, onValueChange = { v -> updateSelected { it.copy(xFraction = v) } }, valueRange = 0.08f..0.92f)
                    Slider(value = selectedLayer.yFraction, onValueChange = { v -> updateSelected { it.copy(yFraction = v) } }, valueRange = 0.1f..0.9f)

                    Text("Accent Color", color = tokens.textSecondary, fontSize = 11.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(0xFFFFFFFFL, 0xFF22D3EEL, 0xFF4ADE80L, 0xFF6366F1L, 0xFFFB7185L, 0xFFFACC15L).forEach { hex ->
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(2.dp, if (selectedLayer.accentHex == hex) Color.White else Color.Transparent, CircleShape)
                                    .clickable { updateSelected { it.copy(accentHex = hex, colorHex = hex) } }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showImportDialog) {
        var jsonText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("Import Widgy JSON") },
            text = {
                OutlinedTextField(
                    value = jsonText,
                    onValueChange = { jsonText = it },
                    label = { Text("Paste Widgy JSON") },
                    maxLines = 6
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val parsed = runCatching { jsonCodec.decodeFromString<WidgyWidgetConfig>(jsonText) }.getOrNull()
                    if (parsed != null) {
                        draft = parsed.copy(id = "widgy_${UUID.randomUUID().toString().take(6)}")
                        selectedLayerId = draft.layers.firstOrNull()?.id
                        onShowToast("Imported Widgy!")
                    } else {
                        onShowToast("Invalid Widgy JSON")
                    }
                    showImportDialog = false
                }) { Text("Import") }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ThemePacksAndIconsTab(
    settings: LauncherSettings,
    iconPacks: List<IconPackInfo>,
    onApplyThemePack: (ThemePack) -> Unit,
    onSelectIconPack: (String?) -> Unit,
    onChangeIconShape: (IconShape) -> Unit,
    onChangeThemeStyle: (ThemeStyle) -> Unit,
    onChangeBlurIntensity: (Float) -> Unit
) {
    val tokens = LocalOmniTokens.current
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("One-Tap Complete Theme Packs", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
        items(BuiltInThemePacks.packs) { pack ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .omniGlassCard(20.dp, 0.7f)
                    .clickable { onApplyThemePack(pack) }
                    .padding(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Brush.linearGradient(pack.wallpaperColors.map { Color(it) }))
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(pack.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(pack.subtitle, color = tokens.textSecondary, fontSize = 11.sp)
                }
                if (settings.selectedWallpaperPresetId == pack.id) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = Color(0xFF4ADE80))
                }
            }
        }

        item {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .omniGlassCard(20.dp, 0.7f)
                    .padding(14.dp)
            ) {
                Text("Theme Style & Frosted Blur", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    ThemeStyle.entries.forEach { st ->
                        FilterChip(
                            selected = settings.themeStyle == st,
                            onClick = { onChangeThemeStyle(st) },
                            label = { Text(st.title, fontSize = 11.sp) }
                        )
                    }
                }
                Text("Glass Blur Intensity: ${settings.blurIntensity.toInt()}", color = tokens.textSecondary, fontSize = 12.sp)
                Slider(value = settings.blurIntensity, onValueChange = onChangeBlurIntensity, valueRange = 0f..40f)
            }
        }

        item {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .omniGlassCard(20.dp, 0.7f)
                    .padding(14.dp)
            ) {
                Text("Icon Shape", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    IconShape.entries.forEach { sh ->
                        FilterChip(
                            selected = settings.iconShape == sh,
                            onClick = { onChangeIconShape(sh) },
                            label = { Text(sh.title, fontSize = 11.sp) }
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text("Installed 3rd-Party Icon Packs (${iconPacks.size} found)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                FilterChip(
                    selected = settings.selectedIconPackPackage == null,
                    onClick = { onSelectIconPack(null) },
                    label = { Text("System Default Icons") }
                )
                iconPacks.forEach { pack ->
                    FilterChip(
                        selected = settings.selectedIconPackPackage == pack.packageName,
                        onClick = { onSelectIconPack(pack.packageName) },
                        label = { Text(pack.label) }
                    )
                }
            }
        }
    }
}
