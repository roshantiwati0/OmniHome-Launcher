package com.omnihome.launcher.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import com.omnihome.launcher.MainViewModel
import com.omnihome.launcher.data.model.GestureConfig
import kotlin.math.abs

/** What a home screen background can react to. */
class HomeGestureHandlers(
    val onDoubleTap: () -> Unit = {},
    val onLongPress: (Offset) -> Unit = {},
    val onSwipeUp: () -> Unit = {},
    /** [xFraction] and [yFraction] say where the swipe started, 0..1. */
    val onSwipeDown: (xFraction: Float, yFraction: Float) -> Unit = { _, _ -> },
    val onPinchIn: () -> Unit = {},
    val onPinchOut: () -> Unit = {},
    val onTwoFingerUp: () -> Unit = {},
    val onTwoFingerDown: () -> Unit = {}
)

fun centroidOf(points: List<PointerInputChange>): Offset {
    if (points.isEmpty()) return Offset.Zero
    var x = 0f
    var y = 0f
    points.forEach {
        x += it.position.x
        y += it.position.y
    }
    return Offset(x / points.size, y / points.size)
}

fun spanOf(points: List<PointerInputChange>): Float {
    if (points.size < 2) return 0f
    val c = centroidOf(points)
    var sum = 0f
    points.forEach { sum += (it.position - c).getDistance() }
    return sum / points.size * 2f
}

/**
 * Gestures on the empty part of a home screen. It runs after the children, so anything
 * that is tappable or scrollable on top keeps working.
 */
suspend fun PointerInputScope.detectHomeGestures(handlers: () -> HomeGestureHandlers) {
    var lastTapTime = 0L
    var lastTapPos = Offset.Zero
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = true)
        val slop = viewConfiguration.touchSlop
        val longMs = viewConfiguration.longPressTimeoutMillis
        val start = down.position
        var latest = down.uptimeMillis
        var moved = false
        var longFired = false
        var multi = false
        var fired = false
        var startSpan = 0f
        var startCentroid = Offset.Zero

        while (true) {
            val waitingForLong = !moved && !longFired && !multi
            val event = if (waitingForLong) {
                val remaining = longMs - (latest - down.uptimeMillis)
                if (remaining <= 0L) null else withTimeoutOrNull(remaining) { awaitPointerEvent() }
            } else {
                awaitPointerEvent()
            }
            if (event == null) {
                longFired = true
                handlers().onLongPress(start)
                continue
            }
            event.changes.firstOrNull()?.let { latest = it.uptimeMillis }
            val pressed = event.changes.filter { it.pressed }
            if (pressed.isEmpty()) {
                if (!moved && !longFired && !multi) {
                    if (latest - lastTapTime < 320L && (start - lastTapPos).getDistance() < slop * 5) {
                        lastTapTime = 0L
                        handlers().onDoubleTap()
                    } else {
                        lastTapTime = latest
                        lastTapPos = start
                    }
                }
                break
            }
            if (pressed.size >= 2) {
                if (!multi) {
                    multi = true
                    startSpan = spanOf(pressed)
                    startCentroid = centroidOf(pressed)
                } else if (!fired) {
                    val dSpan = spanOf(pressed) - startSpan
                    val dy = centroidOf(pressed).y - startCentroid.y
                    if (abs(dSpan) > slop * 5) {
                        fired = true
                        if (dSpan < 0) handlers().onPinchIn() else handlers().onPinchOut()
                    } else if (abs(dy) > slop * 5) {
                        fired = true
                        if (dy < 0) handlers().onTwoFingerUp() else handlers().onTwoFingerDown()
                    }
                }
                event.changes.forEach { it.consume() }
                continue
            }
            if (multi) continue
            val p = pressed.first()
            if (p.isConsumed && !fired && !longFired) break // a scrolling child took the finger
            val delta = p.position - start
            if (!moved && delta.getDistance() > slop) moved = true
            if (moved && !fired && !longFired && abs(delta.y) > abs(delta.x) * 1.2f && abs(delta.y) > slop * 4) {
                fired = true
                if (delta.y < 0) handlers().onSwipeUp()
                else handlers().onSwipeDown(start.x / size.width.coerceAtLeast(1), start.y / size.height.coerceAtLeast(1))
            }
            if (fired || longFired) p.consume()
        }
    }
}

/**
 * Vertical swipes that also work when they start on top of a tappable child,
 * such as a row in a list that does not scroll.
 */
suspend fun PointerInputScope.detectSwipesOverChildren(
    enabled: () -> Boolean,
    onSwipeUp: () -> Unit,
    onSwipeDown: (xFraction: Float, yFraction: Float) -> Unit
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (!enabled()) return@awaitEachGesture
        val slop = viewConfiguration.touchSlop
        val start = down.position
        var fired = false
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val pressed = event.changes.filter { it.pressed }
            if (pressed.isEmpty() || pressed.size > 1) break
            val p = pressed.first()
            val delta = p.position - start
            if (!fired) {
                if (abs(delta.x) > slop * 2 && abs(delta.x) > abs(delta.y)) break // sideways: not ours
                if (abs(delta.y) > slop * 4 && abs(delta.y) > abs(delta.x) * 1.2f) {
                    fired = true
                    if (delta.y < 0) onSwipeUp()
                    else onSwipeDown(start.x / size.width.coerceAtLeast(1), start.y / size.height.coerceAtLeast(1))
                }
            }
            if (fired) p.consume()
        }
    }
}

/**
 * Long press that works even when the content underneath is itself tappable,
 * such as a widget with buttons. Short taps still reach the content.
 */
fun Modifier.longPressOverChildren(key: Any?, onLongPress: () -> Unit): Modifier = pointerInput(key) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val slop = viewConfiguration.touchSlop
        val longMs = viewConfiguration.longPressTimeoutMillis
        var latest = down.uptimeMillis
        var fired = false
        while (true) {
            val event = if (!fired) {
                val remaining = longMs - (latest - down.uptimeMillis)
                if (remaining <= 0L) null else withTimeoutOrNull(remaining) { awaitPointerEvent(PointerEventPass.Initial) }
            } else {
                awaitPointerEvent(PointerEventPass.Initial)
            }
            if (event == null) {
                fired = true
                onLongPress()
                continue
            }
            event.changes.firstOrNull()?.let { latest = it.uptimeMillis }
            val p = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!p.pressed) {
                if (fired) p.consume()
                break
            }
            if (!fired && (p.position - down.position).getDistance() > slop) break
            if (fired) p.consume()
        }
    }
}

/** Standard wiring of the user's gesture settings for a home background. */
@Composable
fun Modifier.homeGestures(
    vm: MainViewModel,
    gestures: GestureConfig,
    onLongPress: (Offset) -> Unit,
    onSwipeUp: (() -> Unit)? = null,
    onSwipeDown: ((Float, Float) -> Unit)? = null
): Modifier {
    val haptics = LocalHapticFeedback.current
    val handlers by rememberUpdatedState(
        HomeGestureHandlers(
            onDoubleTap = { vm.executeGesture(gestures.doubleTap, "doubleTap") },
            onLongPress = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onLongPress(it)
            },
            onSwipeUp = { if (onSwipeUp != null) onSwipeUp() else vm.executeGesture(gestures.swipeUp, "swipeUp") },
            onSwipeDown = { x, y ->
                if (onSwipeDown != null) onSwipeDown(x, y)
                else if (x > 0.72f && y < 0.3f) vm.executeGesture(gestures.swipeDownRightCorner, "swipeDownRightCorner")
                else vm.executeGesture(gestures.swipeDown, "swipeDown")
            },
            onPinchIn = { vm.executeGesture(gestures.pinchIn, "pinchIn") },
            onPinchOut = { vm.executeGesture(gestures.pinchOut, "pinchOut") },
            onTwoFingerUp = { vm.executeGesture(gestures.twoFingerSwipeUp, "twoFingerSwipeUp") },
            onTwoFingerDown = { vm.executeGesture(gestures.twoFingerSwipeDown, "twoFingerSwipeDown") }
        )
    )
    return this.pointerInput(Unit) { detectHomeGestures { handlers } }
}
