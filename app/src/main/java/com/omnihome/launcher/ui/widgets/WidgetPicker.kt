package com.omnihome.launcher.ui.widgets

import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.*
import com.omnihome.launcher.ui.components.ChoiceRow
import com.omnihome.launcher.ui.components.ClickRow
import com.omnihome.launcher.ui.components.FullSheet
import com.omnihome.launcher.ui.components.PillTabs
import com.omnihome.launcher.ui.components.SectionCard
import com.omnihome.launcher.ui.components.SliderRow
import com.omnihome.launcher.ui.components.SwitchRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Ready-made looks by name, kept for code that wants the simple list. */
val widgetStylePresets: List<Pair<String, WidgetStyle>> get() = widgetStyleGallery.map { it.name to it.style }

@Composable
private fun SizeButton(label: String, onClick: () -> Unit) {
    Text(
        label,
        color = Color.White,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .clip(CircleShape)
            .background(Color(0x29FFFFFF))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}

/** Swallows touches so a preview does not react to them. */
@Composable
private fun BoxScope.TouchShield() {
    Box(
        Modifier
            .matchParentSize()
            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false).consume() } }
    )
}

/** The list you add widgets from: built-in ones, your own designs, and widgets of other apps. */
@Composable
fun WidgetPickerOverlay(vm: MainViewModel, settings: LauncherSettings) {
    val target by vm.widgetPickerTarget.collectAsState()
    val where = target ?: return
    val toToday = where == "today"
    val mode = settings.homeMode
    val gridMode = (mode == HomeMode.GRID || mode == HomeMode.IOS) && !toToday
    val columns = if (mode == HomeMode.IOS) settings.ios.columns else settings.nova.columns
    var tab by remember { mutableIntStateOf(0) }
    var style by remember { mutableStateOf(WidgetStyle()) }
    var category by remember { mutableStateOf("All") }
    var editAfter by remember { mutableStateOf(false) }
    var importingWidget by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val variants = remember { mutableStateMapOf<ReadyWidgetKind, Int>() }
    val categories = remember { listOf("All") + ReadyWidgetKind.entries.map { it.category }.distinct() }
    val close = { vm.closeWidgetPicker() }

    fun add(kind: ReadyWidgetKind, spanX: Int, spanY: Int) {
        val widget = WidgetInstance(
            id = LayoutSeeder.newId("w"),
            readyKind = kind,
            style = style,
            variant = variants[kind] ?: 0
        )
        vm.addWidget(widget, spanX, spanY, toToday)
        vm.closeWidgetPicker()
        if (editAfter) vm.setEditingWidget(widget.id)
    }

    fun addImported(widget: WidgetInstance, spanX: Int, spanY: Int) {
        vm.addWidget(widget, spanX, spanY, toToday)
        importingWidget = false
        vm.closeWidgetPicker()
        if (editAfter) vm.setEditingWidget(widget.id)
    }

    FullSheet(
        title = "Widgets",
        subtitle = when {
            toToday -> "Adds to Today view"
            mode == HomeMode.SMART -> "Adds to the widget page"
            mode == HomeMode.WAVE -> "Adds above your favourites"
            else -> "Adds to the page you are on"
        },
        onClose = close
    ) {
        PillTabs(listOf("Built-in", "My designs", "From apps"), tab) { tab = it }
        when (tab) {
            0 -> {
                val kinds = remember(category) {
                    ReadyWidgetKind.entries.filter { category == "All" || it.category == category }
                }
                LazyColumn(
                    contentPadding = PaddingValues(top = 6.dp, bottom = 40.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item(key = "__looks") {
                        Column {
                            StyleGallery(style, settings.savedWidgetStyles) { style = it }
                            ChoiceRow("Kind of widget", categories, category, { it }) { category = it }
                            SwitchRow(
                                "Open the editor after adding", editAfter,
                                "Change colours, font, photo, timed designs and the tap action right away"
                            ) { editAfter = it }
                            Box(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                                SectionCard {
                                    ClickRow("Paste a shared widget", "Import a built-in widget from an OMNIB1: share code") {
                                        importingWidget = true
                                    }
                                }
                            }
                        }
                    }
                    items(kinds, key = { it.name }) { kind ->
                        val names = remember(kind) { kind.variantNames() }
                        val variant = (variants[kind] ?: 0).coerceIn(0, names.lastIndex)
                        Column(Modifier.padding(horizontal = 16.dp)) {
                            Text(kind.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Text(kind.category, color = Color(0xFF94A3B8), fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
                            val preview = remember(kind, style, variant) {
                                WidgetInstance(id = "preview_${kind.name}", readyKind = kind, style = style, variant = variant)
                            }
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(preview.listHeight(emptyList()))
                            ) {
                                WidgetView(preview, vm, Modifier.fillMaxSize())
                                TouchShield()
                            }
                            if (names.size > 1) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .padding(top = 10.dp)
                                        .horizontalScroll(rememberScrollState())
                                ) {
                                    names.forEachIndexed { i, name ->
                                        Text(
                                            name,
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(if (i == variant) Color(0xFF0A84FF) else Color(0x1FFFFFFF))
                                                .clickable { variants[kind] = i }
                                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 10.dp)) {
                                if (!gridMode) {
                                    SizeButton("Add") { add(kind, columns, 2) }
                                } else if (kind == ReadyWidgetKind.SEARCH_BAR) {
                                    SizeButton("Add") { add(kind, columns, 1) }
                                } else {
                                    SizeButton("Small  2×2") { add(kind, 2, 2) }
                                    SizeButton("Medium  $columns×2") { add(kind, columns, 2) }
                                    SizeButton("Large  $columns×4") { add(kind, columns, 4) }
                                }
                            }
                        }
                    }
                }
            }

            1 -> LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item(key = "new") {
                    SectionCard {
                        ClickRow("Design a new widget", "Place text, rings, bars, clocks and photos layer by layer") {
                            close()
                            vm.setStudioOpen(true)
                        }
                    }
                }
                items(settings.customWidgyConfigs, key = { it.id }) { config ->
                    WidgyPreviewCard(config, vm) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 10.dp)) {
                            SizeButton("Add") {
                                vm.addWidget(
                                    WidgetInstance(id = LayoutSeeder.newId("w"), widgyId = config.id),
                                    config.spanCols, config.spanRows, toToday
                                )
                                close()
                            }
                            SizeButton("Delete") { vm.deleteWidgy(config.id) }
                        }
                    }
                }
            }

            else -> ExternalWidgetList(vm) { info ->
                close()
                vm.requestExternalWidget(info)
            }
        }
    }

    if (importingWidget) {
        ImportWidgetDialog(
            gridMode = gridMode,
            columns = columns,
            clipboardText = { clipboard.getText()?.text.orEmpty() },
            onDismiss = { importingWidget = false },
            onAdd = { parsed, sx, sy -> addImported(parsed, sx, sy) }
        )
    }
}

@Composable
private fun ImportWidgetDialog(
    gridMode: Boolean,
    columns: Int,
    clipboardText: () -> String,
    onDismiss: () -> Unit,
    onAdd: (WidgetInstance, Int, Int) -> Unit
) {
    var raw by remember { mutableStateOf("") }
    var spanChoice by remember { mutableIntStateOf(1) } // 0 = Small, 1 = Medium, 2 = Large
    val parsed = remember(raw) { decodeWidgetCode(raw) }
    val (sx, sy) = when {
        !gridMode -> columns to 2
        parsed?.readyKind == ReadyWidgetKind.SEARCH_BAR -> columns to 1
        spanChoice == 0 -> 2 to 2
        spanChoice == 2 -> columns to 4
        else -> columns to 2
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Import shared widget") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = raw,
                    onValueChange = { raw = it },
                    label = { Text("Paste OMNIB1: share code") },
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(onClick = { raw = clipboardText() }) { Text("Paste from clipboard") }
                if (parsed != null) {
                    Text(
                        "Ready to add: ${parsed.readyKind?.title ?: "Widget"}",
                        color = Color(0xFF34D399),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    if (gridMode && parsed.readyKind != ReadyWidgetKind.SEARCH_BAR) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("2×2", "${columns}×2", "${columns}×4").forEachIndexed { idx, label ->
                                Text(
                                    label,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (spanChoice == idx) Color(0xFF0A84FF) else Color(0x29FFFFFF))
                                        .clickable { spanChoice = idx }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                } else if (raw.isNotBlank()) {
                    Text("Not a valid OMNIB1: widget share code.", color = Color(0xFFF87171), fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { parsed?.let { onAdd(it, sx, sy) } }, enabled = parsed != null) { Text("Import") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun WidgyPreviewCard(config: WidgyWidgetConfig, vm: MainViewModel, footer: @Composable () -> Unit) {
    val telemetry by vm.telemetry.collectAsState()
    val media by vm.mediaState.collectAsState()
    Column {
        Text(config.name, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 8.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF1E1B4B), Color(0xFF0C3642))))
                .padding(12.dp)
        ) {
            WidgyWidgetCanvas(
                config = config,
                telemetry = telemetry,
                media = media,
                onTapAction = { _, _ -> },
                modifier = Modifier
                    .fillMaxWidth()
                    .height((config.spanRows * 78).dp)
            )
        }
        footer()
    }
}

private class ProviderRow(val info: AppWidgetProviderInfo, val label: String, val appLabel: String, val size: String)

@Composable
private fun ExternalWidgetList(vm: MainViewModel, onPick: (AppWidgetProviderInfo) -> Unit) {
    val context = LocalContext.current
    val rows by produceState<List<ProviderRow>?>(initialValue = null) {
        value = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            runCatching {
                vm.appWidgetManager.installedProviders.map { info ->
                    val appLabel = runCatching {
                        pm.getApplicationLabel(pm.getApplicationInfo(info.provider.packageName, 0)).toString()
                    }.getOrDefault(info.provider.packageName)
                    val density = context.resources.displayMetrics.density
                    val w = ((info.minWidth / density + 30) / 70).toInt().coerceIn(1, 5)
                    val h = ((info.minHeight / density + 30) / 70).toInt().coerceIn(1, 5)
                    ProviderRow(info, runCatching { info.loadLabel(pm) }.getOrDefault("Widget"), appLabel, "$w × $h")
                }.distinctBy { it.info.provider }.sortedWith(compareBy({ it.appLabel.lowercase() }, { it.label.lowercase() }))
            }.getOrDefault(emptyList())
        }
    }
    val list = rows
    if (list == null) {
        Text("Looking for widgets…", color = Color(0xFF94A3B8), fontSize = 14.sp, modifier = Modifier.padding(24.dp))
        return
    }
    if (list.isEmpty()) {
        Text("No app on this phone offers widgets.", color = Color(0xFF94A3B8), fontSize = 14.sp, modifier = Modifier.padding(24.dp))
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(list, key = { it.info.provider.flattenToString() }) { row ->
            val preview by produceState<ImageBitmap?>(initialValue = null, row.info.provider) {
                value = withContext(Dispatchers.IO) {
                    runCatching {
                        val dpi = context.resources.displayMetrics.densityDpi
                        val drawable = row.info.loadPreviewImage(context, dpi) ?: row.info.loadIcon(context, dpi)
                        drawable?.toBitmap(
                            width = drawable.intrinsicWidth.coerceIn(48, 600),
                            height = drawable.intrinsicHeight.coerceIn(48, 600)
                        )?.asImageBitmap()
                    }.getOrNull()
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF151824))
                    .clickable { onPick(row.info) }
                    .padding(12.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(width = 96.dp, height = 64.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x14FFFFFF))
                ) {
                    val bmp = preview
                    if (bmp != null) Image(bmp, null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(4.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(row.label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${row.appLabel}  •  ${row.size}", color = Color(0xFF94A3B8), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

// -------------------------------------------------------------------- editor

/** A row of pills where each pill stands for a text value stored in the widget's options. */
@Composable
private fun OptionChoice(
    title: String,
    widget: WidgetInstance,
    key: String,
    default: String,
    choices: List<Pair<String, String>>,
    onChange: (WidgetInstance) -> Unit
) {
    val current = widget.opt(key, default)
    val selected = choices.firstOrNull { it.first == current } ?: choices.first()
    ChoiceRow(title, choices, selected, { it.second }) { onChange(widget.withOpt(key, it.first)) }
}

/**
 * Change one built-in widget: its design, its own content, its look, the designs it switches to
 * on a schedule and what a tap on it does.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetEditorOverlay(vm: MainViewModel, settings: LauncherSettings) {
    val editingId by vm.editingWidgetId.collectAsState()
    val id = editingId ?: return
    val stored = settings.widgets.firstOrNull { it.id == id }
    if (stored == null) {
        // a widget that was just added needs a moment to reach the saved settings
        LaunchedEffect(id) {
            delay(1500)
            vm.setEditingWidget(null)
        }
        return
    }
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val apps by vm.apps.collectAsState()
    var draft by remember(id) { mutableStateOf(stored) }
    var ruleId by remember(id) { mutableStateOf<String?>(null) }
    var tab by remember(id) { mutableIntStateOf(0) }
    var subPage by remember(id) { mutableStateOf<String?>(null) }
    var shortcutPickApp by remember(id) { mutableStateOf<AppEntry?>(null) }
    /** "countdown" or the id of the to-do whose date is being set. */
    var dateFor by remember(id) { mutableStateOf<String?>(null) }

    val rule = draft.timedRules.firstOrNull { it.id == ruleId }
    val shown = rule?.widget ?: draft
    val kind = shown.readyKind

    val shortcutAppEntry = remember(apps, shown.tapShortcutPkg) {
        shown.tapShortcutPkg?.let { pkg -> apps.firstOrNull { it.packageName == pkg } }
    }
    val resolvedShortcutLabel by produceState<String?>(
        initialValue = null,
        shown.tapShortcutPkg,
        shown.tapShortcutId,
        shortcutAppEntry
    ) {
        val pkg = shown.tapShortcutPkg
        val sid = shown.tapShortcutId
        if (pkg.isNullOrBlank() || sid.isNullOrBlank()) {
            value = null
        } else {
            val entry = shortcutAppEntry
            val match = if (entry != null) vm.loadShortcuts(entry).firstOrNull { it.id == sid }?.label else null
            val appName = entry?.displayName ?: pkg
            value = if (!match.isNullOrBlank()) "$appName • $match" else "$appName • $sid"
        }
    }

    fun wrap(next: WidgetInstance): WidgetInstance {
        val r = rule ?: return next
        return draft.copy(
            timedRules = draft.timedRules.map {
                if (it.id == r.id) it.copy(widget = next.copy(id = draft.id, timedRules = emptyList())) else it
            }
        )
    }

    fun stage(next: WidgetInstance) {
        draft = wrap(next)
    }

    fun commit(next: WidgetInstance) {
        val whole = wrap(next)
        draft = whole
        vm.updateWidget(whole)
    }

    fun keep(uris: List<android.net.Uri>): List<String> = uris.map { uri ->
        runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        uri.toString()
    }

    val backgroundPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            commit(shown.copy(style = shown.style.copy(background = WidgetBackground.PHOTO, backgroundPhotoUri = keep(listOf(uri)).first())))
        }
    }
    val photosPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) commit(shown.copy(photoUris = (shown.photoUris + keep(uris)).distinct().takeLast(30)))
    }

    // Back closes the open sub page first, then leaves the timed design, then the editor itself
    BackHandler(enabled = subPage != null || rule != null) {
        when {
            subPage == "shortcut_pick" -> subPage = "shortcut_apps"
            subPage != null -> subPage = null
            else -> ruleId = null
        }
    }

    FullSheet(
        title = when {
            subPage == "apps" || subPage == "shortcut_apps" -> "Choose an app"
            subPage == "shortcut_pick" -> "Choose a shortcut"
            subPage == "cities" -> "Cities"
            rule != null -> "Timed design"
            else -> "Edit widget"
        },
        subtitle = kind?.title,
        onClose = { vm.setEditingWidget(null) }
    ) {
        Box(
            Modifier
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF312E81), Color(0xFF0E7490), Color(0xFF9D174D))))
                .padding(16.dp)
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(shown.listHeight(settings.customWidgyConfigs).coerceAtMost(190.dp))
            ) {
                // the preview always shows the design being edited, whatever the time is
                WidgetView(
                    shown.copy(
                        timedRules = emptyList(),
                        tapAction = GestureAction.NONE,
                        tapUrl = "",
                        tapShortcutPkg = null,
                        tapShortcutId = null
                    ),
                    vm,
                    Modifier.fillMaxSize()
                )
                TouchShield()
            }
        }

        when (subPage) {
            "apps" -> AppChooser(vm) { entry ->
                commit(
                    shown.copy(
                        tapAction = GestureAction.OPEN_APP,
                        tapPackage = entry.packageName,
                        tapUrl = "",
                        tapShortcutPkg = null,
                        tapShortcutId = null
                    )
                )
                subPage = null
            }

            "shortcut_apps" -> AppChooser(vm) { entry ->
                shortcutPickApp = entry
                subPage = "shortcut_pick"
            }

            "shortcut_pick" -> {
                val pickApp = shortcutPickApp
                if (pickApp == null) {
                    subPage = "shortcut_apps"
                } else {
                    ShortcutChooser(
                        app = pickApp,
                        vm = vm,
                        onChooseAnotherApp = { subPage = "shortcut_apps" },
                        onPick = { shortcut ->
                            commit(
                                shown.copy(
                                    tapAction = GestureAction.NONE,
                                    tapPackage = null,
                                    tapUrl = "",
                                    tapShortcutPkg = shortcut.packageName,
                                    tapShortcutId = shortcut.id
                                )
                            )
                            subPage = null
                        }
                    )
                }
            }

            "cities" -> CityChooser(shown.timeZoneIds) { zone ->
                val next = if (zone in shown.timeZoneIds) shown.timeZoneIds - zone else (shown.timeZoneIds + zone).takeLast(8)
                commit(shown.copy(timeZoneIds = next))
            }

            else -> {
                val tabs = if (rule == null) listOf("Design", "Look", "Timed", "Tap") else listOf("Design", "Look", "Tap")
                val current = tabs.getOrElse(tab) { "Design" }
                if (rule != null) {
                    Text(
                        "‹  Back to the main design",
                        color = Color(0xFF7DD3FC),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .clip(CircleShape)
                            .clickable {
                                ruleId = null
                                tab = 2
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
                PillTabs(tabs, tabs.indexOf(current)) { tab = it }
                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    when (current) {
                        "Design" -> {
                            DesignSection(
                                widget = shown,
                                settings = settings,
                                vm = vm,
                                onChange = { commit(it) },
                                onStage = { stage(it) },
                                onSave = { vm.updateWidget(draft) },
                                onPickDate = { dateFor = it },
                                onPickPhotos = { photosPicker.launch(arrayOf("image/*")) },
                                onOpenCities = { subPage = "cities" }
                            )
                            if (rule == null) {
                                SectionCard("Share") {
                                    ClickRow("Copy share code", "Copies an OMNIB1: code to your clipboard") {
                                        clipboard.setText(AnnotatedString(encodeWidgetCode(draft)))
                                        vm.showToast("Share code copied")
                                    }
                                    ClickRow("Share widget code", "Send the OMNIB1: code with another app") {
                                        val send = Intent(Intent.ACTION_SEND)
                                            .setType("text/plain")
                                            .putExtra(Intent.EXTRA_SUBJECT, kind?.title ?: "Widget")
                                            .putExtra(Intent.EXTRA_TEXT, encodeWidgetCode(draft))
                                        runCatching {
                                            context.startActivity(
                                                Intent.createChooser(send, "Share widget").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        "Look" -> WidgetLookSection(
                            style = shown.style,
                            settings = settings,
                            vm = vm,
                            onChange = { commit(shown.copy(style = it)) },
                            onStage = { stage(shown.copy(style = it)) },
                            onSave = { vm.updateWidget(draft) },
                            onPickPhoto = { backgroundPicker.launch(arrayOf("image/*")) }
                        )

                        "Timed" -> TimedWidgetSection(
                            widget = draft,
                            onChange = {
                                draft = it
                                vm.updateWidget(it)
                            },
                            onEditDesign = {
                                ruleId = it
                                tab = 0
                            }
                        )

                        else -> WidgetTapSection(
                            widget = shown,
                            appLabel = shown.tapPackage?.let { pkg ->
                                apps.firstOrNull { it.packageName == pkg }?.displayName ?: pkg
                            },
                            shortcutLabel = resolvedShortcutLabel,
                            onChange = { commit(it) },
                            onChooseApp = { subPage = "apps" },
                            onChooseShortcut = { subPage = "shortcut_apps" }
                        )
                    }
                    Spacer(Modifier.height(30.dp))
                }
            }
        }
    }

    val pickingFor = dateFor
    if (pickingFor != null) {
        val todo = settings.todoItems.firstOrNull { it.id == pickingFor }
        val startDay = when {
            pickingFor == "countdown" && shown.targetEpochDay > 0L -> shown.targetEpochDay
            todo != null && todo.dueEpochDay > 0L -> todo.dueEpochDay
            else -> LocalDate.now().toEpochDay()
        }
        val state = rememberDatePickerState(initialSelectedDateMillis = startDay * 86_400_000L)
        DatePickerDialog(
            onDismissRequest = { dateFor = null },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { millis ->
                        val day = millis / 86_400_000L
                        if (pickingFor == "countdown") {
                            commit(shown.copy(targetEpochDay = day).withOpt("from", LocalDate.now().toEpochDay().toString()))
                        } else {
                            vm.updateSettings { s ->
                                s.copy(todoItems = s.todoItems.map { if (it.id == pickingFor) it.copy(dueEpochDay = day) else it })
                            }
                        }
                    }
                    dateFor = null
                }) { Text("OK") }
            },
            dismissButton = {
                Row {
                    if (pickingFor != "countdown") {
                        TextButton(onClick = {
                            vm.updateSettings { s ->
                                s.copy(todoItems = s.todoItems.map { if (it.id == pickingFor) it.copy(dueEpochDay = 0L) else it })
                            }
                            dateFor = null
                        }) { Text("No date") }
                    }
                    TextButton(onClick = { dateFor = null }) { Text("Cancel") }
                }
            }
        ) { DatePicker(state = state) }
    }
}

/** The "Design" tab: which design of the kind to draw, and the widget's own content and choices. */
@Composable
private fun DesignSection(
    widget: WidgetInstance,
    settings: LauncherSettings,
    vm: MainViewModel,
    onChange: (WidgetInstance) -> Unit,
    onStage: (WidgetInstance) -> Unit,
    onSave: () -> Unit,
    onPickDate: (String) -> Unit,
    onPickPhotos: () -> Unit,
    onOpenCities: () -> Unit
) {
    val kind = widget.readyKind ?: return
    val context = LocalContext.current
    val names = remember(kind) { kind.variantNames() }
    if (names.size > 1) {
        SectionCard("Design") {
            val indexes = names.indices.toList()
            ChoiceRow(null, indexes, widget.variant.coerceIn(0, names.lastIndex), { names[it] }) {
                onChange(widget.copy(variant = it))
            }
        }
    }

    when (kind) {
        ReadyWidgetKind.ANALOG_CLOCK -> SectionCard("Clock") {
            SwitchRow("Second hand", widget.optBool("seconds", true)) { onChange(widget.withOpt("seconds", it)) }
        }

        ReadyWidgetKind.WORLD_CLOCK -> SectionCard("Cities") {
            val zones = widget.timeZoneIds
            if (zones.isEmpty()) {
                Text(
                    "Showing New York, London, Dubai and Tokyo until you choose your own.",
                    color = Color(0xFF94A3B8), fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
            zones.forEach { zone ->
                ClickRow(zoneCityName(zone), value = "Remove") { onChange(widget.copy(timeZoneIds = zones - zone)) }
            }
            ClickRow("Add or remove cities", "Search every time zone. Up to 8.") { onOpenCities() }
        }

        ReadyWidgetKind.MONTH_CALENDAR -> SectionCard("Calendar") {
            SwitchRow("Week starts on Monday", widget.optBool("monday")) { onChange(widget.withOpt("monday", it)) }
            SwitchRow("Dots on days with events", widget.optBool("events"), "Reads your calendar") { on ->
                onChange(widget.withOpt("events", on))
                if (on && !WidgetLiveData.hasCalendarPermission(context)) vm.requestPermission("calendar")
            }
        }

        ReadyWidgetKind.AGENDA -> SectionCard("Agenda") {
            Column(Modifier.padding(12.dp)) {
                OutlinedTextField(
                    value = widget.title, onValueChange = { onChange(widget.copy(title = it)) },
                    label = { Text("Heading (empty shows Agenda)") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                )
            }
            OptionChoice(
                "Look ahead", widget, "days", "7",
                listOf("1" to "Today", "3" to "3 days", "7" to "A week", "14" to "2 weeks", "30" to "A month"), onChange
            )
        }

        ReadyWidgetKind.CALENDAR_COUNTDOWN -> SectionCard("Countdown") {
            Column(Modifier.padding(12.dp)) {
                OutlinedTextField(
                    value = widget.title, onValueChange = { onChange(widget.copy(title = it)) },
                    label = { Text("What are you counting to?") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                )
            }
            ClickRow(
                title = "Date",
                subtitle = "After the day has passed it counts the days since",
                value = if (widget.targetEpochDay > 0L) {
                    LocalDate.ofEpochDay(widget.targetEpochDay).format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()))
                } else "New Year"
            ) { onPickDate("countdown") }
            SwitchRow("Every year", widget.optBool("yearly"), "For birthdays and anniversaries") { onChange(widget.withOpt("yearly", it)) }
        }

        ReadyWidgetKind.WEATHER_HOURLY, ReadyWidgetKind.WEATHER_WEEK, ReadyWidgetKind.WEATHER_DETAILS -> SectionCard("Weather") {
            SwitchRow("Fahrenheit", widget.optBool("fahrenheit")) { onChange(widget.withOpt("fahrenheit", it)) }
            if (kind == ReadyWidgetKind.WEATHER_HOURLY) {
                Column(Modifier.padding(12.dp)) {
                    OutlinedTextField(
                        value = widget.opt("city", ""),
                        onValueChange = { onChange(widget.withOpt("city", it)) },
                        label = { Text("Fixed city (empty = my location)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Text(
                "Tap the widget on the home screen to refresh it.",
                color = Color(0xFF94A3B8), fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }

        ReadyWidgetKind.STEP_RINGS, ReadyWidgetKind.ACTIVITY_RINGS -> SectionCard("Goals") {
            val goal = widget.optInt("goal", 8000)
            SliderRow("Steps a day", "%,d".format(goal), goal.toFloat(), 1000f..30000f, steps = 57, onFinished = onSave) {
                onStage(widget.withOpt("goal", ((it / 500f).toInt() * 500).toString()))
            }
            if (kind == ReadyWidgetKind.ACTIVITY_RINGS) {
                val km = widget.optInt("kmGoal", 5)
                SliderRow("Distance", "$km km", km.toFloat(), 1f..30f, steps = 28, onFinished = onSave) {
                    onStage(widget.withOpt("kmGoal", it.toInt().toString()))
                }
                val kcal = widget.optInt("kcalGoal", 300)
                SliderRow("Energy", "$kcal kcal", kcal.toFloat(), 50f..1500f, steps = 28, onFinished = onSave) {
                    onStage(widget.withOpt("kcalGoal", ((it / 50f).toInt() * 50).toString()))
                }
                Text(
                    "The phone counts steps only. Distance and energy are estimated from your steps.",
                    color = Color(0xFF94A3B8), fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
        }

        ReadyWidgetKind.PHOTO_SLIDESHOW -> SectionCard("Photos") {
            ClickRow("Add photos", "${widget.photoUris.size} chosen. More than one makes a slideshow. Up to 30.") { onPickPhotos() }
            if (widget.photoUris.isNotEmpty()) {
                ClickRow("Remove all photos", titleColor = Color(0xFFFF6B6B)) { onChange(widget.copy(photoUris = emptyList())) }
            }
            if (widget.photoUris.size > 1) {
                OptionChoice(
                    "Next photo every", widget, "interval", "7",
                    listOf("4" to "4 s", "7" to "7 s", "15" to "15 s", "60" to "1 min", "600" to "10 min", "3600" to "1 hour"), onChange
                )
                SwitchRow("Shuffle", widget.optBool("shuffle")) { onChange(widget.withOpt("shuffle", it)) }
            }
            SwitchRow("Show the whole photo", widget.optBool("fit"), "Off fills the widget and crops the edges") {
                onChange(widget.withOpt("fit", it))
            }
            OptionChoice(
                "On top of the photo", widget, "overlay", "caption",
                listOf("caption" to "Caption", "time" to "Time", "date" to "Date", "both" to "Time and date", "none" to "Nothing"), onChange
            )
            if (widget.opt("overlay", "caption") == "caption") {
                Column(Modifier.padding(12.dp)) {
                    OutlinedTextField(
                        value = widget.text, onValueChange = { onChange(widget.copy(text = it)) },
                        label = { Text("Caption (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        ReadyWidgetKind.NOTES_TODO -> {
            SectionCard("List") {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = widget.title, onValueChange = { onChange(widget.copy(title = it)) },
                        label = { Text("Heading (empty shows To-do)") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = widget.opt("listId", ""), onValueChange = { onChange(widget.withOpt("listId", it)) },
                        label = { Text("Separate list tag (empty shows all tasks)") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                }
                SwitchRow("Hide finished tasks", widget.optBool("hideDone")) { onChange(widget.withOpt("hideDone", it)) }
                val activeListId = widget.opt("listId", "").trim()
                if (settings.todoItems.any { it.done && (activeListId.isEmpty() || it.listId == activeListId) }) {
                    ClickRow("Delete finished tasks") {
                        vm.updateSettings { s ->
                            s.copy(todoItems = s.todoItems.filterNot { it.done && (activeListId.isEmpty() || it.listId == activeListId) })
                        }
                    }
                }
            }
            SectionCard("Due dates & reminders") {
                val activeListId = widget.opt("listId", "").trim()
                val open = settings.todoItems.filter { !it.done && (activeListId.isEmpty() || it.listId == activeListId) }
                var quickText by remember { mutableStateOf("") }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    OutlinedTextField(
                        value = quickText, onValueChange = { quickText = it },
                        label = { Text("New task with 1h reminder") }, singleLine = true, modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = {
                        if (quickText.isNotBlank()) {
                            vm.addTodoToList(
                                text = quickText,
                                listId = activeListId,
                                reminderAtMillis = System.currentTimeMillis() + 3_600_000L
                            )
                            quickText = ""
                        }
                    }) { Text("Remind") }
                }
                if (open.isEmpty()) {
                    Text(
                        "No open tasks. Add one with + on the widget.",
                        color = Color(0xFF94A3B8), fontSize = 13.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
                open.forEach { item ->
                    ClickRow(item.text, value = if (item.dueEpochDay > 0L) dueLabel(item.dueEpochDay) else "No date") { onPickDate(item.id) }
                }
            }
        }

        ReadyWidgetKind.NOTE -> SectionCard("Note") {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = widget.title, onValueChange = { onChange(widget.copy(title = it)) },
                    label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = widget.text, onValueChange = { onChange(widget.copy(text = it)) },
                    label = { Text("Text") }, maxLines = 6, modifier = Modifier.fillMaxWidth()
                )
            }
        }

        ReadyWidgetKind.QUOTE -> SectionCard("Words") {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = widget.text, onValueChange = { onChange(widget.copy(text = it)) },
                    label = { Text("Your quotes, one per line (empty shows built-in ones)") }, maxLines = 6, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = widget.title, onValueChange = { onChange(widget.copy(title = it)) },
                    label = { Text("By") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                )
            }
            OptionChoice("New quote every", widget, "every", "day", listOf("day" to "Day", "hour" to "Hour"), onChange)
        }

        ReadyWidgetKind.CUSTOM_TEXT -> SectionCard("Text") {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = widget.title, onValueChange = { onChange(widget.copy(title = it)) },
                    label = { Text("Small heading (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = widget.text, onValueChange = { onChange(widget.copy(text = it)) },
                    label = { Text("Your text") }, maxLines = 6, modifier = Modifier.fillMaxWidth()
                )
            }
            OptionChoice("Line up", widget, "align", "center", listOf("left" to "Left", "center" to "Centre", "right" to "Right"), onChange)
            val size = widget.optInt("size", 20)
            SliderRow("Letter size", "$size", size.toFloat(), 10f..60f, onFinished = onSave) {
                onStage(widget.withOpt("size", it.toInt().toString()))
            }
        }

        ReadyWidgetKind.BLANK -> Text(
            "This widget is empty on purpose. Use it to keep a free space between icons and other widgets.",
            color = Color(0xFF94A3B8), fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(horizontal = 8.dp)
        )

        else -> Unit
    }

    SectionCard("Widget type") {
        ChoiceRow(null, ReadyWidgetKind.entries, kind, { it.title }) {
            if (it != kind) onChange(widget.copy(readyKind = it, variant = 0))
        }
    }
}
