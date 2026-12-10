package com.omnihome.launcher.data.model

import kotlinx.serialization.Serializable

/** Which side the names of the Wave list hug. The alphabet sits on the other thumb's side. */
@Serializable
enum class WaveAlign(val title: String) {
    LEFT("Left"),
    CENTER("Centre"),
    RIGHT("Right")
}

/** How app pictures are drawn in the Wave list. */
@Serializable
enum class WaveIconLook(val title: String) {
    ORIGINAL("App colours"),
    MONO("Grey"),
    TINTED("Highlight colour"),
    THEMED("Themed")
}

/** What a tap on the round button of the Wave style does. */
@Serializable
enum class WaveButtonTap(val title: String) {
    MENU("Quick actions"),
    SEARCH("Search"),
    ALL_APPS("All apps")
}

/** What a sideways swipe on a name does. */
@Serializable
enum class WaveSwipeAction(val title: String) {
    POPUP("Pop-up"),
    LINKED_APP("Second app"),
    SHORTCUT("App shortcut"),
    NOTIFICATIONS("Clear its notifications"),
    NONE("Nothing")
}

/** What the user put into the pop-up of one app: a folder of other apps and one widget. */
@Serializable
data class WavePopup(
    val appKey: String,
    val folderName: String = "",
    val folderKeys: List<String> = emptyList(),
    val widgetId: String? = null,
    val shortcutPkg: String? = null,
    val shortcutId: String? = null,
    val shortcutLabel: String? = null
)

/** Everything that only the Wave style needs. All values have defaults so old backups still load. */
@Serializable
data class WaveConfig(
    val align: WaveAlign = WaveAlign.LEFT,
    val alphabetOnLeft: Boolean = false,
    val font: WidgetFont = WidgetFont.DEFAULT,
    val textSizePercent: Int = 100,
    val rowSpacingDp: Int = 9,
    val iconLook: WaveIconLook = WaveIconLook.ORIGINAL,
    val accentHighlights: Boolean = true,
    val showClock: Boolean = true,
    val showDate: Boolean = true,
    val showWeather: Boolean = true,
    val showBattery: Boolean = true,
    val showCalendar: Boolean = true,
    val showAlarm: Boolean = true,
    val showMedia: Boolean = true,
    val notificationSummaries: Boolean = true,
    val mutedNotificationPackages: List<String> = emptyList(),
    val widgetStack: Boolean = true,
    val showButton: Boolean = true,
    val buttonTap: WaveButtonTap = WaveButtonTap.MENU,
    val swipeRight: WaveSwipeAction = WaveSwipeAction.POPUP,
    val swipeLeft: WaveSwipeAction = WaveSwipeAction.LINKED_APP,
    val letterBubble: Boolean = true,
    val letterHaptics: Boolean = true,
    val searchContacts: Boolean = true,
    val popups: List<WavePopup> = emptyList(),
    val directAlphabetLaunch: Boolean = false,
    val quickActions: List<String> = emptyList(),
    val widgetHeights: Map<String, Int> = emptyMap(),
    val showScreenTime: Boolean = false,
    val showSearchHiddenPrompt: Boolean = true
) {
    fun popupOf(appKey: String): WavePopup? = popups.firstOrNull { it.appKey == appKey }
}
