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
 * Packs [tiles] onto a grid [columns] wide, Windows Phone 8.1 style.
 *
 * The grid is made of 2×2 **cells** (columns 0-1, 2-3, 4-5 by row pairs) and everything stays
 * aligned to them:
 *
 * - Tiles spanning two or more columns (medium, wide, large, widgets) are placed first-fit in list
 *   order: the first free spot scanning row by row, starting only on even columns *and* even
 *   rows. A tile with an odd height (the 6×3 widget) reserves its area rounded up to whole cells,
 *   i.e. 4 rows, so the next tile starts on the next even row; the tile itself keeps its real size.
 * - Small tiles fill a cell as a **block**. The first small opens a block at the first free 2×2
 *   cell (same scan as above) and reserves all of it; the following smalls in list order take its
 *   quadrants top-left, top-right, bottom-left, bottom-right until it is full, then the next small
 *   opens a new block. A non-small tile in between does not close the block: later smalls keep
 *   filling it, so at most one block is partially filled at any time.
 *
 * Spans wider than the grid are clamped to it; quadrants outside a grid with an odd column count
 * are skipped. A tile's slot depends only on the tiles before it. The result is deterministic and
 * in the same order as [tiles].
 */
fun packTiles(tiles: List<Tile>, columns: Int = START_GRID_COLUMNS): List<TilePlacement> {
    require(columns > 0) { "columns must be positive" }
    val grid = OccupancyGrid(columns)
    val cellWidth = minOf(2, columns)
    var block: Pair<Int, Int>? = null
    var nextQuadrant = 0
    return tiles.map { tile ->
        if (tile.size == TileSize.Small) {
            var open = block
            if (open == null || nextQuadrant >= QUADRANTS) {
                open = grid.firstFit(cellWidth, CELL_ROWS)
                grid.occupy(open.first, open.second, cellWidth, CELL_ROWS)
                block = open
                nextQuadrant = 0
            }
            // Quadrants beyond the grid edge (odd column counts) hold no tile.
            while (open.first + nextQuadrant % 2 >= columns) nextQuadrant++
            val quadrant = nextQuadrant++
            TilePlacement(tile, open.first + quadrant % 2, open.second + quadrant / 2)
        } else {
            val span = tile.size.columns.coerceAtMost(columns)
            val height = tile.size.rows.roundUpToEven()
            val (column, row) = grid.firstFit(span, height)
            grid.occupy(column, row, span, height)
            TilePlacement(tile, column, row)
        }
    }
}

/** Quadrants (small-tile slots) in one 2×2 cell. */
private const val QUADRANTS = 4

/** Rows of one 2×2 cell. */
private const val CELL_ROWS = 2

/** This value rounded up to the next even number. */
private fun Int.roundUpToEven(): Int = this + this % 2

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

    /**
     * Returns the first (column, row) where a [span]×[height] area fits, scanning row-major over
     * the 2×2 cell origins: columns and rows both advance in steps of two.
     */
    fun firstFit(span: Int, height: Int): Pair<Int, Int> {
        var row = firstOpenRow - firstOpenRow % 2
        while (true) {
            for (column in 0..columns - span step 2) {
                if (isFree(column, row, span, height)) return column to row
            }
            row += 2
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
