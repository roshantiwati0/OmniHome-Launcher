package com.omnihome.launcher.ui.home

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Width-derived geometry for the iOS style matching real iPhone (393 pt) proportions.
 * All dp dimensions scale proportionally with the screen width `w`.
 */
data class IosLayoutMetrics(
    val refWidthDp: Float,
    val columns: Int,
    val pageMarginDp: Float,
    val iconSizeDp: Float,
    val iconCornerDp: Float,
    val horizontalGapDp: Float,
    val desktopSidePadDp: Float,
    val cellWidthDp: Float,
    val rowHeightDp: Float,
    val topReserveDp: Float,
    val dockHeightDp: Float,
    val dockSideMarginDp: Float,
    val dockBottomMarginDp: Float,
    val dockCornerDp: Float,
    val dockInnerPadDp: Float,
    val dockIconSizeDp: Float,
    val searchPillHeightDp: Float,
    val searchPillWidthDp: Float,
    val indicatorBandHeightDp: Float,
    val widgetCornerDp: Float
)

fun computeIosLayoutMetrics(
    widthDp: Float,
    heightDp: Float = widthDp * 2.1f,
    columns: Int = 4,
    dockColumns: Int = 4,
    iconSizePercent: Int = 100,
    iosIconScale: Float = 1f
): IosLayoutMetrics {
    val w = if (widthDp > heightDp && heightDp > 0f) {
        minOf(widthDp, heightDp * 0.72f).coerceAtLeast(280f)
    } else {
        widthDp.coerceAtLeast(280f)
    }
    val cols = columns.coerceIn(3, 8)
    val dockCols = dockColumns.coerceIn(1, 7)
    val margin = 0.069f * w
    val scale = (iconSizePercent / 100f).coerceIn(0.65f, 1.5f) * iosIconScale.coerceIn(0.7f, 1.35f)
    val baseIconRatio = if (cols == 4) 0.153f else 0.153f * (4f / cols)
    val minGap = 6f
    val maxIconByWidth = ((w - 2f * margin - (cols - 1) * minGap) / cols).coerceAtLeast(24f)
    val iconSize = (baseIconRatio * w * scale).coerceIn(24f, maxIconByWidth)
    val hGap = if (cols > 1) {
        ((w - 2f * margin - cols * iconSize) / (cols - 1)).coerceAtLeast(minGap)
    } else 0f
    // Offset the outer pager padding by half a gap so col-0 and col-(N-1) outer edges sit at exact `margin`.
    val desktopSidePad = (margin - hGap * 0.5f).coerceAtLeast(2f)
    val cellWidth = ((w - desktopSidePad * 2f) / cols).coerceAtLeast(iconSize + 4f)
    val iconCorner = iconSize * 0.225f
    val rowHeight = 0.24f * w
    val topReserve = 0.065f * w
    val dockHeight = 0.245f * w
    val dockSideMargin = 0.03f * w
    val dockBottomMargin = 0.03f * w
    val dockCorner = 0.087f * w
    val dockW = (w - 2f * dockSideMargin).coerceAtLeast(160f)
    val dockInnerPad = if (dockCols <= cols) {
        (margin - dockSideMargin - hGap * 0.5f).coerceAtLeast(4f)
    } else {
        0.03f * w
    }
    val dockUsable = (dockW - dockInnerPad * 2f).coerceAtLeast(80f)
    val maxDockIcon = (dockUsable / dockCols - 6f).coerceAtLeast(24f)
    val dockIconSize = minOf(iconSize, maxDockIcon, (dockHeight - 14f).coerceAtLeast(24f))
    val searchPillHeight = 0.076f * w
    val searchPillWidth = 0.22f * w
    val indicatorBandHeight = searchPillHeight + 12f
    val widgetCorner = 0.056f * w

    return IosLayoutMetrics(
        refWidthDp = w,
        columns = cols,
        pageMarginDp = margin,
        iconSizeDp = iconSize,
        iconCornerDp = iconCorner,
        horizontalGapDp = hGap,
        desktopSidePadDp = desktopSidePad,
        cellWidthDp = cellWidth,
        rowHeightDp = rowHeight,
        topReserveDp = topReserve,
        dockHeightDp = dockHeight,
        dockSideMarginDp = dockSideMargin,
        dockBottomMarginDp = dockBottomMargin,
        dockCornerDp = dockCorner,
        dockInnerPadDp = dockInnerPad,
        dockIconSizeDp = dockIconSize,
        searchPillHeightDp = searchPillHeight,
        searchPillWidthDp = searchPillWidth,
        indicatorBandHeightDp = indicatorBandHeight,
        widgetCornerDp = widgetCorner
    )
}

fun iosSquircleShapeFor(iconSize: Dp): Shape = RoundedCornerShape(iconSize * 0.225f)

/**
 * Width-proportional icon size for Nova, Smart, Drawer, and Folders.
 * Avoids fixed dp caps so grids naturally scale across 360–480+ dp phones.
 */
fun computeGridIconSizeDp(
    widthDp: Float,
    columns: Int,
    sideMarginDp: Float,
    iconSizePercent: Int = 100
): Float {
    val w = widthDp.coerceAtLeast(240f)
    val cols = columns.coerceIn(2, 8)
    val baseRatio = when (cols) {
        2 -> 0.20f
        3 -> 0.172f
        4 -> 0.153f
        5 -> 0.132f
        6 -> 0.114f
        else -> (0.64f / cols)
    }
    val scale = (iconSizePercent / 100f).coerceIn(0.65f, 1.5f)
    val usable = (w - sideMarginDp * 2f).coerceAtLeast(120f)
    val maxPerCell = (usable / cols - 8f).coerceAtLeast(24f)
    return (w * baseRatio * scale).coerceIn(24f, maxPerCell)
}

data class WaveLayoutMetrics(
    val favIconDp: Float,
    val listIconDp: Float,
    val alphabetSidePadDp: Float,
    val oppositeSidePadDp: Float,
    val popupIconDp: Float,
    val headerTopGapDp: Float
)

fun computeWaveLayoutMetrics(widthDp: Float, iconSizePercent: Int = 100): WaveLayoutMetrics {
    val w = widthDp.coerceAtLeast(280f)
    val scale = (iconSizePercent / 100f).coerceIn(0.65f, 1.5f)
    return WaveLayoutMetrics(
        favIconDp = (0.106f * w * scale).coerceAtLeast(28f),
        listIconDp = (0.095f * w * scale).coerceAtLeast(24f),
        alphabetSidePadDp = 0.141f * w,
        oppositeSidePadDp = 0.073f * w,
        popupIconDp = (0.105f * w * scale).coerceAtLeast(28f),
        headerTopGapDp = 0.082f * w
    )
}
