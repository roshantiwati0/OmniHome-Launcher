package com.omnihome.launcher.data.model

import androidx.compose.ui.graphics.ImageBitmap
import com.omnihome.launcher.ui.components.MotionConfig
import com.omnihome.launcher.ui.workbench.WorkbenchSet
import kotlinx.serialization.Serializable

@Serializable
enum class HomeMode(val title: String, val subtitle: String) {
    GRID("Nova", "Desktop grid, dock, app drawer, folders, drag & drop, gestures"),
    SMART("Smart", "Clean home, app page sorted by category, smart search"),
    WAVE("Wave", "One-hand favourites list, A-Z wave, inline notifications"),
    IOS("iOS", "iPhone pages, App Library, Spotlight, jiggle mode, Control Center")
}

@Serializable
enum class ThemeStyle(val title: String) {
    IOS_GLASS("Frosted Glass"),
    AMOLED_DARK("AMOLED Black"),
    MINIMAL_MATTE("Minimal Matte"),
    MATERIAL_YOU("Wallpaper Colors")
}

@Serializable
enum class IconShape(val title: String) {
    SQUIRCLE("Squircle"),
    CIRCLE("Circle"),
    TEARDROP("Teardrop"),
    ROUNDED("Rounded Square"),
    SQUARE("Square")
}

@Serializable
enum class DrawerStyle(val title: String) {
    VERTICAL("Vertical"),
    HORIZONTAL("Horizontal"),
    LIST("List"),
    CATEGORIES("Categories")
}

@Serializable
enum class FolderStyle(val title: String) {
    GRID("Grid"),
    STACK("Stack"),
    FAN("Fan"),
    IOS_BLUR("iOS")
}

@Serializable
enum class BadgeStyle(val title: String) {
    NUMERIC("Number"),
    DOT("Dot"),
    NONE("Off")
}

@Serializable
enum class GestureAction(val title: String) {
    NONE("Nothing"),
    OPEN_DRAWER("App drawer"),
    OPEN_SEARCH("Search"),
    OPEN_CONTROL_CENTER("Control Center"),
    LOCK_SCREEN("Lock screen"),
    NOTIFICATION_SHADE("Notifications"),
    QUICK_SETTINGS("Quick settings"),
    RECENT_APPS("Recent apps"),
    SCREENSHOT("Screenshot"),
    SWITCH_MODE("Switch launcher style"),
    OPEN_STUDIO("Widget studio"),
    OPEN_SETTINGS("OmniHome settings"),
    TOGGLE_TORCH("Flashlight"),
    HOME_MENU("Home menu"),
    OPEN_APP("Open an app"),
    OPEN_WORKBENCH("Workbench"),
    OPEN_LOCK_PAGE("Lock-style page"),
    ONE_HAND_MODE("One-hand mode")
}

@Serializable
enum class AppCategory(val title: String, val iosTitle: String) {
    COMMUNICATION("Communication", "Social"),
    SOCIAL("Social", "Social"),
    INTERNET("Internet", "Information & Reading"),
    MEDIA("Media", "Entertainment"),
    GAMES("Games", "Games"),
    FINANCE("Finance", "Productivity & Finance"),
    SHOPPING("Shopping", "Shopping & Food"),
    PRODUCTIVITY("Productivity", "Productivity & Finance"),
    UTILITIES("Utility", "Utilities"),
    SETTINGS("Settings", "Utilities"),
    OTHER("Other", "Other")
}

const val OMNI_SETTINGS_ACTIVITY = "com.omnihome.launcher.OmniSettingsVirtual"

/** Runtime view of one launchable activity plus what the user changed about it. */
data class AppEntry(
    val packageName: String,
    val activityName: String,
    val label: String,
    val customLabel: String? = null,
    val category: AppCategory = AppCategory.OTHER,
    /** Square, full-bleed bitmap. Clip it with the chosen icon shape unless [iconPreShaped]. */
    val icon: ImageBitmap? = null,
    val iconPreShaped: Boolean = false,
    val isSystemApp: Boolean = false,
    val firstInstallTime: Long = 0L,
    val isHidden: Boolean = false,
    val isLocked: Boolean = false,
    val badgeCount: Int = 0,
    val latestNotificationTitle: String? = null,
    val latestNotificationText: String? = null,
    val swipeUpKey: String? = null,
    val usageScore: Int = 0,
    val lastUsed: Long = 0L,
    val monochromeIcon: ImageBitmap? = null,
    val userSerialNumber: Long = 0L,
    val isWorkProfile: Boolean = false
) {
    /** Unique per launcher activity. A package can have several. */
    val key: String get() = if (isWorkProfile) "$packageName/$activityName#w$userSerialNumber" else "$packageName/$activityName"
    val displayName: String
        get() = customLabel?.takeIf { it.isNotBlank() } ?: label
    val isVirtualSettings: Boolean
        get() = activityName == OMNI_SETTINGS_ACTIVITY
}

@Serializable
data class AppOverride(
    val key: String,
    val customLabel: String? = null,
    val customCategory: AppCategory? = null,
    val customIconUri: String? = null,
    val isHidden: Boolean = false,
    val isLocked: Boolean = false,
    val swipeUpKey: String? = null,
    val usageScore: Int = 0,
    val lastUsed: Long = 0L
)

data class ShortcutEntry(
    val packageName: String,
    val id: String,
    val label: String,
    val icon: ImageBitmap?
)

@Serializable
data class HomeFolder(
    val id: String,
    val name: String,
    val appKeys: List<String>,
    val style: FolderStyle? = null
)

// ---------------------------------------------------------------- desktop grid

@Serializable
enum class GridItemType { APP, FOLDER, WIDGET, WORKBENCH_SET }

const val DOCK_PAGE = -1

/**
 * One thing placed on a desktop page or in the dock.
 * [col]/[row] are in cells and may be half values when subgrid positioning is on.
 */
@Serializable
data class GridItem(
    val id: String,
    val type: GridItemType,
    val ref: String,
    val page: Int = 0,
    val col: Float = 0f,
    val row: Float = 0f,
    val spanX: Int = 1,
    val spanY: Int = 1
)

@Serializable
data class DesktopLayout(
    val columns: Int = 4,
    val rows: Int = 6,
    val dockColumns: Int = 4,
    val pageCount: Int = 1,
    val items: List<GridItem> = emptyList(),
    val seeded: Boolean = false
) {
    val dockItems: List<GridItem> get() = items.filter { it.page == DOCK_PAGE }.sortedBy { it.col }
    fun pageItems(page: Int): List<GridItem> = items.filter { it.page == page }
}

// ---------------------------------------------------------------------- widgets

@Serializable
enum class ReadyWidgetKind(val title: String, val category: String) {
    SEARCH_BAR("Search bar", "Search"),
    DIGITAL_CLOCK("Digital clock", "Clock"),
    FLIP_CLOCK("Flip clock", "Clock"),
    ANALOG_CLOCK("Analog clock", "Clock"),
    WORD_CLOCK("Word clock", "Clock"),
    WORLD_CLOCK("World clock", "Clock"),
    DATE("Date", "Calendar"),
    MONTH_CALENDAR("Month calendar", "Calendar"),
    CALENDAR_COUNTDOWN("Countdown", "Calendar"),
    NEXT_EVENT("Next event", "Calendar"),
    WEATHER_HOURLY("Weather", "Weather"),
    WEATHER_WEEK("Weather week", "Weather"),
    DUAL_BATTERY("Batteries", "Battery"),
    STEP_RINGS("Steps", "Health"),
    MUSIC_VISUALIZER("Now playing", "Media"),
    PHOTO_SLIDESHOW("Photo", "Photo"),
    SYSTEM_MONITOR("RAM & storage", "System"),
    NOTES_TODO("To-do", "Productivity"),
    NOTE("Note", "Productivity"),
    QUOTE("Quote", "Text"),
    SUN_TIMES("Sunrise & sunset", "Astronomy"),
    MOON_PHASE("Moon phase", "Astronomy"),
    WEATHER_DETAILS("Weather details", "Weather"),
    AGENDA("Agenda", "Calendar"),
    TIME_PROGRESS("Day & year progress", "Calendar"),
    ACTIVITY_RINGS("Activity rings", "Health"),
    CUSTOM_TEXT("Custom text", "Text"),
    BLANK("Blank space", "Layout")
}

@Serializable
enum class WidgetBackground(val title: String) {
    GLASS("Glass"),
    SOLID("Colour"),
    GRADIENT("Gradient"),
    PHOTO("Photo"),
    CLEAR("Clear")
}

@Serializable
enum class WidgetFont(val title: String) {
    DEFAULT("Default"),
    ROUNDED("Rounded"),
    SERIF("Serif"),
    MONO("Mono"),
    CONDENSED("Condensed"),
    CURSIVE("Script"),
    LIGHT("Light"),
    THIN("Thin"),
    BLACK("Heavy"),
    CASUAL("Casual"),
    SMALL_CAPS("Small caps"),
    SERIF_MONO("Typewriter"),
    DOT_MATRIX("Dot Matrix")
}

@Serializable
data class WidgetStyle(
    val background: WidgetBackground = WidgetBackground.GLASS,
    val colorA: Long = 0xFF1C1F2E,
    val colorB: Long = 0xFF4338CA,
    val textColor: Long = 0xFFFFFFFF,
    val accentColor: Long = 0xFF22D3EE,
    val font: WidgetFont = WidgetFont.DEFAULT,
    val opacity: Float = 1f,
    val backgroundPhotoUri: String? = null,
    val cornerRadiusDp: Float = 22f,
    val borderWidthDp: Float = 0f,
    val borderColor: Long = 0xFFFFFFFF,
    /** Direction of the gradient in degrees, 0 = left to right, 90 = top to bottom. */
    val gradientAngle: Int = 45,
    /** How much a background photo is darkened so text stays readable. */
    val photoDim: Float = 0.28f,
    val photoBlurDp: Float = 0f,
    /** Colour wash laid over the background. 0 strength means off. */
    val tintColor: Long = 0xFF0A84FF,
    val tintStrength: Float = 0f,
    val textScale: Float = 1f,
    val textShadow: Boolean = false,
    val textAlign: WidgyTextAlign = WidgyTextAlign.CENTER,
    val photoFilter: String = "none",
    val photoAlign: String = "center"
)

/** A second design that replaces a built-in widget between two times of the day. */
@Serializable
data class TimedWidgetRule(
    val id: String,
    /** Minutes after midnight. When end is before start the rule runs over midnight. */
    val startMinute: Int = 22 * 60,
    val endMinute: Int = 7 * 60,
    /** 1 = Monday … 7 = Sunday. Empty means every day. */
    val days: List<Int> = emptyList(),
    val enabled: Boolean = true,
    val widget: WidgetInstance,
    /** "time", "rain", "clear", "cloudy", "cold", "hot" */
    val weatherRule: String = "time"
)

@Serializable
data class WidgetInstance(
    val id: String,
    val readyKind: ReadyWidgetKind? = null,
    val widgyId: String? = null,
    val appWidgetId: Int? = null,
    val style: WidgetStyle = WidgetStyle(),
    val photoUris: List<String> = emptyList(),
    val text: String = "",
    val title: String = "",
    val targetEpochDay: Long = 0L,
    val timeZoneIds: List<String> = emptyList(),
    /** Which of the kind's designs to draw, for example the analog clock face. */
    val variant: Int = 0,
    /** Small per-widget choices such as "seconds", "unit" or "goal". */
    val options: Map<String, String> = emptyMap(),
    val tapAction: GestureAction = GestureAction.NONE,
    val tapPackage: String? = null,
    val timedRules: List<TimedWidgetRule> = emptyList(),
    val tapUrl: String = "",
    val tapShortcutPkg: String? = null,
    val tapShortcutId: String? = null
)

@Serializable
enum class WidgyBackgroundStyle(val title: String) {
    GLASS("Frosted Glass"),
    TRANSPARENT_CROP("Transparent"),
    SOLID("Solid"),
    GRADIENT("Gradient"),
    PHOTO("Photo")
}

@Serializable
enum class WidgyLayerType(val title: String) {
    TEXT("Text"),
    SHAPE("Shape"),
    RING_PROGRESS("Ring"),
    BAR_PROGRESS("Bar"),
    ANALOG_CLOCK("Clock"),
    BAR_CHART("Chart"),
    PHOTO("Photo"),
    ICON("Icon"),
    ARC_PROGRESS("Arc"),
    TAP_AREA("Tap area")
}

@Serializable
enum class WidgyShape(val title: String) {
    RECTANGLE("Rectangle"),
    ELLIPSE("Ellipse"),
    LINE("Line"),
    TRIANGLE("Triangle"),
    POLYGON("Polygon"),
    STAR("Star")
}

@Serializable
enum class WidgyTextAlign(val title: String) {
    LEFT("Left"),
    CENTER("Centre"),
    RIGHT("Right")
}

@Serializable
enum class WidgyTextCase(val title: String) {
    AS_TYPED("As typed"),
    UPPER("UPPER"),
    LOWER("lower")
}

@Serializable
enum class WidgyChartSource(val title: String) {
    HOURLY_TEMP("Next hours"),
    DAILY_MAX("Daily high"),
    DAILY_MIN("Daily low"),
    STEPS_WEEK("Steps (7 days)")
}

@Serializable
enum class WidgyChartStyle(val title: String) {
    BARS("Bars"),
    LINE("Line"),
    AREA("Filled line")
}

@Serializable
enum class WidgyPhotoSource(val title: String) {
    FILE("My photo"),
    ALBUM_ART("Album art")
}

@Serializable
enum class WidgyTapExtra(val title: String) {
    NONE("Launcher action"),
    LINK("Open a link"),
    MEDIA_PLAY_PAUSE("Play / pause"),
    MEDIA_NEXT("Next song"),
    MEDIA_PREVIOUS("Previous song")
}

@Serializable
enum class WidgyCondition(val title: String) {
    ALWAYS("Always"),
    CHARGING("Charging"),
    NOT_CHARGING("Not charging"),
    BATTERY_LOW("Battery 20% or less"),
    MUSIC_PLAYING("Music playing"),
    MUSIC_STOPPED("Music not playing"),
    DAYTIME("Day (6am-6pm)"),
    NIGHT("Night"),
    WIFI_ON("Wi-Fi on"),
    WIFI_OFF("Wi-Fi off"),
    HAS_EVENT("Has a next event"),
    WEATHER_READY("Weather loaded")
}

@Serializable
enum class WidgyBlend(val title: String) {
    NORMAL("Normal"),
    MULTIPLY("Multiply"),
    SCREEN("Screen"),
    OVERLAY("Overlay"),
    ADD("Add"),
    DARKEN("Darken"),
    LIGHTEN("Lighten"),
    DIFFERENCE("Difference")
}

@Serializable
data class WidgyLayer(
    val id: String,
    val name: String,
    val type: WidgyLayerType,
    val visible: Boolean = true,
    val xFraction: Float = 0.5f,
    val yFraction: Float = 0.5f,
    val widthFraction: Float = 0.4f,
    val heightFraction: Float = 0.25f,
    val text: String = "{time}",
    val fontSizeSp: Float = 22f,
    val font: WidgetFont = WidgetFont.DEFAULT,
    val bold: Boolean = true,
    val colorHex: Long = 0xFFFFFFFF,
    val accentHex: Long = 0xFF22D3EE,
    val cornerRadiusDp: Float = 14f,
    val rotation: Float = 0f,
    val opacity: Float = 1f,
    val photoUri: String? = null,
    val progressDataTag: String = "{battery}",
    val tapAction: GestureAction = GestureAction.NONE,
    val tapPackage: String? = null,
    // added for the full studio; every field has a default so older saved designs still load
    val locked: Boolean = false,
    val groupId: String? = null,
    val shape: WidgyShape = WidgyShape.RECTANGLE,
    val shapeSides: Int = 5,
    val starInset: Float = 0.45f,
    val gradientEndHex: Long? = null,
    val gradientAngle: Float = 0f,
    val strokeWidthDp: Float = 0f,
    val strokeHex: Long = 0xFFFFFFFF,
    val shadowRadiusDp: Float = 0f,
    val shadowHex: Long = 0x99000000,
    val shadowDxDp: Float = 0f,
    val shadowDyDp: Float = 2f,
    val fontWeight: Int = 0,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val letterSpacingSp: Float = 0f,
    val lineSpacing: Float = 1.2f,
    val textAlign: WidgyTextAlign = WidgyTextAlign.CENTER,
    val textCase: WidgyTextCase = WidgyTextCase.AS_TYPED,
    val maxLines: Int = 1,
    val iconName: String = "star",
    val trackHex: Long = 0x30FFFFFF,
    val thickness: Float = 0.12f,
    val arcStart: Float = 135f,
    val arcSweep: Float = 270f,
    val roundCaps: Boolean = true,
    val showValue: Boolean = true,
    val chartSource: WidgyChartSource = WidgyChartSource.HOURLY_TEMP,
    val chartStyle: WidgyChartStyle = WidgyChartStyle.BARS,
    val clockSeconds: Boolean = false,
    val clockTicks: Boolean = false,
    val clockFace: Boolean = true,
    val photoSource: WidgyPhotoSource = WidgyPhotoSource.FILE,
    val photoFit: Boolean = false,
    val tapExtra: WidgyTapExtra = WidgyTapExtra.NONE,
    val tapUrl: String = "",
    val visibleWhen: WidgyCondition = WidgyCondition.ALWAYS,
    val blend: WidgyBlend = WidgyBlend.NORMAL,
    val autoShrink: Boolean = false,
    val blurDp: Float = 0f,
    val imageFilter: String = "none"
)

@Serializable
data class WidgyWidgetConfig(
    val id: String,
    val name: String,
    val spanCols: Int = 4,
    val spanRows: Int = 2,
    val backgroundStyle: WidgyBackgroundStyle = WidgyBackgroundStyle.GLASS,
    val blurStrength: Float = 22f,
    val backgroundOpacity: Float = 0.22f,
    val cornerRadiusDp: Float = 24f,
    val bgColorHex: Long = 0xFF141824,
    val bgGradientEndHex: Long = 0xFF312E81,
    val tapAction: GestureAction = GestureAction.NONE,
    val tapPackage: String? = null,
    val layers: List<WidgyLayer> = emptyList(),
    // added for the full studio; defaults keep older saved designs loading
    val bgPhotoUri: String? = null,
    val bgPhotoDim: Float = 0f,
    val bgGradientAngle: Float = 45f,
    val bgStrokeWidthDp: Float = 0f,
    val bgStrokeHex: Long = 0x55FFFFFF,
    /** Optional second look used while the phone is in dark mode: only its background and layers are read. */
    val darkVariant: WidgyWidgetConfig? = null
)

@Serializable
data class TodoItem(
    val id: String,
    val text: String,
    val done: Boolean = false,
    /** Day the task is due, as an epoch day. 0 means no date. */
    val dueEpochDay: Long = 0L,
    val listId: String = "",
    val reminderAtMillis: Long = 0L
)

@Serializable
data class GestureConfig(
    val doubleTap: GestureAction = GestureAction.LOCK_SCREEN,
    val swipeUp: GestureAction = GestureAction.OPEN_DRAWER,
    val swipeDown: GestureAction = GestureAction.OPEN_SEARCH,
    val swipeDownRightCorner: GestureAction = GestureAction.OPEN_CONTROL_CENTER,
    val twoFingerSwipeUp: GestureAction = GestureAction.OPEN_SETTINGS,
    val twoFingerSwipeDown: GestureAction = GestureAction.QUICK_SETTINGS,
    val pinchIn: GestureAction = GestureAction.HOME_MENU,
    val pinchOut: GestureAction = GestureAction.OPEN_SEARCH,
    val homeButton: GestureAction = GestureAction.NONE,
    val appKeys: Map<String, String> = emptyMap(),
    val shakeAction: GestureAction = GestureAction.NONE,
    val volumeUpHoldAction: GestureAction = GestureAction.NONE,
    val volumeDownHoldAction: GestureAction = GestureAction.NONE
)

@Serializable
data class ThemePack(
    val id: String,
    val name: String,
    val subtitle: String,
    val themeStyle: ThemeStyle,
    val iconShape: IconShape,
    val accentHex: Long,
    val wallpaperColors: List<Long>
)

@Serializable
data class DrawerTab(
    val id: String,
    val name: String,
    val categories: List<AppCategory> = emptyList(),
    val appKeys: List<String> = emptyList()
)

fun defaultDrawerTabs(): List<DrawerTab> = listOf(
    DrawerTab("all", "Apps"),
    DrawerTab("social", "Social", listOf(AppCategory.COMMUNICATION, AppCategory.SOCIAL)),
    DrawerTab("games", "Games", listOf(AppCategory.GAMES)),
    DrawerTab("media", "Media", listOf(AppCategory.MEDIA)),
    DrawerTab("tools", "Tools", listOf(AppCategory.UTILITIES, AppCategory.PRODUCTIVITY, AppCategory.FINANCE, AppCategory.SETTINGS))
)

@Serializable
enum class WorkbenchHandleSide(val title: String) {
    LEFT("Left"),
    RIGHT("Right")
}

@Serializable
data class WorkbenchStripConfig(
    val showHandleInAllApps: Boolean = true,
    val side: WorkbenchHandleSide = WorkbenchHandleSide.LEFT,
    val handleHeightDp: Int = 64,
    val handlePositionFraction: Float = 0.48f,
    val activeKeys: List<String> = emptyList()
)

@Serializable
data class LauncherSettings(
    val onboardingDone: Boolean = false,
    val homeMode: HomeMode = HomeMode.GRID,
    val themeStyle: ThemeStyle = ThemeStyle.IOS_GLASS,
    val iconShape: IconShape = IconShape.SQUIRCLE,
    val iconSizePercent: Int = 100,
    val labelSizeSp: Int = 12,
    val drawerStyle: DrawerStyle = DrawerStyle.VERTICAL,
    val drawerColumns: Int = 5,
    val folderStyle: FolderStyle = FolderStyle.IOS_BLUR,
    val badgeStyle: BadgeStyle = BadgeStyle.NUMERIC,
    val enableSubgridPositioning: Boolean = false,
    val infiniteHomeScroll: Boolean = false,
    val wallpaperScroll: Boolean = true,
    val dockShowGlassBackground: Boolean = false,
    val showAppLabels: Boolean = true,
    val showDockLabels: Boolean = false,
    val minimalDotsInWaveMode: Boolean = false,
    val waveShowIcons: Boolean = true,
    val ultraImmersiveMode: Boolean = false,
    val wallpaperDim: Float = 0.08f,
    val blurIntensity: Float = 24f,
    val dynamicIslandEnabled: Boolean = true,
    val dynamicIslandAllModes: Boolean = false,
    val assistiveTouchEnabled: Boolean = false,
    val controlCenterEnabled: Boolean = true,
    val systemWideOverlayEnabled: Boolean = false,
    val selectedIconPackPackage: String? = null,
    val selectedWallpaperPresetId: String = "aurora_obsidian",
    val accentOverrideHex: Long? = null,
    val appLockPin: String = "1234",
    val useBiometricLock: Boolean = true,
    val gestures: GestureConfig = GestureConfig(),
    val appOverrides: Map<String, AppOverride> = emptyMap(),
    val folders: List<HomeFolder> = emptyList(),
    val widgets: List<WidgetInstance> = emptyList(),
    val nova: DesktopLayout = DesktopLayout(columns = 4, rows = 6, dockColumns = 4),
    /** Nova style only: scroll effect, dock pages, drawer, folders, gestures. See NovaModels.kt. */
    val novaConfig: NovaConfig = NovaConfig(),
    val ios: DesktopLayout = DesktopLayout(columns = 4, rows = 6, dockColumns = 4),
    val smartHomeKeys: List<String> = emptyList(),
    val smartWidgetIds: List<String> = emptyList(),
    val smartSeeded: Boolean = false,
    val smartCategoryBarBottom: Boolean = true,
    /** Smart style only: home layout, categories, pages, popup widgets. See ui/home/smart/SmartModels.kt. */
    val smart: com.omnihome.launcher.ui.home.smart.SmartConfig = com.omnihome.launcher.ui.home.smart.SmartConfig(),
    val niagaraFavorites: List<String> = emptyList(),
    val niagaraWidgetIds: List<String> = emptyList(),
    val niagaraSeeded: Boolean = false,
    /** Wave style only: alignment, font, header rows, pop-ups. See WaveModels.kt. */
    val wave: WaveConfig = WaveConfig(),
    val iosTodayWidgetIds: List<String> = emptyList(),
    val iosRemovedFromHome: List<String> = emptyList(),
    val iosOptions: IosOptions = IosOptions(),
    val customWidgyConfigs: List<WidgyWidgetConfig> = defaultWidgyTemplates(),
    val drawerTabs: List<DrawerTab> = defaultDrawerTabs(),
    val todoItems: List<TodoItem> = emptyList(),
    /** Widget looks the user saved in the widget editor. */
    val savedWidgetStyles: List<WidgetStyle> = emptyList(),
    val noteText: String = "",
    val recentSearches: List<String> = emptyList(),
    /** Look for a newer OmniHome by itself and fetch it on Wi-Fi. */
    val updateAuto: Boolean = true,
    /** Install a fetched update without asking, where the phone allows it. */
    val updateSilentInstall: Boolean = false,
    val lastUpdateCheck: Long = 0L,
    val skippedVersionCode: Long = 0L,
    val motion: MotionConfig = MotionConfig(),
    val look: LookConfig = LookConfig(),
    val edgePanel: EdgePanelConfig = EdgePanelConfig(),
    val workbenchSets: List<WorkbenchSet> = emptyList(),
    val recentWorkbenchSetIds: List<String> = emptyList(),
    val workbenchGuideShown: Boolean = false,
    val workbenchStrip: WorkbenchStripConfig = WorkbenchStripConfig(),
    val atomicCards: Map<String, AtomicCardConfig> = emptyMap(),
    val bigFolders: List<String> = emptyList(),
    val folderCustomIcons: Map<String, String> = emptyMap(),
    val routines: List<LauncherRoutine> = emptyList(),
    val savedLayouts: List<SavedHomeLayout> = emptyList(),
    val lockPageEnabled: Boolean = false,
    val oneHandMode: Boolean = false,
    val allowLandscape: Boolean = false,
    val searchEngine: WebSearchEngine = WebSearchEngine.GOOGLE,
    val todoLists: Map<String, List<TodoItem>> = emptyMap(),
    val hideNotificationPreviews: Boolean = false,
    val shownStyleHints: List<String> = emptyList(),
    /** Raised when an update offers new defaults, so the owner can be asked once. */
    val settingsVersion: Int = 0
)

fun defaultWidgyTemplates(): List<WidgyWidgetConfig> = listOf(
    WidgyWidgetConfig(
        id = "widgy_cyber_glass",
        name = "Glass Dashboard",
        spanCols = 4,
        spanRows = 2,
        backgroundStyle = WidgyBackgroundStyle.GLASS,
        blurStrength = 24f,
        backgroundOpacity = 0.24f,
        cornerRadiusDp = 24f,
        layers = listOf(
            WidgyLayer(
                id = "l1", name = "Time", type = WidgyLayerType.TEXT,
                xFraction = 0.28f, yFraction = 0.38f, text = "{time}", fontSizeSp = 34f
            ),
            WidgyLayer(
                id = "l2", name = "Date & weather", type = WidgyLayerType.TEXT,
                xFraction = 0.30f, yFraction = 0.68f, text = "{date}  •  {weather}",
                fontSizeSp = 12f, bold = false, colorHex = 0xFFCBD5E1
            ),
            WidgyLayer(
                id = "l3", name = "Battery ring", type = WidgyLayerType.RING_PROGRESS,
                xFraction = 0.80f, yFraction = 0.42f, widthFraction = 0.22f, heightFraction = 0.45f,
                progressDataTag = "{battery}", accentHex = 0xFF4ADE80
            ),
            WidgyLayer(
                id = "l4", name = "Storage bar", type = WidgyLayerType.BAR_PROGRESS,
                xFraction = 0.50f, yFraction = 0.88f, widthFraction = 0.84f, heightFraction = 0.06f,
                progressDataTag = "{storage}", accentHex = 0xFF22D3EE
            )
        )
    )
)

// ------------------------------------------------------------- runtime state

data class ContactSearchResult(
    val id: String,
    val name: String,
    val phoneNumber: String
)

data class NotificationActionItem(
    val title: String,
    val actionId: String
)

data class NotificationPreview(
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val timestampMillis: Long,
    val canReply: Boolean,
    val key: String,
    val actions: List<NotificationActionItem> = emptyList(),
    val avatar: ImageBitmap? = null
)

data class MediaPlaybackState(
    val isPlaying: Boolean = false,
    val hasSession: Boolean = false,
    val title: String = "Not playing",
    val artist: String = "",
    val packageName: String? = null,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val artwork: ImageBitmap? = null
)

data class DayForecast(
    val label: String,
    val minC: Int,
    val maxC: Int,
    val code: Int
)

data class SystemTelemetry(
    val timeText: String = "--:--",
    val amPm: String = "",
    val seconds: Int = 0,
    val minutes: Int = 0,
    val hours: Int = 0,
    val dateText: String = "",
    val dayOfWeek: String = "",
    val dayOfMonth: Int = 1,
    val monthName: String = "",
    val batteryPercent: Int = 0,
    val isCharging: Boolean = false,
    val bluetoothDeviceName: String = "",
    val bluetoothBatteryPercent: Int? = null,
    val stepsToday: Int = 0,
    val stepGoal: Int = 8000,
    val ramUsedPercent: Int = 0,
    val ramSummary: String = "",
    val storageUsedPercent: Int = 0,
    val storageSummary: String = "",
    val weatherLoaded: Boolean = false,
    val weatherTempC: Int = 0,
    val weatherCode: Int = 0,
    val weatherCondition: String = "",
    val weatherPlace: String = "",
    val weatherHourly: List<Pair<String, Int>> = emptyList(),
    val weatherDaily: List<DayForecast> = emptyList(),
    val nextCalendarEvent: String = "",
    val calendarPermission: Boolean = false,
    val networkLabel: String = "",
    val isTorchOn: Boolean = false,
    val brightnessPercent: Int = 50,
    val volumePercent: Int = 50,
    val isDndEnabled: Boolean = false,
    val wifiOn: Boolean = false,
    val bluetoothOn: Boolean = false,
    val mobileDataOn: Boolean = false,
    val airplaneOn: Boolean = false,
    val earphonesConnected: Boolean = false,
    val stepHistory: List<Pair<String, Int>> = emptyList(),
    val appScreenTimeMs: Map<String, Long> = emptyMap()
)
