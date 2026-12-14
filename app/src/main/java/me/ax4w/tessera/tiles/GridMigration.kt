// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.tiles

/*
 * Until version 2 of the tile layout, the packed grid placed tiles on 2×2 blocks: small tiles filled the
 * quarters of a block, other tiles started on even columns and rows, and later tiles filled holes from
 * the top. The 1×1 grid ([packTiles]) packs the same order differently, so a stored layout from before
 * is reordered once into the reading order of its old placement: packing that order on the 1×1 grid
 * gives the same placement wherever the old one had no gaps, which keeps the start screen users built.
 */

/** The layout version that packs on the 1×1 grid; layouts without a version are older. */
internal const val ONE_BY_ONE_GRID_VERSION = 2

/**
 * These tiles (and every folder's apps) reordered into the reading order of their placement on the old
 * 2×2 grid. Hidden tiles cannot be told apart here, so they count as placed; tiles keep their ids,
 * sizes and saved cells.
 */
internal fun List<Tile>.inOneByOneGridOrder(): List<Tile> = legacyReadingOrder(this).map { tile ->
    val folder = tile.kind as? TileKind.Folder ?: return@map tile
    val children = tile.folderChildTiles()
    val appsById = children.zip(folder.apps).associate { (child, app) -> child.id to app }
    val apps = legacyReadingOrder(children).map { appsById.getValue(it.id) }
    tile.copy(kind = folder.copy(apps = apps))
}

/** [tiles] sorted by where the old 2×2 packing placed them, row by row. */
private fun legacyReadingOrder(tiles: List<Tile>): List<Tile> =
    legacyPackTiles(tiles).sortedWith(compareBy({ it.row }, { it.column })).map { it.tile }

/**
 * The packing before the 1×1 grid, kept only for [inOneByOneGridOrder]. 2×2 cells; small tiles fill a
 * cell's quarters top-left, top-right, bottom-left, bottom-right; a full-width tile restarts the
 * alignment below it and closes the open small-tile cell.
 */
private fun legacyPackTiles(tiles: List<Tile>, columns: Int = START_GRID_COLUMNS): List<TilePlacement> {
    val grid = LegacyGrid(columns)
    var origin = 0
    var block: Pair<Int, Int>? = null
    var nextQuadrant = 0
    return tiles.map { tile ->
        if (tile.size == TileSize.Small) {
            var open = block
            if (open == null || nextQuadrant >= LEGACY_QUADRANTS) {
                open = grid.firstFit(LEGACY_CELL, LEGACY_CELL, origin)
                grid.occupy(open.first, open.second, LEGACY_CELL, LEGACY_CELL)
                block = open
                nextQuadrant = 0
            }
            val quadrant = nextQuadrant++
            TilePlacement(tile, open.first + quadrant % LEGACY_CELL, open.second + quadrant / LEGACY_CELL)
        } else {
            val span = tile.size.columns.coerceAtMost(columns)
            val (column, row) = grid.firstFit(span, tile.size.rows, origin)
            grid.occupy(column, row, span, tile.size.rows)
            if (span == columns) {
                origin = row + tile.size.rows
                block = null
            }
            TilePlacement(tile, column, row)
        }
    }
}

/** Small-tile slots in one old 2×2 cell. */
private const val LEGACY_QUADRANTS = 4

/** Side of one old cell. */
private const val LEGACY_CELL = 2

/** The old packing's occupancy: tiles start on even columns and on rows an even distance from an origin. */
private class LegacyGrid(private val columns: Int) {

    private val rows = mutableListOf<BooleanArray>()

    /** Lowest row that may still have a free cell; rows above it are full. */
    private var firstOpenRow = 0

    /** The first (column, row) where a [span]×[height] area fits, on the old cell origins from [origin]. */
    fun firstFit(span: Int, height: Int, origin: Int): Pair<Int, Int> {
        val start = maxOf(firstOpenRow, origin)
        var row = start - (start - origin) % LEGACY_CELL
        while (true) {
            for (column in 0..columns - span step LEGACY_CELL) {
                if (isFree(column, row, span, height)) return column to row
            }
            row += LEGACY_CELL
        }
    }

    /** Marks a [span]×[height] area at [column], [row] as taken. */
    fun occupy(column: Int, row: Int, span: Int, height: Int) {
        for (r in row until row + height) {
            val cells = rowAt(r)
            for (c in column until (column + span).coerceAtMost(columns)) cells[c] = true
        }
        while (firstOpenRow < rows.size && rows[firstOpenRow].all { it }) firstOpenRow++
    }

    /** Whether every cell of a [span]×[height] area at [column], [row] is free. */
    private fun isFree(column: Int, row: Int, span: Int, height: Int): Boolean = (row until row + height).all { r ->
        val cells = rows.getOrNull(r) ?: return@all true
        (column until column + span).none { cells[it] }
    }

    /** The cells of [row], adding empty rows as needed. */
    private fun rowAt(row: Int): BooleanArray {
        while (rows.size <= row) rows += BooleanArray(columns)
        return rows[row]
    }
}
