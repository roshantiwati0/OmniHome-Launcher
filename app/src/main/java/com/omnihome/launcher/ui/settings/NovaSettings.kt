package com.omnihome.launcher.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.*
import com.omnihome.launcher.ui.components.AppIconImage
import com.omnihome.launcher.ui.components.AppPickerDialog
import com.omnihome.launcher.ui.components.ChoiceRow
import com.omnihome.launcher.ui.components.ClickRow
import com.omnihome.launcher.ui.components.FullSheet
import com.omnihome.launcher.ui.components.MultiAppPickerDialog
import com.omnihome.launcher.ui.components.SectionCard
import com.omnihome.launcher.ui.components.SliderRow
import com.omnihome.launcher.ui.components.SwatchRow
import com.omnihome.launcher.ui.components.SwitchRow
import com.omnihome.launcher.ui.components.novaDeletePage
import com.omnihome.launcher.ui.components.novaDeleteTab
import com.omnihome.launcher.ui.components.novaMoveTab
import com.omnihome.launcher.ui.components.novaSaveTab
import com.omnihome.launcher.ui.components.novaSetDockPages
import com.omnihome.launcher.ui.components.novaSwapPages
import com.omnihome.launcher.ui.components.novaUpdate
import com.omnihome.launcher.ui.theme.LocalOmniTokens
import com.omnihome.launcher.ui.theme.iconShapeToCompose

/** Which Nova settings page is open: null, "root" or the name of a sub page. */
object NovaSettingsNav {
    var page by mutableStateOf<String?>(null)
}

private val novaPages = listOf(
    Triple("desktop", "Home screen", "Scroll effect, page indicator, search bar, pages, lock"),
    Triple("dock", "Dock", "Dock pages, icons per page, background"),
    Triple("drawer", "App drawer", "Layout, search bar, tabs, most used row, animation"),
    Triple("tabs", "Drawer tabs", "Add, rename, reorder, choose apps"),
    Triple("folders", "Folders", "Window, background, columns, sorting"),
    Triple("look", "Labels and badges", "Label colour, lines, font, badge colour and corner"),
    Triple("night", "Night mode", "Dark or light drawer, folders and search bar"),
    Triple("gestures", "Gestures", "Swipes, pinch, rotate, double tap, home button"),
    Triple("hide", "Hide apps", "Tick the apps to keep out of the drawer")
)

/** The row inside the Home tab of Settings that opens the Nova pages. */
@Composable
fun NovaSettingsEntry() {
    SectionCard("Nova") {
        ClickRow("Nova settings", "Scroll effects, dock pages, drawer tabs and folders, gestures, night mode") {
            NovaSettingsNav.page = "root"
        }
    }
}

/** The Nova part of the Home tab: quick switches plus the row that opens every Nova page. */
@Composable
fun NovaSettingsSection(vm: MainViewModel, settings: LauncherSettings) {
    val nova = settings.novaConfig
    SectionCard("Nova") {
        ClickRow("Nova settings", "Scroll effects, dock pages, drawer tabs and folders, gestures, night mode") {
            NovaSettingsNav.page = "root"
        }
        ChoiceRow("Scroll effect", NovaScrollEffect.entries, nova.scrollEffect, { it.title }) { v ->
            vm.novaUpdate { it.copy(scrollEffect = v) }
        }
        SwitchRow("Lock desktop", nova.lockDesktop, "Stops icons and widgets from being moved by accident") { on ->
            vm.novaUpdate { it.copy(lockDesktop = on) }
        }
    }
}

/** Draws the open Nova settings page on top of the Settings screen. Back goes up one level. */
@Composable
fun NovaSettingsHost(vm: MainViewModel, settings: LauncherSettings) {
    DisposableEffect(Unit) {
        onDispose { NovaSettingsNav.page = null }
    }
    val page = NovaSettingsNav.page ?: return
    val up = { NovaSettingsNav.page = if (page == "root") null else "root" }
    BackHandler(enabled = true) { up() }
    val title = novaPages.firstOrNull { it.first == page }?.second ?: "Nova settings"

    FullSheet(title = title, subtitle = if (page == "root") "Nova style" else "Nova settings", onClose = up) {
        Column(
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            when (page) {
                "desktop" -> NovaDesktopPage(vm, settings)
                "dock" -> NovaDockPage(vm, settings)
                "drawer" -> NovaDrawerPage(vm, settings)
                "tabs" -> NovaTabsPage(vm, settings)
                "folders" -> NovaFoldersPage(vm, settings)
                "look" -> NovaLookPage(vm, settings)
                "night" -> NovaNightPage(vm, settings)
                "gestures" -> NovaGesturesPage(vm, settings)
                "hide" -> NovaHidePage(vm, settings)
                else -> {
                    if (settings.homeMode != HomeMode.GRID) {
                        Note("These settings belong to the Nova style. Choose Nova on the Style tab to see them at work.")
                    }
                    SectionCard {
                        novaPages.forEach { (id, name, about) ->
                            ClickRow(name, about) { NovaSettingsNav.page = id }
                        }
                    }
                }
            }
            Spacer(Modifier.height(30.dp))
        }
    }
}

@Composable
private fun Note(text: String) {
    Text(text, color = Color(0xFF94A3B8), fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(horizontal = 6.dp))
}

/** A small pill button used in the page and tab lists. */
@Composable
private fun Pill(text: String, enabled: Boolean = true, active: Boolean = false, onClick: () -> Unit) {
    val tokens = LocalOmniTokens.current
    Text(
        text,
        color = if (enabled) Color.White else Color(0x66FFFFFF),
        fontSize = 12.sp,
        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
        maxLines = 1,
        modifier = Modifier
            .clip(CircleShape)
            .background(if (active) tokens.accent.copy(alpha = 0.9f) else Color(0x1FFFFFFF))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    )
}

// ------------------------------------------------------------------ home screen

@Composable
private fun NovaDesktopPage(vm: MainViewModel, settings: LauncherSettings) {
    val nova = settings.novaConfig
    val layout = settings.nova
    SectionCard("Scrolling") {
        ChoiceRow("Scroll effect", NovaScrollEffect.entries, nova.scrollEffect, { it.title }) { v ->
            vm.novaUpdate { it.copy(scrollEffect = v) }
        }
        ChoiceRow("Page indicator", NovaPageIndicator.entries, nova.pageIndicator, { it.title }) { v ->
            vm.novaUpdate { it.copy(pageIndicator = v) }
        }
        SwitchRow("Endless scrolling", settings.infiniteHomeScroll, "After the last page comes the first one") { on ->
            vm.updateSettings { it.copy(infiniteHomeScroll = on) }
        }
        SwitchRow("Wallpaper moves with pages", settings.wallpaperScroll) { on ->
            vm.updateSettings { it.copy(wallpaperScroll = on) }
        }
    }
    SectionCard("Grid") {
        ChoiceRow("Columns", (3..8).toList(), layout.columns, { "$it" }) { vm.setGridSize(HomeMode.GRID, it, layout.rows) }
        ChoiceRow("Rows", (4..10).toList(), layout.rows, { "$it" }) { vm.setGridSize(HomeMode.GRID, layout.columns, it) }
        ChoiceRow("Side padding", NovaPadding.entries, nova.pagePadding, { it.title }) { v ->
            vm.novaUpdate { it.copy(pagePadding = v) }
        }
        SwitchRow("Half-step placing", settings.enableSubgridPositioning, "Icons and widgets can sit between two cells") { on ->
            vm.updateSettings { it.copy(enableSubgridPositioning = on) }
        }
        SwitchRow("Let items overlap", nova.allowOverlap, "A widget or icon can be dropped on top of another widget") { on ->
            vm.novaUpdate { it.copy(allowOverlap = on) }
        }
        SwitchRow("Lock desktop", nova.lockDesktop, "Nothing can be dragged until you turn this off") { on ->
            vm.novaUpdate { it.copy(lockDesktop = on) }
        }
    }
    SectionCard("Search bar") {
        SwitchRow("Search bar on desktop", nova.searchBar) { on -> vm.novaUpdate { it.copy(searchBar = on) } }
        if (nova.searchBar) {
            SwitchRow("Place search bar at the bottom", nova.searchBarBottom) { on ->
                vm.novaUpdate { it.copy(searchBarBottom = on) }
            }
        }
        ChoiceRow("Shape", NovaBarShape.entries, nova.searchBarShape, { it.title }) { v ->
            vm.novaUpdate { it.copy(searchBarShape = v) }
        }
        ChoiceRow("Colour", NovaBarFill.entries, nova.searchBarFill, { it.title }) { v ->
            vm.novaUpdate { it.copy(searchBarFill = v) }
        }
        SwitchRow("Microphone button", nova.searchBarMic) { on -> vm.novaUpdate { it.copy(searchBarMic = on) } }
    }
    SectionCard("Pages") {
        val default = nova.defaultPage.coerceIn(0, (layout.pageCount - 1).coerceAtLeast(0))
        repeat(layout.pageCount) { i ->
            val count = layout.pageItems(i).size
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Page ${i + 1}", color = Color.White, fontSize = 15.sp)
                    Text(if (count == 0) "Empty" else "$count items", color = Color(0xFF94A3B8), fontSize = 12.sp)
                }
                Pill(if (i == default) "Default" else "Set default", active = i == default) {
                    vm.novaUpdate { it.copy(defaultPage = i) }
                }
                Pill("Up", enabled = i > 0) { vm.novaSwapPages(i, i - 1) }
                Pill("Down", enabled = i < layout.pageCount - 1) { vm.novaSwapPages(i, i + 1) }
                if (count == 0 && layout.pageCount > 1) {
                    Pill("Delete") { vm.novaDeletePage(i) }
                }
            }
        }
        ClickRow("Add a page", "Goes to the end. An empty last page is removed after the next drag.") {
            vm.addPage(HomeMode.GRID)
        }
    }
    Note("The Home button brings you to the default page. Drag an icon to the right edge to make a new page while dragging.")
}

// ------------------------------------------------------------------ dock

@Composable
private fun NovaDockPage(vm: MainViewModel, settings: LauncherSettings) {
    val nova = settings.novaConfig
    val layout = settings.nova
    SectionCard("Dock") {
        SwitchRow("Show the dock", nova.dockEnabled) { on -> vm.novaUpdate { it.copy(dockEnabled = on) } }
        if (nova.dockEnabled) {
            ChoiceRow("Dock style", NovaDockStyle.entries, nova.dockStyle, { it.title }) { st ->
                vm.novaUpdate { it.copy(dockStyle = st) }
            }
            ChoiceRow("Bottom spacing", listOf(6, 12, 18, 24), nova.dockBottomGapDp, { "${it}dp" }) { g ->
                vm.novaUpdate { it.copy(dockBottomGapDp = g) }
            }
        }
        ChoiceRow("Dock pages", listOf(1, 2, 3), nova.dockPages.coerceIn(1, 3), { "$it" }) { vm.novaSetDockPages(it) }
        ChoiceRow("Icons per page", (3..7).toList(), layout.dockColumns, { "$it" }) { vm.setDockColumns(HomeMode.GRID, it) }
        var size by remember(nova.dockIconPercent) { mutableFloatStateOf(nova.dockIconPercent.toFloat()) }
        SliderRow(
            "Dock icon size", "${size.toInt()}%", size, 70f..130f,
            onFinished = { vm.novaUpdate { it.copy(dockIconPercent = size.toInt()) } }
        ) { size = it }
        SwitchRow("Names in the dock", settings.showDockLabels) { on -> vm.updateSettings { it.copy(showDockLabels = on) } }
        SwitchRow("Dock overlays desktop", nova.dockOverlay, "Lets desktop widgets slide behind the dock") { on ->
            vm.novaUpdate { it.copy(dockOverlay = on) }
        }
        SwitchRow("Drawer button in dock", nova.dockDrawerButton) { on ->
            vm.novaUpdate { it.copy(dockDrawerButton = on) }
        }
    }
    SectionCard("Background") {
        SwitchRow("Dock background", settings.dockShowGlassBackground) { on ->
            vm.updateSettings { it.copy(dockShowGlassBackground = on) }
        }
        ClickRow("Frosted glass", value = if (nova.dockBgColor == 0L) "In use" else null) {
            vm.novaUpdate { it.copy(dockBgColor = 0L) }
        }
        SwatchRow("Or a colour", nova.dockBgColor) { c -> vm.novaUpdate { it.copy(dockBgColor = c) } }
        var alpha by remember(nova.dockBgAlpha) { mutableFloatStateOf(nova.dockBgAlpha) }
        SliderRow(
            "Colour strength", "${(alpha * 100).toInt()}%", alpha, 0.1f..1f,
            onFinished = { vm.novaUpdate { it.copy(dockBgAlpha = alpha) } }
        ) { alpha = it }
        ChoiceRow("Corners", listOf(0, 12, 20, 28, 40), nova.dockBgRadius, { if (it == 0) "Square" else "$it" }) { v ->
            vm.novaUpdate { it.copy(dockBgRadius = v) }
        }
    }
    Note("With more than one dock page, swipe sideways on the dock to turn it. Colour, strength and corners apply when a colour is chosen.")
}

// ------------------------------------------------------------------ drawer

@Composable
private fun NovaDrawerPage(vm: MainViewModel, settings: LauncherSettings) {
    val nova = settings.novaConfig
    SectionCard("Layout") {
        ChoiceRow("Drawer style", DrawerStyle.entries, settings.drawerStyle, { it.title }) { v ->
            vm.updateSettings { it.copy(drawerStyle = v) }
        }
        ChoiceRow("Columns", (3..7).toList(), settings.drawerColumns, { "$it" }) { v ->
            vm.updateSettings { it.copy(drawerColumns = v) }
        }
        ChoiceRow("Sort apps", NovaSort.entries, nova.drawerSort, { it.title }) { v -> vm.novaUpdate { it.copy(drawerSort = v) } }
        var size by remember(nova.drawerIconPercent) { mutableFloatStateOf(nova.drawerIconPercent.toFloat()) }
        SliderRow(
            "Drawer icon size", "${size.toInt()}%", size, 70f..130f,
            onFinished = { vm.novaUpdate { it.copy(drawerIconPercent = size.toInt()) } }
        ) { size = it }
        SwitchRow("Names under icons", nova.drawerShowLabels) { on -> vm.novaUpdate { it.copy(drawerShowLabels = on) } }
        SwitchRow("Most used apps on top", nova.drawerFrequentRow) { on -> vm.novaUpdate { it.copy(drawerFrequentRow = on) } }
    }
    SectionCard("Search bar") {
        ChoiceRow("Place", NovaDrawerSearch.entries, nova.drawerSearch, { it.title }) { v ->
            vm.novaUpdate { it.copy(drawerSearch = v) }
        }
        SwitchRow("Open the keyboard with the drawer", nova.drawerAutoKeyboard) { on ->
            vm.novaUpdate { it.copy(drawerAutoKeyboard = on) }
        }
    }
    SectionCard("Tabs and folders") {
        SwitchRow("Show tabs", nova.drawerShowTabs) { on -> vm.novaUpdate { it.copy(drawerShowTabs = on) } }
        SwitchRow("Swipe sideways to change tab", nova.drawerTabSwipe) { on -> vm.novaUpdate { it.copy(drawerTabSwipe = on) } }
        ClickRow("Edit tabs", value = "${settings.drawerTabs.ifEmpty { defaultDrawerTabs() }.size}") { NovaSettingsNav.page = "tabs" }
        ClickRow(
            "Drawer folders",
            "Make one from the drawer's three-dot menu. Hold a folder to change or delete it.",
            value = "${nova.drawerFolders.size}"
        ) { vm.showToast("Open the drawer, tap the three dots, then New folder") }
        ClickRow("Hide apps", value = "${settings.appOverrides.values.count { it.isHidden }}") { NovaSettingsNav.page = "hide" }
    }
    SectionCard("Look") {
        ChoiceRow("Opening animation", NovaDrawerAnim.entries, nova.drawerAnim, { it.title }) { v ->
            vm.novaUpdate { it.copy(drawerAnim = v) }
        }
        SwitchRow("Card with rounded top", nova.drawerCard, "Off fills the whole screen") { on ->
            vm.novaUpdate { it.copy(drawerCard = on) }
        }
        var side by remember(nova.drawerSideMarginDp) { mutableFloatStateOf(nova.drawerSideMarginDp.toFloat()) }
        SliderRow(
            "Width", if (side < 1f) "Full width" else "${side.toInt()} dp gap each side", side, 0f..48f,
            onFinished = { vm.novaUpdate { it.copy(drawerSideMarginDp = side.toInt()) } }
        ) { side = it }
        var top by remember(nova.drawerTopGapDp) { mutableFloatStateOf(nova.drawerTopGapDp.toFloat()) }
        SliderRow(
            "Height", if (top < 1f) "Full height" else "${top.toInt()} dp gap on top", top, 0f..320f,
            onFinished = { vm.novaUpdate { it.copy(drawerTopGapDp = top.toInt()) } }
        ) { top = it }
        SwitchRow("Blur the background", nova.drawerBlur, "Blurs the home screen behind the drawer") { on ->
            vm.novaUpdate { it.copy(drawerBlur = on) }
        }
        if (nova.drawerBlur) {
            var blur by remember(nova.drawerBlurRadius) { mutableFloatStateOf(nova.drawerBlurRadius.toFloat()) }
            SliderRow(
                "Blur strength", "${blur.toInt()}", blur, 4f..60f,
                onFinished = { vm.novaUpdate { it.copy(drawerBlurRadius = blur.toInt()) } }
            ) { blur = it }
        }
        var alpha by remember(nova.drawerBgAlpha) { mutableFloatStateOf(nova.drawerBgAlpha) }
        SliderRow(
            "Background strength", "${(alpha * 100).toInt()}%", alpha, 0.3f..1f,
            onFinished = { vm.novaUpdate { it.copy(drawerBgAlpha = alpha) } }
        ) { alpha = it }
        ClickRow("Night mode colour", value = if (nova.drawerBgColor == 0L) "In use" else null) {
            vm.novaUpdate { it.copy(drawerBgColor = 0L) }
        }
        SwatchRow("Or a colour", nova.drawerBgColor) { c -> vm.novaUpdate { it.copy(drawerBgColor = c) } }
        SwitchRow("Mark new apps", nova.drawerNewAppDot, "A dot on apps installed lately that you have not opened") { on ->
            vm.novaUpdate { it.copy(drawerNewAppDot = on) }
        }
    }
    Note("The sideways drawer style uses the scroll effect chosen for the home screen.")
}

@Composable
private fun NameDialog(title: String, initial: String, onDismiss: () -> Unit, onDone: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontSize = 18.sp) },
        text = {
            OutlinedTextField(value = text, onValueChange = { text = it.take(24) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        },
        confirmButton = { TextButton(onClick = { onDone(text.trim()) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun NovaTabsPage(vm: MainViewModel, settings: LauncherSettings) {
    val apps by vm.apps.collectAsState()
    val visible = remember(apps) { apps.filter { !it.isHidden } }
    val tabs = settings.drawerTabs.ifEmpty { defaultDrawerTabs() }
    var renaming by remember { mutableStateOf<String?>(null) }
    var picking by remember { mutableStateOf<String?>(null) }
    var adding by remember { mutableStateOf(false) }
    val tokens = LocalOmniTokens.current

    Note("A tab shows the apps of its categories plus the apps you pick. A tab with nothing chosen shows every app.")
    tabs.forEachIndexed { index, tab ->
        key(tab.id) {
            SectionCard(tab.name) {
                ClickRow("Name", value = tab.name) { renaming = tab.id }
                Text("Categories", color = Color.White, fontSize = 15.sp, modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                ) {
                    AppCategory.entries.forEach { c ->
                        val on = c in tab.categories
                        Text(
                            c.title,
                            color = Color.White,
                            fontSize = 13.sp,
                            maxLines = 1,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (on) tokens.accent.copy(alpha = 0.9f) else Color(0x1FFFFFFF))
                                .clickable {
                                    vm.novaSaveTab(tab.copy(categories = if (on) tab.categories - c else tab.categories + c))
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
                ClickRow("Picked apps", value = "${tab.appKeys.size}") { picking = tab.id }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Pill("Move up", enabled = index > 0) { vm.novaMoveTab(tab.id, -1) }
                    Pill("Move down", enabled = index < tabs.lastIndex) { vm.novaMoveTab(tab.id, 1) }
                    Pill("Delete", enabled = tabs.size > 1) { vm.novaDeleteTab(tab.id) }
                }
            }
        }
    }
    SectionCard {
        ClickRow("Add a tab", "Give it a name and pick its apps") { adding = true }
        ClickRow("Back to the starter tabs", titleColor = Color(0xFFFF6B6B)) {
            vm.updateSettings { it.copy(drawerTabs = defaultDrawerTabs()) }
        }
    }

    val renameTab = tabs.firstOrNull { it.id == renaming }
    if (renameTab != null) {
        NameDialog("Tab name", renameTab.name, onDismiss = { renaming = null }) { name ->
            if (name.isNotBlank()) vm.novaSaveTab(renameTab.copy(name = name))
            renaming = null
        }
    }
    val pickTab = tabs.firstOrNull { it.id == picking }
    if (pickTab != null) {
        MultiAppPickerDialog(
            title = "Apps in ${pickTab.name}",
            apps = visible,
            initial = pickTab.appKeys,
            settings = settings,
            onDismiss = { picking = null },
            onDone = { _, keys ->
                vm.novaSaveTab(pickTab.copy(appKeys = keys))
                picking = null
            }
        )
    }
    if (adding) {
        MultiAppPickerDialog(
            title = "New tab",
            apps = visible,
            initial = emptyList(),
            settings = settings,
            initialName = "New tab",
            onDismiss = { adding = false },
            onDone = { name, keys ->
                vm.novaSaveTab(DrawerTab(LayoutSeeder.newId("tab"), name.ifBlank { "New tab" }, appKeys = keys))
                adding = false
            }
        )
    }
}

// ------------------------------------------------------------------ folders

@Composable
private fun NovaFoldersPage(vm: MainViewModel, settings: LauncherSettings) {
    val nova = settings.novaConfig
    SectionCard("Folder icon") {
        ChoiceRow("Preview", FolderStyle.entries, settings.folderStyle, { it.title }) { v ->
            vm.updateSettings { it.copy(folderStyle = v) }
        }
    }
    SectionCard("Open folder") {
        ChoiceRow("Window", NovaFolderWindow.entries, nova.folderWindow, { it.title }) { v ->
            vm.novaUpdate { it.copy(folderWindow = v) }
        }
        ChoiceRow("Columns", listOf(0, 3, 4, 5), nova.folderColumns, { if (it == 0) "Auto" else "$it" }) { v ->
            vm.novaUpdate { it.copy(folderColumns = v) }
        }
        ChoiceRow("Order of apps", NovaFolderSort.entries, nova.folderSort, { it.title }) { v ->
            vm.novaUpdate { it.copy(folderSort = v) }
        }
        ClickRow("Theme background", value = if (nova.folderBgColor == 0L) "In use" else null) {
            vm.novaUpdate { it.copy(folderBgColor = 0L) }
        }
        SwatchRow("Or a colour", nova.folderBgColor) { c -> vm.novaUpdate { it.copy(folderBgColor = c) } }
        var alpha by remember(nova.folderBgAlpha) { mutableFloatStateOf(nova.folderBgAlpha) }
        SliderRow(
            "Background strength", "${(alpha * 100).toInt()}%", alpha, 0.2f..1f,
            onFinished = { vm.novaUpdate { it.copy(folderBgAlpha = alpha) } }
        ) { alpha = it }
    }
    Note(
        "In an open folder, Edit apps adds or takes out apps. Hold a folder on the desktop for its own look and for " +
            "\"Tap opens first app\": then a tap starts the first app and a swipe up opens the folder."
    )
}

// ------------------------------------------------------------------ labels and badges

@Composable
private fun NovaLookPage(vm: MainViewModel, settings: LauncherSettings) {
    val nova = settings.novaConfig
    SectionCard("Icons") {
        var size by remember(settings.iconSizePercent) { mutableFloatStateOf(settings.iconSizePercent.toFloat()) }
        SliderRow(
            "Icon size", "${size.toInt()}%", size, 70f..140f,
            onFinished = { vm.updateSettings { it.copy(iconSizePercent = size.toInt()) } }
        ) { size = it }
        ChoiceRow("Shape", IconShape.entries, settings.iconShape, { it.title }) { v -> vm.updateSettings { it.copy(iconShape = v) } }
    }
    SectionCard("Labels on the desktop") {
        SwitchRow("Names under icons", settings.showAppLabels) { on -> vm.updateSettings { it.copy(showAppLabels = on) } }
        ChoiceRow("Size", listOf(10, 11, 12, 13, 14), settings.labelSizeSp, { "$it" }) { v ->
            vm.updateSettings { it.copy(labelSizeSp = v) }
        }
        ChoiceRow("Font", NovaLabelFont.entries, nova.labelFont, { it.title }) { v -> vm.novaUpdate { it.copy(labelFont = v) } }
        ChoiceRow("Lines", listOf(1, 2), nova.labelLines.coerceIn(1, 2), { "$it" }) { v -> vm.novaUpdate { it.copy(labelLines = v) } }
        SwatchRow("Colour", nova.labelColor) { c -> vm.novaUpdate { it.copy(labelColor = c) } }
        SwitchRow("Shadow", nova.labelShadow) { on -> vm.novaUpdate { it.copy(labelShadow = on) } }
    }
    SectionCard("Notification badges") {
        ChoiceRow("Style", BadgeStyle.entries, settings.badgeStyle, { it.title }) { v -> vm.updateSettings { it.copy(badgeStyle = v) } }
        ChoiceRow("Corner", NovaCorner.entries, nova.badgeCorner, { it.title }) { v -> vm.novaUpdate { it.copy(badgeCorner = v) } }
        SwatchRow("Colour", nova.badgeColor) { c -> vm.novaUpdate { it.copy(badgeColor = c) } }
    }
    Note("Badges need Notification access, on the Permissions tab of Settings.")
}

// ------------------------------------------------------------------ night mode

@Composable
private fun NovaNightPage(vm: MainViewModel, settings: LauncherSettings) {
    val nova = settings.novaConfig
    SectionCard("Night mode") {
        ChoiceRow("When", NovaNightMode.entries, nova.nightMode, { it.title }) { v -> vm.novaUpdate { it.copy(nightMode = v) } }
    }
    SectionCard("What turns dark at night") {
        SwitchRow("App drawer", nova.nightDrawer, "Off keeps it dark all the time") { on -> vm.novaUpdate { it.copy(nightDrawer = on) } }
        SwitchRow("Folders", nova.nightFolders, "Off keeps them dark all the time") { on -> vm.novaUpdate { it.copy(nightFolders = on) } }
        SwitchRow("Search bar", nova.nightSearchBar, "A light search bar turns dark at night") { on ->
            vm.novaUpdate { it.copy(nightSearchBar = on) }
        }
    }
    Note("By day these panels are light, at night dark. \"Evening to morning\" means 7 in the evening to 7 in the morning.")
}

// ------------------------------------------------------------------ gestures

@Composable
private fun NovaGestureRow(
    id: String,
    title: String,
    settings: LauncherSettings,
    appMap: Map<String, AppEntry>,
    vm: MainViewModel
) {
    val binding = settings.novaBinding(id)
    var open by remember { mutableStateOf(false) }
    var pickingApp by remember { mutableStateOf(false) }
    var pickingShortcutApp by remember { mutableStateOf(false) }
    var shortcutApp by remember { mutableStateOf<AppEntry?>(null) }
    val label = when {
        binding.nova != NovaAction.NONE -> binding.nova.title
        !binding.shortcutId.isNullOrBlank() -> "Shortcut: ${binding.shortcutLabel ?: "App shortcut"}"
        binding.action == GestureAction.OPEN_APP -> appMap[binding.appKey]?.displayName?.let { "Open $it" } ?: "Nothing"
        else -> binding.action.title
    }
    val save: (NovaBinding) -> Unit = { b -> vm.updateSettings { it.withNovaBinding(id, b) } }
    ClickRow(title, value = label) { open = true }
    if (open) {
        val plain = remember { GestureAction.entries.filterNot { it == GestureAction.OPEN_APP } }
        val own = remember { NovaAction.entries.filterNot { it == NovaAction.NONE } }
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(title, fontSize = 18.sp) },
            text = {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(plain, key = { it.name }) { action ->
                        val current = binding.nova == NovaAction.NONE && binding.action == action
                        Text(
                            action.title,
                            fontSize = 15.sp,
                            fontWeight = if (current) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    save(NovaBinding(action = action))
                                    open = false
                                }
                                .padding(horizontal = 8.dp, vertical = 12.dp)
                        )
                    }
                    item(key = "nova_open_app") {
                        Text(
                            "Open an app…",
                            fontSize = 15.sp,
                            fontWeight = if (binding.action == GestureAction.OPEN_APP && binding.shortcutId == null) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    open = false
                                    pickingApp = true
                                }
                                .padding(horizontal = 8.dp, vertical = 12.dp)
                        )
                    }
                    if (vm.canReadShortcuts()) {
                        item(key = "nova_open_shortcut") {
                            Text(
                                "Open a shortcut…",
                                fontSize = 15.sp,
                                fontWeight = if (binding.shortcutId != null) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        open = false
                                        pickingShortcutApp = true
                                    }
                                    .padding(horizontal = 8.dp, vertical = 12.dp)
                            )
                        }
                    }
                    items(own, key = { "nova_${it.name}" }) { action ->
                        Text(
                            action.title,
                            fontSize = 15.sp,
                            fontWeight = if (binding.nova == action) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    save(NovaBinding(nova = action))
                                    open = false
                                }
                                .padding(horizontal = 8.dp, vertical = 12.dp)
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text("Cancel") } }
        )
    }
    if (pickingApp) {
        AppPickerDialog(
            title = title,
            apps = appMap.values.filter { !it.isHidden }.sortedBy { it.displayName.lowercase() },
            vm = vm,
            onDismiss = { pickingApp = false },
            onPick = { app ->
                save(NovaBinding(action = GestureAction.OPEN_APP, appKey = app.key))
                pickingApp = false
            }
        )
    }
    if (pickingShortcutApp) {
        AppPickerDialog(
            title = "Choose app for shortcut",
            apps = appMap.values.filter { !it.isHidden }.sortedBy { it.displayName.lowercase() },
            vm = vm,
            onDismiss = { pickingShortcutApp = false },
            onPick = { app ->
                pickingShortcutApp = false
                shortcutApp = app
            }
        )
    }
    val chosenShortcutApp = shortcutApp
    if (chosenShortcutApp != null) {
        val shortcuts by produceState<List<ShortcutEntry>?>(initialValue = null, chosenShortcutApp.packageName) {
            value = vm.loadShortcuts(chosenShortcutApp)
        }
        AlertDialog(
            onDismissRequest = { shortcutApp = null },
            title = { Text("${chosenShortcutApp.displayName} shortcuts", fontSize = 18.sp) },
            text = {
                when (val list = shortcuts) {
                    null -> Text("Loading shortcuts…", fontSize = 14.sp)
                    emptyList<ShortcutEntry>() -> Text("This app has no pinned shortcuts.", fontSize = 14.sp)
                    else -> LazyColumn(Modifier.heightIn(max = 360.dp)) {
                        items(list, key = { it.id }) { sc ->
                            Text(
                                sc.label,
                                fontSize = 15.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        save(
                                            NovaBinding(
                                                action = GestureAction.OPEN_APP,
                                                shortcutPkg = sc.packageName,
                                                shortcutId = sc.id,
                                                shortcutLabel = sc.label
                                            )
                                        )
                                        shortcutApp = null
                                    }
                                    .padding(horizontal = 8.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { shortcutApp = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun NovaGesturesPage(vm: MainViewModel, settings: LauncherSettings) {
    val appMap by vm.appMap.collectAsState()
    SectionCard("On the home screen") {
        NovaGestures.forEach { (id, title) ->
            key(id) { NovaGestureRow(id, title, settings, appMap, vm) }
        }
    }
    Note(
        "Every gesture can run an action, open one app or do a Nova-only thing such as showing the dock or going to the default page. " +
            "Rotate and pinch need two fingers on empty space."
    )
    Note(
        "On icons: hold an app, then Edit for \"Swipe up on icon\" or \"Swipe down opens\" for a swipe down. " +
            "Hold a folder for \"Tap opens first app\"."
    )
    SectionCard("Needed for lock, screenshot and recent apps") {
        PermissionRows(vm, AllPermissionItems.filter { it.kind == "accessibility" })
    }
}

// ------------------------------------------------------------------ hide apps

@Composable
private fun NovaHidePage(vm: MainViewModel, settings: LauncherSettings) {
    val apps by vm.apps.collectAsState()
    val sorted = remember(apps) { apps.sortedBy { it.displayName.lowercase() } }
    val shape = iconShapeToCompose(settings.iconShape)
    Note("Ticked apps leave the drawer and search. They stay installed and open after the PIN under Hidden apps.")
    SectionCard {
        ClickRow("Open hidden apps", value = "${sorted.count { it.isHidden }}") {
            vm.setSettingsOpen(false)
            vm.requestHiddenVault()
        }
    }
    SectionCard("All apps") {
        sorted.forEach { app ->
            key(app.key) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { vm.toggleAppHidden(app.key) }
                        .padding(horizontal = 16.dp, vertical = 7.dp)
                ) {
                    AppIconImage(app, 34.dp, shape)
                    Spacer(Modifier.width(14.dp))
                    Text(
                        app.displayName, color = Color.White, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Checkbox(checked = app.isHidden, onCheckedChange = null)
                }
            }
        }
    }
}
