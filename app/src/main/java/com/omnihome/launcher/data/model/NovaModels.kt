package com.omnihome.launcher.data.model

import kotlinx.serialization.Serializable

/** How a desktop page moves while you swipe to the next one. */
@Serializable
enum class NovaScrollEffect(val title: String) {
    NONE("Simple"),
    CUBE_OUT("Cube"),
    CUBE_IN("In the box"),
    CARD_STACK("Card stack"),
    TABLET("Tablet"),
    ZOOM("Zoom"),
    WHEEL("Wheel"),
    FLIP("Flip"),
    FADE("Fade"),
    CAROUSEL("Carousel")
}

@Serializable
enum class NovaPageIndicator(val title: String) {
    DOTS("Dots"),
    LINE("Line"),
    NUMBERS("Numbers"),
    NONE("Off"),
    PILL("Pill")
}

@Serializable
enum class NovaDockStyle(val title: String) {
    FLOATING_PILL("Floating capsule"),
    FULL_BAR("Full width bar"),
    TRANSPARENT("Icons only")
}

@Serializable
enum class NovaPadding(val title: String, val dp: Int) {
    NONE("None", 0),
    SMALL("Small", 8),
    MEDIUM("Medium", 18),
    LARGE("Large", 30)
}

@Serializable
enum class NovaBarShape(val title: String) {
    PILL("Pill"),
    ROUNDED("Rounded"),
    SQUARE("Square")
}

@Serializable
enum class NovaBarFill(val title: String) {
    GLASS("Glass"),
    LIGHT("Light"),
    DARK("Dark"),
    ACCENT("Highlight colour")
}

@Serializable
enum class NovaLabelFont(val title: String) {
    NORMAL("Normal"),
    MEDIUM("Medium"),
    LIGHT("Light"),
    CONDENSED("Condensed")
}

@Serializable
enum class NovaCorner(val title: String) {
    TOP_END("Top right"),
    TOP_START("Top left"),
    BOTTOM_END("Bottom right"),
    BOTTOM_START("Bottom left")
}

@Serializable
enum class NovaNightMode(val title: String) {
    ALWAYS("Always dark"),
    SYSTEM("Follow phone"),
    AUTO("Evening to morning"),
    OFF("Always light")
}

@Serializable
enum class NovaDrawerSearch(val title: String) {
    TOP("Top"),
    BOTTOM("Bottom"),
    OFF("Hidden")
}

@Serializable
enum class NovaDrawerAnim(val title: String) {
    SLIDE_UP("Slide up"),
    FADE("Fade"),
    ZOOM("Zoom"),
    NONE("None")
}

@Serializable
enum class NovaSort(val title: String) {
    NAME("A to Z"),
    MOST_USED("Most used"),
    NEWEST("Newest first"),
    COLOR("By colour")
}

@Serializable
enum class NovaFolderSort(val title: String) {
    MANUAL("As added"),
    NAME("A to Z"),
    MOST_USED("Most used")
}

@Serializable
enum class NovaFolderWindow(val title: String) {
    CARD("Card"),
    IMMERSIVE("Full screen")
}

/** Things only the Nova style can do from a gesture. */
@Serializable
enum class NovaAction(val title: String) {
    NONE("Nothing"),
    DEFAULT_PAGE("Go to the default page"),
    TOGGLE_DOCK("Show or hide the dock"),
    LOCK_DESKTOP("Lock or unlock the desktop"),
    HIDDEN_APPS("Hidden apps"),
    VOICE_SEARCH("Voice search"),
    ASSISTANT("Assistant")
}

/** What one gesture does: a general action, one chosen app, or a Nova-only action. */
@Serializable
data class NovaBinding(
    val action: GestureAction = GestureAction.NONE,
    val appKey: String? = null,
    val nova: NovaAction = NovaAction.NONE,
    val shortcutPkg: String? = null,
    val shortcutId: String? = null,
    val shortcutLabel: String? = null
) {
    val isNothing: Boolean
        get() = nova == NovaAction.NONE &&
            shortcutId == null &&
            (action == GestureAction.NONE || (action == GestureAction.OPEN_APP && appKey == null))
}

/** Everything that belongs to the Nova style only. */
@Serializable
data class NovaConfig(
    // desktop
    val scrollEffect: NovaScrollEffect = NovaScrollEffect.NONE,
    val pageIndicator: NovaPageIndicator = NovaPageIndicator.PILL,
    val pagePadding: NovaPadding = NovaPadding.MEDIUM,
    val defaultPage: Int = 0,
    val lockDesktop: Boolean = false,
    val allowOverlap: Boolean = false,
    // dock
    val dockEnabled: Boolean = true,
    val dockPages: Int = 1,
    val dockIconPercent: Int = 100,
    /** 0 means the frosted glass look. */
    val dockBgColor: Long = 0L,
    val dockBgAlpha: Float = 0.45f,
    val dockBgRadius: Int = 30,
    // labels and badges on the desktop
    val labelColor: Long = 0xFFFFFFFF,
    val labelShadow: Boolean = true,
    val labelLines: Int = 1,
    val labelFont: NovaLabelFont = NovaLabelFont.NORMAL,
    val badgeColor: Long = 0xFFFF3B30,
    val badgeCorner: NovaCorner = NovaCorner.TOP_END,
    // search bar on top of the pages
    val searchBar: Boolean = false,
    val searchBarShape: NovaBarShape = NovaBarShape.PILL,
    val searchBarFill: NovaBarFill = NovaBarFill.GLASS,
    val searchBarMic: Boolean = true,
    // night mode
    val nightMode: NovaNightMode = NovaNightMode.ALWAYS,
    val nightDrawer: Boolean = true,
    val nightFolders: Boolean = true,
    val nightSearchBar: Boolean = true,
    // app drawer
    val drawerSearch: NovaDrawerSearch = NovaDrawerSearch.TOP,
    val drawerAnim: NovaDrawerAnim = NovaDrawerAnim.SLIDE_UP,
    val drawerSort: NovaSort = NovaSort.NAME,
    val drawerFrequentRow: Boolean = true,
    val drawerShowLabels: Boolean = true,
    val drawerIconPercent: Int = 100,
    val drawerTabSwipe: Boolean = true,
    val drawerShowTabs: Boolean = true,
    val drawerCard: Boolean = false,
    val drawerAutoKeyboard: Boolean = false,
    val drawerBgAlpha: Float = 0.88f,
    /** Gap on the left and right of the drawer panel, in dp (0 = full width). */
    val drawerSideMarginDp: Int = 0,
    /** Gap above the drawer panel, in dp (0 = full height). */
    val drawerTopGapDp: Int = 0,
    /** Blur the home screen (and the wallpaper where the phone allows it) behind the drawer. */
    val drawerBlur: Boolean = true,
    val drawerBlurRadius: Int = 28,
    val drawerFolders: List<HomeFolder> = emptyList(),
    /** 0 means the night mode colour. */
    val drawerBgColor: Long = 0L,
    /** A small dot on apps installed in the last few days that were not opened yet. */
    val drawerNewAppDot: Boolean = true,
    // folders
    /** 0 means the theme's glass colour. */
    val folderBgColor: Long = 0L,
    val folderBgAlpha: Float = 0.62f,
    val folderSort: NovaFolderSort = NovaFolderSort.MANUAL,
    /** 0 picks 3 or 4 by itself. */
    val folderColumns: Int = 3,
    val folderWindow: NovaFolderWindow = NovaFolderWindow.CARD,
    /** Folders where a tap opens the first app and a swipe up opens the folder. */
    val folderTapFirst: List<String> = emptyList(),
    // gestures
    val bindings: Map<String, NovaBinding> = emptyMap(),
    /** App key to the app that opens when you swipe down on its icon. */
    val iconSwipeDown: Map<String, String> = emptyMap(),
    val searchBarBottom: Boolean = false,
    val dockOverlay: Boolean = false,
    val dockDrawerButton: Boolean = false,
    val dockStyle: NovaDockStyle = NovaDockStyle.FLOATING_PILL,
    val dockBottomGapDp: Int = 12
)

/** Gesture ids with the name shown in settings. */
val NovaGestures: List<Pair<String, String>> = listOf(
    "doubleTap" to "Double tap",
    "swipeUp" to "Swipe up",
    "swipeDown" to "Swipe down",
    "pinchIn" to "Pinch in",
    "pinchOut" to "Pinch out",
    "twoUp" to "Two fingers up",
    "twoDown" to "Two fingers down",
    "rotateCw" to "Two fingers, turn right",
    "rotateCcw" to "Two fingers, turn left",
    "doubleTapSwipeUp" to "Double tap, then swipe up",
    "doubleTapSwipeDown" to "Double tap, then swipe down",
    "homeButton" to "Home button on the default page"
)

/** The gestures every style shares live in [GestureConfig]; the rest are Nova's own. */
fun GestureConfig.novaBase(id: String): GestureAction? = when (id) {
    "doubleTap" -> doubleTap
    "swipeUp" -> swipeUp
    "swipeDown" -> swipeDown
    "pinchIn" -> pinchIn
    "pinchOut" -> pinchOut
    "twoUp" -> twoFingerSwipeUp
    "twoDown" -> twoFingerSwipeDown
    "homeButton" -> homeButton
    else -> null
}

fun GestureConfig.withNovaBase(id: String, action: GestureAction): GestureConfig = when (id) {
    "doubleTap" -> copy(doubleTap = action)
    "swipeUp" -> copy(swipeUp = action)
    "swipeDown" -> copy(swipeDown = action)
    "pinchIn" -> copy(pinchIn = action)
    "pinchOut" -> copy(pinchOut = action)
    "twoUp" -> copy(twoFingerSwipeUp = action)
    "twoDown" -> copy(twoFingerSwipeDown = action)
    "homeButton" -> copy(homeButton = action)
    else -> this
}

/**
 * What a gesture does in the Nova style. A shared gesture set to anything but "Nothing"
 * wins, so the general Gestures tab keeps working; app and Nova-only choices are kept aside.
 */
fun LauncherSettings.novaBinding(id: String): NovaBinding {
    val base = gestures.novaBase(id)
    val own = novaConfig.bindings[id]
    return when {
        base == null -> own ?: NovaBinding()
        base != GestureAction.NONE -> NovaBinding(action = base)
        else -> own ?: NovaBinding()
    }
}

fun LauncherSettings.withNovaBinding(id: String, binding: NovaBinding): LauncherSettings {
    val base = gestures.novaBase(id)
    val plain = binding.nova == NovaAction.NONE && binding.action != GestureAction.OPEN_APP && binding.shortcutId == null
    return when {
        base != null && plain -> copy(
            gestures = gestures.withNovaBase(id, binding.action),
            novaConfig = novaConfig.copy(bindings = novaConfig.bindings - id)
        )
        base != null -> copy(
            gestures = gestures.withNovaBase(id, GestureAction.NONE),
            novaConfig = novaConfig.copy(bindings = novaConfig.bindings + (id to binding))
        )
        else -> copy(novaConfig = novaConfig.copy(bindings = novaConfig.bindings + (id to binding)))
    }
}

/** Dock slots are numbered through all dock pages: page * columns + slot. */
fun DesktopLayout.dockPageItems(dockPage: Int): List<GridItem> =
    dockItems.filter { it.col.toInt() / dockColumns.coerceAtLeast(1) == dockPage }
