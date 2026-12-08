package com.omnihome.launcher.ui.studio

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Redo
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.omnihome.launcher.ui.components.ClickRow
import com.omnihome.launcher.ui.components.FullSheet
import com.omnihome.launcher.ui.components.PillTabs
import com.omnihome.launcher.ui.components.SectionCard
import com.omnihome.launcher.ui.widgets.WidgyWidgetCanvas

/**
 * Widget studio: the list of designs, the widgets placed on home, the starter gallery,
 * and the layer-by-layer editor.
 */
@Composable
fun WidgetStudioScreen(vm: MainViewModel, settings: LauncherSettings) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var editing by remember { mutableStateOf<WidgyWidgetConfig?>(null) }
    var importing by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<WidgyWidgetConfig?>(null) }
    var swapping by remember { mutableStateOf<WidgetInstance?>(null) }
    val current = editing
    // Back in the editor returns to the list of designs, not all the way home
    BackHandler(enabled = current != null) { editing = null }

    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val parsed = readDesignFile(context, uri)
            if (parsed == null) vm.showToast("That file is not a widget design") else editing = parsed
        }
    }

    if (current == null) {
        val designs = settings.customWidgyConfigs
        val placed = settings.widgets.filter { it.widgyId != null }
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
                        ClickRow("New blank widget", "Start with a clock and a date") { editing = blankWidgy(designs.size + 1) }
                        ClickRow("Paste a shared design", "Use a share code someone sent you") { importing = true }
                        ClickRow("Open a design file", "A design saved from this studio") {
                            runCatching { openFile.launch(arrayOf("text/*", "application/json", "application/octet-stream")) }
                        }
                        ClickRow("Ready-made widgets", "Clocks, weather, calendar, photos and more") {
                            vm.setStudioOpen(false)
                            vm.openWidgetPicker(false)
                        }
                    }
                }
                if (placed.isNotEmpty()) {
                    item(key = "placed") {
                        SectionCard("On your home screen") {
                            placed.forEach { widget ->
                                val name = designs.firstOrNull { it.id == widget.widgyId }?.name ?: "Deleted design"
                                Text(name, color = Color.White, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp))
                                StudioPillRow {
                                    StudioPill("Show another design") { swapping = widget }
                                    StudioPill("Edit design", enabled = designs.any { it.id == widget.widgyId }) {
                                        editing = designs.firstOrNull { it.id == widget.widgyId }
                                    }
                                    StudioPill("Remove from home") { vm.removeWidget(widget.id) }
                                }
                            }
                            StudioHint("Saving a design updates every place it is used.")
                        }
                    }
                }
                if (designs.isNotEmpty()) {
                    item(key = "mine_title") { StudioHeading("Your designs") }
                    items(designs, key = { "mine_" + it.id }) { config ->
                        val uses = placed.count { it.widgyId == config.id }
                        DesignCard(config, vm, if (uses == 0) "Not on home" else "On home: $uses") { editing = config }
                        StudioPillRow {
                            StudioPill("Edit", filled = true) { editing = config }
                            StudioPill("Add to home") {
                                vm.addWidget(WidgetInstance(id = LayoutSeeder.newId("w"), widgyId = config.id), config.spanCols, config.spanRows)
                                vm.setStudioOpen(false)
                            }
                            StudioPill("Duplicate") { vm.saveWidgy(config.asNewDesign((config.name + " copy").take(40)), false) }
                            StudioPill("Copy code") {
                                clipboard.setText(AnnotatedString(encodeDesignCode(config)))
                                vm.showToast("Share code copied. Paste it in any chat.")
                            }
                            StudioPill("Share") { shareDesignText(context, config) }
                            StudioPill("Delete") { deleting = config }
                        }
                    }
                }
                item(key = "starter_title") { StudioHeading("Start from a design") }
                items(starterDesigns(), key = { it.id }) { config ->
                    DesignCard(config, vm, "Tap to make it yours") { editing = config.asNewDesign() }
                }
            }
        }
    } else {
        WidgyEditor(initial = current, vm = vm, settings = settings, onBack = { editing = null })
    }

    if (importing) {
        ImportDialog(
            clipboardText = { clipboard.getText()?.text.orEmpty() },
            onDismiss = { importing = false },
            onImport = { raw ->
                val parsed = decodeDesignCode(raw)
                if (parsed == null) vm.showToast("That is not a widget design") else editing = parsed
                importing = false
            }
        )
    }

    val doomed = deleting
    if (doomed != null) {
        val uses = settings.widgets.count { it.widgyId == doomed.id }
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete ${doomed.name}?") },
            text = {
                Text(if (uses == 0) "The design is removed for good." else "The design is removed for good, and so is its widget on home ($uses).")
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteWidgy(doomed.id)
                    deleting = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } }
        )
    }

    val slot = swapping
    if (slot != null) {
        AlertDialog(
            onDismissRequest = { swapping = null },
            title = { Text("Show which design here?", fontSize = 18.sp) },
            text = {
                Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                    settings.customWidgyConfigs.forEach { config ->
                        Text(
                            (if (config.id == slot.widgyId) "✓  " else "") + config.name,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    vm.updateWidget(slot.copy(widgyId = config.id))
                                    swapping = null
                                }
                                .padding(horizontal = 8.dp, vertical = 12.dp)
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { swapping = null }) { Text("Cancel") } }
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
                .padding(12.dp),
            contentAlignment = androidx.compose.ui.Alignment.Center
        ) {
            WidgyWidgetCanvas(
                config = config,
                telemetry = telemetry,
                media = media,
                onTapAction = { _, _ -> },
                modifier = Modifier
                    .fillMaxWidth((config.spanCols / 4f).coerceIn(0.45f, 1f))
                    .height((config.spanRows.coerceIn(1, 4) * 78).dp),
                interactive = false
            )
            Box(
                Modifier
                    .matchParentSize()
                    .clickable(onClick = onClick)
            )
        }
        Row(Modifier.padding(start = 6.dp, top = 6.dp, end = 6.dp)) {
            Text(config.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                if (config.darkVariant != null) "$hint  •  light + dark" else hint,
                color = Color(0xFF94A3B8), fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun ImportDialog(clipboardText: () -> String, onDismiss: () -> Unit, onImport: (String) -> Unit) {
    var raw by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Paste design") },
        text = {
            Column {
                OutlinedTextField(
                    value = raw, onValueChange = { raw = it },
                    label = { Text("Share code") }, maxLines = 6, modifier = Modifier.fillMaxWidth()
                )
                TextButton(onClick = { raw = clipboardText() }) { Text("Paste from clipboard") }
            }
        },
        confirmButton = { TextButton(onClick = { onImport(raw) }, enabled = raw.isNotBlank()) { Text("Import") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun WidgyEditor(initial: WidgyWidgetConfig, vm: MainViewModel, settings: LauncherSettings, onBack: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val telemetry by vm.telemetry.collectAsState()
    val media by vm.mediaState.collectAsState()
    val apps by vm.apps.collectAsState()
    val wallpaper by vm.wallpaperColors.collectAsState()

    val state = remember(initial.id) { WidgyEditorState(initial) }
    var tab by remember { mutableIntStateOf(0) }
    var pickAppFor by remember { mutableStateOf<String?>(null) } // "widget" or a layer id
    var photoFor by remember { mutableStateOf<String?>(null) } // "background" or a layer id
    var pickingIcon by remember { mutableStateOf(false) }
    var sharing by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val draft = state.draft
    val selected = state.selected
    val alreadySaved = settings.customWidgyConfigs.any { it.id == draft.id }
    val maxCols = if (settings.homeMode == HomeMode.IOS) settings.ios.columns else settings.nova.columns

    fun leave() {
        when {
            state.multiMode -> {
                state.multiMode = false
                state.multi = emptySet()
            }
            state.dirty -> confirmLeave = true
            else -> onBack()
        }
    }
    // Back goes one step at a time: out of "select several", then ask about unsaved work, then the list
    BackHandler(enabled = true) { leave() }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val target = photoFor
        if (uri != null && target != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            if (target == "background") {
                state.editLook { it.copy(bgPhotoUri = uri.toString(), backgroundStyle = WidgyBackgroundStyle.PHOTO) }
            } else {
                state.editLayer(target) { it.copy(photoUri = uri.toString(), photoSource = WidgyPhotoSource.FILE) }
            }
        }
        photoFor = null
    }
    val saveFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) {
            vm.showToast(if (writeDesignFile(context, uri, state.draft)) "Design saved to the file" else "Could not write the file")
        }
    }

    FullSheet(
        title = draft.name.ifBlank { "Widget" },
        subtitle = if (state.editDark) "Editing the dark look" else "Tap a layer, drag to move, use the handles",
        onClose = { leave() },
        actions = {
            StudioIconButton(Icons.Rounded.Undo, "Undo", enabled = state.undoStack.isNotEmpty()) { state.undo() }
            StudioIconButton(Icons.Rounded.Redo, "Redo", enabled = state.redoStack.isNotEmpty()) { state.redo() }
        }
    ) {
        StudioCanvas(
            state = state,
            telemetry = telemetry,
            media = media,
            widthFraction = (draft.spanCols.toFloat() / maxCols).coerceIn(0.4f, 1f),
            height = (draft.spanRows.coerceIn(1, 4) * 70).dp.coerceAtMost(190.dp),
            onLayerTapped = { tab = 1 }
        )

        StudioPillRow {
            StudioPill("Save & add to home", filled = true) {
                vm.saveWidgy(state.draft, true)
                state.markSaved()
                vm.setStudioOpen(false)
            }
            StudioPill("Save") {
                vm.saveWidgy(state.draft, false)
                state.markSaved()
                onBack()
            }
            StudioPill("Share") { sharing = true }
            if (draft.darkVariant != null) {
                StudioPill(if (state.editDark) "Dark look" else "Light look") {
                    state.editDark = !state.editDark
                    state.selectedId = null
                    state.multi = emptySet()
                }
            }
            StudioPill(if (state.snap) "Snap on" else "Snap off") { state.snap = !state.snap }
            if (alreadySaved) StudioPill("Delete") { confirmDelete = true }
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
                0 -> LayersTab(state) { tab = 1 }
                1 -> if (selected == null) {
                    Text(
                        "Tap a layer on the preview, or pick one in Layers.",
                        color = Color(0xFF94A3B8), fontSize = 14.sp, modifier = Modifier.padding(8.dp)
                    )
                } else {
                    LayerContentSection(
                        state, selected, telemetry,
                        onPickPhoto = {
                            photoFor = selected.id
                            runCatching { photoPicker.launch(arrayOf("image/*")) }
                        },
                        onPickIcon = { pickingIcon = true }
                    )
                    LayerLookSection(state, selected, wallpaper)
                    LayerPositionSection(state, selected)
                    LayerRulesSection(state, selected)
                    LayerTapSection(
                        state, selected,
                        appName = apps.firstOrNull { it.packageName == selected.tapPackage }?.displayName,
                        onPickApp = { pickAppFor = selected.id }
                    )
                }
                else -> WidgetTab(
                    state = state,
                    maxCols = maxCols,
                    wallpaper = wallpaper,
                    appName = apps.firstOrNull { it.packageName == draft.tapPackage }?.displayName,
                    onPickBackgroundPhoto = {
                        photoFor = "background"
                        runCatching { photoPicker.launch(arrayOf("image/*")) }
                    },
                    onPickApp = { pickAppFor = "widget" }
                )
            }
            Spacer(Modifier.height(30.dp))
        }
    }

    val appTarget = pickAppFor
    if (appTarget != null) {
        AppPickerDialog(
            title = "Open which app?",
            apps = apps.filterNot { it.isHidden },
            vm = vm,
            onDismiss = { pickAppFor = null },
            onPick = { app ->
                if (appTarget == "widget") state.commit(state.draft.copy(tapPackage = app.packageName))
                else state.editLayer(appTarget) { it.copy(tapPackage = app.packageName) }
                pickAppFor = null
            }
        )
    }

    if (pickingIcon && selected != null) {
        IconPickerDialog(
            current = selected.iconName,
            telemetry = telemetry,
            media = media,
            onDismiss = { pickingIcon = false },
            onPick = { name ->
                state.editLayer(selected.id) { it.copy(iconName = name) }
                pickingIcon = false
            }
        )
    }

    if (sharing) {
        AlertDialog(
            onDismissRequest = { sharing = false },
            title = { Text("Share this design", fontSize = 18.sp) },
            text = {
                Column {
                    Text("A design travels as one line of text. Photos stay on this phone and are not sent.", fontSize = 13.sp, lineHeight = 18.sp)
                    TextButton(onClick = {
                        clipboard.setText(AnnotatedString(encodeDesignCode(state.draft)))
                        vm.showToast("Share code copied. Paste it in any chat.")
                        sharing = false
                    }) { Text("Copy the share code") }
                    TextButton(onClick = {
                        shareDesignText(context, state.draft)
                        sharing = false
                    }) { Text("Send with an app") }
                    TextButton(onClick = {
                        val fileName = state.draft.name.filter { it.isLetterOrDigit() || it == ' ' || it == '-' }.trim().ifBlank { "widget" }
                        runCatching { saveFile.launch("$fileName.txt") }
                        sharing = false
                    }) { Text("Save as a file") }
                }
            },
            confirmButton = { TextButton(onClick = { sharing = false }) { Text("Close") } }
        )
    }

    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text("Leave without saving?") },
            text = { Text("Your changes to this design are not saved yet.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.saveWidgy(state.draft, false)
                    state.markSaved()
                    confirmLeave = false
                    onBack()
                }) { Text("Save") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { confirmLeave = false }) { Text("Keep editing") }
                    TextButton(onClick = {
                        confirmLeave = false
                        onBack()
                    }) { Text("Discard") }
                }
            }
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this design?") },
            text = { Text("It is also removed from the home screen wherever it is used.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    vm.deleteWidgy(state.draft.id)
                    onBack()
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
        )
    }
}
