package com.omnihome.launcher.ui.home

import android.app.WallpaperManager
import android.graphics.Typeface
import android.os.SystemClock
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import coil.compose.AsyncImage
import com.omnihome.launcher.ui.components.LocalOmniMotion
import com.omnihome.launcher.ui.components.OmniHapticKind
import com.omnihome.launcher.ui.components.OmniMotion
import com.omnihome.launcher.ui.components.rememberOmniHaptic
import com.omnihome.launcher.ui.components.trackIconBounds
import com.omnihome.launcher.data.model.ReadyWidgetKind
import com.omnihome.launcher.ui.look.LauncherWallpaperLayer
import com.omnihome.launcher.ui.look.omniLiquidGlass
import com.omnihome.launcher.ui.theme.LocalOmniLiquidGlass
import com.omnihome.launcher.ui.theme.LocalOmniTokens
import com.omnihome.launcher.ui.home.ios.stackMembers
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import com.omnihome.launcher.ui.theme.LocalOmniIsLight
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.AppMenuRequest
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.*
import com.omnihome.launcher.ui.components.AnchoredPopup
import com.omnihome.launcher.ui.components.AppIconImage
import com.omnihome.launcher.ui.components.AppIconTile
import com.omnihome.launcher.ui.components.AppPickerDialog
import com.omnihome.launcher.ui.components.FolderIconImage
import com.omnihome.launcher.ui.components.FolderIconTile
import com.omnihome.launcher.ui.components.LabelShadow
import com.omnihome.launcher.ui.components.MenuDivider
import com.omnihome.launcher.ui.components.MenuHeader
import com.omnihome.launcher.ui.components.MenuRow
import com.omnihome.launcher.ui.components.NotificationCard
import com.omnihome.launcher.ui.components.ShortcutRow
import com.omnihome.launcher.ui.components.centroidOf
import com.omnihome.launcher.ui.components.novaUpdate
import com.omnihome.launcher.ui.components.spanOf
import com.omnihome.launcher.ui.theme.iconShapeToCompose
import com.omnihome.launcher.ui.theme.omniGlassCard
import com.omnihome.launcher.ui.widgets.LocalWidgetDefaultCornerDp
import com.omnihome.launcher.ui.widgets.WidgetView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.floor
import kotlin.math.roundToInt

/** What would happen if the dragged item were dropped right now. */
sealed interface DropAction {
    data object None : DropAction
    data class Zone(val index: Int) : DropAction
    data class Move(val page: Int, val col: Float, val row: Float) : DropAction
    data class Swap(val otherId: String, val page: Int, val col: Float, val row: Float) : DropAction
    data class IntoFolder(val targetId: String, val page: Int, val col: Float, val row: Float) : DropAction
}

data class ItemMenu(val item: GridItem, val anchor: Rect)

/** Everything about the desktop that changes while the user touches it. */
@Stable
class DesktopUiState {
    var dragItem by mutableStateOf<GridItem?>(null)
    var dragPos by mutableStateOf(Offset.Zero)
    var dragGrab by mutableStateOf(Offset.Zero)
    var dragSize by mutableStateOf(Size.Zero)
    var hover by mutableStateOf<DropAction>(DropAction.None)

    /** iOS "jiggle" mode. */
    var editMode by mutableStateOf(false)
    var pressedId by mutableStateOf<String?>(null)

    /** Long-press menu of a folder or widget. Apps use the shared app menu. */
    var itemMenu by mutableStateOf<ItemMenu?>(null)
    var resizeId by mutableStateOf<String?>(null)
    var removeAsk by mutableStateOf<GridItem?>(null)

    /** Which page of a multi-page dock is showing (Nova). */
    var dockPage by mutableStateOf(0)

    /** App key whose "swipe down opens" app is being chosen (Nova). */
    var swipeDownFor by mutableStateOf<String?>(null)
}

/** Where things are on screen, in pixels, in the host's own coordinates. */
class DesktopGeometry(
    val width: Float,
    val height: Float,
    val pageLeft: Float,
    val pageTop: Float,
    val pageW: Float,
    val pageH: Float,
    val cols: Int,
    val rows: Int,
    val dockLeft: Float,
    val dockTop: Float,
    val dockW: Float,
    val dockH: Float,
    val dockCols: Int,
    val dropBarBottom: Float,
    /** iOS look: dock items packed side by side and centred (item id -> position), used outside edit mode. */
    val dockPacked: Map<String, Int> = emptyMap()
) {
    val cellW: Float get() = pageW / cols
    val cellH: Float get() = pageH / rows
    val slotW: Float get() = dockW / dockCols.coerceAtLeast(1)

    fun cellRect(col: Float, row: Float, spanX: Int, spanY: Int) = Rect(
        pageLeft + col * cellW,
        pageTop + row * cellH,
        pageLeft + (col + spanX) * cellW,
        pageTop + (row + spanY) * cellH
    )

    fun slotRect(slot: Int) = Rect(dockLeft + slot * slotW, dockTop, dockLeft + (slot + 1) * slotW, dockTop + dockH)

    fun rectOf(item: GridItem): Rect =
        if (item.page == DOCK_PAGE) {
            val packed = dockPacked[item.id]
            if (packed != null) {
                val shift = (dockCols - dockPacked.size).coerceAtLeast(0) * slotW * 0.5f
                Rect(dockLeft + shift + packed * slotW, dockTop, dockLeft + shift + (packed + 1) * slotW, dockTop + dockH)
            } else slotRect(item.col.toInt() % dockCols.coerceAtLeast(1))
        }
        else cellRect(item.col, item.row, item.spanX, item.spanY)

    fun inDock(p: Offset) = dockH > 0f && p.y >= dockTop && p.y <= dockTop + dockH
    fun inPage(p: Offset) = p.x >= pageLeft && p.x <= pageLeft + pageW && p.y >= pageTop && p.y <= pageTop + pageH
}

private class DesktopEnv(
    val mode: HomeMode,
    val ui: DesktopUiState,
    val vm: MainViewModel,
    val pagerState: PagerState,
    val scope: CoroutineScope,
    val leading: Int,
    val geo: () -> DesktopGeometry,
    val layout: () -> DesktopLayout,
    val settings: () -> LauncherSettings,
    val appMap: () -> Map<String, AppEntry>,
    val haptic: () -> Unit,
    val onEmptyLongPress: () -> Unit,
    val onSwipeUp: (GridItem?) -> Unit,
    val onSwipeDown: (Float, Float) -> Unit,
    /** Null in the iOS style. */
    val nova: () -> NovaConfig?,
    val dockPages: () -> Int,
    /** Runs a named gesture; false when nothing is set for it. */
    val gesture: (String) -> Boolean,
    /** Rotation and double-tap-swipe are only looked for when the host handles them. */
    val extraGestures: () -> Boolean,
    val onItemTap: (GridItem, Rect) -> Boolean,
    val onItemSwipeDown: (GridItem, Rect) -> Boolean,
    val rootOrigin: () -> Offset = { Offset.Zero }
)

private enum class Phase { WAIT, SWIPE, PAGER, LONG, DRAG, MULTI, DOCK, WRAP, DONE }

/** Angle of the line between the first two fingers, in degrees. */
private fun angleOf(points: List<PointerInputChange>): Float {
    if (points.size < 2) return 0f
    val sorted = points.sortedBy { it.id.value }
    val d = sorted[1].position - sorted[0].position
    return Math.toDegrees(atan2(d.y, d.x).toDouble()).toFloat()
}

private fun angleDelta(now: Float, start: Float): Float {
    var d = now - start
    while (d > 180f) d -= 360f
    while (d < -180f) d += 360f
    return d
}

/** The gestures every style has, used when the host does not handle them itself. */
private fun runSharedGesture(vm: MainViewModel, gestures: GestureConfig, id: String): Boolean {
    val (action, slot) = when (id) {
        "doubleTap" -> gestures.doubleTap to "doubleTap"
        "pinchIn" -> gestures.pinchIn to "pinchIn"
        "pinchOut" -> gestures.pinchOut to "pinchOut"
        "twoUp" -> gestures.twoFingerSwipeUp to "twoFingerSwipeUp"
        "twoDown" -> gestures.twoFingerSwipeDown to "twoFingerSwipeDown"
        else -> return false
    }
    vm.executeGesture(action, slot)
    return true
}

private fun hitTest(layout: DesktopLayout, g: DesktopGeometry, page: Int, pos: Offset, dockPage: Int = 0): GridItem? {
    if (g.inDock(pos)) {
        if (pos.x < g.dockLeft || pos.x > g.dockLeft + g.dockW) return null
        if (g.dockPacked.isNotEmpty()) {
            val shift = (g.dockCols - g.dockPacked.size).coerceAtLeast(0) * g.slotW * 0.5f
            val idx = ((pos.x - g.dockLeft - shift) / g.slotW).let { if (it < 0f) -1 else it.toInt() }
            val id = g.dockPacked.entries.firstOrNull { it.value == idx }?.key ?: return null
            return layout.items.firstOrNull { it.id == id }
        }
        val slot = ((pos.x - g.dockLeft) / g.slotW).toInt() + dockPage * g.dockCols
        return layout.items.firstOrNull { it.page == DOCK_PAGE && it.col.toInt() == slot }
    }
    if (!g.inPage(pos)) return null
    val cx = (pos.x - g.pageLeft) / g.cellW
    val cy = (pos.y - g.pageTop) / g.cellH
    return layout.items.lastOrNull {
        it.page == page && cx >= it.col && cx < it.col + it.spanX && cy >= it.row && cy < it.row + it.spanY
    }
}

private fun computeDrop(env: DesktopEnv, pos: Offset): DropAction {
    val item = env.ui.dragItem ?: return DropAction.None
    val g = env.geo()
    val layout = env.layout()

    if (env.mode == HomeMode.GRID && pos.y < g.dropBarBottom) {
        val zones = if (item.type == GridItemType.APP) 3 else 1
        return DropAction.Zone(((pos.x / g.width) * zones).toInt().coerceIn(0, zones - 1))
    }

    if (g.dockH > 0f && pos.y >= g.dockTop - g.dockH * 0.15f && item.type != GridItemType.WIDGET) {
        val local = ((pos.x - g.dockLeft) / g.slotW).toInt().coerceIn(0, g.dockCols - 1)
        // slots are numbered through all dock pages
        val slot = local + env.ui.dockPage * g.dockCols
        val occupant = layout.items.firstOrNull { it.page == DOCK_PAGE && it.col.toInt() == slot && it.id != item.id }
        if (occupant == null) return DropAction.Move(DOCK_PAGE, slot.toFloat(), 0f)
        val centre = g.dockLeft + (local + 0.5f) * g.slotW
        return if (item.type == GridItemType.APP && abs(pos.x - centre) < g.slotW * 0.2f) {
            DropAction.IntoFolder(occupant.id, DOCK_PAGE, slot.toFloat(), 0f)
        } else {
            DropAction.Swap(occupant.id, DOCK_PAGE, slot.toFloat(), 0f)
        }
    }

    val page = env.pagerState.currentPage - env.leading
    if (page < 0 || page >= layout.pageCount) return DropAction.None
    val single = item.spanX == 1 && item.spanY == 1
    var col: Float
    var row: Float
    if (single) {
        val fx = (pos.x - g.pageLeft) / g.cellW
        val fy = (pos.y - g.pageTop) / g.cellH
        if (env.settings().enableSubgridPositioning) {
            col = ((fx - 0.5f) * 2f).roundToInt() / 2f
            row = ((fy - 0.5f) * 2f).roundToInt() / 2f
        } else {
            col = floor(fx)
            row = floor(fy)
        }
    } else {
        val fx = (pos.x - env.ui.dragGrab.x - g.pageLeft) / g.cellW
        val fy = (pos.y - env.ui.dragGrab.y - g.pageTop) / g.cellH
        if (env.nova() != null && env.settings().enableSubgridPositioning) {
            col = (fx * 2f).roundToInt() / 2f
            row = (fy * 2f).roundToInt() / 2f
        } else {
            col = fx.roundToInt().toFloat()
            row = fy.roundToInt().toFloat()
        }
    }
    col = col.coerceIn(0f, (layout.columns - item.spanX).toFloat().coerceAtLeast(0f))
    row = row.coerceIn(0f, (layout.rows - item.spanY).toFloat().coerceAtLeast(0f))

    val others = layout.itemsAt(page, col, row, item.spanX, item.spanY, ignoreId = item.id)
    if (others.isEmpty()) return DropAction.Move(page, col, row)
    if (others.size == 1) {
        val o = others[0]
        val oSingle = o.spanX == 1 && o.spanY == 1
        if (oSingle && single) {
            val centre = g.cellRect(o.col, o.row, 1, 1).center
            val near = abs(pos.x - centre.x) < g.cellW * 0.24f && abs(pos.y - centre.y) < g.cellH * 0.24f
            return if (item.type == GridItemType.APP && near) DropAction.IntoFolder(o.id, page, o.col, o.row)
            else DropAction.Swap(o.id, page, o.col, o.row)
        }
    }
    // Nova can let widgets and icons sit on top of each other
    if (env.nova()?.allowOverlap == true && (!single || others.any { it.spanX > 1 || it.spanY > 1 })) {
        return DropAction.Move(page, col, row)
    }
    val spot = layout.findNearestFreeCell(page, col, row, item.spanX, item.spanY, ignoreId = item.id)
    return if (spot != null) DropAction.Move(page, spot.first.toFloat(), spot.second.toFloat()) else DropAction.None
}

private fun performDrop(env: DesktopEnv, action: DropAction) {
    val item = env.ui.dragItem ?: return
    val vm = env.vm
    when (action) {
        is DropAction.Zone -> when {
            action.index == 0 -> vm.removeItem(env.mode, item.id)
            item.type == GridItemType.APP && action.index == 1 -> env.appMap()[item.ref]?.let { vm.openAppInfo(it) }
            item.type == GridItemType.APP && action.index == 2 -> vm.uninstallApp(item.ref.substringBefore("/"))
        }
        is DropAction.Move -> {
            if (action.page != item.page || action.col != item.col || action.row != item.row) {
                vm.moveItem(env.mode, item.id, action.page, action.col, action.row)
            } else {
                vm.trimPages(env.mode)
            }
        }
        is DropAction.Swap -> vm.swapItems(env.mode, item.id, action.otherId)
        is DropAction.IntoFolder -> vm.dropOnItem(env.mode, item.id, action.targetId)
        DropAction.None -> {
            vm.trimPages(env.mode)
            if (env.geo().inPage(env.ui.dragPos)) vm.showToast("No room here")
        }
    }
}

private fun turnPage(env: DesktopEnv, dir: Int) {
    val layout = env.layout()
    val dragged = env.ui.dragItem ?: return
    val g = env.geo()
    val dockPages = env.dockPages()
    if (dockPages > 1 && g.dockH > 0f && env.ui.dragPos.y >= g.dockTop) {
        // held at the edge of the dock: turn the dock, not the desktop
        env.ui.dockPage = (env.ui.dockPage + dir).coerceIn(0, dockPages - 1)
        return
    }
    val cur = env.pagerState.currentPage - env.leading
    val target = cur + dir
    if (target < 0) return
    if (target >= layout.pageCount) {
        // a fresh page appears at the far right, but only if this one is not about to be left empty
        val othersHere = layout.pageItems(cur).any { it.id != dragged.id }
        if (!othersHere || layout.pageCount >= 15) return
        env.vm.addPage(env.mode)
        env.scope.launch {
            delay(140)
            env.pagerState.animateScrollToPage(target + env.leading)
        }
    } else {
        env.scope.launch { env.pagerState.animateScrollToPage(target + env.leading) }
    }
}

/**
 * One detector for the whole desktop. It sees touches before the pager and the icons,
 * works out what is under the finger from the grid maths, and only takes the touch
 * over once it knows the user is not paging sideways.
 */
private suspend fun PointerInputScope.desktopGestures(env: DesktopEnv) {
    var lastTapTime = 0L
    var lastTapPos = Offset.Zero
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val ui = env.ui
        val g = env.geo()
        val layout = env.layout()
        val deskPage = env.pagerState.currentPage - env.leading
        if (deskPage < 0 || deskPage >= layout.pageCount) return@awaitEachGesture
        if (env.pagerState.isScrollInProgress) return@awaitEachGesture

        val slop = viewConfiguration.touchSlop
        val edge = 30.dp.toPx()
        val start = down.position
        val hit = hitTest(layout, g, deskPage, start, ui.dockPage)
        // a second touch right after a tap on empty space may become "double tap, then swipe"
        val afterTap = env.extraGestures() && hit == null && down.uptimeMillis - lastTapTime < 350L &&
            (start - lastTapPos).getDistance() < slop * 8
        var startAngle = 0f
        val longMs = if (ui.editMode && hit != null) 140L else viewConfiguration.longPressTimeoutMillis
        var latest = down.uptimeMillis
        var phase = Phase.WAIT
        var fired = false
        var startSpan = 0f
        var startCentroid = Offset.Zero
        var edgeDir = 0
        var edgeSince = 0L

        ui.pressedId = hit?.takeIf { it.type != GridItemType.WIDGET }?.id
        // in jiggle mode the widgets must not react to taps
        if (ui.editMode && hit?.type == GridItemType.WIDGET) down.consume()

        try {
            while (true) {
                val event: PointerEvent? = when (phase) {
                    Phase.WAIT -> {
                        val remaining = longMs - (latest - down.uptimeMillis)
                        if (remaining <= 0L) null
                        else withTimeoutOrNull(remaining) { awaitPointerEvent(PointerEventPass.Initial) }
                    }
                    Phase.DRAG -> withTimeoutOrNull(110L) { awaitPointerEvent(PointerEventPass.Initial) }
                    else -> awaitPointerEvent(PointerEventPass.Initial)
                }

                if (event == null) {
                    if (phase == Phase.WAIT) {
                        // held still long enough: long press
                        ui.pressedId = null
                        env.haptic()
                        if (hit == null) {
                            env.onEmptyLongPress()
                            phase = Phase.DONE
                        } else if (ui.editMode) {
                            val rect = g.rectOf(hit)
                            ui.dragGrab = start - rect.topLeft
                            ui.dragSize = rect.size
                            ui.dragPos = start
                            ui.dragItem = hit
                            ui.hover = computeDrop(env, start)
                            phase = Phase.DRAG
                        } else {
                            val rect = g.rectOf(hit).translate(env.rootOrigin())
                            if (hit.type == GridItemType.APP && env.nova() == null) {
                                env.vm.showAppMenu(AppMenuRequest(hit.ref, rect, gridItemId = hit.id))
                            } else {
                                ui.itemMenu = ItemMenu(hit, rect)
                            }
                            phase = Phase.LONG
                        }
                    } else if (phase == Phase.DRAG) {
                        // no movement: check whether the finger is resting at a screen edge
                        val now = SystemClock.uptimeMillis()
                        if (edgeDir != 0 && now - edgeSince > 650L && !env.pagerState.isScrollInProgress) {
                            edgeSince = now
                            turnPage(env, edgeDir)
                        }
                    }
                    continue
                }

                event.changes.firstOrNull()?.let { latest = it.uptimeMillis }
                val pressed = event.changes.filter { it.pressed }

                if (pressed.isEmpty()) {
                    when (phase) {
                        Phase.WAIT -> {
                            ui.pressedId = null
                            if (hit != null) {
                                if (ui.editMode) {
                                    val rect = g.rectOf(hit)
                                    val inBadge = if (hit.type == GridItemType.WIDGET) {
                                        start.x < rect.left + 46.dp.toPx() && start.y < rect.top + 46.dp.toPx()
                                    } else {
                                        start.x < rect.left + rect.width * 0.5f && start.y < rect.top + rect.height * 0.45f
                                    }
                                    if (inBadge) ui.removeAsk = hit
                                    event.changes.forEach { it.consume() }
                                } else {
                                    val rootRect = g.rectOf(hit).translate(env.rootOrigin())
                                    if (!env.onItemTap(hit, rootRect)) {
                                        when (hit.type) {
                                            GridItemType.APP -> {
                                                val exact = env.vm.boundsTracker.visibleBoundsFor(hit.ref) ?: rootRect
                                                env.vm.launchKey(hit.ref, exact)
                                            }
                                            GridItemType.FOLDER -> {
                                                val curS = env.settings()
                                                val folder = curS.folders.firstOrNull { it.id == hit.ref }
                                                if (folder != null && (folder.id in curS.bigFolders || hit.spanX >= 2 || hit.spanY >= 2)) {
                                                    val itemRect = g.rectOf(hit)
                                                    val rx = ((start.x - itemRect.left) / itemRect.width.coerceAtLeast(1f)).coerceIn(0f, 1f)
                                                    val ry = ((start.y - itemRect.top) / itemRect.height.coerceAtLeast(1f)).coerceIn(0f, 1f)
                                                    when (val res = resolveBigFolderTap(folder, rx, ry)) {
                                                        is BigFolderTapResult.LaunchApp -> {
                                                            val exact = env.vm.boundsTracker.visibleBoundsFor(res.appKey) ?: rootRect
                                                            env.vm.launchKey(res.appKey, exact)
                                                        }
                                                        BigFolderTapResult.OpenFolder -> env.vm.setOpenFolder(hit.ref, rootRect)
                                                    }
                                                } else {
                                                    env.vm.setOpenFolder(hit.ref, rootRect)
                                                }
                                            }
                                            GridItemType.WORKBENCH_SET -> env.vm.launchWorkbenchSetById(hit.ref)
                                            GridItemType.WIDGET -> Unit
                                        }
                                    }
                                }
                            } else if (ui.editMode) {
                                ui.editMode = false
                            } else if (latest - lastTapTime < 320L && (start - lastTapPos).getDistance() < slop * 5) {
                                lastTapTime = 0L
                                env.gesture("doubleTap")
                            } else {
                                lastTapTime = latest
                                lastTapPos = start
                            }
                        }
                        Phase.DRAG -> {
                            performDrop(env, computeDrop(env, ui.dragPos))
                            ui.dragItem = null
                            ui.hover = DropAction.None
                            event.changes.forEach { it.consume() }
                        }
                        Phase.PAGER -> Unit
                        else -> event.changes.forEach { it.consume() }
                    }
                    break
                }

                if (pressed.size >= 2 && (phase == Phase.WAIT || phase == Phase.MULTI || (phase == Phase.SWIPE && !fired))) {
                    ui.pressedId = null
                    if (phase != Phase.MULTI) {
                        phase = Phase.MULTI
                        fired = false
                        startSpan = spanOf(pressed)
                        startCentroid = centroidOf(pressed)
                        startAngle = angleOf(pressed)
                    } else if (!fired) {
                        val dSpan = spanOf(pressed) - startSpan
                        val dy = centroidOf(pressed).y - startCentroid.y
                        val turn = if (env.extraGestures()) angleDelta(angleOf(pressed), startAngle) else 0f
                        if (abs(turn) > 28f && abs(dSpan) < slop * 5) {
                            fired = true
                            env.gesture(if (turn > 0f) "rotateCw" else "rotateCcw")
                        } else if (abs(dSpan) > slop * 5) {
                            fired = true
                            env.gesture(if (dSpan < 0) "pinchIn" else "pinchOut")
                        } else if (abs(dy) > slop * 5) {
                            fired = true
                            env.gesture(if (dy < 0) "twoUp" else "twoDown")
                        }
                    }
                    event.changes.forEach { it.consume() }
                    continue
                }

                val p = pressed.firstOrNull { it.id == down.id } ?: pressed.first()
                val pos = p.position
                val delta = pos - start

                when (phase) {
                    Phase.WAIT -> if (delta.getDistance() > slop) {
                        ui.pressedId = null
                        val pages = layout.pageCount
                        val wraps = env.mode == HomeMode.GRID && env.leading == 0 && pages > 1 &&
                            env.settings().infiniteHomeScroll &&
                            ((deskPage == 0 && delta.x > 0f) || (deskPage == pages - 1 && delta.x < 0f))
                        phase = when {
                            abs(delta.y) > abs(delta.x) -> Phase.SWIPE
                            env.dockPages() > 1 && g.inDock(start) -> Phase.DOCK
                            wraps -> Phase.WRAP
                            else -> Phase.PAGER
                        }
                    }
                    Phase.SWIPE -> {
                        if (!fired && abs(delta.y) > slop * 4) {
                            fired = true
                            if (delta.y < 0) {
                                if (afterTap && env.gesture("doubleTapSwipeUp")) lastTapTime = 0L
                                else env.onSwipeUp(hit)
                            } else if (afterTap && env.gesture("doubleTapSwipeDown")) {
                                lastTapTime = 0L
                            } else if (hit == null || !env.onItemSwipeDown(hit, g.rectOf(hit).translate(env.rootOrigin()))) {
                                env.onSwipeDown(start.x / g.width, start.y / g.height)
                            }
                        }
                        p.consume()
                    }
                    Phase.PAGER -> break
                    Phase.DOCK -> {
                        // sideways swipe on a dock with several pages
                        if (!fired && abs(delta.x) > slop * 3) {
                            fired = true
                            ui.dockPage = (ui.dockPage + if (delta.x < 0f) 1 else -1).coerceIn(0, env.dockPages() - 1)
                        }
                        p.consume()
                    }
                    Phase.WRAP -> {
                        // endless scrolling: past the last page comes the first one
                        if (!fired && abs(delta.x) > slop * 4) {
                            fired = true
                            val target = if (delta.x < 0f) 0 else layout.pageCount - 1
                            env.scope.launch { env.pagerState.animateScrollToPage(target) }
                        }
                        p.consume()
                    }
                    Phase.LONG -> {
                        if (hit != null && delta.getDistance() > slop && env.nova()?.lockDesktop == true) {
                            env.vm.showToast("Desktop is locked")
                            phase = Phase.DONE
                        } else if (hit != null && delta.getDistance() > slop) {
                            env.vm.dismissAppMenu()
                            ui.itemMenu = null
                            val rect = g.rectOf(hit)
                            ui.dragGrab = start - rect.topLeft
                            ui.dragSize = rect.size
                            ui.dragPos = pos
                            ui.dragItem = hit
                            if (env.mode == HomeMode.IOS) ui.editMode = true
                            phase = Phase.DRAG
                        }
                        p.consume()
                    }
                    Phase.DRAG -> {
                        ui.dragPos = pos
                        ui.hover = computeDrop(env, pos)
                        val dir = when {
                            pos.x < edge -> -1
                            pos.x > g.width - edge -> 1
                            else -> 0
                        }
                        val now = SystemClock.uptimeMillis()
                        if (dir != edgeDir) {
                            edgeDir = dir
                            edgeSince = now
                        } else if (dir != 0 && now - edgeSince > 650L && !env.pagerState.isScrollInProgress) {
                            edgeSince = now
                            turnPage(env, dir)
                        }
                        p.consume()
                    }
                    Phase.MULTI, Phase.DONE -> p.consume()
                }
            }
        } finally {
            ui.pressedId = null
            if (ui.dragItem != null) {
                ui.dragItem = null
                ui.hover = DropAction.None
                env.vm.trimPages(env.mode)
            }
        }
    }
}

/**
 * The paged icon grid with a dock that Nova and the iOS style share.
 * Pager pages before [leadingPages] and after the desktop pages are drawn by [extraPage].
 */
@Composable
fun DesktopHost(
    mode: HomeMode,
    layout: DesktopLayout,
    settings: LauncherSettings,
    appMap: Map<String, AppEntry>,
    vm: MainViewModel,
    ui: DesktopUiState,
    pagerState: PagerState,
    leadingPages: Int,
    trailingPages: Int,
    iosStyle: Boolean,
    topReserve: Dp,
    onEmptyLongPress: () -> Unit,
    onSwipeUp: (GridItem?) -> Unit,
    onSwipeDown: (xFraction: Float, yFraction: Float) -> Unit,
    indicator: @Composable (currentDesktopPage: Int, pageCount: Int) -> Unit,
    extraPage: @Composable (pagerPage: Int) -> Unit,
    /** Set by the Nova style only: scroll effect, dock pages, label and badge look, lock, overlap. */
    nova: NovaConfig? = null,
    /** Named gestures (double tap, pinch, rotate...). Returns false when nothing is set for one. */
    onGesture: ((id: String) -> Boolean)? = null,
    /** Return true to replace what a tap on an item normally does. */
    onItemTap: ((GridItem, Rect) -> Boolean)? = null,
    /** Return true when a swipe down that started on an item was used up. */
    onItemSwipeDown: ((GridItem, Rect) -> Boolean)? = null,
    bottomReserve: Dp = 0.dp) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val view = LocalView.current
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    val isLightTheme = LocalOmniIsLight.current
    val tokens = LocalOmniTokens.current
    val liquid = LocalOmniLiquidGlass.current
    BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { rootOrigin = it.boundsInRoot().topLeft }) {
        val w = maxWidth
        val h = maxHeight
        val isLandscape = w > h
        val effectiveDockStyle = if (iosStyle) NovaDockStyle.FLOATING_PILL else (nova?.dockStyle ?: NovaDockStyle.FLOATING_PILL)
        val isFullBar = !iosStyle && effectiveDockStyle == NovaDockStyle.FULL_BAR
        val isPill = iosStyle || effectiveDockStyle == NovaDockStyle.FLOATING_PILL
        val iosMetrics = if (iosStyle) {
            computeIosLayoutMetrics(
                widthDp = w.value,
                heightDp = h.value,
                columns = layout.columns,
                dockColumns = layout.dockColumns,
                iconSizePercent = settings.iconSizePercent,
                iosIconScale = 1f
            )
        } else null
        val hPad = when {
            iosMetrics != null -> iosMetrics.desktopSidePadDp.dp
            nova != null -> nova.pagePadding.dp.dp
            else -> 8.dp
        }
        val dockSide = when {
            isFullBar -> 0.dp
            iosMetrics != null -> iosMetrics.dockSideMarginDp.dp
            else -> (w * 0.03f).coerceIn(10.dp, 18.dp)
        }
        val dockInnerPad = when {
            isFullBar -> (w * 0.03f).coerceIn(10.dp, 18.dp)
            iosMetrics != null -> iosMetrics.dockInnerPadDp.dp
            else -> (w * 0.025f).coerceIn(8.dp, 16.dp)
        }
        val showDock = nova?.dockEnabled ?: true
        val dockPages = (nova?.dockPages ?: 1).coerceIn(1, 3)
        val labelLines = (nova?.labelLines ?: 1).coerceIn(1, 2)
        val dockScale = ((nova?.dockIconPercent ?: 100) / 100f).coerceIn(0.7f, 1.3f)
        val pageW = (w - hPad * 2).coerceAtLeast(120.dp)
        val cellW = pageW / layout.columns
        val labelRoom = if (settings.showAppLabels) ((settings.labelSizeSp + 3) * labelLines + 9).dp else 0.dp
        val refWidthDp = if (isLandscape) minOf(w.value, h.value * 0.72f) else w.value
        val baseGridIcon = computeGridIconSizeDp(
            widthDp = refWidthDp,
            columns = layout.columns,
            sideMarginDp = hPad.value,
            iconSizePercent = 100
        ).dp
        val baseIcon = minOf(baseGridIcon, cellW * if (isLandscape) 0.62f else 0.82f)
        val dockLabels = settings.showDockLabels && !iosStyle
        val dockW = (w - dockSide * 2).coerceAtLeast(120.dp)
        val dockIconsW = (dockW - dockInnerPad * 2).coerceAtLeast(80.dp)
        val hasDrawerBtn = nova?.dockDrawerButton == true && !iosStyle
        val totalDockCols = layout.dockColumns.coerceAtLeast(1) + if (hasDrawerBtn) 1 else 0
        val slotW = dockIconsW / totalDockCols
        val dockDropW = slotW * layout.dockColumns.coerceAtLeast(1)
        val dockIcon = when {
            !showDock -> 0.dp
            iosMetrics != null -> iosMetrics.dockIconSizeDp.dp
            else -> minOf(
                baseIcon * (settings.iconSizePercent / 100f) * dockScale,
                (slotW - 6.dp).coerceAtLeast(24.dp),
                (refWidthDp * if (dockLabels) 0.135f else 0.145f).dp
            ).coerceAtLeast(24.dp)
        }
        val dockContentH = when {
            !showDock -> 0.dp
            iosMetrics != null -> iosMetrics.dockHeightDp.dp
            else -> dockIcon + (if (dockLabels) (settings.labelSizeSp + 12).dp else 0.dp) + (refWidthDp * 0.052f).dp.coerceIn(18.dp, 28.dp)
        }
        val dockH = if (!showDock) 0.dp else if (isFullBar) dockContentH + navBottom else dockContentH
        val indicatorH = if (iosMetrics != null) iosMetrics.indicatorBandHeightDp.dp else 26.dp
        val dockBottomGap = when {
            !showDock -> 0.dp
            isFullBar -> 0.dp
            iosMetrics != null -> maxOf(navBottom + 2.dp, iosMetrics.dockBottomMarginDp.dp)
            else -> navBottom + (nova?.dockBottomGapDp?.coerceIn(4, 28) ?: 10).dp
        }
        val pageTop = statusTop + if (iosMetrics != null && topReserve == 0.dp) iosMetrics.topReserveDp.dp else topReserve
        val dockTop = h - dockBottomGap - bottomReserve - dockH
        val overlayExtra = if (nova?.dockOverlay == true && !iosStyle) dockH * 0.4f else 0.dp
        val availablePageH = (dockTop - indicatorH - 4.dp - pageTop + overlayExtra).coerceAtLeast(120.dp)
        val pageH = if (iosMetrics != null && !isLandscape) {
            minOf((iosMetrics.rowHeightDp * layout.rows).dp, availablePageH)
        } else {
            availablePageH
        }
        val cellH = pageH / layout.rows
        val iconSize = if (iosMetrics != null) {
            iosMetrics.iconSizeDp.dp.coerceAtMost((cellH - labelRoom * 0.7f).coerceAtLeast(24.dp)).coerceAtLeast(24.dp)
        } else {
            minOf(baseIcon * (settings.iconSizePercent / 100f), (cellH - labelRoom - 6.dp).coerceAtLeast(24.dp)).coerceAtLeast(24.dp)
        }
        val widgetSidePad = if (iosMetrics != null) (iosMetrics.horizontalGapDp * 0.5f).coerceAtLeast(2f).dp else (w * 0.015f).coerceIn(4.dp, 10.dp)
        val defaultWidgetCorner = if (iosMetrics != null) iosMetrics.widgetCornerDp.dp else (refWidthDp * 0.058f).dp.coerceIn(20.dp, 28.dp)

        val geo = with(density) {
            DesktopGeometry(
                width = w.toPx(),
                height = h.toPx(),
                pageLeft = hPad.toPx(),
                pageTop = pageTop.toPx(),
                pageW = pageW.toPx(),
                pageH = pageH.toPx(),
                cols = layout.columns,
                rows = layout.rows,
                dockLeft = (dockSide + dockInnerPad).toPx(),
                dockTop = dockTop.toPx(),
                dockW = dockDropW.toPx(),
                dockH = dockContentH.toPx(),
                dockCols = layout.dockColumns,
                dropBarBottom = (statusTop + 66.dp).toPx(),
                dockPacked = if (mode == HomeMode.IOS && !ui.editMode) {
                    layout.items.filter { it.page == DOCK_PAGE }
                        .sortedBy { it.col }
                        .take(layout.dockColumns.coerceAtLeast(1))
                        .mapIndexed { i, it -> it.id to i }
                        .toMap()
                } else emptyMap()
            )
        }
        val geoState = rememberUpdatedState(geo)
        val layoutState = rememberUpdatedState(layout)
        val settingsState = rememberUpdatedState(settings)
        val appMapState = rememberUpdatedState(appMap)
        val emptyLongState = rememberUpdatedState(onEmptyLongPress)
        val swipeUpState = rememberUpdatedState(onSwipeUp)
        val swipeDownState = rememberUpdatedState(onSwipeDown)
        val novaState = rememberUpdatedState(nova)
        val dockPagesState = rememberUpdatedState(dockPages)
        val gestureState = rememberUpdatedState(onGesture)
        val itemTapState = rememberUpdatedState(onItemTap)
        val itemSwipeDownState = rememberUpdatedState(onItemSwipeDown)
        val env = remember(mode, ui, pagerState, leadingPages) {
            DesktopEnv(
                mode = mode,
                ui = ui,
                vm = vm,
                pagerState = pagerState,
                scope = scope,
                leading = leadingPages,
                geo = { geoState.value },
                layout = { layoutState.value },
                settings = { settingsState.value },
                appMap = { appMapState.value },
                haptic = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
                onEmptyLongPress = { emptyLongState.value() },
                onSwipeUp = { swipeUpState.value(it) },
                onSwipeDown = { x, y -> swipeDownState.value(x, y) },
                nova = { novaState.value },
                dockPages = { dockPagesState.value },
                gesture = { id ->
                    val handler = gestureState.value
                    if (handler != null) handler(id) else runSharedGesture(vm, settingsState.value.gestures, id)
                },
                extraGestures = { gestureState.value != null },
                onItemTap = { item, rect -> itemTapState.value?.invoke(item, rect) ?: false },
                onItemSwipeDown = { item, rect -> itemSwipeDownState.value?.invoke(item, rect) ?: false },
                rootOrigin = { rootOrigin }
            )
        }
        LaunchedEffect(dockPages) {
            if (ui.dockPage >= dockPages) ui.dockPage = dockPages - 1
        }
        val pageEffect = if (iosStyle) settings.iosOptions.pageEffect else (nova?.scrollEffect ?: NovaScrollEffect.NONE)
        val dockShift = (ui.dockPage * layout.dockColumns).toFloat()

        val chromeAlpha by remember(leadingPages, layout.pageCount) {
            derivedStateOf {
                val pos = pagerState.currentPage + pagerState.currentPageOffsetFraction
                val first = leadingPages.toFloat()
                val last = (leadingPages + layout.pageCount - 1).toFloat()
                when {
                    pos < first -> (1f - (first - pos)).coerceIn(0f, 1f)
                    pos > last -> (1f - (pos - last)).coerceIn(0f, 1f)
                    else -> 1f
                }
            }
        }
        val currentDesk = (pagerState.currentPage - leadingPages).coerceIn(0, (layout.pageCount - 1).coerceAtLeast(0))

        LaunchedEffect(pagerState.currentPage, leadingPages) {
            vm.visibleDesktopPage = (pagerState.currentPage - leadingPages).coerceAtLeast(0)
        }

        // the wallpaper slides a little as the pages turn, like on a stock launcher
        val totalPages = leadingPages + layout.pageCount + trailingPages
        LaunchedEffect(settings.wallpaperScroll, totalPages) {
            val wm = WallpaperManager.getInstance(context)
            if (!settings.wallpaperScroll) {
                view.windowToken?.let { runCatching { wm.setWallpaperOffsets(it, 0.5f, 0.5f) } }
                return@LaunchedEffect
            }
            val steps = (totalPages - 1).coerceAtLeast(1)
            runCatching { wm.setWallpaperOffsetSteps(1f / steps, 1f) }
            snapshotFlow { pagerState.currentPage + pagerState.currentPageOffsetFraction }.collect { pos ->
                val token = view.windowToken ?: return@collect
                runCatching { wm.setWallpaperOffsets(token, (pos / steps).coerceIn(0f, 1f), 0.5f) }
            }
        }

        val motion = LocalOmniMotion.current
        // ----------------------------------------------- pages + dock (touch layer)
        CompositionLocalProvider(LocalWidgetDefaultCornerDp provides defaultWidgetCorner) {
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(env) { desktopGestures(env) }
        ) {
            DesktopWallpaperBackdrop(
                settings = settings,
                currentDesk = currentDesk,
                pagerState = pagerState,
                leadingPages = leadingPages
            )
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = ui.dragItem == null,
                beyondViewportPageCount = 1,
                flingBehavior = PagerDefaults.flingBehavior(
                    state = pagerState,
                    snapAnimationSpec = motion.spatialSpring<Float>(
                        stiffness = OmniMotion.PAGE_STIFFNESS,
                        damping = OmniMotion.PAGE_DAMPING
                    )
                ),
                modifier = Modifier.fillMaxSize()
            ) { pagerPage ->
                val desk = pagerPage - leadingPages
                if (desk >= 0 && desk < layout.pageCount) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .then(
                                if (pageEffect == NovaScrollEffect.NONE) Modifier
                                else Modifier.graphicsLayer {
                                    val off = (pagerState.currentPage - pagerPage) + pagerState.currentPageOffsetFraction
                                    novaPageEffect(pageEffect, off.coerceIn(-1f, 1f))
                                }
                            )
                    ) {
                        Box(
                            Modifier
                                .padding(start = hPad, top = pageTop)
                                .size(pageW, pageH)
                        ) {
                            if (!ui.editMode && desk in settings.look.hiddenHomePages) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    Text(
                                        text = "Page ${desk + 1} hidden in Focus Mode",
                                        color = Color(0x88FFFFFF),
                                        fontSize = 13.sp
                                    )
                                }
                            } else {
                                HoverHighlight(ui, desk, cellW, cellH, iconSize)
                                layout.pageItems(desk).forEach { item ->
                                    key(item.id) {
                                        DesktopItemView(
                                            item = item,
                                            cellW = cellW,
                                            cellH = cellH,
                                            iconSize = iconSize,
                                            showLabel = settings.showAppLabels,
                                            settings = settings,
                                            appMap = appMap,
                                            vm = vm,
                                            ui = ui,
                                            nova = nova,
                                            labelLines = labelLines,
                                            iosStyle = iosStyle,
                                            widgetSidePad = widgetSidePad
                                        )
                                    }
                                }
    
                            }
                        }
                    }
                } else {
                    extraPage(pagerPage)
                }
            }

            if (showDock) {
                val drawBackdrop = isPill || isFullBar || settings.dockShowGlassBackground || nova?.dockOverlay == true
                val dockShape = when {
                    isFullBar -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                    iosMetrics != null -> RoundedCornerShape(iosMetrics.dockCornerDp.dp)
                    iosStyle -> RoundedCornerShape(30.dp)
                    else -> RoundedCornerShape((nova?.dockBgRadius?.coerceIn(8, 38) ?: 30).dp)
                }
                Box(
                    Modifier
                        .offset(x = dockSide, y = dockTop)
                        .size(dockW, dockH)
                        .graphicsLayer { alpha = chromeAlpha }
                ) {
                    if (drawBackdrop) {
                        val hasCustomColor = !iosStyle && nova != null && nova.dockBgColor != 0L
                        if (hasCustomColor && nova != null) {
                            Box(
                                Modifier
                                    .matchParentSize()
                                    .clip(dockShape)
                                    .background(Color(nova.dockBgColor).copy(alpha = nova.dockBgAlpha.coerceIn(0.15f, 1f)))
                                    .border(
                                        width = 0.8.dp,
                                        color = Color.White.copy(alpha = 0.28f),
                                        shape = dockShape
                                    )
                            )
                        } else {
                            val frostedBg = when {
                                isLightTheme -> Color(0x9EF4F6FA)
                                !iosStyle -> Color(0x3DFFFFFF)
                                else -> Color(0x5C121624)
                            }
                            val rimBrush = Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = if (isLightTheme) 0.72f else if (!iosStyle) 0.44f else 0.36f),
                                    Color.White.copy(alpha = 0.14f)
                                )
                            )
                            val sheenBrush = Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = if (liquid) 0.22f else 0.10f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = if (isLightTheme) 0.04f else 0.08f)
                                )
                            )
                            Box(
                                Modifier
                                    .matchParentSize()
                                    .clip(dockShape)
                                    .background(frostedBg)
                                    .background(sheenBrush)
                                    .border(1.dp, rimBrush, dockShape)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                start = dockInnerPad,
                                end = dockInnerPad,
                                bottom = if (isFullBar) navBottom else 0.dp
                            )
                    ) {
                        HoverHighlight(ui, DOCK_PAGE, slotW, dockContentH, dockIcon, colShift = dockShift)
                        val dockShown = if (dockPages > 1) layout.dockPageItems(ui.dockPage) else layout.dockItems
                        dockShown.forEach { item ->
                            key(item.id) {
                                DesktopItemView(
                                    item = item,
                                    cellW = slotW,
                                    cellH = dockContentH,
                                    iconSize = dockIcon,
                                    showLabel = dockLabels,
                                    settings = settings,
                                    appMap = appMap,
                                    vm = vm,
                                    ui = ui,
                                    nova = nova,
                                    colShift = geo.dockPacked[item.id]?.let { packed ->
                                        item.col - packed - (layout.dockColumns - geo.dockPacked.size).coerceAtLeast(0) * 0.5f
                                    } ?: dockShift,
                                    iosStyle = iosStyle,
                                    widgetSidePad = widgetSidePad
                                )
                            }
                        }
                        if (hasDrawerBtn) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .width(slotW)
                                    .height(dockContentH)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(dockIcon)
                                        .clip(iconShapeToCompose(settings.iconShape))
                                        .background(tokens.glassSurface.copy(alpha = 0.72f))
                                        .border(1.dp, Color.White.copy(alpha = 0.32f), iconShapeToCompose(settings.iconShape))
                                        .clickable { vm.setDrawerOpen(true) }
                                ) {
                                    Icon(
                                        Icons.Rounded.Apps,
                                        contentDescription = "All apps",
                                        tint = Color.White,
                                        modifier = Modifier.size(dockIcon * 0.46f)
                                    )
                                }
                            }
                        }
                        if (dockPages > 1) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 3.dp)
                            ) {
                                repeat(dockPages) { i ->
                                    Box(
                                        Modifier
                                            .size(4.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = if (i == ui.dockPage) 0.92f else 0.35f))
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // ------------------------------------------------------- page indicator
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .offset(y = dockTop - indicatorH - 2.dp)
                .fillMaxWidth()
                .height(indicatorH)
                .graphicsLayer { alpha = chromeAlpha }
        ) {
            if (chromeAlpha > 0.5f) indicator(currentDesk, layout.pageCount)
        }

        // ------------------------------------------ Nova's drop targets on top
        val dragging = ui.dragItem
        if (mode == HomeMode.GRID && dragging != null) {
            val zones = if (dragging.type == GridItemType.APP) {
                listOf(Icons.Rounded.Close to "Remove", Icons.Rounded.Info to "App info", Icons.Rounded.Delete to "Uninstall")
            } else {
                listOf(Icons.Rounded.Close to "Remove")
            }
            val activeZone = (ui.hover as? DropAction.Zone)?.index ?: -1
            Row(
                modifier = Modifier
                    .padding(top = statusTop + 4.dp, start = 8.dp, end = 8.dp)
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xE6151824))
            ) {
                zones.forEachIndexed { i, (icon, label) ->
                    val active = i == activeZone
                    val tint = if (i == 2) Color(0xFFFF6B6B) else Color.White
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(if (active) Color(0x40FFFFFF) else Color.Transparent)
                    ) {
                        Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(label, color = tint, fontSize = 13.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                    }
                }
            }
        }

        // ----------------------------------------------- the thing being dragged
        if (dragging != null) {
            val dragW = with(density) { ui.dragSize.width.toDp() }
            val dragH = with(density) { ui.dragSize.height.toDp() }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (ui.dragPos.x - ui.dragGrab.x).roundToInt(),
                            (ui.dragPos.y - ui.dragGrab.y).roundToInt()
                        )
                    }
                    .size(dragW, dragH)
                    .graphicsLayer {
                        scaleX = 1.12f
                        scaleY = 1.12f
                        alpha = 0.94f
                    }
            ) {
                DesktopItemContent(
                    item = dragging,
                    iconSize = if (dragging.page == DOCK_PAGE) dockIcon else iconSize,
                    showLabel = false,
                    settings = settings,
                    appMap = appMap,
                    vm = vm,
                    nova = nova,
                    iosStyle = iosStyle,
                    widgetSidePad = widgetSidePad
                )
            }
        }
        }
    }
}

/** Scopes pager offset reads so scrolling doesn't recompose the entire desktop host. */
@Composable
private fun DesktopWallpaperBackdrop(
    settings: LauncherSettings,
    currentDesk: Int,
    pagerState: PagerState,
    leadingPages: Int
) {
    val pageOffset = pagerState.currentPage + pagerState.currentPageOffsetFraction - leadingPages
    LauncherWallpaperLayer(
        settings = settings,
        currentPage = currentDesk,
        pageOffsetFraction = pageOffset
    )
}

/**
 * Moves one pager page for a scroll effect. [off] is how far the page is from the middle
 * of the screen in pages: above zero it has gone to the left, below zero it waits on the right.
 */
fun GraphicsLayerScope.novaPageEffect(effect: NovaScrollEffect, off: Float) {
    if (off == 0f) return
    val a = abs(off)
    when (effect) {
        NovaScrollEffect.NONE -> Unit
        NovaScrollEffect.CUBE_OUT -> {
            cameraDistance = 24f * density
            transformOrigin = TransformOrigin(if (off > 0f) 1f else 0f, 0.5f)
            rotationY = -90f * off
        }
        NovaScrollEffect.CUBE_IN -> {
            cameraDistance = 24f * density
            transformOrigin = TransformOrigin(if (off > 0f) 1f else 0f, 0.5f)
            rotationY = 90f * off
        }
        NovaScrollEffect.CARD_STACK -> if (off > 0f) {
            // the page you leave stays where it is and sinks back; the next one slides over it
            translationX = size.width * off
            scaleX = 1f - 0.2f * a
            scaleY = 1f - 0.2f * a
            alpha = 1f - a
        }
        NovaScrollEffect.TABLET -> {
            cameraDistance = 24f * density
            rotationY = 30f * off
        }
        NovaScrollEffect.ZOOM -> {
            scaleX = 1f - 0.25f * a
            scaleY = 1f - 0.25f * a
            alpha = 1f - 0.6f * a
        }
        NovaScrollEffect.WHEEL -> {
            transformOrigin = TransformOrigin(0.5f, 1f)
            rotationZ = -18f * off
        }
        NovaScrollEffect.FLIP -> {
            cameraDistance = 30f * density
            translationX = size.width * off
            rotationY = -180f * off
            alpha = if (a > 0.5f) 0f else 1f
        }
        NovaScrollEffect.FADE -> {
            alpha = (1f - a * 1.15f).coerceIn(0f, 1f)
        }
        NovaScrollEffect.CAROUSEL -> {
            scaleX = 1f - 0.16f * a
            scaleY = 1f - 0.16f * a
            translationY = 14f * a
            alpha = (1f - 0.35f * a).coerceIn(0f, 1f)
        }
    }
}

@Composable
private fun HoverHighlight(ui: DesktopUiState, page: Int, cellW: Dp, cellH: Dp, iconSize: Dp, colShift: Float = 0f) {
    val item = ui.dragItem ?: return
    val (col, row, folder) = when (val h = ui.hover) {
        is DropAction.Move -> if (h.page == page) Triple(h.col, h.row, false) else return
        is DropAction.Swap -> if (h.page == page) Triple(h.col, h.row, false) else return
        is DropAction.IntoFolder -> if (h.page == page) Triple(h.col, h.row, true) else return
        else -> return
    }
    val spanX = if (page == DOCK_PAGE) 1 else item.spanX
    val spanY = if (page == DOCK_PAGE) 1 else item.spanY
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .offset(x = cellW * (col - colShift), y = cellH * row)
            .size(cellW * spanX, cellH * spanY)
    ) {
        if (folder) {
            Box(
                Modifier
                    .size(iconSize * 1.28f)
                    .clip(RoundedCornerShape(30))
                    .background(Color(0x55FFFFFF))
                    .border(1.5.dp, Color(0xAAFFFFFF), RoundedCornerShape(30))
            )
        } else {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(5.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0x24FFFFFF))
                    .border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(20.dp))
            )
        }
    }
}

@Composable
private fun DesktopItemContent(
    item: GridItem,
    iconSize: Dp,
    showLabel: Boolean,
    settings: LauncherSettings,
    appMap: Map<String, AppEntry>,
    vm: MainViewModel,
    nova: NovaConfig? = null,
    labelLines: Int = 1,
    iosStyle: Boolean = false,
    widgetSidePad: Dp = 5.dp
) {
    val itemIconShape = if (iosStyle) iosSquircleShapeFor(iconSize) else iconShapeToCompose(settings.iconShape)
    when (item.type) {
        GridItemType.APP -> {
            val app = appMap[item.ref]
            if (item.spanX > 1 || item.spanY > 1) {
                val notifs by vm.notifications.collectAsState()
                AtomicAppHomeCard(
                    itemId = item.id,
                    app = app,
                    spanX = item.spanX,
                    spanY = item.spanY,
                    settings = settings,
                    vm = vm,
                    notifications = notifs,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = widgetSidePad, vertical = 5.dp)
                        .trackIconBounds(app?.key)
                )
            } else if (nova == null) {
                AppIconTile(app, settings, iconSize, showLabel, shape = itemIconShape, trackLaunchBounds = true)
            } else {
                NovaTile(
                    settings, nova, showLabel, app?.displayName ?: "",
                    badge = app?.badgeCount ?: 0, locked = app?.isLocked == true, lines = labelLines,
                    trackAppKey = app?.key
                ) { AppIconImage(app = app, size = iconSize, shape = itemIconShape) }
            }
        }
        GridItemType.FOLDER -> {
            val folder = settings.folders.firstOrNull { it.id == item.ref }
            if (folder != null && (folder.id in settings.bigFolders || item.spanX >= 2 || item.spanY >= 2)) {
                BigFolderHomeCard(
                    folder = folder,
                    appMap = appMap,
                    settings = settings,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = widgetSidePad, vertical = 5.dp)
                )
            } else if (folder != null && nova == null) {
                FolderIconTile(folder, appMap, settings, iconSize, showLabel, shape = itemIconShape)
            } else if (folder != null && nova != null) {
                val apps = remember(folder.appKeys, appMap) { folder.appKeys.mapNotNull { appMap[it] } }
                val customUri = settings.folderCustomIcons[folder.id]
                NovaTile(
                    settings, nova, showLabel, folder.name,
                    badge = apps.sumOf { it.badgeCount }, locked = false, lines = labelLines
                ) {
                    if (!customUri.isNullOrBlank()) {
                        AsyncImage(
                            model = customUri,
                            contentDescription = folder.name,
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier.size(iconSize).clip(itemIconShape)
                        )
                    } else {
                        FolderIconImage(
                            apps = apps,
                            style = folder.style ?: settings.folderStyle,
                            size = iconSize,
                            shape = itemIconShape
                        )
                    }
                }
            }
        }
        GridItemType.WORKBENCH_SET -> {
            val set = settings.workbenchSets.firstOrNull { it.id == item.ref }
            WorkbenchSetHomeTile(
                set = set,
                fallbackTitle = "Workbench",
                appMap = appMap,
                iconSize = iconSize,
                showLabel = showLabel,
                settings = settings
            )
        }
        GridItemType.WIDGET -> {
            val widget = settings.widgets.firstOrNull { it.id == item.ref }
            if (widget != null) {
                WidgetView(
                    widget, vm,
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = widgetSidePad, vertical = 5.dp)
                )
            }
        }
    }
}

/** Nova's own icon tile: label colour, shadow, font and lines, badge colour and corner. */
@Composable
private fun NovaTile(
    settings: LauncherSettings,
    nova: NovaConfig,
    showLabel: Boolean,
    label: String,
    badge: Int,
    locked: Boolean,
    lines: Int,
    trackAppKey: String? = null,
    icon: @Composable () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = if (trackAppKey != null) Modifier.trackIconBounds(trackAppKey) else Modifier) {
            icon()
            if (badge > 0 && settings.badgeStyle != BadgeStyle.NONE) {
                val align = when (nova.badgeCorner) {
                    NovaCorner.TOP_END -> Alignment.TopEnd
                    NovaCorner.TOP_START -> Alignment.TopStart
                    NovaCorner.BOTTOM_END -> Alignment.BottomEnd
                    NovaCorner.BOTTOM_START -> Alignment.BottomStart
                }
                val dx = if (nova.badgeCorner == NovaCorner.TOP_END || nova.badgeCorner == NovaCorner.BOTTOM_END) 5.dp else (-5).dp
                val dy = if (nova.badgeCorner == NovaCorner.TOP_END || nova.badgeCorner == NovaCorner.TOP_START) (-5).dp else 5.dp
                val fill = Color(nova.badgeColor)
                if (settings.badgeStyle == BadgeStyle.DOT) {
                    Box(
                        Modifier
                            .align(align)
                            .offset(x = dx, y = dy)
                            .size(11.dp)
                            .clip(CircleShape)
                            .background(fill)
                            .border(1.5.dp, Color.White, CircleShape)
                    )
                } else {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(align)
                            .offset(x = dx, y = dy)
                            .defaultMinSize(minWidth = 18.dp, minHeight = 18.dp)
                            .clip(CircleShape)
                            .background(fill)
                            .padding(horizontal = 4.dp)
                    ) {
                        Text(
                            text = if (badge > 99) "99+" else badge.toString(),
                            color = if (fill.luminance() > 0.6f) Color.Black else Color.White,
                            fontSize = 10.sp,
                            lineHeight = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            if (locked) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(if (nova.badgeCorner == NovaCorner.BOTTOM_END) Alignment.BottomStart else Alignment.BottomEnd)
                        .offset(x = if (nova.badgeCorner == NovaCorner.BOTTOM_END) (-4).dp else 4.dp, y = 4.dp)
                        .size(17.dp)
                        .clip(CircleShape)
                        .background(Color(0xE6111827))
                ) { Icon(Icons.Rounded.Lock, null, tint = Color.White, modifier = Modifier.size(10.dp)) }
            }
        }
        if (showLabel) {
            val condensed = remember {
                runCatching { FontFamily(Typeface.create("sans-serif-condensed", Typeface.NORMAL)) }.getOrDefault(FontFamily.Default)
            }
            Spacer(Modifier.height(5.dp))
            Text(
                text = label,
                color = Color(nova.labelColor),
                fontSize = settings.labelSizeSp.sp,
                lineHeight = (settings.labelSizeSp + 3).sp,
                maxLines = lines.coerceIn(1, 2),
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                fontWeight = when (nova.labelFont) {
                    NovaLabelFont.MEDIUM -> FontWeight.Medium
                    NovaLabelFont.LIGHT -> FontWeight.Light
                    else -> FontWeight.Normal
                },
                fontFamily = if (nova.labelFont == NovaLabelFont.CONDENSED) condensed else FontFamily.Default,
                style = if (nova.labelShadow) TextStyle(shadow = LabelShadow) else TextStyle.Default,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
        }
    }
}

@Composable
private fun DesktopItemView(
    item: GridItem,
    cellW: Dp,
    cellH: Dp,
    iconSize: Dp,
    showLabel: Boolean,
    settings: LauncherSettings,
    appMap: Map<String, AppEntry>,
    vm: MainViewModel,
    ui: DesktopUiState,
    nova: NovaConfig? = null,
    labelLines: Int = 1,
    colShift: Float = 0f,
    iosStyle: Boolean = false,
    widgetSidePad: Dp = 5.dp
) {
    val motion = LocalOmniMotion.current
    val density = LocalDensity.current
    val row = if (item.page == DOCK_PAGE) 0f else item.row
    val target = with(density) { IntOffset((cellW * (item.col - colShift)).roundToPx(), (cellH * row).roundToPx()) }
    val pos by animateIntOffsetAsState(target, motion.spatialSpring(stiffness = OmniMotion.PAGE_STIFFNESS, damping = OmniMotion.PAGE_DAMPING), label = "pos")
    val beingDragged = ui.dragItem?.id == item.id
    val scale by animateFloatAsState(
        targetValue = if (ui.pressedId == item.id) 0.88f else 1f,
        animationSpec = OmniMotion.snappy(motion),
        label = "press"
    )
    val rotation = if (ui.editMode && !beingDragged) {
        val transition = rememberInfiniteTransition(label = "jiggle")
        val r by transition.animateFloat(
            initialValue = -1.4f,
            targetValue = 1.4f,
            animationSpec = infiniteRepeatable(tween(105 + (item.id.hashCode() and 31)), RepeatMode.Reverse),
            label = "r"
        )
        r
    } else 0f
    val spanX = if (item.page == DOCK_PAGE) 1 else item.spanX
    val spanY = if (item.page == DOCK_PAGE) 1 else item.spanY

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .offset { pos }
            .size(cellW * spanX, cellH * spanY)
            .graphicsLayer {
                alpha = if (beingDragged) 0f else 1f
                scaleX = scale
                scaleY = scale
                rotationZ = if (item.type == GridItemType.WIDGET) rotation * 0.35f else rotation
            }
    ) {
        DesktopItemContent(item, iconSize, showLabel, settings, appMap, vm, nova, labelLines, iosStyle = iosStyle, widgetSidePad = widgetSidePad)
        if (nova == null && item.type == GridItemType.WIDGET && !ui.editMode) {
            val stackList = settings.iosOptions.widgetStacks.entries.firstOrNull { it.key == item.ref || item.ref in it.value }?.let { listOf(it.key) + it.value }
            if (stackList != null && stackList.size > 1) {
                val activeIdx = stackList.indexOf(item.ref).coerceAtLeast(0)
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0x55000000))
                        .padding(horizontal = 3.dp, vertical = 5.dp)
                ) {
                    stackList.forEachIndexed { idx, _ ->
                        Box(
                            modifier = Modifier
                                .size(if (idx == activeIdx) 6.dp else 4.dp)
                                .clip(CircleShape)
                                .background(if (idx == activeIdx) Color.White else Color(0x66FFFFFF))
                        )
                    }
                }
            }
        }
        if (ui.editMode) {
            val labelRoom = if (showLabel) (settings.labelSizeSp + 12).dp else 0.dp
            val jiggleBadgeSize = (iconSize * 0.36f).coerceIn(18.dp, 26.dp)
            val badgeMod = if (item.type == GridItemType.WIDGET) {
                Modifier
                    .align(Alignment.TopStart)
                    .offset(x = widgetSidePad + 2.dp, y = 4.dp)
            } else {
                Modifier
                    .align(Alignment.Center)
                    .offset(x = -(iconSize / 2) + 2.dp, y = -(iconSize / 2) - labelRoom / 2 + 2.dp)
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = badgeMod
                    .size(jiggleBadgeSize)
                    .clip(CircleShape)
                    .background(Color(0xFFE5E5EA))
            ) {
                Box(
                    Modifier
                        .size(width = jiggleBadgeSize * 0.45f, height = (jiggleBadgeSize * 0.1f).coerceAtLeast(1.8.dp))
                        .background(Color.Black)
                )
            }
        }
    }
}

/** Long-press menu for a folder or a widget on the desktop. */
@Composable
fun DesktopItemMenu(mode: HomeMode, ui: DesktopUiState, layout: DesktopLayout, settings: LauncherSettings, vm: MainViewModel) {
    val context = LocalContext.current
    val pickFor = ui.swipeDownFor
    if (pickFor != null) {
        val allApps by vm.appMap.collectAsState()
        AppPickerDialog(
            title = "Swipe down opens",
            apps = allApps.values.filter { !it.isHidden && it.key != pickFor }.sortedBy { it.displayName.lowercase() },
            vm = vm,
            onDismiss = { ui.swipeDownFor = null },
            onPick = { picked ->
                vm.novaUpdate { it.copy(iconSwipeDown = it.iconSwipeDown + (pickFor to picked.key)) }
                ui.swipeDownFor = null
            }
        )
    }
    val menu = ui.itemMenu ?: return
    val item = menu.item
    val close = { ui.itemMenu = null }
    AnchoredPopup(anchor = menu.anchor, onDismiss = close) {
        if (item.type == GridItemType.APP) {
            NovaAppMenuRows(mode, item, ui, settings, vm, close)
        } else if (item.type == GridItemType.FOLDER) {
            val folder = settings.folders.firstOrNull { it.id == item.ref }
            MenuHeader(folder?.name ?: "Folder", "${folder?.appKeys?.size ?: 0} apps")
            val pickFolderPhoto = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                if (uri != null) {
                    runCatching {
                        context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    vm.setFolderCustomIcon(item.ref, uri.toString())
                }
                close()
            }
            MenuRow(Icons.Rounded.FolderOpen, "Open") {
                vm.setOpenFolder(item.ref, menu.anchor)
                close()
            }
            val isBigFolder = item.ref in settings.bigFolders || item.spanX >= 2 || item.spanY >= 2
            MenuRow(Icons.Rounded.GridView, "Big folder (2x2)", trailing = if (isBigFolder) "On" else "Off") {
                vm.toggleBigFolder(mode, item.ref, item.id)
                close()
            }
            val hasCustomFolderPic = settings.folderCustomIcons.containsKey(item.ref)
            MenuRow(Icons.Rounded.Photo, "Custom folder photo", trailing = if (hasCustomFolderPic) "Set" else null) {
                pickFolderPhoto.launch(arrayOf("image/*"))
            }
            if (hasCustomFolderPic) {
                MenuRow(Icons.Rounded.Clear, "Reset folder photo") {
                    vm.setFolderCustomIcon(item.ref, null)
                    close()
                }
            }
            val current = folder?.style ?: settings.folderStyle
            MenuRow(Icons.Rounded.Style, "Folder look", trailing = current.title) {
                val all = FolderStyle.entries
                vm.setFolderStyle(item.ref, all[(all.indexOf(current) + 1) % all.size])
            }
            if (mode == HomeMode.GRID) {
                val tapFirst = item.ref in settings.novaConfig.folderTapFirst
                MenuRow(Icons.Rounded.TouchApp, "Tap opens first app", trailing = if (tapFirst) "On" else "Off") {
                    vm.novaUpdate { c ->
                        c.copy(folderTapFirst = if (tapFirst) c.folderTapFirst - item.ref else c.folderTapFirst + item.ref)
                    }
                }
            }
            MenuDivider()
            MenuRow(Icons.Rounded.CallSplit, "Ungroup apps") {
                vm.deleteFolder(mode, item.ref)
                close()
            }
            MenuRow(Icons.Rounded.RemoveCircleOutline, "Remove folder", tint = Color(0xFFFF6B6B)) {
                vm.removeItem(mode, item.id)
                close()
            }
        } else if (item.type == GridItemType.WORKBENCH_SET) {
            val set = settings.workbenchSets.firstOrNull { it.id == item.ref }
            MenuHeader(set?.name ?: "Workbench Set", "${set?.appKeys?.size ?: 0} apps")
            MenuRow(Icons.Rounded.PlayArrow, "Launch workspace") {
                vm.launchWorkbenchSetById(item.ref)
                close()
            }
            MenuRow(Icons.Rounded.Edit, "Edit set") {
                if (set != null) vm.loadWorkbenchSet(set)
                vm.setWorkbenchOpen(true)
                close()
            }
            MenuRow(Icons.Rounded.RemoveCircleOutline, "Remove from Home", tint = Color(0xFFFF6B6B)) {
                vm.removeItem(mode, item.id)
                close()
            }
        } else {
            val widget = settings.widgets.firstOrNull { it.id == item.ref }
            val name = when {
                widget?.readyKind != null -> widget.readyKind.title
                widget?.widgyId != null -> settings.customWidgyConfigs.firstOrNull { it.id == widget.widgyId }?.name ?: "Custom widget"
                else -> "Widget"
            }
            MenuHeader(name, "${item.spanX} × ${item.spanY}")
            if (widget?.readyKind != null) {
                MenuRow(Icons.Rounded.Palette, "Edit look") {
                    vm.setEditingWidget(widget.id)
                    close()
                }
            } else if (widget?.widgyId != null) {
                MenuRow(Icons.Rounded.Brush, "Open in designer") {
                    vm.setStudioOpen(true)
                    close()
                }
            }
            if (widget != null && widget.appWidgetId == null && !item.ref.startsWith("ext_")) {
                MenuRow(Icons.Rounded.ContentCopy, "Duplicate") {
                    vm.duplicateDesktopWidget(mode, item.id)
                    close()
                }
            }
            MenuRow(Icons.Rounded.PhotoSizeSelectSmall, "Small", trailing = "2 × 2") {
                vm.resizeItem(mode, item.id, 2, 2)
                close()
            }
            MenuRow(Icons.Rounded.PhotoSizeSelectLarge, "Medium", trailing = "${layout.columns} × 2") {
                vm.resizeItem(mode, item.id, layout.columns, 2)
                close()
            }
            MenuRow(Icons.Rounded.PhotoSizeSelectActual, "Large", trailing = "${layout.columns} × 4") {
                vm.resizeItem(mode, item.id, layout.columns, 4)
                close()
            }
            MenuRow(Icons.Rounded.AspectRatio, "Custom size") {
                ui.resizeId = item.id
                close()
            }
            MenuDivider()
            MenuRow(Icons.Rounded.RemoveCircleOutline, "Remove widget", tint = Color(0xFFFF6B6B)) {
                vm.removeItem(mode, item.id)
                close()
            }
        }
    }
}

/** Nova's long-press menu of an app on the desktop: notifications, shortcuts and the icon's own settings. */
@Composable
private fun NovaAppMenuRows(
    mode: HomeMode,
    item: GridItem,
    ui: DesktopUiState,
    settings: LauncherSettings,
    vm: MainViewModel,
    close: () -> Unit
) {
    val appMap by vm.appMap.collectAsState()
    val app = appMap[item.ref]
    if (app == null) {
        MenuHeader("App not found")
        MenuRow(Icons.Rounded.RemoveCircleOutline, "Remove from Home") {
            vm.removeItem(mode, item.id)
            close()
        }
        return
    }
    val notifications by vm.notifications.collectAsState()
    val shortcuts by produceState(initialValue = emptyList<ShortcutEntry>(), app.packageName) {
        value = vm.loadShortcuts(app)
    }
    val key = app.key
    MenuHeader(
        title = app.displayName,
        subtitle = app.category.title,
        leading = { AppIconImage(app, 34.dp, iconShapeToCompose(settings.iconShape)) }
    )
    notifications.filter { it.packageName == app.packageName }.take(2).forEach { n ->
        NotificationCard(n, Modifier.padding(horizontal = 10.dp, vertical = 3.dp), onOpened = close)
    }
    if (shortcuts.isNotEmpty()) {
        MenuDivider()
        shortcuts.take(5).forEach { s ->
            ShortcutRow(s) {
                vm.startShortcut(s)
                close()
            }
        }
    }
    MenuDivider()
    MenuRow(Icons.Rounded.RemoveCircleOutline, "Remove from Home") {
        vm.removeItem(mode, item.id)
        close()
    }
    var showCardSizes by remember(item.id) { mutableStateOf(false) }
    var showWidgetPair by remember(item.id) { mutableStateOf(false) }
    MenuRow(Icons.Rounded.Layers, "Add to Workbench") {
        vm.addToWorkbenchStrip(key)
        close()
    }
    MenuRow(Icons.Rounded.Widgets, "Make big card") {
        showCardSizes = !showCardSizes
    }
    if (showCardSizes) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            listOf("1x1" to (1 to 1), "2x1" to (2 to 1), "2x2" to (2 to 2), "4x2" to (4 to 2)).forEach { (label, sz) ->
                val cur = item.spanX == sz.first && item.spanY == sz.second
                Text(
                    text = label,
                    color = if (cur) Color.Black else Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (cur) Color.White else Color(0x28FFFFFF))
                        .clickable {
                            vm.setAtomicCardSize(mode, item.id, key, sz.first, sz.second)
                            close()
                        }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
        if (item.spanX > 1 || item.spanY > 1) {
            MenuRow(Icons.Rounded.Palette, "Pair built-in widget") {
                showWidgetPair = !showWidgetPair
            }
            if (showWidgetPair) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "None",
                        color = Color.White,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0x28FFFFFF))
                            .clickable { vm.setAtomicCardWidget(item.id, key, null); close() }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                    ReadyWidgetKind.entries.take(10).forEach { kind ->
                        Text(
                            text = kind.title,
                            color = Color.White,
                            fontSize = 11.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0x28FFFFFF))
                                .clickable { vm.setAtomicCardWidget(item.id, key, kind); close() }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
    MenuRow(Icons.Rounded.Edit, "Edit") {
        vm.setEditingApp(key)
        close()
    }
    val downTarget = settings.novaConfig.iconSwipeDown[key]?.let { appMap[it] }
    MenuRow(Icons.Rounded.ArrowDownward, "Swipe down opens", trailing = downTarget?.displayName ?: "Nothing") {
        ui.swipeDownFor = key
        close()
    }
    if (downTarget != null) {
        MenuRow(Icons.Rounded.Clear, "Clear swipe down") {
            vm.novaUpdate { it.copy(iconSwipeDown = it.iconSwipeDown - key) }
            close()
        }
    }
    MenuRow(if (app.isHidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff, if (app.isHidden) "Unhide" else "Hide app") {
        vm.toggleAppHidden(key)
        close()
    }
    MenuRow(if (app.isLocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock, if (app.isLocked) "Remove lock" else "Lock app") {
        vm.toggleAppLocked(key)
        close()
    }
    MenuRow(Icons.Rounded.Info, "App info") {
        vm.openAppInfo(app)
        close()
    }
    if (!app.isSystemApp) {
        MenuRow(Icons.Rounded.Delete, "Uninstall", tint = Color(0xFFFF6B6B)) {
            vm.uninstallApp(app.packageName)
            close()
        }
    }
}

/** Bottom panel with plus and minus buttons for a widget's width and height. */
@Composable
fun WidgetResizeBar(mode: HomeMode, ui: DesktopUiState, layout: DesktopLayout, vm: MainViewModel, modifier: Modifier = Modifier) {
    val id = ui.resizeId ?: return
    val item = layout.items.firstOrNull { it.id == id }
    if (item == null) {
        LaunchedEffect(id) { ui.resizeId = null }
        return
    }
    Column(
        modifier = modifier
            .padding(12.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xF21B1E2A))
            .clickable(enabled = false) {}
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Widget size", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        ResizeStepper("Width", item.spanX, 1, layout.columns) { vm.resizeItem(mode, id, it, item.spanY) }
        ResizeStepper("Height", item.spanY, 1, layout.rows) { vm.resizeItem(mode, id, item.spanX, it) }
        TextButton(onClick = { ui.resizeId = null }, modifier = Modifier.align(Alignment.End)) { Text("Done") }
    }
}

@Composable
private fun ResizeStepper(label: String, value: Int, min: Int, max: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
        StepButton(Icons.Rounded.Remove, value > min) { onChange(value - 1) }
        Text(value.toString(), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(40.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        StepButton(Icons.Rounded.Add, value < max) { onChange(value + 1) }
    }
}

@Composable
private fun StepButton(icon: androidx.compose.ui.graphics.vector.ImageVector, enabled: Boolean, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(Color(if (enabled) 0x33FFFFFF else 0x14FFFFFF))
            .clickable(enabled = enabled, onClick = onClick)
    ) { Icon(icon, null, tint = if (enabled) Color.White else Color(0x66FFFFFF), modifier = Modifier.size(20.dp)) }
}

/** iOS asks what to do when the minus badge is tapped. */
@Composable
fun RemoveItemDialog(mode: HomeMode, ui: DesktopUiState, settings: LauncherSettings, appMap: Map<String, AppEntry>, vm: MainViewModel) {
    val item = ui.removeAsk ?: return
    val close = { ui.removeAsk = null }
    val app = if (item.type == GridItemType.APP) appMap[item.ref] else null
    val title = when (item.type) {
        GridItemType.APP -> "Remove “${app?.displayName ?: "app"}”?"
        GridItemType.FOLDER -> "Remove folder?"
        GridItemType.WIDGET -> "Remove widget?"
        GridItemType.WORKBENCH_SET -> "Remove Workbench set?"
    }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(title, fontSize = 18.sp) },
        text = {
            Text(
                when (item.type) {
                    GridItemType.APP -> "Removing it from the Home Screen keeps the app in your App Library."
                    GridItemType.FOLDER -> "The apps stay in your App Library."
                    GridItemType.WIDGET -> "You can add it again from the widget list."
                    GridItemType.WORKBENCH_SET -> "Your saved Workbench set stays in Workbench."
                },
                fontSize = 14.sp
            )
        },
        confirmButton = {
            TextButton(onClick = {
                vm.removeItem(mode, item.id)
                close()
            }) { Text(if (item.type == GridItemType.APP) "Remove from Home Screen" else "Remove") }
        },
        dismissButton = {
            Row {
                if (app != null && !app.isSystemApp) {
                    TextButton(onClick = {
                        vm.uninstallApp(app.packageName)
                        close()
                    }) { Text("Delete App", color = Color(0xFFFF6B6B)) }
                }
                TextButton(onClick = close) { Text("Cancel") }
            }
        }
    )
}

/** Row of dots under the pages. */
@Composable
fun PageDots(current: Int, count: Int, modifier: Modifier = Modifier) {
    if (count <= 1) return
    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        repeat(count) { i ->
            Box(
                Modifier
                    .size(if (i == current) 7.dp else 6.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = if (i == current) 0.95f else 0.4f))
            )
        }
    }
}
