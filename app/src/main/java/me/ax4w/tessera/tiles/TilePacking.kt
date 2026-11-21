// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.tiles

/**
 * Where a tile sits on the start grid, in grid units.
 *
 * @property tile the placed tile.
 * @property column leftmost (start-side) column the tile covers.
 * @property row topmost row the tile covers.
 */
data class TilePlacement(
    val tile: Tile,
    val column: Int,
    val row: Int,
) {
    /** Number of columns the tile covers. */
    val columnSpan: Int get() = tile.size.columns

    /** Number of rows the tile covers. */
    val rowSpan: Int get() = tile.size.rows

    /** First column after the tile (exclusive end). */
    val endColumn: Int get() = column + columnSpan

    /** First row below the tile (exclusive end). */
    val endRow: Int get() = row + rowSpan

    /** Whether the tile covers the cell at [cellColumn], [cellRow]. */
    fun covers(cellColumn: Int, cellRow: Int): Boolean =
        cellColumn in column until endColumn && cellRow in row until endRow
}

/**
 * Packs [tiles] onto a grid [columns] wide.
 *
 * Tiles are placed first-fit in list order: each one goes to the first free spot found by
 * scanning row by row from the top, so later small tiles back-fill holes left by wider ones.
 * Tiles spanning two or more columns only start on even columns, which keeps the grid in tidy
 * two-column groups. Spans wider than the grid are clamped to it. The result is deterministic
 * and in the same order as [tiles].
 */
fun packTiles(tiles: List<Tile>, columns: Int = START_GRID_COLUMNS): List<TilePlacement> {
    require(columns > 0) { "columns must be positive" }
    val grid = OccupancyGrid(columns)
    return tiles.map { tile ->
        val span = tile.size.columns.coerceAtMost(columns)
        val (column, row) = grid.firstFit(span, tile.size.rows)
        grid.occupy(column, row, span, tile.size.rows)
        TilePlacement(tile, column, row)
    }
}

/** Number of rows the packed grid uses (0 when empty). */
fun List<TilePlacement>.rowCount(): Int = maxOfOrNull { it.endRow } ?: 0

/**
 * Tracks which cells are taken while packing. Grows downwards on demand.
 *
 * @param columns grid width.
 */
private class OccupancyGrid(private val columns: Int) {

    private val rows = mutableListOf<BooleanArray>()

    /** Lowest row that may still have a free cell; rows above it are full. */
    private var firstOpenRow = 0

    /** Returns the first (column, row) where a [span]×[height] tile fits, scanning row-major. */
    fun firstFit(span: Int, height: Int): Pair<Int, Int> {
        val step = if (span >= 2) 2 else 1
        var row = firstOpenRow
        while (true) {
            for (column in 0..columns - span step step) {
                if (isFree(column, row, span, height)) return column to row
            }
            row++
        }
    }

    /** Marks the cells of a [span]×[height] tile at [column], [row] as taken. */
    fun occupy(column: Int, row: Int, span: Int, height: Int) {
        for (r in row until row + height) {
            val cells = rowAt(r)
            for (c in column until column + span) cells[c] = true
        }
        while (firstOpenRow < rows.size && rows[firstOpenRow].all { it }) firstOpenRow++
    }

    /** Whether every cell of a [span]×[height] tile at [column], [row] is free. */
    private fun isFree(column: Int, row: Int, span: Int, height: Int): Boolean =
        (row until row + height).all { r ->
            val cells = rows.getOrNull(r) ?: return@all true
            (column until column + span).none { cells[it] }
        }

    /** The cells of [row], adding empty rows as needed. */
    private fun rowAt(row: Int): BooleanArray {
        while (rows.size <= row) rows += BooleanArray(columns)
        return rows[row]
    }
}
