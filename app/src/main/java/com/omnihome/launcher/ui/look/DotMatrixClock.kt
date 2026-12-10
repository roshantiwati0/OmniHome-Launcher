package com.omnihome.launcher.ui.look

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val DOT_GLYPHS: Map<Char, IntArray> = mapOf(
    '0' to intArrayOf(0b01110, 0b10001, 0b10011, 0b10101, 0b11001, 0b10001, 0b01110),
    '1' to intArrayOf(0b00100, 0b01100, 0b00100, 0b00100, 0b00100, 0b00100, 0b01110),
    '2' to intArrayOf(0b01110, 0b10001, 0b00001, 0b00110, 0b01000, 0b10000, 0b11111),
    '3' to intArrayOf(0b11110, 0b00001, 0b00001, 0b01110, 0b00001, 0b00001, 0b11110),
    '4' to intArrayOf(0b00010, 0b00110, 0b01010, 0b10010, 0b11111, 0b00010, 0b00010),
    '5' to intArrayOf(0b11111, 0b10000, 0b11110, 0b00001, 0b00001, 0b10001, 0b01110),
    '6' to intArrayOf(0b00110, 0b01000, 0b10000, 0b11110, 0b10001, 0b10001, 0b01110),
    '7' to intArrayOf(0b11111, 0b00001, 0b00010, 0b00100, 0b01000, 0b01000, 0b01000),
    '8' to intArrayOf(0b01110, 0b10001, 0b10001, 0b01110, 0b10001, 0b10001, 0b01110),
    '9' to intArrayOf(0b01110, 0b10001, 0b10001, 0b01111, 0b00001, 0b00010, 0b01100),
    ':' to intArrayOf(0b00000, 0b00100, 0b00100, 0b00000, 0b00100, 0b00100, 0b00000),
    '-' to intArrayOf(0b00000, 0b00000, 0b00000, 0b11111, 0b00000, 0b00000, 0b00000),
    ' ' to intArrayOf(0b00000, 0b00000, 0b00000, 0b00000, 0b00000, 0b00000, 0b00000)
)

/**
 * 5x7 circular LED dot-matrix clock/text display inspired by minimalist dot-matrix UIs.
 */
@Composable
fun DotMatrixTimeText(
    text: String,
    dotSize: Dp,
    color: Color,
    modifier: Modifier = Modifier,
    dimDotColor: Color = color.copy(alpha = 0.14f)
) {
    val clean = remember(text) { text.filter { it in DOT_GLYPHS }.ifEmpty { "00:00" } }
    val colsPerChar = 5
    val rows = 7
    val gapUnits = 0.42f
    val charGapUnits = 1.15f
    val pitchUnits = 1f + gapUnits
    val charWidthUnits = colsPerChar * 1f + (colsPerChar - 1) * gapUnits
    val colonWidthUnits = 2 * 1f + gapUnits

    val totalUnitsW = remember(clean) {
        var sum = 0f
        clean.forEachIndexed { idx, ch ->
            if (idx > 0) sum += charGapUnits
            sum += if (ch == ':') colonWidthUnits else charWidthUnits
        }
        sum.coerceAtLeast(1f)
    }
    val totalUnitsH = rows * 1f + (rows - 1) * gapUnits
    val widthDp = dotSize * totalUnitsW
    val heightDp = dotSize * totalUnitsH

    Canvas(modifier = modifier.size(width = widthDp, height = heightDp)) {
        val dotPx = dotSize.toPx()
        val radius = dotPx * 0.46f
        val step = dotPx * pitchUnits
        var cursorX = 0f

        clean.forEachIndexed { idx, ch ->
            if (idx > 0) cursorX += dotPx * charGapUnits
            val glyph = DOT_GLYPHS[ch] ?: DOT_GLYPHS[' ']!!
            if (ch == ':') {
                for (r in 0 until rows) {
                    val lit = r == 1 || r == 2 || r == 4 || r == 5
                    val cx = cursorX + dotPx * 0.7f
                    val cy = r * step + dotPx * 0.5f
                    drawCircle(color = if (lit) color else dimDotColor, radius = radius * 0.9f, center = Offset(cx, cy))
                }
                cursorX += dotPx * colonWidthUnits
            } else {
                for (r in 0 until rows) {
                    val bits = glyph[r]
                    for (c in 0 until colsPerChar) {
                        val lit = ((bits shr (colsPerChar - 1 - c)) and 1) == 1
                        val cx = cursorX + c * step + dotPx * 0.5f
                        val cy = r * step + dotPx * 0.5f
                        drawCircle(color = if (lit) color else dimDotColor, radius = radius, center = Offset(cx, cy))
                    }
                }
                cursorX += dotPx * charWidthUnits
            }
        }
    }
}
