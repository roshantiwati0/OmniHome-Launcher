package com.omnihome.launcher.ui.home.smart

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import com.omnihome.launcher.data.model.AppCategory
import com.omnihome.launcher.data.model.AppEntry
import com.omnihome.launcher.data.model.HomeFolder
import com.omnihome.launcher.data.model.LauncherSettings
import com.omnihome.launcher.data.model.LayoutSeeder
import com.omnihome.launcher.data.model.ReadyWidgetKind
import com.omnihome.launcher.data.model.WidgetInstance
import kotlinx.serialization.Serializable

/** How the favourite apps are arranged on the Smart home page. */
@Serializable
enum class SmartHomeLayout(val title: String) {
    GRID("Grid"),
    FLOWER("Flower"),
    ARC("Arc"),
    ROW("One row"),
    HONEYCOMB("Honeycomb")
}

@Serializable
enum class SmartSort(val title: String) {
    NAME("Name"),
    MOST_USED("Most used"),
    LAST_USED("Recently used"),
    NEWEST("Newest first"),
    COLOR("Icon colour"),
    MANUAL("Own order")
}

@Serializable
enum class SmartPage(val title: String, val subtitle: String) {
    WIDGETS("Widget page", "Your widgets, one under another"),
    HOME("Home", "Clock and favourite apps"),
    APPS("App page", "All apps, sorted into categories"),
    FEED("News page", "Headlines from the feeds you add"),
    SEARCH("Search", "Quick search page")
}

@Serializable
enum class SmartClockStyle(val title: String) {
    LIGHT("Light"),
    BOLD("Bold"),
    STACKED("Stacked"),
    SMALL("Small")
}

/** One tab of the app page. Built-in ones use the name of an [AppCategory] as id. */
@Serializable
data class SmartCategory(
    val id: String,
    val name: String,
    val icon: String = "",
    val sort: SmartSort? = null
)

@Serializable
data class SmartFeed(
    val url: String,
    val title: String = ""
)

/** Everything only the Smart style needs to remember. */
@Serializable
data class SmartConfig(
    val homeLayout: SmartHomeLayout = SmartHomeLayout.GRID,
    val homeColumns: Int = 4,
    val homeLabels: Boolean = false,
    val arcRightHand: Boolean = true,
    val lockHome: Boolean = false,
    val showClock: Boolean = true,
    val clockStyle: SmartClockStyle = SmartClockStyle.LIGHT,
    val showDate: Boolean = true,
    val showWeather: Boolean = true,
    val showEvent: Boolean = true,
    val showAlarm: Boolean = true,
    val showBattery: Boolean = false,
    val showMedia: Boolean = true,
    val showSearchBar: Boolean = true,
    /** App key to the app a double tap on its home icon opens. */
    val doubleTap: Map<String, String> = emptyMap(),
    /** App key to the id of the widget a swipe up on its home icon shows. */
    val popupWidgets: Map<String, String> = emptyMap(),
    /** Empty means the automatic categories. */
    val categories: List<SmartCategory> = emptyList(),
    /** App key to category id, for apps the user moved by hand. */
    val appCategories: Map<String, String> = emptyMap(),
    val defaultSort: SmartSort = SmartSort.NAME,
    val categoryBarRight: Boolean = false,
    val categoryNames: Boolean = false,
    val appPageList: Boolean = false,
    val appPageLabels: Boolean = true,
    val pages: List<SmartPage> = listOf(SmartPage.WIDGETS, SmartPage.HOME, SmartPage.APPS),
    val feeds: List<SmartFeed> = emptyList(),
    val manualOrder: List<String> = emptyList(),
    val widgetPageCount: Int = 1,
    val widgetHeights: Map<String, Int> = emptyMap(),
    val homeFolders: List<HomeFolder> = emptyList(),
    val drawerFolders: List<HomeFolder> = emptyList()
)

/** Pure helpers that read or change the Smart part of the settings. */
object SmartOps {

    fun defaultCategories(): List<SmartCategory> = AppCategory.entries.map { SmartCategory(it.name, it.title) }

    fun categories(cfg: SmartConfig): List<SmartCategory> = cfg.categories.ifEmpty { defaultCategories() }

    fun isBuiltIn(id: String): Boolean = AppCategory.entries.any { it.name == id }

    /** The category an app shows under. Apps of a deleted category fall back to their automatic one. */
    fun categoryIdOf(app: AppEntry, cfg: SmartConfig, validIds: Set<String>): String {
        val chosen = cfg.appCategories[app.key]
        if (chosen != null && chosen in validIds) return chosen
        return app.category.name
    }

    /** Home is always there and the app page too, so the drawer gesture has somewhere to go. */
    fun pages(cfg: SmartConfig): List<SmartPage> {
        val out = cfg.pages.distinct().toMutableList()
        if (SmartPage.HOME !in out) out.add(SmartPage.HOME)
        if (SmartPage.APPS !in out) out.add(SmartPage.APPS)
        return out
    }

    fun update(s: LauncherSettings, transform: (SmartConfig) -> SmartConfig): LauncherSettings =
        s.copy(smart = transform(s.smart))

    fun saveCategory(cfg: SmartConfig, category: SmartCategory): SmartConfig {
        val list = categories(cfg)
        return if (list.any { it.id == category.id }) cfg.copy(categories = list.map { if (it.id == category.id) category else it })
        else cfg.copy(categories = list + category)
    }

    fun deleteCategory(cfg: SmartConfig, id: String): SmartConfig {
        val list = categories(cfg).filterNot { it.id == id }
        return cfg.copy(
            // an empty list would bring every automatic category back
            categories = list.ifEmpty { listOf(SmartCategory(AppCategory.OTHER.name, AppCategory.OTHER.title)) },
            appCategories = cfg.appCategories.filterValues { it != id }
        )
    }

    fun moveCategory(cfg: SmartConfig, id: String, delta: Int): SmartConfig {
        val list = categories(cfg).toMutableList()
        val i = list.indexOfFirst { it.id == id }
        val j = i + delta
        if (i < 0 || j < 0 || j >= list.size) return cfg
        val item = list.removeAt(i)
        list.add(j, item)
        return cfg.copy(categories = list)
    }

    fun setAppCategory(cfg: SmartConfig, appKey: String, categoryId: String?): SmartConfig =
        if (categoryId == null) cfg.copy(appCategories = cfg.appCategories - appKey)
        else cfg.copy(appCategories = cfg.appCategories + (appKey to categoryId))

    fun movePage(cfg: SmartConfig, page: SmartPage, delta: Int): SmartConfig {
        val list = pages(cfg).toMutableList()
        val i = list.indexOf(page)
        val j = i + delta
        if (i < 0 || j < 0 || j >= list.size) return cfg
        list.removeAt(i)
        list.add(j, page)
        return cfg.copy(pages = list)
    }

    fun setPageEnabled(cfg: SmartConfig, page: SmartPage, on: Boolean): SmartConfig {
        val list = pages(cfg)
        return when {
            on && page !in list -> cfg.copy(pages = if (page == SmartPage.WIDGETS) listOf(page) + list else list + page)
            !on && page != SmartPage.HOME && page != SmartPage.APPS -> cfg.copy(pages = list - page)
            else -> cfg
        }
    }

    /** Gives an app a popup widget of a built-in kind. A widget it had before is thrown away. */
    fun setPopupReadyWidget(s: LauncherSettings, appKey: String, kind: ReadyWidgetKind): LauncherSettings {
        val cleared = clearPopupWidget(s, appKey)
        val widget = WidgetInstance(id = LayoutSeeder.newId("w"), readyKind = kind)
        return cleared.copy(
            widgets = cleared.widgets + widget,
            smart = cleared.smart.copy(popupWidgets = cleared.smart.popupWidgets + (appKey to widget.id))
        )
    }

    /** Takes a widget off the widget page and hangs it on an app icon instead. */
    fun setPopupFromWidgetPage(s: LauncherSettings, appKey: String, widgetId: String): LauncherSettings {
        if (s.widgets.none { it.id == widgetId }) return s
        val cleared = clearPopupWidget(s, appKey)
        return cleared.copy(
            smartWidgetIds = cleared.smartWidgetIds - widgetId,
            smart = cleared.smart.copy(popupWidgets = cleared.smart.popupWidgets + (appKey to widgetId))
        )
    }

    /** Built-in popup widgets are deleted. A widget of another app goes back to the widget page so it is not lost. */
    fun clearPopupWidget(s: LauncherSettings, appKey: String): LauncherSettings {
        val id = s.smart.popupWidgets[appKey] ?: return s
        val widget = s.widgets.firstOrNull { it.id == id }
        val smart = s.smart.copy(popupWidgets = s.smart.popupWidgets - appKey)
        return when {
            widget == null -> s.copy(smart = smart)
            widget.appWidgetId != null || widget.widgyId != null ->
                s.copy(smart = smart, smartWidgetIds = (s.smartWidgetIds + id).distinct())
            else -> s.copy(smart = smart, widgets = s.widgets.filterNot { it.id == id })
        }
    }

    fun sortApps(
        apps: List<AppEntry>,
        sort: SmartSort,
        hues: Map<String, Float>,
        manualOrder: List<String> = emptyList()
    ): List<AppEntry> = when (sort) {
        SmartSort.NAME -> apps.sortedBy { it.displayName.lowercase() }
        SmartSort.MOST_USED -> apps.sortedWith(compareByDescending<AppEntry> { it.usageScore }.thenBy { it.displayName.lowercase() })
        SmartSort.LAST_USED -> apps.sortedWith(compareByDescending<AppEntry> { it.lastUsed }.thenBy { it.displayName.lowercase() })
        SmartSort.NEWEST -> apps.sortedWith(compareByDescending<AppEntry> { it.firstInstallTime }.thenBy { it.displayName.lowercase() })
        SmartSort.COLOR -> apps.sortedWith(compareBy<AppEntry> { hues[it.key] ?: 999f }.thenBy { it.displayName.lowercase() })
        SmartSort.MANUAL -> {
            val rank = manualOrder.withIndex().associate { it.value to it.index }
            apps.sortedWith(compareBy<AppEntry> { rank[it.key] ?: Int.MAX_VALUE }.thenBy { it.displayName.lowercase() })
        }
    }

    /**
     * A number to sort icons by colour: 0..360 is the hue of colourful icons,
     * 400 and up are the grey ones from dark to light. Call it off the main thread.
     */
    fun iconHue(app: AppEntry): Float {
        val source = app.icon ?: return 999f
        return runCatching {
            var bmp = source.asAndroidBitmap()
            if (bmp.config == Bitmap.Config.HARDWARE) bmp = bmp.copy(Bitmap.Config.ARGB_8888, false)
            val small = Bitmap.createScaledBitmap(bmp, 8, 8, true)
            var r = 0L
            var g = 0L
            var b = 0L
            var n = 0L
            for (y in 0 until 8) {
                for (x in 0 until 8) {
                    val p = small.getPixel(x, y)
                    if (android.graphics.Color.alpha(p) > 120) {
                        r += android.graphics.Color.red(p)
                        g += android.graphics.Color.green(p)
                        b += android.graphics.Color.blue(p)
                        n++
                    }
                }
            }
            if (n == 0L) return@runCatching 999f
            val hsv = FloatArray(3)
            android.graphics.Color.RGBToHSV((r / n).toInt(), (g / n).toInt(), (b / n).toInt(), hsv)
            if (hsv[1] < 0.16f) 400f + hsv[2] * 100f else hsv[0]
        }.getOrDefault(999f)
    }
}
