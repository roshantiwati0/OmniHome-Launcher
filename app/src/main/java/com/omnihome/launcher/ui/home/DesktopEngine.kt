package com.omnihome.launcher.ui.home

import android.app.WallpaperManager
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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.AppMenuRequest
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.*
import com.omnihome.launcher.ui.components.AnchoredPopup
import com.omnihome.launcher.ui.components.AppIconTile
import com.omnihome.launcher.ui.components.FolderIconTile
import com.omnihome.launcher.ui.components.MenuDivider
import com.omnihome.launcher.ui.components.MenuHeader
import com.omnihome.launcher.ui.components.MenuRow
import com.omnihome.launcher.ui.components.centroidOf
import com.omnihome.launcher.ui.components.spanOf
import com.omnihome.launcher.ui.theme.omniGlassCard
import com.omnihome.launcher.ui.widgets.WidgetView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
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
    val dropBarBottom: Float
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
        if (item.page == DOCK_PAGE) slotRect(item.col.toInt()) else cellRect(item.col, item.row, item.spanX, item.spanY)

    fun inDock(p: Offset) = p.y >= dockTop && p.y <= dockTop + dockH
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
    val onSwipeDown: (Float, Float) -> Unit
)

private enum class Phase { WAIT, SWIPE, PAGER, LONG, DRAG, MULTI, DONE }

private fun hitTest(layout: DesktopLayout, g: DesktopGeometry, page: Int, pos: Offset): GridItem? {
    if (g.inDock(pos)) {
        if (pos.x < g.dockLeft || pos.x > g.dockLeft + g.dockW) return null
        val slot = ((pos.x - g.dockLeft) / g.slotW).toInt()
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

    if (pos.y >= g.dockTop - g.dockH * 0.15f && item.type != GridItemType.WIDGET) {
        val slot = ((pos.x - g.dockLeft) / g.slotW).toInt().coerceIn(0, g.dockCols - 1)
        val occupant = layout.items.firstOrNull { it.page == DOCK_PAGE && it.col.toInt() == slot && it.id != item.id }
        if (occupant == null) return DropAction.Move(DOCK_PAGE, slot.toFloat(), 0f)
        val centre = g.dockLeft + (slot + 0.5f) * g.slotW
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
        col = ((pos.x - env.ui.dragGrab.x - g.pageLeft) / g.cellW).roundToInt().toFloat()
        row = ((pos.y - env.ui.dragGrab.y - g.pageTop) / g.cellH).roundToInt().toFloat()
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
        val hit = hitTest(layout, g, deskPage, start)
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
                            val rect = g.rectOf(hit)
                            if (hit.type == GridItemType.APP) {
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
                                    when (hit.type) {
                                        GridItemType.APP -> env.vm.launchKey(hit.ref)
                                        GridItemType.FOLDER -> env.vm.setOpenFolder(hit.ref)
                                        GridItemType.WIDGET -> Unit
                                    }
                                }
                            } else if (ui.editMode) {
                                ui.editMode = false
                            } else if (latest - lastTapTime < 320L && (start - lastTapPos).getDistance() < slop * 5) {
                                lastTapTime = 0L
                                env.vm.executeGesture(env.settings().gestures.doubleTap)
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
                    } else if (!fired) {
                        val dSpan = spanOf(pressed) - startSpan
                        val dy = centroidOf(pressed).y - startCentroid.y
                        val gestures = env.settings().gestures
                        if (abs(dSpan) > slop * 5) {
                            fired = true
                            env.vm.executeGesture(if (dSpan < 0) gestures.pinchIn else gestures.pinchOut)
                        } else if (abs(dy) > slop * 5) {
                            fired = true
                            env.vm.executeGesture(if (dy < 0) gestures.twoFingerSwipeUp else gestures.twoFingerSwipeDown)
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
                        phase = if (abs(delta.y) > abs(delta.x)) Phase.SWIPE else Phase.PAGER
                    }
                    Phase.SWIPE -> {
                        if (!fired && abs(delta.y) > slop * 4) {
                            fired = true
                            if (delta.y < 0) env.onSwipeUp(hit) else env.onSwipeDown(start.x / g.width, start.y / g.height)
                        }
                        p.consume()
                    }
                    Phase.PAGER -> break
                    Phase.LONG -> {
                        if (hit != null && delta.getDistance() > slop) {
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
    extraPage: @Composable (pagerPage: Int) -> Unit
) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val view = LocalView.current
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val hPad = if (iosStyle) 14.dp else 8.dp
        val dockSide = if (iosStyle) 12.dp else 8.dp
        val pageW = maxWidth - hPad * 2
        val cellW = pageW / layout.columns
        val labelRoom = if (settings.showAppLabels) (settings.labelSizeSp + 12).dp else 0.dp
        val baseIcon = minOf(cellW * 0.68f, 62.dp)
        val dockLabels = settings.showDockLabels && !iosStyle
        val dockH = baseIcon + (if (dockLabels) labelRoom else 0.dp) + (if (iosStyle) 30.dp else 20.dp)
        val indicatorH = if (iosStyle) 42.dp else 24.dp
        val dockBottomGap = navBottom + if (iosStyle) 10.dp else 4.dp
        val pageTop = statusTop + topReserve
        val dockTop = maxHeight - dockBottomGap - dockH
        val pageH = (dockTop - indicatorH - pageTop).coerceAtLeast(120.dp)
        val cellH = pageH / layout.rows
        val iconSize = minOf(baseIcon, cellH - labelRoom - 10.dp).coerceAtLeast(30.dp) * (settings.iconSizePercent / 100f)
        val dockIcon = minOf(baseIcon * (settings.iconSizePercent / 100f), dockH - 14.dp)
        val dockW = maxWidth - dockSide * 2
        val slotW = dockW / layout.dockColumns.coerceAtLeast(1)

        val geo = with(density) {
            DesktopGeometry(
                width = maxWidth.toPx(),
                height = maxHeight.toPx(),
                pageLeft = hPad.toPx(),
                pageTop = pageTop.toPx(),
                pageW = pageW.toPx(),
                pageH = pageH.toPx(),
                cols = layout.columns,
                rows = layout.rows,
                dockLeft = dockSide.toPx(),
                dockTop = dockTop.toPx(),
                dockW = dockW.toPx(),
                dockH = dockH.toPx(),
                dockCols = layout.dockColumns,
                dropBarBottom = (statusTop + 66.dp).toPx()
            )
        }
        val geoState = rememberUpdatedState(geo)
        val layoutState = rememberUpdatedState(layout)
        val settingsState = rememberUpdatedState(settings)
        val appMapState = rememberUpdatedState(appMap)
        val emptyLongState = rememberUpdatedState(onEmptyLongPress)
        val swipeUpState = rememberUpdatedState(onSwipeUp)
        val swipeDownState = rememberUpdatedState(onSwipeDown)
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
                onSwipeDown = { x, y -> swipeDownState.value(x, y) }
            )
        }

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

        // ----------------------------------------------- pages + dock (touch layer)
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(env) { desktopGestures(env) }
        ) {
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = ui.dragItem == null,
                beyondViewportPageCount = 1,
                modifier = Modifier.fillMaxSize()
            ) { pagerPage ->
                val desk = pagerPage - leadingPages
                if (desk >= 0 && desk < layout.pageCount) {
                    Box(Modifier.fillMaxSize()) {
                        Box(
                            Modifier
                                .padding(start = hPad, top = pageTop)
                                .size(pageW, pageH)
                        ) {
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
                                        ui = ui
                                    )
                                }
                            }
                        }
                    }
                } else {
                    extraPage(pagerPage)
                }
            }

            Box(
                Modifier
                    .offset(x = dockSide, y = dockTop)
                    .size(dockW, dockH)
                    .graphicsLayer { alpha = chromeAlpha }
            ) {
                if (iosStyle) {
                    Box(
                        Modifier
                            .matchParentSize()
                            .clip(RoundedCornerShape(34.dp))
                            .background(Color(0x47FFFFFF))
                    )
                } else if (settings.dockShowGlassBackground) {
                    Box(Modifier.matchParentSize().omniGlassCard(28.dp))
                }
                HoverHighlight(ui, DOCK_PAGE, slotW, dockH, dockIcon)
                layout.dockItems.forEach { item ->
                    key(item.id) {
                        DesktopItemView(
                            item = item,
                            cellW = slotW,
                            cellH = dockH,
                            iconSize = dockIcon,
                            showLabel = dockLabels,
                            settings = settings,
                            appMap = appMap,
                            vm = vm,
                            ui = ui
                        )
                    }
                }
            }
        }

        // ------------------------------------------------------- page indicator
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .offset(y = dockTop - indicatorH)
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
            val w = with(density) { ui.dragSize.width.toDp() }
            val h = with(density) { ui.dragSize.height.toDp() }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (ui.dragPos.x - ui.dragGrab.x).roundToInt(),
                            (ui.dragPos.y - ui.dragGrab.y).roundToInt()
                        )
                    }
                    .size(w, h)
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
                    vm = vm
                )
            }
        }
    }
}

@Composable
private fun HoverHighlight(ui: DesktopUiState, page: Int, cellW: Dp, cellH: Dp, iconSize: Dp) {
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
            .offset(x = cellW * col, y = cellH * row)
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
    vm: MainViewModel
) {
    when (item.type) {
        GridItemType.APP -> AppIconTile(appMap[item.ref], settings, iconSize, showLabel)
        GridItemType.FOLDER -> {
            val folder = settings.folders.firstOrNull { it.id == item.ref }
            if (folder != null) FolderIconTile(folder, appMap, settings, iconSize, showLabel)
        }
        GridItemType.WIDGET -> {
            val widget = settings.widgets.firstOrNull { it.id == item.ref }
            if (widget != null) {
                WidgetView(
                    widget, vm,
                    Modifier
                        .fillMaxSize()
                        .padding(5.dp)
                )
            }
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
    ui: DesktopUiState
) {
    val density = LocalDensity.current
    val row = if (item.page == DOCK_PAGE) 0f else item.row
    val target = with(density) { IntOffset((cellW * item.col).roundToPx(), (cellH * row).roundToPx()) }
    val pos by animateIntOffsetAsState(target, spring(stiffness = Spring.StiffnessMediumLow), label = "pos")
    val beingDragged = ui.dragItem?.id == item.id
    val scale by animateFloatAsState(if (ui.pressedId == item.id) 0.9f else 1f, label = "press")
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
        DesktopItemContent(item, iconSize, showLabel, settings, appMap, vm)
        if (ui.editMode) {
            val labelRoom = if (showLabel) (settings.labelSizeSp + 12).dp else 0.dp
            val badgeMod = if (item.type == GridItemType.WIDGET) {
                Modifier
                    .align(Alignment.TopStart)
                    .offset(x = 1.dp, y = 1.dp)
            } else {
                Modifier
                    .align(Alignment.Center)
                    .offset(x = -(iconSize / 2) + 2.dp, y = -(iconSize / 2) - labelRoom / 2 + 2.dp)
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = badgeMod
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFE5E5EA))
            ) {
                Box(
                    Modifier
                        .size(width = 10.dp, height = 2.dp)
                        .background(Color.Black)
                )
            }
        }
    }
}

/** Long-press menu for a folder or a widget on the desktop. */
@Composable
fun DesktopItemMenu(mode: HomeMode, ui: DesktopUiState, layout: DesktopLayout, settings: LauncherSettings, vm: MainViewModel) {
    val menu = ui.itemMenu ?: return
    val item = menu.item
    val close = { ui.itemMenu = null }
    AnchoredPopup(anchor = menu.anchor, onDismiss = close) {
        if (item.type == GridItemType.FOLDER) {
            val folder = settings.folders.firstOrNull { it.id == item.ref }
            MenuHeader(folder?.name ?: "Folder", "${folder?.appKeys?.size ?: 0} apps")
            MenuRow(Icons.Rounded.FolderOpen, "Open") {
                vm.setOpenFolder(item.ref)
                close()
            }
            val current = folder?.style ?: settings.folderStyle
            MenuRow(Icons.Rounded.Style, "Folder look", trailing = current.title) {
                val all = FolderStyle.entries
                vm.setFolderStyle(item.ref, all[(all.indexOf(current) + 1) % all.size])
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
