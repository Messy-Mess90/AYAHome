package com.ayahome.launcher.data

import kotlin.math.max
import kotlin.math.min

/**
 * Pure, deterministic state transition logic for the unlimited AYAHome app dock.
 */
object DockOrderLogic {

    /**
     * Appends [componentFlatName] to the end of the dock (before the end-cap '+' button)
     * if it is not already present. Unlimited capacity; no default seeding.
     */
    fun appendApp(current: List<DockEntry>, componentFlatName: String): List<DockEntry> {
        if (current.any { it.componentFlatName == componentFlatName }) return current
        return current + DockEntry(componentFlatName)
    }

    /**
     * Removes [componentFlatName] from the dock while preserving relative order of remaining apps.
     */
    fun removeApp(current: List<DockEntry>, componentFlatName: String): List<DockEntry> {
        return current.filterNot { it.componentFlatName == componentFlatName }
    }

    /**
     * Shifts an item from [fromIndex] to [toIndex] cleanly within bounds.
     */
    fun moveApp(current: List<DockEntry>, fromIndex: Int, toIndex: Int): List<DockEntry> {
        if (current.size < 2) return current
        if (fromIndex !in current.indices) return current
        val clampedTarget = toIndex.coerceIn(0, current.lastIndex)
        if (fromIndex == clampedTarget) return current

        val mutable = current.toMutableList()
        val item = mutable.removeAt(fromIndex)
        mutable.add(clampedTarget, item)
        return mutable.toList()
    }
}

/**
 * Pure grid placement, bounds-clamping, and collision helpers for the Android Widget Canvas
 * above the app dock. Guarantees widgets never overflow into the dock area.
 */
object WidgetGridLogic {

    const val DEFAULT_GRID_COLS = 8
    const val DEFAULT_GRID_ROWS = 3

    fun clampPlacement(
        placement: WidgetPlacement,
        gridCols: Int = DEFAULT_GRID_COLS,
        gridRows: Int = DEFAULT_GRID_ROWS
    ): WidgetPlacement {
        val safeCols = max(1, gridCols)
        val safeRows = max(1, gridRows)
        val clampedColSpan = placement.colSpan.coerceIn(1, safeCols)
        val clampedRowSpan = placement.rowSpan.coerceIn(1, safeRows)
        val clampedCol = placement.col.coerceIn(0, safeCols - clampedColSpan)
        val clampedRow = placement.row.coerceIn(0, safeRows - clampedRowSpan)
        return placement.copy(
            col = clampedCol,
            row = clampedRow,
            colSpan = clampedColSpan,
            rowSpan = clampedRowSpan
        )
    }

    fun overlaps(a: WidgetPlacement, b: WidgetPlacement): Boolean {
        if (a.appWidgetId == b.appWidgetId) return false
        val horizontalOverlap = a.col < (b.col + b.colSpan) && (a.col + a.colSpan) > b.col
        val verticalOverlap = a.row < (b.row + b.rowSpan) && (a.row + a.rowSpan) > b.row
        return horizontalOverlap && verticalOverlap
    }

    /**
     * Finds the first available non-overlapping grid slot for a widget of size [colSpan] x [rowSpan].
     * If the canvas is crowded, gracefully shrinks span to fit or places at (0, 0).
     */
    fun findBestSlot(
        existing: List<WidgetPlacement>,
        desiredColSpan: Int,
        desiredRowSpan: Int,
        gridCols: Int = DEFAULT_GRID_COLS,
        gridRows: Int = DEFAULT_GRID_ROWS
    ): Pair<Int, Int>? {
        val spanC = desiredColSpan.coerceIn(1, gridCols)
        val spanR = desiredRowSpan.coerceIn(1, gridRows)

        for (r in 0..(gridRows - spanR)) {
            for (c in 0..(gridCols - spanC)) {
                val candidate = WidgetPlacement(
                    appWidgetId = -1,
                    providerFlatName = "",
                    col = c,
                    row = r,
                    colSpan = spanC,
                    rowSpan = spanR
                )
                if (existing.none { overlaps(candidate, it) }) {
                    return c to r
                }
            }
        }
        return null
    }

    fun placeNewWidget(
        existing: List<WidgetPlacement>,
        appWidgetId: Int,
        providerFlatName: String,
        desiredColSpan: Int,
        desiredRowSpan: Int,
        gridCols: Int = DEFAULT_GRID_COLS,
        gridRows: Int = DEFAULT_GRID_ROWS
    ): WidgetPlacement {
        val spanC = desiredColSpan.coerceIn(1, gridCols)
        val spanR = desiredRowSpan.coerceIn(1, gridRows)
        val openSlot = findBestSlot(existing, spanC, spanR, gridCols, gridRows)
        if (openSlot != null) {
            return WidgetPlacement(
                appWidgetId = appWidgetId,
                providerFlatName = providerFlatName,
                col = openSlot.first,
                row = openSlot.second,
                colSpan = spanC,
                rowSpan = spanR
            )
        }
        // Try a compact 2x1 or 1x1 fallback slot if desired size didn't fit cleanly
        val fallbackC = min(2, spanC)
        val fallbackR = min(1, spanR)
        val compactSlot = findBestSlot(existing, fallbackC, fallbackR, gridCols, gridRows)
        return clampPlacement(
            WidgetPlacement(
                appWidgetId = appWidgetId,
                providerFlatName = providerFlatName,
                col = compactSlot?.first ?: 0,
                row = compactSlot?.second ?: 0,
                colSpan = if (compactSlot != null) fallbackC else spanC,
                rowSpan = if (compactSlot != null) fallbackR else spanR
            ),
            gridCols,
            gridRows
        )
    }

    fun moveWidget(
        placements: List<WidgetPlacement>,
        appWidgetId: Int,
        deltaCol: Int,
        deltaRow: Int,
        gridCols: Int = DEFAULT_GRID_COLS,
        gridRows: Int = DEFAULT_GRID_ROWS
    ): List<WidgetPlacement> {
        return placements.map { widget ->
            if (widget.appWidgetId == appWidgetId) {
                clampPlacement(
                    widget.copy(col = widget.col + deltaCol, row = widget.row + deltaRow),
                    gridCols,
                    gridRows
                )
            } else {
                widget
            }
        }
    }

    fun resizeWidget(
        placements: List<WidgetPlacement>,
        appWidgetId: Int,
        deltaColSpan: Int,
        deltaRowSpan: Int,
        gridCols: Int = DEFAULT_GRID_COLS,
        gridRows: Int = DEFAULT_GRID_ROWS
    ): List<WidgetPlacement> {
        return placements.map { widget ->
            if (widget.appWidgetId == appWidgetId) {
                clampPlacement(
                    widget.copy(
                        colSpan = widget.colSpan + deltaColSpan,
                        rowSpan = widget.rowSpan + deltaRowSpan
                    ),
                    gridCols,
                    gridRows
                )
            } else {
                widget
            }
        }
    }
}
