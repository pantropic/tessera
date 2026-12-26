// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import me.ax4w.tessera.tiles.START_GRID_COLUMNS
import me.ax4w.tessera.tiles.TileCell
import me.ax4w.tessera.tiles.TilePlacement

/**
 * Converts grid units to pixels. Shared by the grid layout and the drag/reorder math so both
 * agree on where every tile is.
 *
 * Coordinates start at the top-left (top-start in RTL) of the first cell, without outer padding.
 *
 * @property cellSize side of one grid cell, in pixels.
 * @property columns number of cells across the grid.
 * @property gap space between neighboring cells, in pixels.
 */
data class GridMetrics(val cellSize: Float, val gap: Float, val columns: Int = START_GRID_COLUMNS) {

    /** Distance from the grid origin to the start of cell [index] along one axis. */
    fun cellOffset(index: Int): Float = index * (cellSize + gap)

    /**
     * The cell a dragged tile's top-start corner at [position] (grid pixels) targets: the nearest cell,
     * except that the [previous] target is kept on each axis until the corner is clearly past the halfway
     * point ([STICKY_CELL]), so a finger resting near a boundary does not flip the preview back and forth.
     */
    internal fun dropCell(position: Offset, previous: TileCell?): TileCell {
        val at = cellPosition(position)
        fun axis(value: Float, kept: Int?): Int =
            if (kept != null && kotlin.math.abs(value - kept) < STICKY_CELL) kept else kotlin.math.round(value).toInt()
        return TileCell(axis(at.x, previous?.column), axis(at.y, previous?.row))
    }

    /** [position] (grid pixels) in cells: x is the column, y the row, both fractional. */
    internal fun cellPosition(position: Offset): Offset {
        val step = cellSize + gap
        return if (step <= 0f) Offset.Zero else position / step
    }

    /** Length covered by [span] cells, including the gaps between them. */
    fun spanExtent(span: Int): Float = if (span <= 0) 0f else span * cellSize + (span - 1) * gap

    /** Pixel bounds of [placement]. */
    fun boundsOf(placement: TilePlacement): Rect = Rect(
        offset = Offset(cellOffset(placement.column), cellOffset(placement.row)),
        size = Size(spanExtent(placement.columnSpan), spanExtent(placement.rowSpan)),
    )

    /** Height of a grid with [rows] rows. */
    fun gridHeight(rows: Int): Float = spanExtent(rows)

    companion object {

        /** Metrics for a grid [width] pixels wide with [columns] cells separated by [gap] pixels. */
        fun forWidth(width: Float, gap: Float, columns: Int = START_GRID_COLUMNS): GridMetrics =
            GridMetrics(cellSize = ((width - (columns - 1) * gap) / columns).coerceAtLeast(0f), gap = gap, columns = columns)
    }
}

/** Two opposite edit targets must fit in the tile plus the overflow on both sides. */
internal fun needsEditMenu(shortSide: Float, target: Float, overflow: Float): Boolean =
    shortSide + 2 * overflow < 2 * target

/** How far past a cell (in cells) a dragged tile's corner goes before the target leaves it. */
private const val STICKY_CELL = 0.7f
