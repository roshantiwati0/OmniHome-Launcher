package com.omnihome.launcher.ui.home.smart

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.AppMenuRequest
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.AppCategory
import com.omnihome.launcher.data.model.AppEntry
import com.omnihome.launcher.data.model.FolderStyle
import com.omnihome.launcher.data.model.HomeFolder
import com.omnihome.launcher.data.model.HomeMode
import com.omnihome.launcher.data.model.LauncherSettings
import com.omnihome.launcher.data.model.LayoutSeeder
import com.omnihome.launcher.data.model.ReadyWidgetKind
import com.omnihome.launcher.data.model.WidgetInstance
import com.omnihome.launcher.ui.components.AnchoredPopup
import com.omnihome.launcher.ui.components.AppIconButton
import com.omnihome.launcher.ui.components.AppIconImage
import com.omnihome.launcher.ui.components.AppPickerDialog
import com.omnihome.launcher.ui.components.FolderIconImage
import com.omnihome.launcher.ui.components.LabelShadow
import com.omnihome.launcher.ui.components.MenuDivider
import com.omnihome.launcher.ui.home.computeGridIconSizeDp
import com.omnihome.launcher.ui.components.MenuHeader
import com.omnihome.launcher.ui.components.MenuRow
import com.omnihome.launcher.ui.components.MultiAppPickerDialog
import com.omnihome.launcher.ui.look.omniLiquidGlass
import com.omnihome.launcher.ui.theme.LocalOmniLiquidGlass
import com.omnihome.launcher.ui.theme.LocalOmniTokens
import com.omnihome.launcher.ui.theme.iconShapeToCompose
import com.omnihome.launcher.ui.widgets.WidgetView
import com.omnihome.launcher.ui.widgets.listHeight
import com.omnihome.launcher.ui.widgets.weatherIcon

private val Muted = Color(0xFF94A3B8)

fun smartWidgetName(widget: WidgetInstance, settings: LauncherSettings): String = when {
    widget.readyKind != null -> widget.readyKind.title
    widget.widgyId != null -> settings.customWidgyConfigs.firstOrNull { it.id == widget.widgyId }?.name ?: "Custom widget"
    else -> "App widget"
}

/** One line of a dialog: a title, an optional value on the right, tappable. */
@Composable
private fun DialogRow(
    title: String,
    value: String? = null,
    icon: ImageVector? = null,
    color: Color = Color.Unspecified,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp)
    ) {
        if (icon != null) {
            Icon(icon, null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
        }
        Text(title, fontSize = 15.sp, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        if (value != null) Text(value, fontSize = 13.sp, color = Muted, maxLines = 1, modifier = Modifier.padding(start = 8.dp))
    }
}

@Composable
private fun DialogHeader(text: String) {
    Text(
        text.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Muted,
        modifier = Modifier.padding(start = 8.dp, top = 12.dp, bottom = 2.dp)
    )
}

@Composable
private fun SmallIconButton(icon: ImageVector, description: String, enabled: Boolean = true, onClick: () -> Unit) {
    Icon(
        icon, description,
        tint = if (enabled) MaterialTheme.colorScheme.onSurface else Color(0x4DFFFFFF),
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(7.dp)
    )
}

/** A list to choose one value from. */
@Composable
fun <T> SmartChoiceDialog(
    title: String,
    options: List<T>,
    selected: T?,
    label: (T) -> String,
    onDismiss: () -> Unit,
    onPick: (T) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontSize = 18.sp) },
        text = {
            Column(
                Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                options.forEach { option ->
                    Text(
                        label(option),
                        fontSize = 15.sp,
                        fontWeight = if (option == selected) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onPick(option) }
                            .padding(horizontal = 8.dp, vertical = 12.dp)
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// ------------------------------------------------------------------ categories

/** Make a new category of the app page or change one: name, picture, sorting, apps, place, delete. */
@Composable
fun SmartCategoryDialog(
    vm: MainViewModel,
    settings: LauncherSettings,
    apps: List<AppEntry>,
    categoryId: String?,
    onDismiss: () -> Unit
) {
    val cfg = settings.smart
    var id by remember { mutableStateOf(categoryId) }
    val existing = SmartOps.categories(cfg).firstOrNull { it.id == id }
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var icon by remember { mutableStateOf(existing?.icon ?: "") }
    var sort by remember { mutableStateOf(existing?.sort) }
    var pickingApps by remember { mutableStateOf(false) }
    var pickingSort by remember { mutableStateOf(false) }
    var askDelete by remember { mutableStateOf(false) }

    fun save(): String {
        val finalId = id ?: LayoutSeeder.newId("cat")
        val category = SmartCategory(finalId, name.trim().ifBlank { existing?.name ?: "New category" }, icon, sort)
        vm.updateSettings { s -> SmartOps.update(s) { SmartOps.saveCategory(it, category) } }
        id = finalId
        return finalId
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (categoryId == null) "New category" else "Edit category", fontSize = 18.sp) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(24) },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                DialogHeader("Picture")
                SmartCategoryIcons.chunked(6).forEach { row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { (iconName, vector) ->
                            val active = iconName == icon
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(2.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.85f) else Color.Transparent)
                                    .clickable { icon = if (active) "" else iconName }
                                    .padding(vertical = 8.dp)
                            ) { Icon(vector, iconName, modifier = Modifier.size(22.dp)) }
                        }
                        repeat(6 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                DialogHeader("Apps")
                DialogRow("Sort apps by", sort?.title ?: "Same as the others") { pickingSort = true }
                DialogRow("Choose the apps", icon = Icons.Rounded.Checklist) {
                    save()
                    pickingApps = true
                }
                if (existing != null) {
                    DialogHeader("Place")
                    DialogRow("Move earlier", icon = Icons.Rounded.ChevronLeft) {
                        vm.updateSettings { s -> SmartOps.update(s) { SmartOps.moveCategory(it, existing.id, -1) } }
                    }
                    DialogRow("Move later", icon = Icons.Rounded.ChevronRight) {
                        vm.updateSettings { s -> SmartOps.update(s) { SmartOps.moveCategory(it, existing.id, 1) } }
                    }
                    DialogRow("Delete this category", icon = Icons.Rounded.Delete, color = Color(0xFFFF6B6B)) { askDelete = true }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                save()
                onDismiss()
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )

    if (pickingSort) {
        SmartChoiceDialog(
            title = "Sort apps by",
            options = listOf<SmartSort?>(null) + SmartSort.entries,
            selected = sort,
            label = { it?.title ?: "Same as the others" },
            onDismiss = { pickingSort = false },
            onPick = {
                sort = it
                pickingSort = false
            }
        )
    }
    val currentId = id
    if (pickingApps && currentId != null) {
        SmartCategoryAppsDialog(vm, settings, apps, currentId, name.trim().ifBlank { "Category" }) { pickingApps = false }
    }
    if (askDelete && existing != null) {
        AlertDialog(
            onDismissRequest = { askDelete = false },
            title = { Text("Delete ${existing.name}?") },
            text = { Text("Its apps stay installed. You still find them under All apps and in their automatic category.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.updateSettings { s -> SmartOps.update(s) { SmartOps.deleteCategory(it, existing.id) } }
                    askDelete = false
                    onDismiss()
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { askDelete = false }) { Text("Cancel") } }
        )
    }
}

/** Tick the apps that belong to one category. */
@Composable
fun SmartCategoryAppsDialog(
    vm: MainViewModel,
    settings: LauncherSettings,
    apps: List<AppEntry>,
    categoryId: String,
    title: String,
    onDismiss: () -> Unit
) {
    val cfg = settings.smart
    val validIds = remember(cfg.categories, categoryId) { SmartOps.categories(cfg).map { it.id }.toSet() + categoryId }
    val visible = remember(apps) { apps.filter { !it.isHidden } }
    val shape = iconShapeToCompose(settings.iconShape)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Apps in $title", fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            LazyColumn(Modifier.heightIn(max = 440.dp)) {
                items(visible, key = { it.key }) { app ->
                    val inside = SmartOps.categoryIdOf(app, cfg, validIds) == categoryId
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                vm.updateSettings { s ->
                                    SmartOps.update(s) { c ->
                                        when {
                                            !inside -> SmartOps.setAppCategory(c, app.key, categoryId)
                                            app.category.name != categoryId -> SmartOps.setAppCategory(c, app.key, null)
                                            categoryId != AppCategory.OTHER.name -> SmartOps.setAppCategory(c, app.key, AppCategory.OTHER.name)
                                            else -> c
                                        }
                                    }
                                }
                            }
                            .padding(vertical = 5.dp, horizontal = 4.dp)
                    ) {
                        AppIconImage(app, 34.dp, shape)
                        Spacer(Modifier.width(12.dp))
                        Text(app.displayName, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Checkbox(checked = inside, onCheckedChange = null)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}

/** All categories in one list: reorder, edit, add, or go back to the automatic set. */
@Composable
fun SmartCategoriesDialog(vm: MainViewModel, settings: LauncherSettings, apps: List<AppEntry>, onDismiss: () -> Unit) {
    val cfg = settings.smart
    val list = SmartOps.categories(cfg)
    var editing by remember { mutableStateOf<String?>(null) }
    var adding by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Categories", fontSize = 18.sp) },
        text = {
            Column(
                Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                list.forEachIndexed { i, category ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { editing = category.id }
                                .padding(horizontal = 6.dp, vertical = 10.dp)
                        ) {
                            Icon(smartCategoryIcon(category), null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(12.dp))
                            Text(category.name, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        SmallIconButton(Icons.Rounded.KeyboardArrowUp, "Move up", enabled = i > 0) {
                            vm.updateSettings { s -> SmartOps.update(s) { SmartOps.moveCategory(it, category.id, -1) } }
                        }
                        SmallIconButton(Icons.Rounded.KeyboardArrowDown, "Move down", enabled = i < list.size - 1) {
                            vm.updateSettings { s -> SmartOps.update(s) { SmartOps.moveCategory(it, category.id, 1) } }
                        }
                    }
                }
                DialogRow("Add a category", icon = Icons.Rounded.Add) { adding = true }
                if (cfg.categories.isNotEmpty() || cfg.appCategories.isNotEmpty()) {
                    DialogRow("Back to automatic categories", icon = Icons.Rounded.Restore) {
                        vm.updateSettings { s -> SmartOps.update(s) { it.copy(categories = emptyList(), appCategories = emptyMap()) } }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
    val editId = editing
    if (editId != null) SmartCategoryDialog(vm, settings, apps, editId) { editing = null }
    if (adding) SmartCategoryDialog(vm, settings, apps, null) { adding = false }
}

// ----------------------------------------------------------------------- pages

/** Page manager: which pages exist and in what order, left to right. */
@Composable
fun SmartPagesDialog(vm: MainViewModel, settings: LauncherSettings, onDismiss: () -> Unit) {
    val pages = SmartOps.pages(settings.smart)
    val off = SmartPage.entries.filterNot { it in pages }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pages", fontSize = 18.sp) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Pages sit side by side in this order. Home is the one you start on.", fontSize = 13.sp, color = Muted)
                Spacer(Modifier.height(6.dp))
                (pages + off).forEach { page ->
                    val on = page in pages
                    val index = pages.indexOf(page)
                    val fixed = page == SmartPage.HOME || page == SmartPage.APPS
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(page.title, fontSize = 15.sp)
                            Text(page.subtitle, fontSize = 12.sp, color = Muted, lineHeight = 15.sp)
                        }
                        if (on) {
                            SmallIconButton(Icons.Rounded.KeyboardArrowUp, "Earlier", enabled = index > 0) {
                                vm.updateSettings { s -> SmartOps.update(s) { SmartOps.movePage(it, page, -1) } }
                            }
                            SmallIconButton(Icons.Rounded.KeyboardArrowDown, "Later", enabled = index < pages.size - 1) {
                                vm.updateSettings { s -> SmartOps.update(s) { SmartOps.movePage(it, page, 1) } }
                            }
                        }
                        if (!fixed) {
                            Switch(
                                checked = on,
                                onCheckedChange = { want -> vm.updateSettings { s -> SmartOps.update(s) { SmartOps.setPageEnabled(it, page, want) } } }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}

// ------------------------------------------------------------- home favourites

/** Choose the widget that pops up from one home icon. */
@Composable
fun SmartPopupWidgetPicker(vm: MainViewModel, settings: LauncherSettings, appKey: String, onDismiss: () -> Unit) {
    val current = settings.smart.popupWidgets[appKey]?.let { id -> settings.widgets.firstOrNull { it.id == id } }
    val pageWidgets = settings.smartWidgetIds.mapNotNull { id -> settings.widgets.firstOrNull { it.id == id } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Popup widget", fontSize = 18.sp) },
        text = {
            Column(
                Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text("Swipe up on the icon and the widget opens on top of the home page.", fontSize = 13.sp, color = Muted)
                if (current != null) {
                    DialogRow("Remove ${smartWidgetName(current, settings)}", icon = Icons.Rounded.RemoveCircleOutline, color = Color(0xFFFF6B6B)) {
                        vm.updateSettings { SmartOps.clearPopupWidget(it, appKey) }
                        onDismiss()
                    }
                }
                if (pageWidgets.isNotEmpty()) {
                    DialogHeader("Move one from the widget page")
                    pageWidgets.forEach { w ->
                        DialogRow(smartWidgetName(w, settings)) {
                            vm.updateSettings { SmartOps.setPopupFromWidgetPage(it, appKey, w.id) }
                            onDismiss()
                        }
                    }
                }
                DialogHeader("New built-in widget")
                ReadyWidgetKind.entries.filterNot { it == ReadyWidgetKind.SEARCH_BAR }.forEach { kind ->
                    DialogRow(kind.title, kind.category) {
                        vm.updateSettings { SmartOps.setPopupReadyWidget(it, appKey, kind) }
                        onDismiss()
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/** Long-press menu of a favourite on the Smart home page. */
@Composable
fun SmartHomeIconMenu(
    vm: MainViewModel,
    settings: LauncherSettings,
    appMap: Map<String, AppEntry>,
    appKey: String,
    anchor: Rect,
    onCreateFolder: () -> Unit = {},
    onAddToFolder: (String) -> Unit = {},
    onStartReorder: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val app = appMap[appKey]
    if (app == null) {
        LaunchedEffect(appKey) { onDismiss() }
        return
    }
    val cfg = settings.smart
    // 0 menu, 1 double tap app, 2 popup widget, 3 existing folder picker
    var stage by remember { mutableIntStateOf(0) }
    val doubleTarget = cfg.doubleTap[appKey]?.let { appMap[it] }
    val popup = cfg.popupWidgets[appKey]?.let { id -> settings.widgets.firstOrNull { it.id == id } }

    when (stage) {
        0 -> {
            BackHandler(onBack = onDismiss)
            AnchoredPopup(anchor = anchor, onDismiss = onDismiss) {
                MenuHeader(
                    title = app.displayName,
                    subtitle = "Home icon",
                    leading = { AppIconImage(app, 34.dp, iconShapeToCompose(settings.iconShape)) }
                )
                MenuRow(Icons.Rounded.Layers, "Add to Workbench") {
                    vm.addToWorkbenchStrip(appKey)
                    onDismiss()
                }
                MenuRow(Icons.Rounded.TouchApp, "Double tap opens", trailing = doubleTarget?.displayName ?: "Off") { stage = 1 }
                if (doubleTarget != null) {
                    MenuRow(Icons.Rounded.Close, "Remove double tap") {
                        vm.updateSettings { s -> SmartOps.update(s) { it.copy(doubleTap = it.doubleTap - appKey) } }
                        onDismiss()
                    }
                }
                MenuRow(Icons.Rounded.Widgets, "Popup widget", trailing = popup?.let { smartWidgetName(it, settings) } ?: "Off") { stage = 2 }
                MenuDivider()
                MenuRow(Icons.Rounded.CreateNewFolder, "Create folder") {
                    onDismiss()
                    onCreateFolder()
                }
                if (cfg.homeFolders.isNotEmpty()) {
                    MenuRow(Icons.Rounded.DriveFileMove, "Add to folder") { stage = 3 }
                }
                MenuRow(Icons.Rounded.OpenWith, "Reorder home apps") {
                    onDismiss()
                    onStartReorder()
                }
                MenuRow(Icons.Rounded.ChevronLeft, "Move earlier") { vm.moveFavorite(HomeMode.SMART, appKey, -1) }
                MenuRow(Icons.Rounded.ChevronRight, "Move later") { vm.moveFavorite(HomeMode.SMART, appKey, 1) }
                MenuRow(Icons.Rounded.RemoveCircleOutline, "Remove from Home") {
                    vm.removeAppFromHome(HomeMode.SMART, appKey)
                    onDismiss()
                }
                MenuDivider()
                MenuRow(Icons.Rounded.MoreHoriz, "More: edit, hide, lock, info") {
                    onDismiss()
                    vm.showAppMenu(AppMenuRequest(appKey, anchor))
                }
            }
        }
        1 -> AppPickerDialog(
            title = "Double tap opens",
            apps = appMap.values.filter { !it.isHidden && it.key != appKey }.sortedBy { it.displayName.lowercase() },
            vm = vm,
            onDismiss = { stage = 0 },
            onPick = { picked ->
                vm.updateSettings { s -> SmartOps.update(s) { it.copy(doubleTap = it.doubleTap + (appKey to picked.key)) } }
                onDismiss()
            }
        )
        2 -> SmartPopupWidgetPicker(vm, settings, appKey) { stage = 0 }
        else -> SmartChoiceDialog(
            title = "Add to folder",
            options = cfg.homeFolders,
            selected = null,
            label = { "${it.name} (${it.appKeys.size})" },
            onDismiss = { stage = 0 },
            onPick = { folder ->
                onAddToFolder(folder.id)
                onDismiss()
            }
        )
    }
}

/** The favourites of the home page as a list: order, remove, add. */
@Composable
fun SmartFavouritesDialog(vm: MainViewModel, settings: LauncherSettings, appMap: Map<String, AppEntry>, onDismiss: () -> Unit) {
    val keys = settings.smartHomeKeys
    val shape = iconShapeToCompose(settings.iconShape)
    var adding by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Home apps", fontSize = 18.sp) },
        text = {
            Column(
                Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                if (keys.isEmpty()) Text("No apps on the home page yet.", fontSize = 13.sp, color = Muted)
                keys.forEachIndexed { i, key ->
                    val app = appMap[key] ?: return@forEachIndexed
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                        AppIconImage(app, 34.dp, shape)
                        Spacer(Modifier.width(12.dp))
                        Text(app.displayName, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        SmallIconButton(Icons.Rounded.KeyboardArrowUp, "Move up", enabled = i > 0) { vm.moveFavorite(HomeMode.SMART, key, -1) }
                        SmallIconButton(Icons.Rounded.KeyboardArrowDown, "Move down", enabled = i < keys.size - 1) { vm.moveFavorite(HomeMode.SMART, key, 1) }
                        SmallIconButton(Icons.Rounded.Close, "Remove") { vm.removeAppFromHome(HomeMode.SMART, key) }
                    }
                }
                if (keys.size < 12) DialogRow("Add an app", icon = Icons.Rounded.Add) { adding = true }
                Text(
                    "Hold an icon on the home page to give it a double tap app or a popup widget.",
                    fontSize = 12.sp, color = Muted, lineHeight = 16.sp, modifier = Modifier.padding(top = 8.dp)
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
    if (adding) {
        AppPickerDialog(
            title = "Add to Home",
            apps = appMap.values.filter { !it.isHidden && it.key !in keys }.sortedBy { it.displayName.lowercase() },
            vm = vm,
            onDismiss = { adding = false },
            onPick = {
                vm.addAppToHome(HomeMode.SMART, it.key)
                adding = false
            }
        )
    }
}

// -------------------------------------------------------------------- overlays

@Composable
private fun SmartScrim(onClose: () -> Unit, alignment: Alignment, content: @Composable () -> Unit) {
    BackHandler(onBack = onClose)
    Box(
        contentAlignment = alignment,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x80000000))
            .pointerInput(Unit) { detectTapGestures { onClose() } }
    ) { content() }
}

/** Forecast that opens from the weather line of the home page. */
@Composable
fun SmartWeatherPanel(vm: MainViewModel, onClose: () -> Unit) {
    val t by vm.telemetry.collectAsState()
    val shape = RoundedCornerShape(28.dp)
    SmartScrim(onClose, Alignment.BottomCenter) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(12.dp)
                .clip(shape)
                .background(Color(0xF2141824))
                .border(1.dp, Color(0x24FFFFFF), shape)
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(weatherIcon(t.weatherCode), null, tint = Color.White, modifier = Modifier.size(40.dp))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("${t.weatherTempC}°", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Light)
                    Text(
                        t.weatherCondition + if (t.weatherPlace.isNotBlank()) "  •  ${t.weatherPlace}" else "",
                        color = Color(0xFFCBD5E1), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    Icons.Rounded.Refresh, "Refresh", tint = Color.White,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable {
                            vm.telemetryProvider.refreshWeatherAsync(force = true)
                            vm.showToast("Updating the weather")
                        }
                        .padding(9.dp)
                )
            }
            if (t.weatherHourly.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier
                        .padding(top = 16.dp)
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    t.weatherHourly.forEach { (label, temp) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(label, color = Muted, fontSize = 12.sp)
                            Text("$temp°", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
            if (t.weatherDaily.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                t.weatherDaily.forEach { day ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Text(day.label, color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Icon(weatherIcon(day.code), null, tint = Color.White, modifier = Modifier.size(20.dp))
                        Text("${day.minC}° / ${day.maxC}°", color = Color(0xFFCBD5E1), fontSize = 14.sp, modifier = Modifier.padding(start = 14.dp))
                    }
                }
            }
        }
    }
}

/** A widget shown on top of the home page after a swipe up on its icon. */
@Composable
fun SmartPopupWidgetOverlay(vm: MainViewModel, settings: LauncherSettings, widgetId: String, title: String, onClose: () -> Unit) {
    val widget = settings.widgets.firstOrNull { it.id == widgetId }
    if (widget == null) {
        LaunchedEffect(widgetId) { onClose() }
        return
    }
    SmartScrim(onClose, Alignment.Center) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
        ) {
            Text(
                title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                style = TextStyle(shadow = LabelShadow), modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(widget.listHeight(settings.customWidgyConfigs))
                    .pointerInput(Unit) { detectTapGestures { } }
            ) { WidgetView(widget, vm, Modifier.fillMaxSize()) }
        }
    }
}

// ------------------------------------------------------------------ smart folders

internal fun smartSaveFolder(
    list: List<HomeFolder>,
    id: String?,
    name: String,
    keys: List<String>,
    exclusive: Boolean = false
): List<HomeFolder> {
    val clean = keys.distinct()
    val base = if (exclusive) {
        val taken = clean.toSet()
        list.map { if (it.id == id) it else it.copy(appKeys = it.appKeys - taken) }
            .filter { it.id == id || it.appKeys.isNotEmpty() }
    } else {
        list
    }
    return when {
        id == null -> if (clean.isEmpty()) base else base + HomeFolder(
            id = LayoutSeeder.newId(if (exclusive) "sdfld" else "shfld"),
            name = name.ifBlank { "Folder" },
            appKeys = clean
        )
        clean.isEmpty() -> base.filterNot { it.id == id }
        else -> base.map {
            if (it.id == id) it.copy(name = name.ifBlank { it.name }, appKeys = clean) else it
        }
    }
}

internal fun smartMoveFolder(list: List<HomeFolder>, id: String, delta: Int): List<HomeFolder> {
    val m = list.toMutableList()
    val i = m.indexOfFirst { it.id == id }
    val j = i + delta
    if (i < 0 || j < 0 || j >= m.size) return list
    val item = m.removeAt(i)
    m.add(j, item)
    return m
}

internal fun smartAddAppToFolder(
    list: List<HomeFolder>,
    folderId: String,
    appKey: String,
    exclusive: Boolean = false
): List<HomeFolder> = list.mapNotNull { f ->
    when {
        f.id == folderId -> f.copy(appKeys = (f.appKeys + appKey).distinct())
        exclusive -> f.copy(appKeys = f.appKeys - appKey).takeIf { it.appKeys.isNotEmpty() }
        else -> f
    }
}

/** Opened Smart folder card: tap to launch, long-press app to remove, inline rename and Edit apps. */
@Composable
fun SmartFolderPopup(
    vm: MainViewModel,
    settings: LauncherSettings,
    appMap: Map<String, AppEntry>,
    folder: HomeFolder,
    isHomeFolder: Boolean,
    onUpdateFolder: (HomeFolder) -> Unit,
    onDeleteFolder: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalOmniTokens.current
    val liquid = LocalOmniLiquidGlass.current
    val focusManager = LocalFocusManager.current
    val apps = remember(folder.appKeys, appMap) { folder.appKeys.mapNotNull { appMap[it] } }
    var name by remember(folder.id) { mutableStateOf(folder.name) }
    var editingApps by remember(folder.id) { mutableStateOf(false) }
    var appMenuTarget by remember(folder.id) { mutableStateOf<Pair<String, Rect>?>(null) }

    SmartScrim(
        onClose = {
            focusManager.clearFocus()
            onDismiss()
        },
        alignment = Alignment.Center
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val w = maxWidth
            val horizPad = (w * 0.061f).coerceIn(18.dp, 32.dp)
            val cardInnerH = (w * 0.031f).coerceIn(10.dp, 18.dp)
            val iconSize = minOf(
                computeGridIconSizeDp(w.value, 3, sideMarginDp = horizPad.value + cardInnerH.value, iconSizePercent = settings.iconSizePercent).dp,
                ((w - horizPad * 2 - cardInnerH * 2) / 3 - 10.dp).coerceAtLeast(24.dp)
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizPad)
            ) {
            BasicTextField(
                value = name,
                onValueChange = { next ->
                    val trimmed = next.take(30)
                    name = trimmed
                    onUpdateFolder(folder.copy(name = trimmed.trim().ifBlank { "Folder" }))
                },
                singleLine = true,
                textStyle = TextStyle(
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    shadow = LabelShadow
                ),
                cursorBrush = SolidColor(Color.White),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
            Text(
                text = "${apps.size} apps",
                color = Color(0xB3FFFFFF),
                fontSize = 12.sp,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .omniLiquidGlass(
                        shape = RoundedCornerShape((w * 0.071f).coerceIn(22.dp, 32.dp)),
                        tokens = tokens,
                        liquidGlass = liquid,
                        surfaceAlpha = 0.88f
                    )
                    .pointerInput(Unit) { detectTapGestures { } }
                    .padding(horizontal = cardInnerH, vertical = 18.dp)
            ) {
                if (apps.isEmpty()) {
                    Text(
                        text = "No apps in this folder yet",
                        color = Color(0xB3FFFFFF),
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp)
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                        modifier = Modifier.heightIn(max = 380.dp)
                    ) {
                        items(apps, key = { it.key }) { app ->
                            AppIconButton(
                                app = app,
                                settings = settings,
                                iconSize = iconSize,
                                showLabel = true,
                                onClick = {
                                    vm.launchApp(app)
                                    onDismiss()
                                },
                                onClickWithBounds = { rect ->
                                    vm.launchApp(app, rect)
                                    onDismiss()
                                },
                                onLongClick = { rect ->
                                    appMenuTarget = app.key to rect
                                }
                            )
                        }
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(top = 14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0x33FFFFFF))
                        .clickable { editingApps = true }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Rounded.Checklist, null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Edit apps", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0x2EFF6B6B))
                        .clickable {
                            onDeleteFolder()
                            onDismiss()
                        }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Rounded.DeleteOutline, null, tint = Color(0xFFFF8A8A), modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (isHomeFolder) "Remove" else "Delete",
                        color = Color(0xFFFF8A8A),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            Text(
                text = "Tap title to rename  •  Hold an app to remove it",
                color = Color(0x99FFFFFF),
                fontSize = 11.sp,
                modifier = Modifier.padding(top = 10.dp)
            )
            }
        }
    }

    val target = appMenuTarget
    val targetApp = target?.let { appMap[it.first] }
    if (target != null && targetApp != null) {
        BackHandler { appMenuTarget = null }
        AnchoredPopup(anchor = target.second, onDismiss = { appMenuTarget = null }) {
            MenuHeader(
                title = targetApp.displayName,
                subtitle = "In ${folder.name}",
                leading = { AppIconImage(targetApp, 32.dp, iconShapeToCompose(settings.iconShape)) }
            )
            MenuRow(Icons.Rounded.OpenInNew, "Open") {
                appMenuTarget = null
                vm.launchApp(targetApp, target.second)
                onDismiss()
            }
            MenuRow(Icons.Rounded.RemoveCircleOutline, "Remove from folder") {
                val remaining = folder.appKeys - targetApp.key
                appMenuTarget = null
                if (remaining.isEmpty()) {
                    onDeleteFolder()
                    onDismiss()
                } else {
                    onUpdateFolder(folder.copy(appKeys = remaining))
                }
            }
            MenuRow(Icons.Rounded.MoreHoriz, "App info & options") {
                appMenuTarget = null
                onDismiss()
                vm.showAppMenu(AppMenuRequest(targetApp.key, target.second))
            }
        }
    }

    if (editingApps) {
        val choices = remember(appMap, folder.appKeys) {
            appMap.values.filter { !it.isHidden || it.key in folder.appKeys }.sortedBy { it.displayName.lowercase() }
        }
        MultiAppPickerDialog(
            title = "Edit ${folder.name}",
            apps = choices,
            initial = folder.appKeys,
            settings = settings,
            initialName = folder.name,
            onDismiss = { editingApps = false },
            onDone = { newName, keys ->
                editingApps = false
                if (keys.isEmpty()) {
                    onDeleteFolder()
                    onDismiss()
                } else {
                    val finalName = newName.ifBlank { folder.name }
                    name = finalName
                    onUpdateFolder(folder.copy(name = finalName, appKeys = keys))
                }
            }
        )
    }
}

/** Long-press menu for a Smart home folder or drawer folder. */
@Composable
fun SmartFolderMenu(
    settings: LauncherSettings,
    appMap: Map<String, AppEntry>,
    folder: HomeFolder,
    anchor: Rect,
    isHomeFolder: Boolean,
    canMoveEarlier: Boolean,
    canMoveLater: Boolean,
    onOpen: () -> Unit,
    onRename: (String) -> Unit,
    onUpdateApps: (name: String, keys: List<String>) -> Unit,
    onChangeStyle: (FolderStyle?) -> Unit,
    onMove: (Int) -> Unit,
    onUngroupToHome: (() -> Unit)? = null,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    // 0 menu, 1 rename dialog, 2 edit apps picker
    var stage by remember(folder.id) { mutableIntStateOf(0) }
    val previewApps = remember(folder.appKeys, appMap) { folder.appKeys.mapNotNull { appMap[it] } }

    when (stage) {
        0 -> {
            BackHandler(onBack = onDismiss)
            AnchoredPopup(anchor = anchor, onDismiss = onDismiss) {
                MenuHeader(
                    title = folder.name,
                    subtitle = "${folder.appKeys.size} apps",
                    leading = {
                        FolderIconImage(
                            apps = previewApps,
                            style = folder.style ?: settings.folderStyle,
                            size = 34.dp,
                            shape = iconShapeToCompose(settings.iconShape)
                        )
                    }
                )
                MenuRow(Icons.Rounded.FolderOpen, "Open") {
                    onDismiss()
                    onOpen()
                }
                MenuRow(Icons.Rounded.Edit, "Rename folder") { stage = 1 }
                MenuRow(Icons.Rounded.Checklist, "Add / remove apps") { stage = 2 }
                MenuRow(Icons.Rounded.Style, "Folder look", trailing = folder.style?.title ?: "Default") {
                    val styles = listOf<FolderStyle?>(null) + FolderStyle.entries
                    val next = styles[(styles.indexOf(folder.style) + 1) % styles.size]
                    onChangeStyle(next)
                }
                if (canMoveEarlier) {
                    MenuRow(Icons.Rounded.ChevronLeft, "Move earlier") { onMove(-1) }
                }
                if (canMoveLater) {
                    MenuRow(Icons.Rounded.ChevronRight, "Move later") { onMove(1) }
                }
                MenuDivider()
                if (isHomeFolder && onUngroupToHome != null) {
                    MenuRow(Icons.Rounded.CallSplit, "Ungroup to Home") {
                        onUngroupToHome()
                        onDismiss()
                    }
                }
                MenuRow(
                    Icons.Rounded.RemoveCircleOutline,
                    if (isHomeFolder) "Remove folder" else "Delete folder, keep apps",
                    tint = Color(0xFFFF6B6B)
                ) {
                    onDelete()
                    onDismiss()
                }
            }
        }
        1 -> {
            var draft by remember(folder.id) { mutableStateOf(folder.name) }
            AlertDialog(
                onDismissRequest = { stage = 0 },
                title = { Text("Rename folder", fontSize = 18.sp) },
                text = {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it.take(30) },
                        label = { Text("Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        onRename(draft.trim().ifBlank { "Folder" })
                        onDismiss()
                    }) { Text("Save") }
                },
                dismissButton = { TextButton(onClick = { stage = 0 }) { Text("Cancel") } }
            )
        }
        else -> {
            val choices = remember(appMap, folder.appKeys) {
                appMap.values.filter { !it.isHidden || it.key in folder.appKeys }.sortedBy { it.displayName.lowercase() }
            }
            MultiAppPickerDialog(
                title = "Edit ${folder.name}",
                apps = choices,
                initial = folder.appKeys,
                settings = settings,
                initialName = folder.name,
                onDismiss = { stage = 0 },
                onDone = { newName, keys ->
                    onUpdateApps(newName, keys)
                    onDismiss()
                }
            )
        }
    }
}

/** Settings dialog to create, edit, reorder, and delete Smart home or app-page folders. */
@Composable
fun SmartFoldersDialog(
    vm: MainViewModel,
    settings: LauncherSettings,
    apps: List<AppEntry>,
    isHome: Boolean,
    onDismiss: () -> Unit
) {
    val cfg = settings.smart
    val folders = if (isHome) cfg.homeFolders else cfg.drawerFolders
    val visible = remember(apps) { apps.filter { !it.isHidden }.sortedBy { it.displayName.lowercase() } }
    // null closed, "" new folder, else editing folder id
    var editingId by remember { mutableStateOf<String?>(null) }

    fun updateFolders(transform: (List<HomeFolder>) -> List<HomeFolder>) {
        vm.updateSettings { s ->
            SmartOps.update(s) { c ->
                if (isHome) c.copy(homeFolders = transform(c.homeFolders))
                else c.copy(drawerFolders = transform(c.drawerFolders))
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isHome) "Home folders" else "App folders", fontSize = 18.sp) },
        text = {
            Column(
                Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                if (folders.isEmpty()) {
                    Text(
                        if (isHome) "No home folders yet. Create one here or hold a home icon."
                        else "No app folders yet. Create one here or tap the folder icon on the app page.",
                        fontSize = 13.sp,
                        color = Muted
                    )
                }
                folders.forEachIndexed { i, folder ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { editingId = folder.id }
                                .padding(horizontal = 6.dp, vertical = 9.dp)
                        ) {
                            Icon(Icons.Rounded.Folder, null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(folder.name, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${folder.appKeys.size} apps", fontSize = 11.sp, color = Muted)
                            }
                        }
                        SmallIconButton(Icons.Rounded.KeyboardArrowUp, "Move up", enabled = i > 0) {
                            updateFolders { smartMoveFolder(it, folder.id, -1) }
                        }
                        SmallIconButton(Icons.Rounded.KeyboardArrowDown, "Move down", enabled = i < folders.size - 1) {
                            updateFolders { smartMoveFolder(it, folder.id, 1) }
                        }
                        SmallIconButton(Icons.Rounded.Delete, "Delete") {
                            updateFolders { it.filterNot { f -> f.id == folder.id } }
                        }
                    }
                }
                DialogRow("Create folder", icon = Icons.Rounded.CreateNewFolder) { editingId = "" }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )

    val editTarget = editingId
    if (editTarget != null) {
        val existing = folders.firstOrNull { it.id == editTarget }
        MultiAppPickerDialog(
            title = if (existing == null) "New folder" else "Edit ${existing.name}",
            apps = visible,
            initial = existing?.appKeys ?: emptyList(),
            settings = settings,
            initialName = existing?.name ?: "Folder",
            onDismiss = { editingId = null },
            onDone = { newName, keys ->
                updateFolders { smartSaveFolder(it, existing?.id, newName, keys, exclusive = !isHome) }
                editingId = null
            }
        )
    }
}
