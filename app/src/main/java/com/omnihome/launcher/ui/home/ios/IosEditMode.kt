package com.omnihome.launcher.ui.home.ios

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.*
import com.omnihome.launcher.ui.components.AnchoredPopup
import com.omnihome.launcher.ui.components.AppIconImage
import com.omnihome.launcher.ui.components.ChoiceRow
import com.omnihome.launcher.ui.components.ClickRow
import com.omnihome.launcher.ui.components.MenuDivider
import com.omnihome.launcher.ui.components.MenuHeader
import com.omnihome.launcher.ui.components.MenuRow
import com.omnihome.launcher.ui.components.SwitchRow
import com.omnihome.launcher.ui.home.DesktopUiState

// ------------------------------------------------------------ widget stacks

/** The widgets of a stack that still exist, front one first. */
fun stackMembers(settings: LauncherSettings, frontId: String): List<String> {
    val others = settings.iosOptions.widgetStacks[frontId].orEmpty()
    if (others.isEmpty()) return listOf(frontId)
    val known = settings.widgets.map { it.id }.toSet()
    return (listOf(frontId) + others).filter { it in known }.distinct()
}

private fun withStacks(s: LauncherSettings, stacks: Map<String, List<String>>): LauncherSettings =
    s.copy(iosOptions = s.iosOptions.copy(widgetStacks = stacks))

fun addWidgetToStack(s: LauncherSettings, frontId: String, widget: WidgetInstance): LauncherSettings {
    val stacks = s.iosOptions.widgetStacks
    val out = s.copy(widgets = s.widgets.filterNot { it.id == widget.id } + widget)
    return withStacks(out, stacks + (frontId to (stacks[frontId].orEmpty() + widget.id)))
}

/** Takes one widget out of a stack and deletes it. When it was the front one, the next takes its place on the grid. */
fun removeWidgetFromStack(s: LauncherSettings, frontId: String, memberId: String): LauncherSettings {
    val stacks = s.iosOptions.widgetStacks
    val others = stacks[frontId] ?: return s
    if (memberId == frontId) {
        val newFront = others.firstOrNull() ?: return s
        val rest = others.drop(1)
        val layout = s.ios.copy(
            items = s.ios.items.map { if (it.type == GridItemType.WIDGET && it.ref == frontId) it.copy(ref = newFront) else it }
        )
        val base = stacks - frontId
        val out = s.copy(ios = layout, widgets = s.widgets.filterNot { it.id == frontId })
        return withStacks(out, if (rest.isEmpty()) base else base + (newFront to rest))
    }
    val rest = others - memberId
    val out = s.copy(widgets = s.widgets.filterNot { it.id == memberId })
    return withStacks(out, if (rest.isEmpty()) stacks - frontId else stacks + (frontId to rest))
}

/** Stacks whose front widget is no longer on the iOS grid: their hidden widgets are deleted with them. */
fun orphanStackKeys(s: LauncherSettings): Set<String> {
    val onGrid = s.ios.items.filter { it.type == GridItemType.WIDGET }.map { it.ref }.toSet()
    return s.iosOptions.widgetStacks.keys.filter { it !in onGrid }.toSet()
}

fun pruneStacks(s: LauncherSettings): LauncherSettings {
    val gone = orphanStackKeys(s)
    if (gone.isEmpty()) return s
    val stacks = s.iosOptions.widgetStacks
    val dead = gone.flatMap { stacks[it].orEmpty() }.toSet()
    return withStacks(s.copy(widgets = s.widgets.filterNot { it.id in dead }), stacks - gone)
}

private fun widgetName(settings: LauncherSettings, widget: WidgetInstance?): String = when {
    widget?.readyKind != null -> widget.readyKind.title
    widget?.widgyId != null -> settings.customWidgyConfigs.firstOrNull { it.id == widget.widgyId }?.name ?: "Custom widget"
    else -> "Widget"
}

/** Pick a built-in widget or one of the user's own designs to put behind another widget. */
@Composable
fun IosStackPicker(settings: LauncherSettings, onDismiss: () -> Unit, onPick: (WidgetInstance) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to stack", fontSize = 18.sp) },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(ReadyWidgetKind.entries, key = { it.name }) { kind ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onPick(WidgetInstance(id = LayoutSeeder.newId("w"), readyKind = kind)) }
                            .padding(horizontal = 8.dp, vertical = 9.dp)
                    ) {
                        Text(kind.title, fontSize = 15.sp)
                        Text(kind.category, fontSize = 12.sp, color = Color(0xFF94A3B8))
                    }
                }
                items(settings.customWidgyConfigs, key = { "widgy_" + it.id }) { config ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onPick(WidgetInstance(id = LayoutSeeder.newId("w"), widgyId = config.id)) }
                            .padding(horizontal = 8.dp, vertical = 9.dp)
                    ) {
                        Text(config.name, fontSize = 15.sp)
                        Text("My design", fontSize = 12.sp, color = Color(0xFF94A3B8))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/**
 * Long-press menu of a folder or a widget on the iOS pages.
 * [layout] is the stored layout; the pressed item may show another widget of its stack.
 */
@Composable
fun IosItemMenu(
    ui: DesktopUiState,
    layout: DesktopLayout,
    settings: LauncherSettings,
    vm: MainViewModel,
    onNextInStack: (frontId: String) -> Unit,
    onAddToStack: (frontId: String) -> Unit
) {
    val menu = ui.itemMenu ?: return
    val shownItem = menu.item
    val item = layout.items.firstOrNull { it.id == shownItem.id } ?: shownItem
    val mode = HomeMode.IOS
    val close = { ui.itemMenu = null }
    AnchoredPopup(anchor = menu.anchor, onDismiss = close) {
        if (item.type == GridItemType.FOLDER) {
            val folder = settings.folders.firstOrNull { it.id == item.ref }
            MenuHeader(folder?.name ?: "Folder", "${folder?.appKeys?.size ?: 0} apps")
            MenuRow(Icons.Rounded.FolderOpen, "Open") {
                vm.setOpenFolder(item.ref)
                close()
            }
            MenuRow(Icons.Rounded.Apps, "Edit Home Screen") {
                ui.editMode = true
                close()
            }
            MenuDivider()
            MenuRow(Icons.Rounded.CallSplit, "Ungroup apps") {
                vm.deleteFolder(mode, item.ref)
                close()
            }
            MenuRow(Icons.Rounded.RemoveCircleOutline, "Remove folder", tint = Color(0xFFFF6B6B)) {
                vm.removeItem(mode, item.id)
                close()
            }
        } else {
            val frontId = item.ref
            val members = stackMembers(settings, frontId)
            val stacked = members.size > 1
            val shownId = if (shownItem.ref in members) shownItem.ref else frontId
            val widget = settings.widgets.firstOrNull { it.id == shownId }
            MenuHeader(
                widgetName(settings, widget),
                if (stacked) "Stack of ${members.size}, ${item.spanX} × ${item.spanY}" else "${item.spanX} × ${item.spanY}"
            )
            if (widget?.readyKind != null) {
                MenuRow(Icons.Rounded.Palette, "Edit widget") {
                    vm.setEditingWidget(widget.id)
                    close()
                }
            } else if (widget?.widgyId != null) {
                MenuRow(Icons.Rounded.Brush, "Open in designer") {
                    vm.setStudioOpen(true)
                    close()
                }
            }
            if (!stacked && widget != null && widget.appWidgetId == null && !frontId.startsWith("ext_")) {
                MenuRow(Icons.Rounded.ContentCopy, "Duplicate") {
                    vm.duplicateDesktopWidget(mode, item.id)
                    close()
                }
            }
            if (stacked) {
                MenuRow(Icons.Rounded.Layers, "Next in stack", trailing = "${members.indexOf(shownId) + 1} of ${members.size}") {
                    onNextInStack(frontId)
                }
            }
            MenuRow(Icons.Rounded.AddCircleOutline, if (stacked) "Add another widget to stack" else "Make a stack") {
                onAddToStack(frontId)
                close()
            }
            if (stacked) {
                MenuRow(Icons.Rounded.LayersClear, "Remove this widget from stack") {
                    // a widget of another app must give its slot back to the system
                    widget?.appWidgetId?.let { id -> runCatching { vm.appWidgetHost.deleteAppWidgetId(id) } }
                    vm.updateSettings { s -> removeWidgetFromStack(s, frontId, shownId) }
                    close()
                }
            }
            MenuDivider()
            MenuRow(Icons.Rounded.PhotoSizeSelectSmall, "Small", trailing = "2 × 2") {
                vm.resizeItem(mode, item.id, 2, 2)
                close()
            }
            MenuRow(Icons.Rounded.PhotoSizeSelectLarge, "Medium", trailing = "${layout.columns} × 2") {
                vm.resizeItem(mode, item.id, layout.columns, 2)
                close()
            }
            MenuRow(Icons.Rounded.PhotoSizeSelectActual, "Large", trailing = "${layout.columns} × 4") {
                vm.resizeItem(mode, item.id, layout.columns, 4)
                close()
            }
            MenuRow(Icons.Rounded.AspectRatio, "Custom size") {
                ui.resizeId = item.id
                close()
            }
            MenuRow(Icons.Rounded.Apps, "Edit Home Screen") {
                ui.editMode = true
                close()
            }
            MenuDivider()
            MenuRow(Icons.Rounded.RemoveCircleOutline, if (stacked) "Remove stack" else "Remove widget", tint = Color(0xFFFF6B6B)) {
                vm.removeItem(mode, item.id)
                vm.updateSettings { s -> pruneStacks(s) }
                close()
            }
        }
    }
}

// ------------------------------------------------------- jiggle mode chrome

@Composable
private fun EditPill(modifier: Modifier = Modifier, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(32.dp)
            .clip(CircleShape)
            .background(Color(0x59FFFFFF))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp)
    ) { content() }
}

/** Top bar of jiggle mode: Edit menu and plus on the left, Done on the right, plus quick Settings & Change style actions. */
@Composable
fun IosEditBar(
    onAddWidget: () -> Unit,
    onCustomize: () -> Unit,
    onEditPages: () -> Unit,
    onWallpaper: () -> Unit,
    onSettings: () -> Unit,
    onChangeStyle: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuOpen by remember { mutableStateOf(false) }
    BackHandler(enabled = menuOpen) { menuOpen = false }
    Column(modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            EditPill(onClick = { menuOpen = !menuOpen }) {
                Text("Edit", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.width(8.dp))
            EditPill(onClick = onAddWidget) {
                Icon(Icons.Rounded.Add, "Add widget", tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.weight(1f))
            EditPill(onClick = onSettings) {
                Icon(Icons.Rounded.Settings, null, tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("Settings", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.width(6.dp))
            EditPill(onClick = onDone) {
                Text("Done", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EditPill(onClick = onChangeStyle) {
                Icon(Icons.Rounded.Style, null, tint = Color.White, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(5.dp))
                Text("Change style", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            }
            EditPill(onClick = onEditPages) {
                Icon(Icons.Rounded.ViewCarousel, null, tint = Color.White, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(5.dp))
                Text("Pages", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        if (menuOpen) {
            Column(
                modifier = Modifier
                    .padding(top = 8.dp)
                    .width(232.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xF51B1E2A))
                    .border(1.dp, Color(0x24FFFFFF), RoundedCornerShape(18.dp))
                    .padding(vertical = 6.dp)
            ) {
                MenuRow(Icons.Rounded.Widgets, "Add Widget") {
                    menuOpen = false
                    onAddWidget()
                }
                MenuRow(Icons.Rounded.Tune, "Customize") {
                    menuOpen = false
                    onCustomize()
                }
                MenuRow(Icons.Rounded.ViewCarousel, "Edit Pages") {
                    menuOpen = false
                    onEditPages()
                }
                MenuRow(Icons.Rounded.Wallpaper, "Wallpaper") {
                    menuOpen = false
                    onWallpaper()
                }
                MenuDivider()
                MenuRow(Icons.Rounded.Style, "Change style") {
                    menuOpen = false
                    onChangeStyle()
                }
                MenuRow(Icons.Rounded.Settings, "Settings") {
                    menuOpen = false
                    onSettings()
                }
            }
        }
    }
}

/** Bottom sheet of jiggle mode: icon size, names, appearance and what the pages show. */
@Composable
fun IosCustomizeSheet(vm: MainViewModel, settings: LauncherSettings, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val options = settings.iosOptions
    fun set(transform: (IosOptions) -> IosOptions) = vm.updateSettings { it.copy(iosOptions = transform(it.iosOptions)) }
    BackHandler { onClose() }
    Column(
        modifier = modifier
            .padding(12.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Color(0xF21B1E2A))
            .border(1.dp, Color(0x24FFFFFF), RoundedCornerShape(28.dp))
            .pointerInput(Unit) { detectTapGestures { } }
            .padding(vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 16.dp, end = 8.dp)) {
            Text("Customize", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            TextButton(onClick = onClose) { Text("Done") }
        }
        ChoiceRow("Icon size", IosIconSize.entries, options.iconSize, { it.title }) { v -> set { it.copy(iconSize = v) } }
        ChoiceRow("Appearance", IosAppearance.entries, options.appearance, { it.title }) { v -> set { it.copy(appearance = v) } }
        SwitchRow(
            "Hide app names", options.hideLabels || options.iconSize == IosIconSize.LARGE,
            if (options.iconSize == IosIconSize.LARGE) "Large icons never show names" else null
        ) { on -> set { it.copy(hideLabels = on) } }
        ChoiceRow("Page transition", NovaScrollEffect.entries, options.pageEffect, { it.title }) { eff ->
            set { it.copy(pageEffect = eff) }
        }
        ChoiceRow("Icon look", com.omnihome.launcher.data.model.IconLookStyle.entries, settings.look.iconLook, { it.title }) { lookStyle ->
            vm.updateSettings { it.copy(look = it.look.copy(iconLook = lookStyle)) }
        }
        SwitchRow("Hide page dots", options.hidePageDots) { on -> set { it.copy(hidePageDots = on) } }
        SwitchRow("Search button above the dock", options.showSearchPill) { on -> set { it.copy(showSearchPill = on) } }
        ClickRow("More icons, dock & animation settings", value = "Customize") {
            onClose()
            vm.openSettingsTab(1)
        }
    }
}

// ------------------------------------------------------------- edit pages

private fun swapPages(vm: MainViewModel, a: Int, b: Int) {
    vm.updateSettings { s ->
        val l = s.ios
        if (a !in 0 until l.pageCount || b !in 0 until l.pageCount) return@updateSettings s
        val swappedHidden = s.look.hiddenHomePages.map { p ->
            when (p) {
                a -> b
                b -> a
                else -> p
            }
        }.distinct()
        s.copy(
            ios = l.copy(
                items = l.items.map {
                    when (it.page) {
                        a -> it.copy(page = b)
                        b -> it.copy(page = a)
                        else -> it
                    }
                }
            ),
            look = s.look.copy(hiddenHomePages = swappedHidden)
        )
    }
}

private fun deletePage(vm: MainViewModel, layout: DesktopLayout, page: Int) {
    // each removal keeps the usual bookkeeping: apps stay in the App Library, widgets are deleted
    layout.pageItems(page).forEach { vm.removeItem(HomeMode.IOS, it.id) }
    vm.updateSettings { s ->
        val l = s.ios
        if (l.items.any { it.page == page }) return@updateSettings s
        val shifted = l.items.map { if (it.page > page) it.copy(page = it.page - 1) else it }
        val count = (if (page < l.pageCount) l.pageCount - 1 else l.pageCount).coerceAtLeast(1)
        val shiftedHidden = s.look.hiddenHomePages
            .filter { it != page }
            .map { if (it > page) it - 1 else it }
            .filter { it in 0 until count }
            .distinct()
        val safeHidden = if (shiftedHidden.size >= count) shiftedHidden.drop(1) else shiftedHidden
        pruneStacks(
            s.copy(
                ios = l.copy(items = shifted, pageCount = count),
                look = s.look.copy(hiddenHomePages = safeHidden)
            )
        )
    }
}

@Composable
private fun SmallRound(icon: ImageVector, description: String, enabled: Boolean, tint: Color = Color.White, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(Color(if (enabled) 0x33FFFFFF else 0x14FFFFFF))
            .clickable(enabled = enabled, onClick = onClick)
    ) { Icon(icon, description, tint = if (enabled) tint else Color(0x66FFFFFF), modifier = Modifier.size(18.dp)) }
}

/** All home pages as small pictures: jump to one, move it left or right, delete it or add a new one. */
@Composable
fun IosPageManager(
    vm: MainViewModel,
    settings: LauncherSettings,
    appMap: Map<String, AppEntry>,
    currentPage: Int,
    onGoTo: (Int) -> Unit,
    onClose: () -> Unit
) {
    val layout = settings.ios
    val hiddenPages = remember(settings.look.hiddenHomePages, layout.pageCount) {
        settings.look.hiddenHomePages.filter { it in 0 until layout.pageCount }.toSet()
    }
    val visibleCount = (layout.pageCount - hiddenPages.size).coerceAtLeast(0)
    var askDelete by remember { mutableStateOf<Int?>(null) }
    BackHandler { onClose() }
    IosBackdropBlur(settings.blurIntensity)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD905070C))
            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume() } }
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 20.dp, end = 12.dp, top = 46.dp, bottom = 6.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text("Edit Pages", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("Tap a page to go there", color = Color(0xFF94A3B8), fontSize = 13.sp)
            }
            TextButton(onClick = onClose) { Text("Done", color = Color.White, fontSize = 15.sp) }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 30.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(layout.pageCount, key = { it }) { page ->
                val pageItems = layout.pageItems(page)
                val isHidden = page in hiddenPages
                val canToggleHide = isHidden || visibleCount > 1
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    BoxWithConstraints(
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.62f)
                            .graphicsLayer { alpha = if (isHidden) 0.45f else 1f }
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(0x2EFFFFFF))
                            .border(
                                if (page == currentPage) 2.dp else 1.dp,
                                if (page == currentPage) Color.White else if (isHidden) Color(0x26FFFFFF) else Color(0x33FFFFFF),
                                RoundedCornerShape(22.dp)
                            )
                            .clickable { onGoTo(page) }
                            .padding(8.dp)
                    ) {
                        val cw = maxWidth / layout.columns.coerceAtLeast(1)
                        val ch = maxHeight / layout.rows.coerceAtLeast(1)
                        val icon = minOf(cw, ch) * 0.7f
                        pageItems.forEach { item ->
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .offset(x = cw * item.col, y = ch * item.row)
                                    .size(cw * item.spanX, ch * item.spanY)
                            ) {
                                when (item.type) {
                                    GridItemType.APP -> AppIconImage(appMap[item.ref], icon, IosIconShape)
                                    GridItemType.FOLDER -> Box(
                                        Modifier
                                            .size(icon)
                                            .clip(IosIconShape)
                                            .background(Color(0x66FFFFFF))
                                    )
                                    GridItemType.WIDGET -> Box(
                                        Modifier
                                            .fillMaxSize()
                                            .padding(3.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0x4DFFFFFF))
                                    )

                                    GridItemType.WORKBENCH_SET -> Box(
                                        Modifier
                                            .size(icon)
                                            .clip(IosIconShape)
                                            .background(Color(0x6638BDF8))
                                    )
                                }
                            }
                        }
                        if (pageItems.isEmpty()) {
                            Text("Empty", color = Color(0x99FFFFFF), fontSize = 12.sp, modifier = Modifier.align(Alignment.Center))
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 8.dp)
                    ) {
                        SmallRound(Icons.Rounded.ChevronLeft, "Move left", page > 0) { swapPages(vm, page, page - 1) }
                        Text("Page ${page + 1}", color = Color.White, fontSize = 13.sp)
                        SmallRound(Icons.Rounded.ChevronRight, "Move right", page < layout.pageCount - 1) { swapPages(vm, page, page + 1) }
                        SmallRound(Icons.Rounded.Delete, "Delete page", layout.pageCount > 1, Color(0xFFFF6B6B)) {
                            if (pageItems.isEmpty()) deletePage(vm, layout, page) else askDelete = page
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .clip(CircleShape)
                            .background(if (!isHidden) Color(0x33FFFFFF) else Color(0x14FFFFFF))
                            .clickable {
                                if (!canToggleHide) {
                                    vm.showToast("At least one page must stay visible")
                                } else {
                                    vm.updateSettings { s ->
                                        val validHidden = s.look.hiddenHomePages
                                            .filter { it in 0 until s.ios.pageCount }
                                            .distinct()
                                        val nextHidden = if (page in validHidden) {
                                            validHidden - page
                                        } else if (s.ios.pageCount - validHidden.size > 1) {
                                            validHidden + page
                                        } else {
                                            validHidden
                                        }
                                        s.copy(look = s.look.copy(hiddenHomePages = nextHidden))
                                    }
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = if (isHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.CheckCircle,
                            contentDescription = if (isHidden) "Hidden" else "Visible",
                            tint = if (isHidden) Color(0xFF94A3B8) else Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (isHidden) "Hidden" else "Visible",
                            color = if (isHidden) Color(0xFF94A3B8) else Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
            if (layout.pageCount < 15) {
                item(key = "add") {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.62f)
                            .clip(RoundedCornerShape(22.dp))
                            .border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(22.dp))
                            .clickable { vm.addPage(HomeMode.IOS) }
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Rounded.Add, null, tint = Color.White, modifier = Modifier.size(30.dp))
                            Text("New page", color = Color.White, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }

    val doomed = askDelete
    if (doomed != null) {
        AlertDialog(
            onDismissRequest = { askDelete = null },
            title = { Text("Delete page ${doomed + 1}?", fontSize = 18.sp) },
            text = { Text("Its apps stay in the App Library. Widgets and folders on this page are removed.", fontSize = 14.sp) },
            confirmButton = {
                TextButton(onClick = {
                    deletePage(vm, layout, doomed)
                    askDelete = null
                }) { Text("Delete", color = Color(0xFFFF6B6B)) }
            },
            dismissButton = { TextButton(onClick = { askDelete = null }) { Text("Cancel") } }
        )
    }
}
