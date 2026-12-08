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
import com.omnihome.launcher.data.model.LauncherSettings
import com.omnihome.launcher.ui.components.AppIconTile
import com.omnihome.launcher.ui.components.BoundsHolder
import com.omnihome.launcher.ui.home.categoryIcon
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
 * Touches of one home icon: tap, double tap, swipe up and long press.
 * A tap waits for a second one only when [wantsDoubleTap] says the icon has a double tap action.
 */
private suspend fun PointerInputScope.detectIconGestures(
    wantsDoubleTap: () -> Boolean,
    wantsSwipeUp: () -> Boolean,
    onPressed: (Boolean) -> Unit,
    onTap: () -> Unit,
    onDoubleTap: () -> Unit,
    onSwipeUp: () -> Unit,
    onLongPress: () -> Unit
) {
    awaitEachGesture {
        val down = awaitFirstDown()
        down.consume()
        onPressed(true)
        try {
            val slop = viewConfiguration.touchSlop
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
                    // the finger is still down: keep its moves away from the page behind
                    while (true) {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                        if (event.changes.none { it.pressed }) break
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
    modifier: Modifier = Modifier
) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (pressed) 0.9f else 1f, label = "smartPress")
    val haptics = LocalHapticFeedback.current
    val bounds = remember { BoundsHolder() }
    val tap by rememberUpdatedState(onTap)
    val doubleTap by rememberUpdatedState(onDoubleTap)
    val swipeUp by rememberUpdatedState(onSwipeUp)
    val longPress by rememberUpdatedState(onLongPress)
    AppIconTile(
        app = app,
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
                    wantsDoubleTap = { doubleTap != null },
                    wantsSwipeUp = { swipeUp != null },
                    onPressed = { pressed = it },
                    onTap = { tap() },
                    onDoubleTap = { doubleTap?.invoke() },
                    onSwipeUp = { swipeUp?.invoke() },
                    onLongPress = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        longPress(bounds.rect)
                    }
                )
            }
    )
}

/**
 * The favourite apps of the home page in the chosen arrangement.
 * [icon] draws one app at the given size, with or without its name.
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
    if (apps.isEmpty()) return
    val base = 58.dp * (settings.iconSizePercent / 100f)
    when (cfg.homeLayout) {
        SmartHomeLayout.GRID -> {
            val cols = cfg.homeColumns.coerceIn(3, 6)
            val size = minOf(base, maxWidth / cols - 10.dp)
            Column(modifier.fillMaxWidth()) {
                apps.chunked(cols).forEach { row ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 9.dp)
                    ) {
                        row.forEach { app ->
                            key(app.key) {
                                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { icon(app, size, cfg.homeLabels) }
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
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 9.dp)
            ) {
                apps.forEach { app -> key(app.key) { icon(app, base, cfg.homeLabels) } }
            }
        }

        SmartHomeLayout.FLOWER -> {
            val ring1 = apps.drop(1).take(6)
            val ring2 = apps.drop(7)
            val factor = when {
                apps.size <= 1 -> 1f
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
                key(apps[0].key) { icon(apps[0], size, false) }
                ring1.forEachIndexed { i, app ->
                    val angle = (-90.0 + i * 360.0 / ring1.size) * PI / 180.0
                    val r = pitch * 1.18f
                    key(app.key) {
                        Box(Modifier.offset(x = r * cos(angle).toFloat(), y = r * sin(angle).toFloat())) { icon(app, size, false) }
                    }
                }
                ring2.forEachIndexed { i, app ->
                    val angle = (-75.0 + i * 360.0 / maxOf(ring2.size, 6)) * PI / 180.0
                    val r = pitch * 2.22f
                    key(app.key) {
                        Box(Modifier.offset(x = r * cos(angle).toFloat(), y = r * sin(angle).toFloat())) { icon(app, size, false) }
                    }
                }
            }
        }

        SmartHomeLayout.ARC -> {
            // quarter circles around the bottom corner your thumb rests in
            val radii = listOf(1.55f, 2.7f, 3.85f, 5.0f)
            val arcs = ArrayList<List<AppEntry>>()
            var rest = apps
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
                    list.forEachIndexed { i, app ->
                        val deg = if (list.size == 1) 45.0 else 90.0 * i / (list.size - 1)
                        val angle = deg * PI / 180.0
                        val dx = r * cos(angle).toFloat()
                        val dy = r * sin(angle).toFloat()
                        key(app.key) {
                            Box(
                                Modifier
                                    .align(if (right) Alignment.BottomEnd else Alignment.BottomStart)
                                    .offset(x = if (right) -dx else dx, y = -dy)
                            ) { icon(app, size, false) }
                        }
                    }
                }
            }
        }
    }
}
