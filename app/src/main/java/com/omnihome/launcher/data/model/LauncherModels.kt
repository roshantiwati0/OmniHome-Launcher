package com.omnihome.launcher.data.model

import android.graphics.drawable.Drawable
import kotlinx.serialization.Serializable

@Serializable
enum class HomeMode(val title: String, val subtitle: String) {
    GRID("Grid Mode", "Nova-style customizable grid, subgrid & multi-dock"),
    SMART("Smart Mode", "Smart Launcher auto-categories, search & pop-ups"),
    WAVE("Wave Mode", "Niagara one-handed A-Z wave & inline replies"),
    IOS("iOS Mode", "iPhone pages, App Library, jiggle & Dynamic Island")
}

@Serializable
enum class ThemeStyle(val title: String) {
    IOS_GLASS("iOS Frosted Glass"),
    AMOLED_DARK("AMOLED Pure Black"),
    MINIMAL_MATTE("Minimal Matte"),
    MATERIAL_YOU("Wallpaper Adaptive")
}

@Serializable
enum class IconShape(val title: String) {
    SQUIRCLE("Squircle"),
    CIRCLE("Circle"),
    TEARDROP("Teardrop"),
    ROUNDED("Rounded Square"),
    SQUARE("Sharp Square")
}

@Serializable
enum class DrawerStyle(val title: String) {
    VERTICAL("Vertical Grid"),
    HORIZONTAL("Paged Grid"),
    LIST("Alphabetical List"),
    CATEGORIES("Smart Categories")
}

@Serializable
enum class FolderStyle(val title: String) {
    GRID("Grid"),
    STACK("Stacked Cards"),
    FAN("Fan Arc"),
    IOS_BLUR("iOS Blur Folder")
}

@Serializable
enum class BadgeStyle(val title: String) {
    NUMERIC("Numeric Count"),
    DOT("Minimal Dot"),
    NONE("Hidden")
}

@Serializable
enum class GestureAction(val title: String) {
    NONE("None"),
    OPEN_DRAWER("Open App Drawer"),
    OPEN_SEARCH("Open Smart Search"),
    OPEN_CONTROL_CENTER("Open Control Center"),
    LOCK_SCREEN("Lock Screen"),
    NOTIFICATION_SHADE("Pull Notification Shade"),
    RECENT_APPS("Recent Apps"),
    SCREENSHOT("Take Screenshot"),
    SWITCH_MODE("Cycle Home Mode"),
    OPEN_STUDIO("Open Widget Studio"),
    OPEN_SETTINGS("Open OmniHome Settings"),
    TOGGLE_TORCH("Toggle Flashlight"),
    OPEN_APP("Launch Specific App")
}

@Serializable
enum class AppCategory(val title: String) {
    COMMUNICATION("Communication"),
    SOCIAL("Social"),
    INTERNET("Internet"),
    MEDIA("Media & Music"),
    GAMES("Games"),
    FINANCE("Finance"),
    PRODUCTIVITY("Productivity"),
    UTILITIES("Utilities"),
    SETTINGS("System & Settings"),
    OTHER("Other")
}

/**
 * Runtime representation of an installed application combined with user customizations.
 */
data class AppEntry(
    val packageName: String,
    val activityName: String,
    val label: String,
    val customLabel: String? = null,
    val category: AppCategory = AppCategory.OTHER,
    val icon: Drawable? = null,
    val customIconPackDrawable: Drawable? = null,
    val customPhotoUri: String? = null,
    val isHidden: Boolean = false,
    val isLocked: Boolean = false,
    val isFavorite: Boolean = false,
    val isInDock: Boolean = false,
    val badgeCount: Int = 0,
    val latestNotificationTitle: String? = null,
    val latestNotificationText: String? = null,
    val swipeUpPackage: String? = null,
    val usageScore: Int = 0
) {
    val displayName: String
        get() = customLabel?.takeIf { it.isNotBlank() } ?: label
}

@Serializable
data class AppOverride(
    val packageName: String,
    val customLabel: String? = null,
    val customCategory: AppCategory? = null,
    val customPhotoUri: String? = null,
    val isHidden: Boolean = false,
    val isLocked: Boolean = false,
    val isFavorite: Boolean = false,
    val swipeUpPackage: String? = null,
    val usageScore: Int = 0
)

@Serializable
data class HomeFolder(
    val id: String,
    val name: String,
    val packageNames: List<String>,
    val style: FolderStyle = FolderStyle.IOS_BLUR,
    val isLocked: Boolean = false,
    val pageIndex: Int = 0
)

@Serializable
enum class ReadyWidgetKind(val title: String, val category: String) {
    FLIP_CLOCK("Flip Clock", "Clock"),
    ANALOG_CLOCK("Minimal Analog Clock", "Clock"),
    WORD_CLOCK("Word Clock", "Clock"),
    WEATHER_HOURLY("Weather & Forecast", "Weather"),
    DUAL_BATTERY("Dual Battery Rings", "Battery"),
    STEP_RINGS("Step & Activity Rings", "Health"),
    MUSIC_VISUALIZER("Now Playing Visualizer", "Media"),
    PHOTO_SLIDESHOW("Photo Memories Frame", "Photo"),
    CALENDAR_COUNTDOWN("Calendar & Countdown", "Calendar"),
    SYSTEM_MONITOR("RAM, Storage & Speed", "System"),
    NOTES_TODO("Quick Notes & To-Do", "Productivity")
}

@Serializable
enum class WidgyBackgroundStyle(val title: String) {
    GLASS("Frosted Glass"),
    TRANSPARENT_CROP("Transparent Wallpaper Crop"),
    SOLID("Solid Card"),
    GRADIENT("Gradient Glow")
}

@Serializable
enum class WidgyLayerType(val title: String) {
    TEXT("Text / Live Tag"),
    SHAPE("Rounded Shape"),
    RING_PROGRESS("Progress Ring"),
    BAR_PROGRESS("Progress Bar"),
    ANALOG_CLOCK("Clock Hands"),
    BAR_CHART("Mini Chart"),
    PHOTO("Photo / Icon")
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
    val colorHex: Long = 0xFFFFFFFF,
    val accentHex: Long = 0xFF22D3EE,
    val cornerRadiusDp: Float = 14f,
    val progressDataTag: String = "{battery}",
    val tapAction: GestureAction = GestureAction.NONE,
    val tapPackage: String? = null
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
    val layers: List<WidgyLayer> = emptyList()
)

@Serializable
data class HomeWidgetPlacement(
    val id: String,
    val readyKind: ReadyWidgetKind? = null,
    val customWidgyId: String? = null,
    val appWidgetId: Int? = null,
    val pageIndex: Int = 0,
    val spanCols: Int = 4,
    val spanRows: Int = 2,
    val subgridOffsetX: Float = 0f,
    val subgridOffsetY: Float = 0f
)

@Serializable
data class TodoItem(
    val id: String,
    val text: String,
    val done: Boolean = false
)

@Serializable
data class GestureConfig(
    val doubleTap: GestureAction = GestureAction.LOCK_SCREEN,
    val swipeUp: GestureAction = GestureAction.OPEN_DRAWER,
    val swipeDown: GestureAction = GestureAction.OPEN_SEARCH,
    val swipeDownRightCorner: GestureAction = GestureAction.OPEN_CONTROL_CENTER,
    val twoFingerSwipeUp: GestureAction = GestureAction.OPEN_STUDIO,
    val twoFingerSwipeDown: GestureAction = GestureAction.NOTIFICATION_SHADE,
    val pinchIn: GestureAction = GestureAction.SWITCH_MODE,
    val pinchOut: GestureAction = GestureAction.OPEN_SETTINGS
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
data class LauncherSettings(
    val homeMode: HomeMode = HomeMode.GRID,
    val themeStyle: ThemeStyle = ThemeStyle.IOS_GLASS,
    val iconShape: IconShape = IconShape.SQUIRCLE,
    val drawerStyle: DrawerStyle = DrawerStyle.CATEGORIES,
    val folderStyle: FolderStyle = FolderStyle.IOS_BLUR,
    val badgeStyle: BadgeStyle = BadgeStyle.NUMERIC,
    val gridColumns: Int = 4,
    val gridRows: Int = 6,
    val enableSubgridPositioning: Boolean = true,
    val infiniteHomeScroll: Boolean = true,
    val dockPageCount: Int = 2,
    val dockPackages: List<String> = emptyList(),
    val dockShowGlassBackground: Boolean = true,
    val showAppLabels: Boolean = true,
    val minimalDotsInWaveMode: Boolean = false,
    val ultraImmersiveMode: Boolean = false,
    val blurIntensity: Float = 24f,
    val dynamicIslandEnabled: Boolean = true,
    val assistiveTouchEnabled: Boolean = true,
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
    val homeWidgets: List<HomeWidgetPlacement> = defaultHomeWidgets(),
    val customWidgyConfigs: List<WidgyWidgetConfig> = defaultWidgyTemplates(),
    val drawerTabs: List<String> = listOf("All", "Social", "Games", "Tools"),
    val todoItems: List<TodoItem> = listOf(
        TodoItem("t1", "Set OmniHome as Default Launcher", false),
        TodoItem("t2", "Customize Widgy Transparent Clock", false),
        TodoItem("t3", "Enable Dynamic Island & Control Center", false)
    ),
    val noteText: String = "OmniHome Scratchpad: Tap to edit quick notes & reminders.",
    val countdownTitle: String = "New Year",
    val countdownEpochDaysOffset: Int = 25
)

fun defaultHomeWidgets(): List<HomeWidgetPlacement> = listOf(
    HomeWidgetPlacement(
        id = "hw_weather_clock",
        readyKind = ReadyWidgetKind.WEATHER_HOURLY,
        pageIndex = 0,
        spanCols = 4,
        spanRows = 2
    ),
    HomeWidgetPlacement(
        id = "hw_battery",
        readyKind = ReadyWidgetKind.DUAL_BATTERY,
        pageIndex = 0,
        spanCols = 2,
        spanRows = 2
    ),
    HomeWidgetPlacement(
        id = "hw_steps",
        readyKind = ReadyWidgetKind.STEP_RINGS,
        pageIndex = 0,
        spanCols = 2,
        spanRows = 2
    )
)

fun defaultWidgyTemplates(): List<WidgyWidgetConfig> = listOf(
    WidgyWidgetConfig(
        id = "widgy_cyber_glass",
        name = "Cyber Glass Dashboard",
        spanCols = 4,
        spanRows = 2,
        backgroundStyle = WidgyBackgroundStyle.GLASS,
        blurStrength = 24f,
        backgroundOpacity = 0.24f,
        cornerRadiusDp = 24f,
        layers = listOf(
            WidgyLayer(
                id = "l1",
                name = "Digital Time",
                type = WidgyLayerType.TEXT,
                xFraction = 0.26f,
                yFraction = 0.38f,
                text = "{time}",
                fontSizeSp = 34f,
                colorHex = 0xFFFFFFFF
            ),
            WidgyLayer(
                id = "l2",
                name = "Date & Weather",
                type = WidgyLayerType.TEXT,
                xFraction = 0.28f,
                yFraction = 0.68f,
                text = "{date}  •  {weather}",
                fontSizeSp = 12f,
                colorHex = 0xFFCBD5E1
            ),
            WidgyLayer(
                id = "l3",
                name = "Battery Ring",
                type = WidgyLayerType.RING_PROGRESS,
                xFraction = 0.78f,
                yFraction = 0.42f,
                widthFraction = 0.22f,
                heightFraction = 0.45f,
                progressDataTag = "{battery}",
                accentHex = 0xFF4ADE80
            ),
            WidgyLayer(
                id = "l4",
                name = "Steps Bar",
                type = WidgyLayerType.BAR_PROGRESS,
                xFraction = 0.50f,
                yFraction = 0.86f,
                widthFraction = 0.84f,
                heightFraction = 0.08f,
                progressDataTag = "{steps}",
                accentHex = 0xFF22D3EE
            )
        )
    )
)

data class ContactSearchResult(
    val id: String,
    val name: String,
    val phoneNumber: String
)

data class NotificationPreview(
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val timestampMillis: Long,
    val canReply: Boolean,
    val key: String
)

data class MediaPlaybackState(
    val isPlaying: Boolean = false,
    val title: String = "Not Playing",
    val artist: String = "Tap to open music",
    val packageName: String? = null,
    val positionMs: Long = 0L,
    val durationMs: Long = 100L
)

data class SystemTelemetry(
    val timeText: String = "09:41",
    val seconds: Int = 0,
    val minutes: Int = 41,
    val hours: Int = 9,
    val dateText: String = "Mon, Dec 7",
    val batteryPercent: Int = 85,
    val isCharging: Boolean = false,
    val bluetoothDeviceName: String = "Earbuds",
    val bluetoothBatteryPercent: Int? = null,
    val stepsToday: Int = 0,
    val stepGoal: Int = 8000,
    val ramUsedPercent: Int = 48,
    val ramSummary: String = "5.8 / 12 GB",
    val storageUsedPercent: Int = 62,
    val storageSummary: String = "158 / 256 GB",
    val weatherTempC: Int = 24,
    val weatherCondition: String = "Clear",
    val weatherHourly: List<Pair<String, Int>> = listOf(
        "Now" to 24, "12p" to 26, "3p" to 27, "6p" to 23, "9p" to 20
    ),
    val nextCalendarEvent: String = "No upcoming events",
    val networkSpeedLabel: String = "5G • Fast",
    val isTorchOn: Boolean = false,
    val brightnessPercent: Int = 65,
    val volumePercent: Int = 60,
    val isDndEnabled: Boolean = false
)
