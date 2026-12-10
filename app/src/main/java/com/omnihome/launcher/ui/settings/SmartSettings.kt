package com.omnihome.launcher.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.LauncherSettings
import com.omnihome.launcher.data.model.ThemeStyle
import com.omnihome.launcher.ui.components.ChoiceRow
import com.omnihome.launcher.ui.components.ClickRow
import com.omnihome.launcher.ui.components.SectionCard
import com.omnihome.launcher.ui.components.SwitchRow
import com.omnihome.launcher.ui.home.smart.SmartCategoriesDialog
import com.omnihome.launcher.ui.home.smart.SmartClockStyle
import com.omnihome.launcher.ui.home.smart.SmartConfig
import com.omnihome.launcher.ui.home.smart.SmartFavouritesDialog
import com.omnihome.launcher.ui.home.smart.SmartFeedsDialog
import com.omnihome.launcher.ui.home.smart.SmartFoldersDialog
import com.omnihome.launcher.ui.home.smart.SmartHomeLayout
import com.omnihome.launcher.ui.home.smart.SmartOps
import com.omnihome.launcher.ui.home.smart.SmartPage
import com.omnihome.launcher.ui.home.smart.SmartPagesDialog
import com.omnihome.launcher.ui.home.smart.SmartSort

/** Everything in Settings that only the Smart style has. Shown on the Home tab. */
@Composable
fun SmartSettingsSection(vm: MainViewModel, settings: LauncherSettings) {
    val apps by vm.apps.collectAsState()
    val appMap by vm.appMap.collectAsState()
    val cfg = settings.smart
    // 0 nothing, 1 home apps, 2 categories, 3 pages, 4 feeds, 5 home folders, 6 app folders.
    var open by remember { mutableIntStateOf(0) }
    fun set(transform: (SmartConfig) -> SmartConfig) = vm.updateSettings { SmartOps.update(it, transform) }

    SectionCard("Smart home page") {
        ChoiceRow("Favourite apps as", SmartHomeLayout.entries.toList(), cfg.homeLayout, { it.title }) { v -> set { it.copy(homeLayout = v) } }
        if (cfg.homeLayout == SmartHomeLayout.GRID || cfg.homeLayout == SmartHomeLayout.HONEYCOMB) {
            ChoiceRow("Icons in a row", (3..6).toList(), cfg.homeColumns, { "$it" }) { v -> set { it.copy(homeColumns = v) } }
        }
        if (cfg.homeLayout == SmartHomeLayout.GRID || cfg.homeLayout == SmartHomeLayout.ROW || cfg.homeLayout == SmartHomeLayout.HONEYCOMB) {
            SwitchRow("Names under home icons", cfg.homeLabels) { on -> set { it.copy(homeLabels = on) } }
        }
        if (cfg.homeLayout == SmartHomeLayout.ARC) {
            SwitchRow("Arc for the right hand", cfg.arcRightHand, "Off puts it in the left corner") { on -> set { it.copy(arcRightHand = on) } }
        }
        ClickRow(
            "Home apps", "Order, add and remove. Hold an icon on the home page for double tap, folders and reorder.",
            value = "${settings.smartHomeKeys.size}"
        ) { open = 1 }
        ClickRow(
            "Home folders", "Create, rename and edit folders on the home page",
            value = "${cfg.homeFolders.size}"
        ) { open = 5 }
        SwitchRow("Lock the home page", cfg.lockHome, "Holding an icon no longer opens its menu") { on -> set { it.copy(lockHome = on) } }
        SwitchRow("Search bar", cfg.showSearchBar) { on -> set { it.copy(showSearchBar = on) } }
    }

    SectionCard("Clock and info on the home page") {
        SwitchRow("Clock", cfg.showClock) { on -> set { it.copy(showClock = on) } }
        if (cfg.showClock) {
            ChoiceRow("Clock look", SmartClockStyle.entries.toList(), cfg.clockStyle, { it.title }) { v -> set { it.copy(clockStyle = v) } }
        }
        SwitchRow("Date", cfg.showDate) { on -> set { it.copy(showDate = on) } }
        SwitchRow("Weather", cfg.showWeather, "Tap it on the home page for the forecast") { on -> set { it.copy(showWeather = on) } }
        SwitchRow("Next calendar event", cfg.showEvent) { on -> set { it.copy(showEvent = on) } }
        SwitchRow("Next alarm", cfg.showAlarm) { on -> set { it.copy(showAlarm = on) } }
        SwitchRow("Battery", cfg.showBattery) { on -> set { it.copy(showBattery = on) } }
        SwitchRow("Music controls while something plays", cfg.showMedia) { on -> set { it.copy(showMedia = on) } }
    }

    SectionCard("App page") {
        SwitchRow(
            "Category bar at the bottom", settings.smartCategoryBarBottom,
            "Off puts it on the side"
        ) { on -> vm.updateSettings { it.copy(smartCategoryBarBottom = on) } }
        if (!settings.smartCategoryBarBottom) {
            SwitchRow("Side bar on the right", cfg.categoryBarRight) { on -> set { it.copy(categoryBarRight = on) } }
        } else {
            SwitchRow("Category names in the bar", cfg.categoryNames) { on -> set { it.copy(categoryNames = on) } }
        }
        SwitchRow("Apps as a list", cfg.appPageList) { on -> set { it.copy(appPageList = on) } }
        if (!cfg.appPageList) {
            SwitchRow("Names under app icons", cfg.appPageLabels) { on -> set { it.copy(appPageLabels = on) } }
        }
        ChoiceRow("Sort apps by", SmartSort.entries.toList(), cfg.defaultSort, { it.title }) { v -> set { it.copy(defaultSort = v) } }
        ClickRow(
            "Categories", "Add, rename, reorder, choose apps. Each one can have its own sorting.",
            value = "${SmartOps.categories(cfg).size}"
        ) { open = 2 }
        ClickRow(
            "App folders", "Group apps into folders shown on the All apps page",
            value = "${cfg.drawerFolders.size}"
        ) { open = 6 }
    }

    SectionCard("Pages") {
        ClickRow("Page manager", "Turn pages on or off and change their order", value = "${SmartOps.pages(cfg).size}") { open = 3 }
        ChoiceRow("Widget pages", (1..4).toList(), cfg.widgetPageCount.coerceIn(1, 4), { "$it" }) { v ->
            set { it.copy(widgetPageCount = v) }
        }
        ClickRow(
            "News feeds",
            if (SmartPage.FEED in cfg.pages) "Sites the news page reads" else "Turn on the news page in the page manager to see them",
            value = "${cfg.feeds.size}"
        ) { open = 4 }
    }

    SectionCard("Ambient theme") {
        val ambient = settings.themeStyle == ThemeStyle.MATERIAL_YOU && settings.accentOverrideHex == null
        SwitchRow("Colours from the wallpaper", ambient, "Panels and highlights follow your wallpaper") { on ->
            vm.updateSettings {
                if (on) it.copy(themeStyle = ThemeStyle.MATERIAL_YOU, accentOverrideHex = null)
                else it.copy(themeStyle = ThemeStyle.IOS_GLASS)
            }
        }
        SwitchRow("Ultra immersive mode", settings.ultraImmersiveMode, "Hides the status and navigation bars") { on ->
            vm.updateSettings { it.copy(ultraImmersiveMode = on) }
        }
    }

    when (open) {
        1 -> SmartFavouritesDialog(vm, settings, appMap) { open = 0 }
        2 -> SmartCategoriesDialog(vm, settings, apps) { open = 0 }
        3 -> SmartPagesDialog(vm, settings) { open = 0 }
        4 -> SmartFeedsDialog(vm, settings) { open = 0 }
        5 -> SmartFoldersDialog(vm, settings, apps, isHome = true) { open = 0 }
        6 -> SmartFoldersDialog(vm, settings, apps, isHome = false) { open = 0 }
    }
}
