// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.tiles

/** Reading order of tiles in a manually arranged grid. */
private val START_READING_ORDER = compareBy<TilePlacement>({ it.row }, { it.column })

/** The chosen origin of a placed tile. */
internal val TilePlacement.cell: TileCell get() = TileCell(column, row)

/**
 * Reads the user-arranged grid. Layouts without coordinates use the original packing, preserving
 * what the user sees until the first move. Newly pinned tiles use the original packing below the
 * arranged tiles. If a saved footprint changes, valid neighbors keep their place when possible.
 * Fully empty rows are collapsed, including gaps saved by earlier Start layouts.
 */
internal fun placeStartTiles(tiles: List<Tile>, columns: Int = START_GRID_COLUMNS): List<TilePlacement> {
    if (tiles.none { it.startCell != null }) return packTiles(tiles, columns)
    val placed = mutableListOf<TilePlacement>()
    val blocked = mutableListOf<TilePlacement>()
    val unplaced = mutableListOf<Tile>()
    // Bound imported coordinates by the layout's size. Real layouts grow at most one footprint
    // per drop, while a malformed backup could otherwise request a grid billions of rows tall.
    val maxSavedRow = maxOf(tiles.size * TileSize.Large.rows, MIN_SAVED_ROWS)
    for (tile in tiles) {
        val cell = tile.startCell
        if (cell == null || cell.row !in 0..maxSavedRow) {
            unplaced += tile
            continue
        }
        val slot = TilePlacement(tile, cell.column.coerceIn(0, lastColumn(tile, columns)), cell.row)
        if (placed.any { it.overlaps(slot) }) blocked += slot else placed += slot
    }
    for (slot in blocked) placed += slot.firstFreeBelow(placed)
    val bottom = placed.rowCount()
    placed += packTiles(unplaced, columns).map { it.copy(row = it.row + bottom) }
    return placed.withoutEmptyRows()
}

/** A generous floor for accepting saved rows from arrangements with many gaps. */
private const val MIN_SAVED_ROWS = 512

/**
 * The next row after the tiles that stay put. Any occupied cell counts, including a cell covered
 * by a larger tile. The dragged tile cannot support a new row by itself.
 */
internal fun List<TilePlacement>.lastDropRow(draggedId: String): Int =
    maxOfOrNull { if (it.tile.id == draggedId) 0 else it.endRow } ?: 0

/**
 * Gives the dragged tile its requested cell within the occupied rows or the next row below them.
 * A tile already there can take the cell just vacated if its entire footprint fits. Otherwise
 * only the tiles intersecting the target are pushed down before empty rows are collapsed.
 */
internal fun moveStartTile(
    placements: List<TilePlacement>,
    id: String,
    target: TileCell,
    columns: Int = START_GRID_COLUMNS,
): List<TilePlacement> {
    val current = placements.firstOrNull { it.tile.id == id } ?: return placements
    val cell = current.clampDropCell(target, placements.lastDropRow(id), columns)
    val moved = current.copy(column = cell.column, row = cell.row)
    return placeStartTileAt(placements, current, moved, columns)
}

/** Keeps the drop target and its preview inside the same grid bounds. */
internal fun TilePlacement.clampDropCell(target: TileCell, lastRow: Int, columns: Int = START_GRID_COLUMNS): TileCell =
    TileCell(target.column.coerceIn(0, lastColumn(tile, columns)), target.row.coerceIn(0, lastRow))

/** Resolves the collisions caused by a move or a changed footprint. */
private fun placeStartTileAt(
    placements: List<TilePlacement>,
    current: TilePlacement,
    moved: TilePlacement,
    columns: Int,
): List<TilePlacement> {
    if (moved == current) return placements
    val (blocked, stationary) = placements.filterNot { it.tile.id == current.tile.id }.partition { it.overlaps(moved) }
    val result = stationary.toMutableList()
    result += moved
    for (slot in blocked.sortedWith(START_READING_ORDER)) {
        val vacated = slot.copy(column = current.column, row = current.row)
        val fitsVacated = blocked.size == 1 && vacated.endColumn <= columns && result.none { it.overlaps(vacated) }
        result += if (fitsVacated) vacated else slot.firstFreeBelow(result)
    }
    return result.withoutEmptyRows()
}

/** Saves the drop and any displaced neighbors, leaving hidden tiles untouched. */
internal fun List<Tile>.withStartTileMoved(id: String, target: TileCell, visibleIds: Set<String>): List<Tile> {
    val placements = placeStartTiles(filter { it.id in visibleIds })
    val updated = moveStartTile(placements, id, target)
    return if (updated === placements) this else withStartCells(updated)
}

/**
 * Moves [id] by [delta] in reading order. A geometric drop can push a wider neighbor down,
 * leaving the two tiles in the same order. Instead assign the reordered tiles to the existing
 * slots, scanning forward only where a footprint no longer fits.
 */
internal fun List<Tile>.withStartTileMovedBy(id: String, delta: Int, visibleIds: Set<String>): List<Tile> {
    val slots = placeStartTiles(filter { it.id in visibleIds }).sortedWith(START_READING_ORDER)
    val from = slots.indexOfFirst { it.tile.id == id }
    if (from < 0) return this
    val to = (from + delta).coerceIn(0, slots.lastIndex)
    if (from == to) return this
    val ordered = slots.map { it.tile }.withTileMoved(id, to)
    val placed = mutableListOf<TilePlacement>()
    var next = 0
    for ((index, tile) in ordered.withIndex()) {
        val slot = slots[index]
        next = maxOf(next, slot.row * START_GRID_COLUMNS + slot.column.coerceAtMost(lastColumn(tile, START_GRID_COLUMNS)))
        while (true) {
            val candidate = TilePlacement(tile, next % START_GRID_COLUMNS, next / START_GRID_COLUMNS)
            next++
            if (candidate.endColumn > START_GRID_COLUMNS || placed.any { it.overlaps(candidate) }) continue
            placed += candidate
            break
        }
    }
    return withStartCells(placed.withoutEmptyRows())
}

/** Resizes at the saved position when possible and saves any cells displaced by the new footprint. */
internal fun List<Tile>.withStartTileResized(id: String, size: TileSize, visibleIds: Set<String>): List<Tile> {
    val resized = withTileUpdated(id) { it.copy(size = size) }
    val visible = filter { it.id in visibleIds }
    if (visible.none { it.startCell != null }) return resized
    val placements = placeStartTiles(visible)
    val current = placements.firstOrNull { it.tile.id == id } ?: return resized
    val tile = current.tile.copy(size = size)
    val adjusted = current.copy(tile = tile, column = current.column.coerceAtMost(lastColumn(tile, START_GRID_COLUMNS)))
    return resized.withStartCells(placeStartTileAt(placements, current, adjusted, START_GRID_COLUMNS))
}

/** Saves the visible grid without rewriting tiles that are currently hidden. */
private fun List<Tile>.withStartCells(placements: List<TilePlacement>): List<Tile> {
    val cells = placements.associate { it.tile.id to it.cell }
    return map { tile -> cells[tile.id]?.let { tile.copy(startCell = it) } ?: tile }
}

/** The furthest start column that still fits the tile's width. */
private fun lastColumn(tile: Tile, columns: Int): Int = (columns - tile.size.columns).coerceAtLeast(0)

/** Whether two tile footprints share any cells. */
private fun TilePlacement.overlaps(other: TilePlacement): Boolean =
    column < other.endColumn && other.column < endColumn && row < other.endRow && other.row < endRow

/** Finds room for this footprint in its existing column, starting at its current row. */
private fun TilePlacement.firstFreeBelow(placed: List<TilePlacement>): TilePlacement {
    var slot = this
    while (true) {
        val nextRow = placed.filter { it.overlaps(slot) }.maxOfOrNull { it.endRow } ?: return slot
        slot = slot.copy(row = nextRow)
    }
}

/** Removes fully empty rows in reading order. A tile spanning several cells keeps all its rows. */
private fun List<TilePlacement>.withoutEmptyRows(): List<TilePlacement> {
    var occupiedThrough = 0
    var emptyRows = 0
    return sortedWith(START_READING_ORDER).map { slot ->
        if (slot.row > occupiedThrough) emptyRows += slot.row - occupiedThrough
        occupiedThrough = maxOf(occupiedThrough, slot.endRow)
        if (emptyRows == 0) slot else slot.copy(row = slot.row - emptyRows)
    }
}
