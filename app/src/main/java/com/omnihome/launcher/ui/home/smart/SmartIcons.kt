package com.omnihome.launcher.ui.home.smart

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.omnihome.launcher.data.model.AppCategory
import com.omnihome.launcher.data.model.AppEntry
import com.omnihome.launcher.data.model.HomeFolder
import com.omnihome.launcher.data.model.LauncherSettings
import com.omnihome.launcher.ui.components.AppIconTile
import com.omnihome.launcher.ui.components.BoundsHolder
import com.omnihome.launcher.ui.components.FolderIconTile
import com.omnihome.launcher.ui.home.categoryIcon
import com.omnihome.launcher.ui.home.computeGridIconSizeDp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Pictures a category tab can use. The name is what gets saved. */
val SmartCategoryIcons: List<Pair<String, ImageVector>> = listOf(
    "folder" to Icons.Rounded.Folder,
    "star" to Icons.Rounded.Star,
    "heart" to Icons.Rounded.Favorite,
    "call" to Icons.Rounded.Call,
    "chat" to Icons.Rounded.Forum,
    "mail" to Icons.Rounded.Email,
    "group" to Icons.Rounded.Group,
    "web" to Icons.Rounded.Language,
    "play" to Icons.Rounded.PlayCircle,
    "music" to Icons.Rounded.MusicNote,
    "movie" to Icons.Rounded.Movie,
    "camera" to Icons.Rounded.CameraAlt,
    "photo" to Icons.Rounded.Photo,
    "games" to Icons.Rounded.SportsEsports,
    "wallet" to Icons.Rounded.AccountBalanceWallet,
    "cart" to Icons.Rounded.ShoppingCart,
    "food" to Icons.Rounded.Restaurant,
    "work" to Icons.Rounded.Work,
    "school" to Icons.Rounded.School,
    "code" to Icons.Rounded.Code,
    "tools" to Icons.Rounded.Build,
    "settings" to Icons.Rounded.Settings,
    "map" to Icons.Rounded.Map,
    "travel" to Icons.Rounded.Flight,
    "car" to Icons.Rounded.DirectionsCar,
    "home" to Icons.Rounded.Home,
    "fitness" to Icons.Rounded.FitnessCenter,
    "health" to Icons.Rounded.LocalHospital,
    "kids" to Icons.Rounded.ChildCare,
    "more" to Icons.Rounded.MoreHoriz
)

fun smartCategoryIcon(category: SmartCategory): ImageVector {
    SmartCategoryIcons.firstOrNull { it.first == category.icon }?.let { return it.second }
    val builtIn = AppCategory.entries.firstOrNull { it.name == category.id }
    return if (builtIn != null) categoryIcon(builtIn) else Icons.Rounded.Folder
}

/**
 * Touches of one home icon: tap, double tap, swipe up, long press, and optional reorder drag.
 * A tap waits for a second one only when [wantsDoubleTap] says the icon has a double tap action.
 */
private suspend fun PointerInputScope.detectIconGestures(
    wantsDoubleTap: () -> Boolean,
    wantsSwipeUp: () -> Boolean,
    canReorderDrag: () -> Boolean,
    reorderImmediate: () -> Boolean,
    onPressed: (Boolean) -> Unit,
    onTap: () -> Unit,
    onDoubleTap: () -> Unit,
    onSwipeUp: () -> Unit,
    onLongPress: () -> Unit,
    onReorderDragStart: (Offset) -> Unit,
    onReorderDragMove: (Offset) -> Unit,
    onReorderDragEnd: () -> Unit,
    onReorderDragCancel: () -> Unit
) {
    awaitEachGesture {
        val down = awaitFirstDown()
        down.consume()
        onPressed(true)
        var draggingStarted = false
        var dragCompleted = false
        try {
            val slop = viewConfiguration.touchSlop
            if (reorderImmediate() && canReorderDrag()) {
                var tapped = false
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) {
                        change.consume()
                        if (draggingStarted) {
                            dragCompleted = true
                            onReorderDragEnd()
                        } else {
                            tapped = true
                        }
                        break
                    }
                    if (!draggingStarted) {
                        if ((change.position - down.position).getDistance() > slop) {
                            change.consume()
                            onPressed(false)
                            draggingStarted = true
                            onReorderDragStart(down.position)
                            onReorderDragMove(change.position)
                        }
                    } else {
                        change.consume()
                        onReorderDragMove(change.position)
                    }
                }
                if (tapped) onTap()
                return@awaitEachGesture
            }

            var tapped = false
            var swiping = false
            val ended = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (change.isConsumed) break // a pager or list took the finger
                    if (!change.pressed) {
                        change.consume()
                        tapped = true
                        break
                    }
                    val d = change.position - down.position
                    if (d.getDistance() > slop) {
                        if (wantsSwipeUp() && d.y < 0f && abs(d.y) > abs(d.x) * 1.4f) {
                            change.consume()
                            swiping = true
                        }
                        break
                    }
                }
                true
            }
            when {
                ended == null -> {
                    onLongPress()
                    // the finger is still down: keep its moves away from the page behind,
                    // and if the user slides past touchSlop while reordering is enabled, begin dragging
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        event.changes.forEach { it.consume() }
                        if (event.changes.none { it.pressed }) {
                            if (draggingStarted) {
                                dragCompleted = true
                                onReorderDragEnd()
                            }
                            break
                        }
                        if (canReorderDrag() && change != null) {
                            if (!draggingStarted) {
                                if ((change.position - down.position).getDistance() > slop) {
                                    draggingStarted = true
                                    onPressed(false)
                                    onReorderDragStart(down.position)
                                    onReorderDragMove(change.position)
                                }
                            } else {
                                onReorderDragMove(change.position)
                            }
                        }
                    }
                }
                swiping -> {
                    var fired = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        change.consume()
                        if (!change.pressed) break
                        if (!fired && down.position.y - change.position.y > slop * 3f) {
                            fired = true
                            onPressed(false)
                            onSwipeUp()
                        }
                    }
                }
                tapped -> {
                    if (wantsDoubleTap()) {
                        val second = withTimeoutOrNull(viewConfiguration.doubleTapTimeoutMillis) { awaitFirstDown() }
                        if (second == null) {
                            onTap()
                        } else {
                            second.consume()
                            waitForUpOrCancellation()?.consume()
                            onDoubleTap()
                        }
                    } else {
                        onTap()
                    }
                }
            }
        } finally {
            onPressed(false)
            if (draggingStarted && !dragCompleted) {
                onReorderDragCancel()
            }
        }
    }
}

/** A home icon of the Smart style. [onDoubleTap] and [onSwipeUp] are null when the icon has no such action. */
@Composable
fun SmartIcon(
    app: AppEntry,
    settings: LauncherSettings,
    iconSize: Dp,
    showLabel: Boolean,
    onTap: () -> Unit,
    onDoubleTap: (() -> Unit)?,
    onSwipeUp: (() -> Unit)?,
    onLongPress: (Rect) -> Unit,
    modifier: Modifier = Modifier,
    canReorderDrag: Boolean = false,
    reorderImmediate: Boolean = false,
    onReorderDragStart: ((Offset) -> Unit)? = null,
    onReorderDragMove: ((Offset) -> Unit)? = null,
    onReorderDragEnd: (() -> Unit)? = null,
    onReorderDragCancel: (() -> Unit)? = null
) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (pressed) 0.9f else 1f, label = "smartPress")
    val haptics = LocalHapticFeedback.current
    val bounds = remember { BoundsHolder() }
    val tap by rememberUpdatedState(onTap)
    val doubleTap by rememberUpdatedState(onDoubleTap)
    val swipeUp by rememberUpdatedState(onSwipeUp)
    val longPress by rememberUpdatedState(onLongPress)
    val reorderAllowed by rememberUpdatedState(canReorderDrag)
    val reorderInstant by rememberUpdatedState(reorderImmediate)
    val dragStart by rememberUpdatedState(onReorderDragStart)
    val dragMove by rememberUpdatedState(onReorderDragMove)
    val dragEnd by rememberUpdatedState(onReorderDragEnd)
    val dragCancel by rememberUpdatedState(onReorderDragCancel)
    AppIconTile(
        app = app,
        settings = settings,
        iconSize = iconSize,
        showLabel = showLabel,
        trackLaunchBounds = true,
        modifier = modifier
            .onGloballyPositioned { bounds.rect = it.boundsInRoot() }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .pointerInput(Unit) {
                detectIconGestures(
                    wantsDoubleTap = { doubleTap != null },
                    wantsSwipeUp = { swipeUp != null },
                    canReorderDrag = { reorderAllowed },
                    reorderImmediate = { reorderInstant },
                    onPressed = { pressed = it },
                    onTap = { tap() },
                    onDoubleTap = { doubleTap?.invoke() },
                    onSwipeUp = { swipeUp?.invoke() },
                    onLongPress = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        longPress(bounds.rect)
                    },
                    onReorderDragStart = { off ->
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        dragStart?.invoke(off)
                    },
                    onReorderDragMove = { pos -> dragMove?.invoke(pos) },
                    onReorderDragEnd = { dragEnd?.invoke() },
                    onReorderDragCancel = { dragCancel?.invoke() }
                )
            }
    )
}

/** A folder tile on the Smart home page supporting tap to open and long-press menu. */
@Composable
fun SmartFolderIcon(
    folder: HomeFolder,
    appMap: Map<String, AppEntry>,
    settings: LauncherSettings,
    iconSize: Dp,
    showLabel: Boolean,
    onTap: () -> Unit,
    onLongPress: (Rect) -> Unit,
    modifier: Modifier = Modifier
) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (pressed) 0.9f else 1f, label = "smartFolderPress")
    val haptics = LocalHapticFeedback.current
    val bounds = remember { BoundsHolder() }
    val tap by rememberUpdatedState(onTap)
    val longPress by rememberUpdatedState(onLongPress)
    FolderIconTile(
        folder = folder,
        appMap = appMap,
        settings = settings,
        iconSize = iconSize,
        showLabel = showLabel,
        modifier = modifier
            .onGloballyPositioned { bounds.rect = it.boundsInRoot() }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .pointerInput(Unit) {
                detectIconGestures(
                    wantsDoubleTap = { false },
                    wantsSwipeUp = { false },
                    canReorderDrag = { false },
                    reorderImmediate = { false },
                    onPressed = { pressed = it },
                    onTap = { tap() },
                    onDoubleTap = {},
                    onSwipeUp = {},
                    onLongPress = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        longPress(bounds.rect)
                    },
                    onReorderDragStart = {},
                    onReorderDragMove = {},
                    onReorderDragEnd = {},
                    onReorderDragCancel = {}
                )
            }
    )
}

/**
 * The favourite apps and folders of the home page in the chosen arrangement.
 * [icon] draws one item at the given size, with or without its name.
 */
@Composable
fun SmartFavourites(
    apps: List<AppEntry>,
    cfg: SmartConfig,
    settings: LauncherSettings,
    maxWidth: Dp,
    modifier: Modifier = Modifier,
    icon: @Composable (app: AppEntry, size: Dp, label: Boolean) -> Unit
) {
    SmartFavouritesItems(
        items = apps,
        itemKey = { it.key },
        cfg = cfg,
        settings = settings,
        maxWidth = maxWidth,
        modifier = modifier,
        content = icon
    )
}

/**
 * Generic layout for Smart home favourites (apps and home folders) in the chosen arrangement.
 */
@Composable
fun <T> SmartFavouritesItems(
    items: List<T>,
    itemKey: (T) -> Any,
    cfg: SmartConfig,
    settings: LauncherSettings,
    maxWidth: Dp,
    modifier: Modifier = Modifier,
    rowScrollEnabled: Boolean = true,
    content: @Composable (item: T, size: Dp, label: Boolean) -> Unit
) {
    if (items.isEmpty()) return
    val refCols = cfg.homeColumns.coerceIn(3, 6)
    val base = computeGridIconSizeDp(
        widthDp = maxWidth.value,
        columns = refCols,
        sideMarginDp = 4f,
        iconSizePercent = settings.iconSizePercent
    ).dp
    when (cfg.homeLayout) {
        SmartHomeLayout.GRID -> {
            val cols = refCols
            val size = base
            Column(modifier.fillMaxWidth()) {
                items.chunked(cols).forEach { row ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 9.dp)
                    ) {
                        row.forEach { item ->
                            key(itemKey(item)) {
                                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { content(item, size, cfg.homeLabels) }
                            }
                        }
                        repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }

        SmartHomeLayout.ROW -> {
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                modifier = modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState(), enabled = rowScrollEnabled)
                    .padding(vertical = 9.dp)
            ) {
                items.forEach { item -> key(itemKey(item)) { content(item, base, cfg.homeLabels) } }
            }
        }

        SmartHomeLayout.FLOWER -> {
            val ring1 = items.drop(1).take(6)
            val ring2 = items.drop(7)
            val factor = when {
                items.size <= 1 -> 1f
                ring2.isEmpty() -> 3.4f
                else -> 5.5f
            }
            val pitch = minOf(base + 8.dp, maxWidth / factor)
            val size = pitch - 8.dp
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier
                    .fillMaxWidth()
                    .height(pitch * factor)
            ) {
                key(itemKey(items[0])) { content(items[0], size, false) }
                ring1.forEachIndexed { i, item ->
                    val angle = (-90.0 + i * 360.0 / ring1.size) * PI / 180.0
                    val r = pitch * 1.18f
                    key(itemKey(item)) {
                        Box(Modifier.offset(x = r * cos(angle).toFloat(), y = r * sin(angle).toFloat())) { content(item, size, false) }
                    }
                }
                ring2.forEachIndexed { i, item ->
                    val angle = (-75.0 + i * 360.0 / maxOf(ring2.size, 6)) * PI / 180.0
                    val r = pitch * 2.22f
                    key(itemKey(item)) {
                        Box(Modifier.offset(x = r * cos(angle).toFloat(), y = r * sin(angle).toFloat())) { content(item, size, false) }
                    }
                }
            }
        }

        SmartHomeLayout.ARC -> {
            // quarter circles around the bottom corner your thumb rests in
            val radii = listOf(1.55f, 2.7f, 3.85f, 5.0f)
            val arcs = ArrayList<List<T>>()
            var rest = items
            for (r in radii) {
                if (rest.isEmpty()) break
                val capacity = (PI / 2 * r).toInt() + 1
                arcs.add(rest.take(capacity))
                rest = rest.drop(capacity)
            }
            val outer = radii[arcs.size - 1]
            val pitch = minOf(base + 8.dp, maxWidth / (outer + 0.9f))
            val size = pitch - 8.dp
            val right = cfg.arcRightHand
            Box(
                modifier
                    .fillMaxWidth()
                    .height(pitch * outer + size)
            ) {
                arcs.forEachIndexed { k, list ->
                    val r = pitch * radii[k]
                    list.forEachIndexed { i, item ->
                        val deg = if (list.size == 1) 45.0 else 90.0 * i / (list.size - 1)
                        val angle = deg * PI / 180.0
                        val dx = r * cos(angle).toFloat()
                        val dy = r * sin(angle).toFloat()
                        key(itemKey(item)) {
                            Box(
                                Modifier
                                    .align(if (right) Alignment.BottomEnd else Alignment.BottomStart)
                                    .offset(x = if (right) -dx else dx, y = -dy)
                            ) { content(item, size, false) }
                        }
                    }
                }
            }
        }

        SmartHomeLayout.HONEYCOMB -> {
            val cols = cfg.homeColumns.coerceIn(3, 5)
            val pitch = minOf(base + 12.dp, maxWidth / (cols + 0.6f))
            val iconSz = (pitch - 10.dp).coerceAtLeast(36.dp)
            val rowsList = items.chunked(cols)
            val totalH = pitch * (0.86f * (rowsList.size - 1).coerceAtLeast(0) + 1.15f)
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .height(totalH)
            ) {
                rowsList.forEachIndexed { rIdx, rowItems ->
                    val stagger = if (rIdx % 2 == 1) pitch * 0.5f else 0.dp
                    val rowW = pitch * rowItems.size
                    val startX = ((maxWidth - rowW - (if (rIdx % 2 == 1) pitch * 0.5f else 0.dp)) / 2f).coerceAtLeast(0.dp) + stagger
                    val yOff = pitch * 0.86f * rIdx
                    rowItems.forEachIndexed { cIdx, item ->
                        key(itemKey(item)) {
                            Box(
                                modifier = Modifier.offset(x = startX + pitch * cIdx, y = yOff)
                            ) {
                                content(item, iconSz, cfg.homeLabels)
                            }
                        }
                    }
                }
            }
        }
    }
}
