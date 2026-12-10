package com.omnihome.launcher.ui.workbench

import android.graphics.Rect
import kotlinx.serialization.Serializable

@Serializable
enum class WorkbenchLayout(val title: String, val maxApps: Int) {
    SPLIT_LR("Left + Right", 4),
    SPLIT_TB("Top + Bottom", 4),
    ONE_BIG_TWO_SMALL("1 Big + 2 Small", 3),
    GRID_FOUR("2 × 2 Grid", 4),
    FLOATING("Main + Floating", 5),
    FIVE_SPLIT("5-App Workspace", 5)
}

@Serializable
data class WorkbenchRectF(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f
)

@Serializable
data class WorkbenchSet(
    val id: String,
    val name: String,
    val appKeys: List<String> = emptyList(),
    val layout: WorkbenchLayout = WorkbenchLayout.SPLIT_LR,
    val splitX: Float = 0.5f,
    val splitY: Float = 0.5f,
    val floatingRect: WorkbenchRectF = WorkbenchRectF(0.38f, 0.12f, 0.94f, 0.58f),
    val lastUsedAt: Long = 0L
)

/**
 * Normalized 0..1 rectangles for [count] apps in the given [layout].
 * Used both by the Workbench task space preview and by [WorkbenchLauncher].
 */
fun computePreviewRects(
    layout: WorkbenchLayout,
    count: Int,
    splitX: Float = 0.5f,
    splitY: Float = 0.5f,
    floatingRect: WorkbenchRectF = WorkbenchRectF(0.38f, 0.12f, 0.94f, 0.58f)
): List<WorkbenchRectF> {
    val n = count.coerceIn(0, 5)
    if (n == 0) return emptyList()
    if (n == 1 && layout != WorkbenchLayout.FLOATING) {
        return listOf(WorkbenchRectF(0f, 0f, 1f, 1f))
    }
    val sx = splitX.coerceIn(0.25f, 0.75f)
    val sy = splitY.coerceIn(0.25f, 0.75f)

    return when (layout) {
        WorkbenchLayout.SPLIT_LR -> when (n) {
            2 -> listOf(
                WorkbenchRectF(0f, 0f, sx, 1f),
                WorkbenchRectF(sx, 0f, 1f, 1f)
            )
            3 -> listOf(
                WorkbenchRectF(0f, 0f, sx, 1f),
                WorkbenchRectF(sx, 0f, 1f, sy),
                WorkbenchRectF(sx, sy, 1f, 1f)
            )
            else -> listOf(
                WorkbenchRectF(0f, 0f, sx, sy),
                WorkbenchRectF(sx, 0f, 1f, sy),
                WorkbenchRectF(0f, sy, sx, 1f),
                WorkbenchRectF(sx, sy, 1f, 1f)
            )
        }
        WorkbenchLayout.SPLIT_TB -> when (n) {
            2 -> listOf(
                WorkbenchRectF(0f, 0f, 1f, sy),
                WorkbenchRectF(0f, sy, 1f, 1f)
            )
            3 -> listOf(
                WorkbenchRectF(0f, 0f, 1f, sy),
                WorkbenchRectF(0f, sy, sx, 1f),
                WorkbenchRectF(sx, sy, 1f, 1f)
            )
            else -> listOf(
                WorkbenchRectF(0f, 0f, sx, sy),
                WorkbenchRectF(sx, 0f, 1f, sy),
                WorkbenchRectF(0f, sy, sx, 1f),
                WorkbenchRectF(sx, sy, 1f, 1f)
            )
        }
        WorkbenchLayout.ONE_BIG_TWO_SMALL -> when (n) {
            2 -> listOf(
                WorkbenchRectF(0f, 0f, sx, 1f),
                WorkbenchRectF(sx, 0f, 1f, 1f)
            )
            else -> listOf(
                WorkbenchRectF(0f, 0f, sx, 1f),
                WorkbenchRectF(sx, 0f, 1f, sy),
                WorkbenchRectF(sx, sy, 1f, 1f)
            )
        }
        WorkbenchLayout.GRID_FOUR -> when (n) {
            2 -> listOf(
                WorkbenchRectF(0f, 0f, sx, 1f),
                WorkbenchRectF(sx, 0f, 1f, 1f)
            )
            3 -> listOf(
                WorkbenchRectF(0f, 0f, sx, sy),
                WorkbenchRectF(sx, 0f, 1f, sy),
                WorkbenchRectF(0f, sy, 1f, 1f)
            )
            else -> listOf(
                WorkbenchRectF(0f, 0f, sx, sy),
                WorkbenchRectF(sx, 0f, 1f, sy),
                WorkbenchRectF(0f, sy, sx, 1f),
                WorkbenchRectF(sx, sy, 1f, 1f)
            )
        }
        WorkbenchLayout.FLOATING -> {
            val out = ArrayList<WorkbenchRectF>(n)
            out.add(WorkbenchRectF(0f, 0f, 1f, 1f))
            val flW = (floatingRect.right - floatingRect.left).coerceIn(0.32f, 0.78f)
            val flH = (floatingRect.bottom - floatingRect.top).coerceIn(0.24f, 0.72f)
            val flL = floatingRect.left.coerceIn(0.03f, 0.97f - flW)
            val flT = floatingRect.top.coerceIn(0.04f, 0.96f - flH)
            for (i in 1 until n) {
                val step = (i - 1) * 0.05f
                val l = (flL - step).coerceIn(0.04f, 0.96f - flW)
                val t = (flT + step).coerceIn(0.04f, 0.96f - flH)
                out.add(WorkbenchRectF(l, t, l + flW, t + flH))
            }
            out
        }
        WorkbenchLayout.FIVE_SPLIT -> when (n) {
            2 -> listOf(
                WorkbenchRectF(0f, 0f, sx, 1f),
                WorkbenchRectF(sx, 0f, 1f, 1f)
            )
            3 -> listOf(
                WorkbenchRectF(0f, 0f, sx, sy),
                WorkbenchRectF(sx, 0f, 1f, sy),
                WorkbenchRectF(0f, sy, 1f, 1f)
            )
            4 -> listOf(
                WorkbenchRectF(0f, 0f, sx, sy),
                WorkbenchRectF(sx, 0f, 1f, sy),
                WorkbenchRectF(0f, sy, sx, 1f),
                WorkbenchRectF(sx, sy, 1f, 1f)
            )
            else -> listOf(
                WorkbenchRectF(0f, 0f, sx, sy),
                WorkbenchRectF(sx, 0f, 1f, sy),
                WorkbenchRectF(0f, sy, 0.333f, 1f),
                WorkbenchRectF(0.333f, sy, 0.667f, 1f),
                WorkbenchRectF(0.667f, sy, 1f, 1f)
            )
        }
    }
}

/** Converts normalized slot rects to pixel bounds on the physical screen. */
fun computeSlotBounds(
    layout: WorkbenchLayout,
    count: Int,
    splitX: Float,
    splitY: Float,
    floatingRect: WorkbenchRectF,
    screenW: Int,
    screenH: Int,
    topInsetPx: Int,
    bottomInsetPx: Int,
    gapPx: Int
): List<Rect> {
    val rects = computePreviewRects(layout, count, splitX, splitY, floatingRect)
    val usableW = screenW.coerceAtLeast(320)
    val top = topInsetPx.coerceIn(0, screenH / 4)
    val bottom = (screenH - bottomInsetPx).coerceAtLeast(top + 320)
    val usableH = (bottom - top).coerceAtLeast(320)
    val halfGap = gapPx / 2
    return rects.map { r ->
        val l = (r.left * usableW).toInt() + if (r.left > 0.01f) halfGap else 0
        val t = top + (r.top * usableH).toInt() + if (r.top > 0.01f) halfGap else 0
        val ri = (r.right * usableW).toInt() - if (r.right < 0.99f) halfGap else 0
        val b = top + (r.bottom * usableH).toInt() - if (r.bottom < 0.99f) halfGap else 0
        Rect(l, t, ri.coerceAtLeast(l + 180), b.coerceAtLeast(t + 180))
    }
}