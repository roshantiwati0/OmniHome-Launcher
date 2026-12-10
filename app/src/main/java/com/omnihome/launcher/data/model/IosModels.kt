package com.omnihome.launcher.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class IosAppearance(val title: String) {
    AUTO("Automatic"),
    LIGHT("Light"),
    DARK("Dark")
}

@Serializable
enum class IosIconSize(val title: String) {
    SMALL("Small"),
    STANDARD("Standard"),
    LARGE("Large")
}

/** Controls that Control Center shows when the user has not chosen their own set. Names of CcControl. */
val DefaultControlCenterTiles: List<String> = listOf(
    "TORCH", "FOCUS", "ROTATION", "TIMER", "CALCULATOR", "CAMERA", "SCREENSHOT", "LOCK", "ALARM", "APPEARANCE", "LOW_POWER", "SILENT"
)

/** Buttons of the AssistiveTouch menu when the user has not chosen their own set. Names of AssistiveAction. */
val DefaultAssistiveMenu: List<String> = listOf(
    "NOTIFICATIONS", "DEVICE", "CONTROL_CENTER", "HOME", "SEARCH", "SCREENSHOT", "RECENTS", "LOCK", "BACK"
)

/**
 * Everything the user can change about the iOS style and the iPhone extras.
 * Lists hold enum names as text, so an older or newer backup never fails to load.
 */
@Serializable
data class IosOptions(
    // home screen
    val appearance: IosAppearance = IosAppearance.DARK,
    val iconSize: IosIconSize = IosIconSize.STANDARD,
    val hideLabels: Boolean = false,
    val hidePageDots: Boolean = false,
    val showSearchPill: Boolean = true,
    val showTodayView: Boolean = true,
    val showAppLibrary: Boolean = true,
    val todayShowSuggestions: Boolean = true,
    /** Widget on the grid -> the other widgets stacked behind it. */
    val widgetStacks: Map<String, List<String>> = emptyMap(),
    val stackSmartRotate: Boolean = true,

    // notification center
    val notificationCenterEnabled: Boolean = true,
    val notificationGroupByApp: Boolean = true,
    val notificationShowPreviews: Boolean = true,

    // control center
    val controlCenterTiles: List<String> = DefaultControlCenterTiles,
    val controlCenterStyleSwitcher: Boolean = true,

    // dynamic island
    val islandIdleInfo: Boolean = true,
    val islandShowNotifications: Boolean = true,
    val islandShowCharging: Boolean = true,
    val islandOffsetDp: Int = 6,

    // assistive touch
    val assistiveMenu: List<String> = DefaultAssistiveMenu,
    val assistiveSingleTap: String = "MENU",
    val assistiveDoubleTap: String = "NONE",
    val assistiveLongPress: String = "NONE",
    val assistiveIdleOpacity: Float = 0.5f,
    val assistiveSizeDp: Int = 50,
    val assistivePosX: Float = 0.94f,
    val assistivePosY: Float = 0.58f,
    val pageEffect: NovaScrollEffect = NovaScrollEffect.NONE,
    val iosStatusBar: Boolean = false
)
