package com.omnihome.launcher.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class ThemeAppearance(val title: String) {
    AUTO("Auto"),
    LIGHT("Light"),
    DARK("Dark")
}

@Serializable
enum class IconLookStyle(val title: String) {
    ORIGINAL("Original"),
    MONOCHROME("Themed"),
    TINTED("Tinted"),
    CLEAR_GLASS("Clear glass")
}

@Serializable
enum class WebSearchEngine(val title: String, val urlTemplate: String) {
    GOOGLE("Google", "https://www.google.com/search?q=%s"),
    DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com/?q=%s"),
    BING("Bing", "https://www.bing.com/search?q=%s"),
    BRAVE("Brave Search", "https://search.brave.com/search?q=%s"),
    STARTPAGE("Startpage", "https://www.startpage.com/do/search?q=%s"),
    ECOSIA("Ecosia", "https://www.ecosia.org/search?q=%s")
}

@Serializable
data class AtomicCardConfig(
    val appKey: String,
    val widgetKind: ReadyWidgetKind? = null
)

@Serializable
enum class EdgePanelSide(val title: String) {
    LEFT("Left"),
    RIGHT("Right")
}

@Serializable
data class EdgeContact(
    val id: String,
    val name: String,
    val phoneNumber: String
)

@Serializable
data class EdgePanelConfig(
    val enabled: Boolean = false,
    val side: EdgePanelSide = EdgePanelSide.RIGHT,
    val handleYFraction: Float = 0.42f,
    val handleHeightDp: Int = 96,
    val handleWidthDp: Int = 18,
    val colorHex: Long = 0xFFFFFFFF,
    val alpha: Float = 0.45f,
    val panelAlpha: Float = 0.90f,
    val appKeys: List<String> = emptyList(),
    val contacts: List<EdgeContact> = emptyList(),
    val shortcutApps: List<String> = emptyList()
)

@Serializable
enum class DayNightSwitchMode(val title: String) {
    SUN("Sunrise & sunset"),
    SCHEDULE("Custom hours")
}

@Serializable
data class DayNightWallpaperConfig(
    val enabled: Boolean = false,
    val mode: DayNightSwitchMode = DayNightSwitchMode.SUN,
    val dayPresetId: String = "sky",
    val nightPresetId: String = "midnight",
    val dayPhotoUri: String? = null,
    val nightPhotoUri: String? = null,
    val dayStartMinute: Int = 7 * 60,
    val nightStartMinute: Int = 19 * 60
)

@Serializable
data class WallpaperSlideshowConfig(
    val enabled: Boolean = false,
    val intervalMinutes: Int = 60,
    val onUnlock: Boolean = false,
    val uris: List<String> = emptyList(),
    val currentIndex: Int = 0,
    val lastChangedAt: Long = 0L
)

@Serializable
data class LookConfig(
    val appearance: ThemeAppearance = ThemeAppearance.DARK,
    val iconLook: IconLookStyle = IconLookStyle.ORIGINAL,
    val launcherFont: WidgetFont = WidgetFont.DEFAULT,
    val liquidGlass: Boolean = true,
    val wallpaperSetId: String? = null,
    val dayNightWallpaper: DayNightWallpaperConfig = DayNightWallpaperConfig(),
    val perPageWallpapersEnabled: Boolean = false,
    val pageWallpapers: Map<Int, String> = emptyMap(),
    val hiddenHomePages: List<Int> = emptyList(),
    val lockClockStyle: Int = 0,
    val lockPhotoUri: String? = null,
    val slideshow: WallpaperSlideshowConfig = WallpaperSlideshowConfig()
)

@Serializable
enum class RoutineTriggerType(val title: String) {
    TIME_RANGE("Time of day"),
    DAYS("Days of week"),
    EARPHONES("Earphones / Bluetooth audio")
}

@Serializable
data class LauncherRoutine(
    val id: String,
    val name: String,
    val enabled: Boolean = true,
    val trigger: RoutineTriggerType = RoutineTriggerType.TIME_RANGE,
    val startMinute: Int = 9 * 60,
    val endMinute: Int = 18 * 60,
    val days: List<Int> = emptyList(),
    val targetLayoutId: String? = null,
    val targetHomeMode: HomeMode? = null,
    val targetWallpaperSetId: String? = null,
    val targetThemeStyle: ThemeStyle? = null,
    val allowedHomePages: List<Int> = emptyList()
)

@Serializable
data class SavedHomeLayout(
    val id: String,
    val name: String,
    val homeMode: HomeMode = HomeMode.GRID,
    val nova: DesktopLayout = DesktopLayout(),
    val ios: DesktopLayout = DesktopLayout(),
    val smartHomeKeys: List<String> = emptyList(),
    val niagaraFavorites: List<String> = emptyList(),
    val folders: List<HomeFolder> = emptyList(),
    val widgets: List<WidgetInstance> = emptyList(),
    val selectedWallpaperPresetId: String = "aurora_obsidian",
    val themeStyle: ThemeStyle = ThemeStyle.IOS_GLASS,
    val savedAt: Long = 0L
)