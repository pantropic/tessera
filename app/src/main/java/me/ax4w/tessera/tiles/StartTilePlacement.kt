// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.tiles

import kotlin.math.roundToInt

/** Reading order of tiles in a manually arranged grid. */
private val START_READING_ORDER = compareBy<TilePlacement>({ it.row }, { it.column })

/** Side of one 2×2 block in cells. */
private const val BLOCK = 2

/**
 * Storage order of an arranged grid: block row by block row, each 2×2 block's tiles together, so
 * the default packing of that order ([packTiles]) comes close to the arrangement once gaps are off.
 */
private val START_STORAGE_ORDER =
    compareBy<TilePlacement>({ it.row / BLOCK }, { it.column / BLOCK }, { it.row }, { it.column })

/** The chosen origin of a placed tile. */
internal val TilePlacement.cell: TileCell get() = TileCell(column, row)

/** Whether tiles of this size sit on the 2×2 blocks: every size except small. */
private val TileSize.isBlockSized: Boolean get() = this != TileSize.Small

/** [value] rounded up to a whole number of blocks. */
private fun roundUpToBlock(value: Int): Int = value + value.mod(BLOCK)

/**
 * The cell a tile of [size] may start on at or before this one: medium and bigger tiles start on a
 * 2×2 block (even column and row), small tiles on any cell, as on Windows Phone.
 */
internal fun TileCell.alignedFor(size: TileSize): TileCell =
    if (size.isBlockSized) TileCell(column - column.mod(BLOCK), row - row.mod(BLOCK)) else this

/**
 * The first row after the rows this tile reserves. Block-sized tiles reserve whole blocks, so a
 * three-row widget keeps the row below it free and every tile underneath stays on the blocks.
 */
private val TilePlacement.reservedEndRow: Int
    get() = row + if (tile.size.isBlockSized) roundUpToBlock(rowSpan) else rowSpan

/*
 * The arranged grid is worked out on the *block grid*, where every 2×2 block starts on an even row
 * and a three-row full-width widget reserves a spare fourth row below it (see [reservedEndRow]).
 * Saved cells and drop targets are block-grid cells. The screen leaves the spare rows out
 * ([shownRows]): nothing can sit beside a full-width tile, so removing its spare row moves
 * everything below it up by one without changing how the tiles fit together.
 */

/** Whether a reserved spare row sits below this tile on the block grid: a three-row full-width widget. */
private fun TilePlacement.hasSpareRow(columns: Int): Boolean = columnSpan >= columns && rowSpan % BLOCK != 0

/** Block-grid placements as the screen shows them, without the spare rows below full-width widgets. */
private fun List<TilePlacement>.shownRows(columns: Int): List<TilePlacement> {
    val spare = filter { it.hasSpareRow(columns) }
    if (spare.isEmpty()) return this
    return map { slot -> slot.copy(row = slot.row - spare.count { it.tile.id != slot.tile.id && it.reservedEndRow <= slot.row }) }
}

/** Shown placements (or the default packing) on the block grid: the inverse of [shownRows]. */
private fun List<TilePlacement>.blockRows(columns: Int): List<TilePlacement> {
    val spare = filter { it.hasSpareRow(columns) }
    if (spare.isEmpty()) return this
    return map { slot -> slot.copy(row = slot.row + spare.count { it.tile.id != slot.tile.id && it.endRow <= slot.row }) }
}

/**
 * Reads the arranged grid used while "Keep tiles where you drop them" is on, as the screen shows it.
 * Layouts without saved cells start from the default packing, so the grid looks the same until the
 * first move. Saved cells are snapped to the blocks, newly pinned tiles are packed below the
 * arranged ones, tiles whose saved cell is taken move down their column, and fully empty block rows
 * are removed.
 */
internal fun placeStartTiles(tiles: List<Tile>, columns: Int = START_GRID_COLUMNS): List<TilePlacement> =
    placeOnBlocks(tiles, columns).shownRows(columns)

/**
 * The block-grid cell to drop a tile of [size] on when its top-start corner is at [column], [row]
 * of the [shown] grid at rest, in fractional cells: the nearest cell a tile of that size may start
 * on, counting the spare rows of full-width widgets above it (other than the dragged tile [draggedId]).
 */
internal fun dropCell(
    shown: List<TilePlacement>,
    draggedId: String,
    size: TileSize,
    column: Float,
    row: Float,
    columns: Int = START_GRID_COLUMNS,
): TileCell {
    val blockRow = row + shown.count { it.tile.id != draggedId && it.hasSpareRow(columns) && it.endRow <= row }
    val span = if (size.isBlockSized) BLOCK else 1
    return TileCell((column / span).roundToInt() * span, (blockRow / span).roundToInt() * span)
}

/** [placeStartTiles] on the block grid, as saved and as moves work on it. */
private fun placeOnBlocks(tiles: List<Tile>, columns: Int): List<TilePlacement> {
    if (tiles.none { it.startCell != null }) return packTiles(tiles, columns).blockRows(columns)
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
        val slot = TilePlacement(tile, cell.column.coerceIn(0, lastColumn(tile, columns)), cell.row).aligned()
        if (placed.any { it.overlaps(slot) }) blocked += slot else placed += slot
    }
    for (slot in blocked) placed += slot.firstFreeBelow(placed)
    val bottom = roundUpToBlock(placed.reservedRowCount())
    placed += packTiles(unplaced, columns).blockRows(columns).map { it.copy(row = it.row + bottom) }
    return placed.withoutEmptyRows()
}

/** A generous floor for accepting saved rows from arrangements with many gaps. */
private const val MIN_SAVED_ROWS = 512

/** Rows reserved by the placed tiles (0 when empty). */
private fun List<TilePlacement>.reservedRowCount(): Int = maxOfOrNull { it.reservedEndRow } ?: 0

/**
 * The last row the dragged tile may start on: the row after the tiles that stay put. Any occupied
 * cell counts, including a cell covered by a larger tile. The dragged tile cannot support a new row
 * by itself.
 */
internal fun List<TilePlacement>.lastDropRow(draggedId: String): Int =
    filterNot { it.tile.id == draggedId }.reservedRowCount()

/**
 * The shown grid [placements] with the tile [id] dropped on the block-grid cell [target] (see
 * [dropCell]), as the screen shows it; [placements] itself when nothing moves. See [moveOnBlocks].
 */
internal fun moveStartTile(
    placements: List<TilePlacement>,
    id: String,
    target: TileCell,
    columns: Int = START_GRID_COLUMNS,
): List<TilePlacement> {
    val blocks = placements.blockRows(columns)
    val moved = moveOnBlocks(blocks, id, target, columns)
    return if (moved === blocks) placements else moved.shownRows(columns)
}

/**
 * The block-grid [placements] with the tile [id] dropped at [target] (clamped to the grid and
 * snapped to the blocks). A tile already there takes the cell just vacated if it is alone and fits
 * there; otherwise the tiles in the way move to just below the dropped tile, pushing whatever they
 * land on further down, as on Windows Phone. Empty block rows are then removed. Returns [placements]
 * itself when nothing moves.
 */
private fun moveOnBlocks(
    placements: List<TilePlacement>,
    id: String,
    target: TileCell,
    columns: Int,
): List<TilePlacement> {
    val current = placements.firstOrNull { it.tile.id == id } ?: return placements
    val cell = current.clampDropCell(target, placements.lastDropRow(id), columns)
    val moved = current.copy(column = cell.column, row = cell.row)
    return placeStartTileAt(placements, current, moved, columns)
}

/** [target] kept inside the grid (at most [lastRow] for its top) and snapped to the blocks. */
internal fun TilePlacement.clampDropCell(target: TileCell, lastRow: Int, columns: Int = START_GRID_COLUMNS): TileCell =
    TileCell(target.column.coerceIn(0, lastColumn(tile, columns)), target.row.coerceIn(0, lastRow)).alignedFor(tile.size)

/** Resolves the collisions caused by moving [current] to [moved], or by a changed footprint. */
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
    val swap = blocked.singleOrNull()?.copy(column = current.column, row = current.row)
    if (swap != null && swap == swap.aligned() && swap.endColumn <= columns && result.none { it.overlaps(swap) }) {
        result += swap
    } else {
        for (slot in blocked.sortedWith(START_READING_ORDER)) result.pushDown(slot, moved.reservedEndRow)
    }
    return result.withoutEmptyRows()
}

/**
 * Places [slot] in its column at [row] or the first row below it that its size may start on, and
 * pushes the tiles it lands on to just below it, the same way. Everything moves down only, so this
 * ends; tiles keep their column and their order within it.
 */
private fun MutableList<TilePlacement>.pushDown(slot: TilePlacement, row: Int) {
    val placed = slot.copy(row = if (slot.tile.size.isBlockSized) roundUpToBlock(row) else row)
    val hit = filter { it.overlaps(placed) }
    removeAll(hit)
    add(placed)
    for (other in hit.sortedWith(START_READING_ORDER)) pushDown(other, placed.reservedEndRow)
}

/** Saves the drop on the block-grid cell [target] and any displaced neighbors, leaving hidden tiles untouched. */
internal fun List<Tile>.withStartTileMoved(id: String, target: TileCell, visibleIds: Set<String>): List<Tile> {
    val placements = placeOnBlocks(filter { it.id in visibleIds }, START_GRID_COLUMNS)
    val updated = moveOnBlocks(placements, id, target, START_GRID_COLUMNS)
    return if (updated === placements) this else withStartCells(updated)
}

/**
 * Moves [id] by [delta] in reading order (for screen readers). A geometric drop can push a wider
 * neighbor down, leaving the two tiles in the same order, so the reordered tiles are assigned to the
 * existing slots instead, scanning forward only where a footprint no longer fits.
 */
internal fun List<Tile>.withStartTileMovedBy(id: String, delta: Int, visibleIds: Set<String>): List<Tile> {
    val slots = placeOnBlocks(filter { it.id in visibleIds }, START_GRID_COLUMNS).sortedWith(START_READING_ORDER)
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
            val fits = candidate == candidate.aligned() && candidate.endColumn <= START_GRID_COLUMNS &&
                placed.none { it.overlaps(candidate) }
            if (!fits) continue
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
    val placements = placeOnBlocks(visible, START_GRID_COLUMNS)
    val current = placements.firstOrNull { it.tile.id == id } ?: return resized
    val tile = current.tile.copy(size = size)
    val adjusted = current.copy(tile = tile, column = current.column.coerceAtMost(lastColumn(tile, START_GRID_COLUMNS))).aligned()
    return resized.withStartCells(placeStartTileAt(placements, current, adjusted, START_GRID_COLUMNS))
}

/**
 * Saves the visible grid's cells and puts the visible tiles into [START_STORAGE_ORDER] within the
 * list positions they already take, so hidden tiles keep their place and the default packing of the
 * stored order stays close to the arrangement.
 */
private fun List<Tile>.withStartCells(placements: List<TilePlacement>): List<Tile> {
    val cells = placements.associate { it.tile.id to it.cell }
    val ordered = placements.sortedWith(START_STORAGE_ORDER).map { it.tile.id }.iterator()
    val byId = associateBy { it.id }
    return map { tile ->
        if (tile.id !in cells) {
            tile
        } else {
            val id = ordered.next()
            byId.getValue(id).copy(startCell = cells.getValue(id))
        }
    }
}

/** These tiles without saved cells, so they follow the default packing again; the same list if none had one. */
internal fun List<Tile>.withoutStartCells(): List<Tile> =
    if (none { it.startCell != null }) this else map { if (it.startCell == null) it else it.copy(startCell = null) }

/** The furthest start column that still fits the tile's width. */
private fun lastColumn(tile: Tile, columns: Int): Int = (columns - tile.size.columns).coerceAtLeast(0)

/** This placement moved back onto a cell its size may start on. */
private fun TilePlacement.aligned(): TilePlacement = cell.alignedFor(tile.size).let { copy(column = it.column, row = it.row) }

/** Whether two tiles' reserved footprints share any cells. */
private fun TilePlacement.overlaps(other: TilePlacement): Boolean =
    column < other.endColumn && other.column < endColumn && row < other.reservedEndRow && other.row < reservedEndRow

/** Finds room for this footprint in its own column, at its current row or below, staying on the blocks. */
private fun TilePlacement.firstFreeBelow(placed: List<TilePlacement>): TilePlacement {
    var slot = this
    while (true) {
        val blockers = placed.filter { it.overlaps(slot) }
        if (blockers.isEmpty()) return slot
        val nextRow = blockers.maxOf { it.reservedEndRow }
        slot = slot.copy(row = if (tile.size.isBlockSized) roundUpToBlock(nextRow) else nextRow)
    }
}

/**
 * Removes fully empty rows. Where a bigger tile lies below, they go in pairs so it stays on the
 * blocks, and a lone empty row (the free half of a block holding small tiles) stays.
 */
private fun List<TilePlacement>.withoutEmptyRows(): List<TilePlacement> {
    val sorted = sortedWith(START_READING_ORDER)
    val lastBlockRow = sorted.lastOrNull { it.tile.size.isBlockSized }?.row ?: -1
    var occupiedThrough = 0
    var removed = 0
    return sorted.map { slot ->
        if (slot.row > occupiedThrough) {
            val empty = slot.row - occupiedThrough
            removed += if (slot.row <= lastBlockRow) empty - empty % BLOCK else empty
        }
        occupiedThrough = maxOf(occupiedThrough, slot.reservedEndRow)
        if (removed == 0) slot else slot.copy(row = slot.row - removed)
    }
}
