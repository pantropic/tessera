// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import kotlin.math.roundToInt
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
 * @property gap space between neighboring cells, in pixels.
 */
data class GridMetrics(val cellSize: Float, val gap: Float) {

    /** Distance from the grid origin to the start of cell [index] along one axis. */
    fun cellOffset(index: Int): Float = index * (cellSize + gap)

    /** The nearest grid cell to the dragged tile's top-start corner in pixels. */
    internal fun nearestCell(position: Offset): TileCell {
        val step = cellSize + gap
        if (step <= 0f) return TileCell(0, 0)
        return TileCell((position.x / step).roundToInt(), (position.y / step).roundToInt())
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
            GridMetrics(cellSize = ((width - (columns - 1) * gap) / columns).coerceAtLeast(0f), gap = gap)
    }
}
