package com.omnihome.launcher.ui.home.wave

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnihome.launcher.ui.components.LabelShadow
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt

/**
 * The alphabet on the edge of the screen. Letters near the finger bulge out towards
 * the list like a wave, and the letter under the finger pops out in a bubble.
 */
@Composable
fun WaveAlphabet(
    letters: List<Char>,
    active: Char?,
    touchY: Float,
    onLeft: Boolean,
    showBubble: Boolean,
    accent: Color,
    font: FontFamily,
    onLetter: (Char, Float) -> Unit,
    onRelease: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (letters.isEmpty()) return
    val density = LocalDensity.current
    val bump by animateFloatAsState(if (active != null) 1f else 0f, label = "wave")
    val latestOnLetter by rememberUpdatedState(onLetter)
    val latestOnRelease by rememberUpdatedState(onRelease)
    // +1 pushes to the right (alphabet on the left edge), -1 pushes to the left
    val dir = if (onLeft) 1 else -1
    val corner = if (onLeft) Alignment.TopStart else Alignment.TopEnd
    // remembers the last letter so the bubble can shrink away after the finger lifts
    val lastLetter = remember { CharArray(1) { ' ' } }
    if (active != null) lastLetter[0] = active
    BoxWithConstraints(
        modifier = modifier
            .fillMaxHeight(0.74f)
            .width(52.dp)
            .pointerInput(letters) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    fun pick(y: Float) {
                        val index = ((y / size.height.coerceAtLeast(1)) * letters.size).toInt().coerceIn(0, letters.lastIndex)
                        latestOnLetter(letters[index], y)
                    }
                    pick(down.position.y)
                    while (true) {
                        val event = awaitPointerEvent()
                        val p = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!p.pressed) break
                        p.consume()
                        pick(p.position.y)
                    }
                    latestOnRelease()
                }
            }
    ) {
        val h = constraints.maxHeight.toFloat()
        val reach = with(density) { 54.dp.toPx() }
        val edgePad = with(density) { 16.dp.toPx() }
        val half = with(density) { 9.dp.toPx() }
        val bubblePx = with(density) { 60.dp.toPx() }
        val bubbleGap = with(density) { 30.dp.toPx() }
        letters.forEachIndexed { i, c ->
            val cy = (i + 0.5f) / letters.size * h
            val d = abs(cy - touchY) / (h * 0.13f)
            val push = bump * exp(-d * d) * reach
            val isActive = c == active
            Text(
                text = c.toString(),
                color = if (isActive) accent else Color.White.copy(alpha = 0.78f),
                fontSize = if (isActive) 19.sp else 11.sp,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                style = TextStyle(shadow = LabelShadow, fontFamily = font),
                modifier = Modifier
                    .align(corner)
                    .offset { IntOffset(dir * (push + edgePad).roundToInt(), (cy - half).roundToInt()) }
            )
        }
        if (showBubble && (active != null || bump > 0.02f)) {
            val y = touchY.coerceIn(0f, h)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(corner)
                    .offset { IntOffset(dir * (reach + edgePad + bubbleGap).roundToInt(), (y - bubblePx / 2f).roundToInt()) }
                    .size(60.dp)
                    .graphicsLayer {
                        scaleX = bump
                        scaleY = bump
                        alpha = bump
                    }
                    .clip(CircleShape)
                    .background(accent)
            ) {
                Text(
                    text = (active ?: lastLetter[0]).toString(),
                    color = if (accent.luminance() > 0.55f) Color(0xFF111111) else Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = font
                )
            }
        }
    }
}
