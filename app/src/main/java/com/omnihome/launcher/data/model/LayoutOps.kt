package com.omnihome.launcher.data.model

import kotlin.math.abs

/** Pure helpers for placing things on a [DesktopLayout]. No Android types here. */

private const val EPS = 0.01f

fun GridItem.overlaps(col: Float, row: Float, spanX: Int, spanY: Int): Boolean {
    val l1 = this.col
    val t1 = this.row
    val r1 = l1 + this.spanX
    val b1 = t1 + this.spanY
    val r2 = col + spanX
    val b2 = row + spanY
    return l1 < r2 - EPS && col < r1 - EPS && t1 < b2 - EPS && row < b1 - EPS
}

fun DesktopLayout.itemsAt(page: Int, col: Float, row: Float, spanX: Int, spanY: Int, ignoreId: String? = null): List<GridItem> =
    items.filter { it.page == page && it.id != ignoreId && it.overlaps(col, row, spanX, spanY) }

fun DesktopLayout.isFree(page: Int, col: Float, row: Float, spanX: Int, spanY: Int, ignoreId: String? = null): Boolean {
    if (col < -EPS || row < -EPS) return false
    if (col + spanX > columns + EPS || row + spanY > rows + EPS) return false
    return itemsAt(page, col, row, spanX, spanY, ignoreId).isEmpty()
}

/** First free whole cell, reading left to right, top to bottom, starting at [startPage]. */
fun DesktopLayout.findFreeCell(
    startPage: Int = 0,
    spanX: Int = 1,
    spanY: Int = 1,
    ignoreId: String? = null,
    allowNewPage: Boolean = true
): Triple<Int, Int, Int>? {
    val sx = spanX.coerceAtMost(columns)
    val sy = spanY.coerceAtMost(rows)
    val last = if (allowNewPage) pageCount else pageCount - 1
    for (page in startPage.coerceAtLeast(0)..last) {
        for (row in 0..(rows - sy)) {
            for (col in 0..(columns - sx)) {
                if (isFree(page, col.toFloat(), row.toFloat(), sx, sy, ignoreId)) return Triple(page, col, row)
            }
        }
    }
    return null
}

/** Free cell closest to the wanted position on one page. */
fun DesktopLayout.findNearestFreeCell(
    page: Int,
    col: Float,
    row: Float,
    spanX: Int,
    spanY: Int,
    ignoreId: String? = null
): Pair<Int, Int>? {
    var best: Pair<Int, Int>? = null
    var bestDist = Float.MAX_VALUE
    for (r in 0..(rows - spanY)) {
        for (c in 0..(columns - spanX)) {
            if (isFree(page, c.toFloat(), r.toFloat(), spanX, spanY, ignoreId)) {
                val d = abs(c - col) + abs(r - row)
                if (d < bestDist) {
                    bestDist = d
                    best = c to r
                }
            }
        }
    }
    return best
}

fun DesktopLayout.freeDockSlot(maxSlots: Int = dockColumns): Int? {
    val used = items.filter { it.page == DOCK_PAGE }.map { it.col.toInt() }.toSet()
    return (0 until maxSlots).firstOrNull { it !in used }
}

fun DesktopLayout.withItem(item: GridItem): DesktopLayout {
    val pages = if (item.page >= pageCount) item.page + 1 else pageCount
    return copy(items = items.filterNot { it.id == item.id } + item, pageCount = pages)
}

fun DesktopLayout.withoutItem(id: String): DesktopLayout = copy(items = items.filterNot { it.id == id })

fun DesktopLayout.withoutRef(type: GridItemType, ref: String): DesktopLayout =
    copy(items = items.filterNot { it.type == type && it.ref == ref })

/** Drops empty pages at the end, always keeping at least one. */
fun DesktopLayout.trimmed(): DesktopLayout {
    val lastUsed = items.filter { it.page >= 0 }.maxOfOrNull { it.page } ?: 0
    return copy(pageCount = (lastUsed + 1).coerceAtLeast(1))
}

/** Places an item in the first free spot; adds a page when everything is full. */
fun DesktopLayout.placeNew(
    id: String,
    type: GridItemType,
    ref: String,
    spanX: Int = 1,
    spanY: Int = 1,
    startPage: Int = 0
): DesktopLayout {
    val sx = spanX.coerceIn(1, columns)
    val sy = spanY.coerceIn(1, rows)
    val spot = findFreeCell(startPage, sx, sy) ?: Triple(pageCount, 0, 0)
    return withItem(GridItem(id, type, ref, spot.first, spot.second.toFloat(), spot.third.toFloat(), sx, sy))
}

/** After the grid size changes: anything that no longer fits moves to a free cell. */
fun DesktopLayout.reflowed(newColumns: Int, newRows: Int): DesktopLayout {
    var out = copy(columns = newColumns, rows = newRows, items = items.filter { it.page == DOCK_PAGE })
    val desktop = items.filter { it.page != DOCK_PAGE }.sortedWith(compareBy({ it.page }, { it.row }, { it.col }))
    for (it0 in desktop) {
        val sx = it0.spanX.coerceAtMost(newColumns)
        val sy = it0.spanY.coerceAtMost(newRows)
        val item = it0.copy(spanX = sx, spanY = sy)
        out = if (out.isFree(item.page, item.col, item.row, sx, sy)) {
            out.withItem(item)
        } else {
            val spot = out.findFreeCell(item.page, sx, sy) ?: Triple(out.pageCount, 0, 0)
            out.withItem(item.copy(page = spot.first, col = spot.second.toFloat(), row = spot.third.toFloat()))
        }
    }
    return out.trimmed()
}

fun DesktopLayout.containsApp(key: String, folders: List<HomeFolder>): Boolean {
    if (items.any { it.type == GridItemType.APP && it.ref == key }) return true
    val folderIds = items.filter { it.type == GridItemType.FOLDER }.map { it.ref }.toSet()
    return folders.any { it.id in folderIds && key in it.appKeys }
}
