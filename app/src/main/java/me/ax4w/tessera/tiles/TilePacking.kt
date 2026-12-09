// SPDX-License-Identifier: Apache-2.0
@file:Suppress("ktlint:standard:filename") // Named after what it does (packing tiles), not after its one class.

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
 * aligned to them. Row parity is relative to a **row origin**, which is 0 until a full-width tile
 * (one spanning every column) is placed and then becomes that tile's end row:
 *
 * - Tiles spanning two or more columns (medium, wide, large, widgets) are placed first-fit in list
 *   order: the first free spot scanning row by row from the origin, starting only on even columns
 *   *and* rows an even distance from the origin.
 * - A full-width tile has no neighbours, so it acts as a separator: it is placed at the first row
 *   from the origin where every column is free, keeps its real height (a 6×3 widget takes exactly 3
 *   rows, no empty row below it) and moves the origin to its end row, so the 2×2 alignment restarts
 *   directly below it. It also closes the open small-tile block: later smalls open a new block below
 *   it instead of back-filling a gap above, which keeps the order predictable.
 * - Small tiles fill a cell as a **block**. The first small opens a block at the first free 2×2
 *   cell (same scan as above) and reserves all of it; the following smalls in list order take its
 *   quadrants top-left, top-right, bottom-left, bottom-right until it is full, then the next small
 *   opens a new block. A non-small, non-full-width tile in between does not close the block: later
 *   smalls keep filling it, so at most one block is partially filled at any time.
 *
 * Spans wider than the grid are clamped to it; quadrants outside a grid with an odd column count
 * are skipped. A tile's slot depends only on the tiles before it. The result is deterministic and
 * in the same order as [tiles].
 */
fun packTiles(tiles: List<Tile>, columns: Int = START_GRID_COLUMNS): List<TilePlacement> {
    require(columns > 0) { "columns must be positive" }
    val grid = OccupancyGrid(columns)
    val cellWidth = minOf(2, columns)
    var origin = 0
    var block: Pair<Int, Int>? = null
    var nextQuadrant = 0
    return tiles.map { tile ->
        if (tile.size == TileSize.Small) {
            var open = block
            if (open == null || nextQuadrant >= QUADRANTS) {
                open = grid.firstFit(cellWidth, CELL_ROWS, origin)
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
            val height = tile.size.rows
            val (column, row) = grid.firstFit(span, height, origin)
            grid.occupy(column, row, span, height)
            if (span == columns) {
                origin = row + height
                block = null
            }
            TilePlacement(tile, column, row)
        }
    }
}

/**
 * [row] rounded up to the 2×2 block alignment of the tiles around it: even distance from the row
 * origin, which is the end row of the latest full-width tile (see [packTiles]) ending at or above
 * [row], or 0. Lets callers such as the folder panel avoid splitting a block.
 */
internal fun List<TilePlacement>.alignToBlockRow(row: Int, columns: Int = START_GRID_COLUMNS): Int {
    val origin = filter { it.columnSpan >= columns && it.endRow <= row }.maxOfOrNull { it.endRow } ?: 0
    return row + (row - origin) % 2
}

/** Quadrants (small-tile slots) in one 2×2 cell. */
private const val QUADRANTS = 4

/** Rows of one 2×2 cell. */
private const val CELL_ROWS = 2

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
     * the 2×2 cell origins: columns and rows both advance in steps of two, rows counted from
     * [origin] (rows above it are never used).
     */
    fun firstFit(span: Int, height: Int, origin: Int): Pair<Int, Int> {
        val start = maxOf(firstOpenRow, origin)
        var row = start - (start - origin) % 2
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
