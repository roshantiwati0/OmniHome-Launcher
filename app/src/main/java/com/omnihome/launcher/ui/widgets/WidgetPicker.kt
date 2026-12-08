package com.omnihome.launcher.ui.widgets

import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.platform.LocalContext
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
import com.omnihome.launcher.ui.components.SwatchRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Ready-made looks, in the spirit of colour widget packs. */
val widgetStylePresets: List<Pair<String, WidgetStyle>> = listOf(
    "Glass" to WidgetStyle(),
    "Midnight" to WidgetStyle(background = WidgetBackground.SOLID, colorA = 0xFF0B0B0F, accentColor = 0xFF0A84FF),
    "Paper" to WidgetStyle(background = WidgetBackground.SOLID, colorA = 0xFFF5F5F0, textColor = 0xFF111111, accentColor = 0xFFFF3B30),
    "Sunset" to WidgetStyle(background = WidgetBackground.GRADIENT, colorA = 0xFFFF5E62, colorB = 0xFFFF9966, accentColor = 0xFFFFF3B0),
    "Ocean" to WidgetStyle(background = WidgetBackground.GRADIENT, colorA = 0xFF2563EB, colorB = 0xFF38BDF8, accentColor = 0xFFBAE6FD),
    "Forest" to WidgetStyle(background = WidgetBackground.GRADIENT, colorA = 0xFF134E4A, colorB = 0xFF22C55E, accentColor = 0xFFBBF7D0),
    "Candy" to WidgetStyle(background = WidgetBackground.GRADIENT, colorA = 0xFFEC4899, colorB = 0xFF8B5CF6, accentColor = 0xFFFDE68A),
    "Mono" to WidgetStyle(background = WidgetBackground.SOLID, colorA = 0xFF1C1C1E, accentColor = 0xFFFFD60A, font = WidgetFont.MONO),
    "Serif" to WidgetStyle(background = WidgetBackground.SOLID, colorA = 0xFF2B2118, textColor = 0xFFF5E6D3, accentColor = 0xFFE0A458, font = WidgetFont.SERIF),
    "Clear" to WidgetStyle(background = WidgetBackground.CLEAR)
)

@Composable
private fun PresetStrip(selected: WidgetStyle, onPick: (WidgetStyle) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        widgetStylePresets.forEach { (name, style) ->
            val active = selected.copy(opacity = 1f) == style
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { onPick(style) }) {
                val swatch = when (style.background) {
                    WidgetBackground.GRADIENT -> Brush.linearGradient(listOf(Color(style.colorA), Color(style.colorB)))
                    WidgetBackground.SOLID -> Brush.linearGradient(listOf(Color(style.colorA), Color(style.colorA)))
                    else -> Brush.linearGradient(listOf(Color(0x40FFFFFF), Color(0x1AFFFFFF)))
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(swatch)
                        .border(if (active) 2.5.dp else 1.dp, if (active) Color(0xFF0A84FF) else Color(0x40FFFFFF), RoundedCornerShape(14.dp))
                ) {
                    Text("Aa", color = Color(style.textColor), fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFamily = widgetFontFamily(style.font))
                }
                Text(name, color = Color(0xFFCBD5E1), fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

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
    val close = { vm.closeWidgetPicker() }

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
                PresetStrip(style) { style = it }
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 40.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(ReadyWidgetKind.entries, key = { it.name }) { kind ->
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text(kind.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                    Text(kind.category, color = Color(0xFF94A3B8), fontSize = 12.sp)
                                }
                            }
                            val preview = remember(kind, style) { WidgetInstance(id = "preview_${kind.name}", readyKind = kind, style = style) }
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(preview.listHeight(emptyList()))
                            ) {
                                WidgetView(preview, vm, Modifier.fillMaxSize())
                                // previews must not react to touches
                                Box(
                                    Modifier
                                        .matchParentSize()
                                        .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false).consume() } }
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 10.dp)) {
                                if (!gridMode) {
                                    SizeButton("Add") {
                                        vm.addReadyWidget(kind, columns, 2, style, toToday)
                                        close()
                                    }
                                } else if (kind == ReadyWidgetKind.SEARCH_BAR) {
                                    SizeButton("Add") {
                                        vm.addReadyWidget(kind, columns, 1, style)
                                        close()
                                    }
                                } else {
                                    SizeButton("Small  2×2") {
                                        vm.addReadyWidget(kind, 2, 2, style)
                                        close()
                                    }
                                    SizeButton("Medium  $columns×2") {
                                        vm.addReadyWidget(kind, columns, 2, style)
                                        close()
                                    }
                                    SizeButton("Large  $columns×4") {
                                        vm.addReadyWidget(kind, columns, 4, style)
                                        close()
                                    }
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

private val worldZones = listOf(
    "Asia/Kolkata", "Asia/Dubai", "Asia/Singapore", "Asia/Tokyo", "Asia/Hong_Kong", "Australia/Sydney",
    "Europe/London", "Europe/Paris", "Europe/Berlin", "Europe/Moscow", "Africa/Johannesburg",
    "America/New_York", "America/Chicago", "America/Los_Angeles", "America/Toronto", "America/Sao_Paulo"
)

/** Change how one built-in widget looks: colours, font, background, and its own content. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetEditorOverlay(vm: MainViewModel, settings: LauncherSettings) {
    val editingId by vm.editingWidgetId.collectAsState()
    val id = editingId ?: return
    val stored = settings.widgets.firstOrNull { it.id == id }
    if (stored == null) {
        LaunchedEffect(id) { vm.setEditingWidget(null) }
        return
    }
    val context = LocalContext.current
    var draft by remember(id) { mutableStateOf(stored) }
    var pickingDate by remember { mutableStateOf(false) }
    val kind = draft.readyKind

    fun commit(next: WidgetInstance) {
        draft = next
        vm.updateWidget(next)
    }

    fun keep(uris: List<android.net.Uri>): List<String> = uris.map { uri ->
        runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        uri.toString()
    }

    val backgroundPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            commit(draft.copy(style = draft.style.copy(background = WidgetBackground.PHOTO, backgroundPhotoUri = keep(listOf(uri)).first())))
        }
    }
    val photosPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) commit(draft.copy(photoUris = keep(uris).take(12)))
    }

    FullSheet(title = "Edit widget", subtitle = kind?.title, onClose = { vm.setEditingWidget(null) }) {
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
                    .height(draft.listHeight(settings.customWidgyConfigs).coerceAtMost(210.dp))
            ) {
                WidgetView(draft, vm, Modifier.fillMaxSize())
                Box(
                    Modifier
                        .matchParentSize()
                        .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false).consume() } }
                )
            }
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            SectionCard("Ready looks") {
                PresetStrip(draft.style) { commit(draft.copy(style = it.copy(backgroundPhotoUri = draft.style.backgroundPhotoUri))) }
            }

            when (kind) {
                ReadyWidgetKind.QUOTE -> SectionCard("Words") {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = draft.text, onValueChange = { commit(draft.copy(text = it)) },
                            label = { Text("Your quote (empty shows a daily quote)") }, maxLines = 4, modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = draft.title, onValueChange = { commit(draft.copy(title = it)) },
                            label = { Text("By") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                ReadyWidgetKind.NOTE -> SectionCard("Note") {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = draft.title, onValueChange = { commit(draft.copy(title = it)) },
                            label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = draft.text, onValueChange = { commit(draft.copy(text = it)) },
                            label = { Text("Text") }, maxLines = 6, modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                ReadyWidgetKind.CALENDAR_COUNTDOWN -> SectionCard("Countdown") {
                    Column(Modifier.padding(12.dp)) {
                        OutlinedTextField(
                            value = draft.title, onValueChange = { commit(draft.copy(title = it)) },
                            label = { Text("What are you counting to?") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                        )
                    }
                    ClickRow(
                        title = "Date",
                        value = if (draft.targetEpochDay > 0L) {
                            LocalDate.ofEpochDay(draft.targetEpochDay).format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()))
                        } else "New Year"
                    ) { pickingDate = true }
                }
                ReadyWidgetKind.PHOTO_SLIDESHOW -> SectionCard("Photos") {
                    ClickRow("Choose photos", "${draft.photoUris.size} chosen. More than one makes a slideshow.") {
                        photosPicker.launch(arrayOf("image/*"))
                    }
                    Column(Modifier.padding(12.dp)) {
                        OutlinedTextField(
                            value = draft.text, onValueChange = { commit(draft.copy(text = it)) },
                            label = { Text("Caption (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                ReadyWidgetKind.WORLD_CLOCK -> SectionCard("Cities") {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        worldZones.chunked(3).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                row.forEach { zone ->
                                    val on = zone in draft.timeZoneIds
                                    Text(
                                        zone.substringAfterLast("/").replace("_", " "),
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(if (on) Color(0xFF0A84FF) else Color(0x1FFFFFFF))
                                            .clickable {
                                                val next = if (on) draft.timeZoneIds - zone else (draft.timeZoneIds + zone).takeLast(6)
                                                commit(draft.copy(timeZoneIds = next))
                                            }
                                            .padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                else -> Unit
            }

            SectionCard("Background") {
                ChoiceRow(null, WidgetBackground.entries, draft.style.background, { it.title }) {
                    if (it == WidgetBackground.PHOTO && draft.style.backgroundPhotoUri == null) backgroundPicker.launch(arrayOf("image/*"))
                    else commit(draft.copy(style = draft.style.copy(background = it)))
                }
                if (draft.style.background == WidgetBackground.PHOTO) {
                    ClickRow("Change photo") { backgroundPicker.launch(arrayOf("image/*")) }
                }
                if (draft.style.background == WidgetBackground.SOLID || draft.style.background == WidgetBackground.GRADIENT) {
                    SwatchRow("Colour", draft.style.colorA) { commit(draft.copy(style = draft.style.copy(colorA = it))) }
                }
                if (draft.style.background == WidgetBackground.GRADIENT) {
                    SwatchRow("Second colour", draft.style.colorB) { commit(draft.copy(style = draft.style.copy(colorB = it))) }
                }
                if (draft.style.background != WidgetBackground.CLEAR && draft.style.background != WidgetBackground.PHOTO) {
                    SliderRow(
                        title = "See-through",
                        valueText = "${(draft.style.opacity * 100).toInt()}%",
                        value = draft.style.opacity,
                        range = 0.15f..1f,
                        onFinished = { vm.updateWidget(draft) }
                    ) { draft = draft.copy(style = draft.style.copy(opacity = it)) }
                }
            }

            SectionCard("Text") {
                SwatchRow("Text colour", draft.style.textColor) { commit(draft.copy(style = draft.style.copy(textColor = it))) }
                SwatchRow("Highlight colour", draft.style.accentColor) { commit(draft.copy(style = draft.style.copy(accentColor = it))) }
                ChoiceRow("Font", WidgetFont.entries, draft.style.font, { it.title }) {
                    commit(draft.copy(style = draft.style.copy(font = it)))
                }
            }
            Spacer(Modifier.height(30.dp))
        }
    }

    if (pickingDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = (if (draft.targetEpochDay > 0L) draft.targetEpochDay else LocalDate.now().toEpochDay()) * 86_400_000L
        )
        DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { commit(draft.copy(targetEpochDay = it / 86_400_000L)) }
                    pickingDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickingDate = false }) { Text("Cancel") } }
        ) { DatePicker(state = state) }
    }
}
