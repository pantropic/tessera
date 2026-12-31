// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.tiles

import kotlin.math.abs
import kotlin.math.max

/**
 * Reading order of tiles in a manually arranged grid, also the order they are stored in, so the
 * default packing of that order ([packTiles]) comes close to the arrangement once gaps are off.
 */
private val START_READING_ORDER = compareBy<TilePlacement>({ it.row }, { it.column })

/** The chosen origin of a placed tile. */
internal val TilePlacement.cell: TileCell get() = TileCell(column, row)

/**
 * Reads the arranged grid used while "Keep tiles where you drop them" is on. Every tile may start on
 * any cell. Layouts without saved cells start from the default packing, so the grid looks the same
 * until the first move. Saved cells are kept inside the grid, newly pinned tiles are packed below
 * the arranged ones, tiles whose saved cell is taken move down their column, and fully empty rows
 * are removed.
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
        val slot = TilePlacement(tile, cell.column.coerceIn(0, lastColumn(tile, columns)), cell.row, columns)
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
 * The last row the dragged tile may start on: the row after the tiles that stay put. Any occupied
 * cell counts, including a cell covered by a larger tile. The dragged tile cannot support a new row
 * by itself.
 */
internal fun List<TilePlacement>.lastDropRow(draggedId: String): Int = filterNot { it.tile.id == draggedId }.rowCount()

/**
 * The arranged grid with the tile [id] dropped at [target] (kept inside the grid). A tile already
 * there takes the cell just vacated if it is alone and fits there; a lone tile of the same size that
 * the drop only partly covers trades places with the dropped tile instead, so nudging a tile toward
 * its neighbor swaps the two. A medium or bigger tile first lines up with the ones it lands on
 * ([linedUp]). Several tiles in the way of a move along the row change sides with the dropped tile if they
 * fit there ([sidestep]). Otherwise the tiles in the way move to just below the dropped tile,
 * together and in their order, pushing whatever they land on further down, as on Windows Phone. Empty
 * rows are then removed. Returns [placements] itself when nothing moves.
 */
internal fun moveStartTile(
    placements: List<TilePlacement>,
    id: String,
    target: TileCell,
    columns: Int = START_GRID_COLUMNS,
): List<TilePlacement> {
    val current = placements.firstOrNull { it.tile.id == id } ?: return placements
    return placeStartTileAt(placements, current, placements.landing(current, target, columns), columns)
}

/** Where [current], one of these tiles, lands when dropped at [target]: inside the grid and lined up ([linedUp]). */
private fun List<TilePlacement>.landing(current: TilePlacement, target: TileCell, columns: Int): TilePlacement {
    val lastRow = lastDropRow(current.tile.id)
    val dropped = current.at(current.clampDropCell(target, lastRow, columns))
    return dropped.linedUp(current, filterNot { it.tile.id == current.tile.id }, lastRow, columns)
}

/**
 * The order of the packed grid's tiles ([placements], from [packTiles], in list order) after a drop of
 * [id] at [target]: the drop is worked out as on the grid with gaps ([moveStartTile]: a tile in the way
 * swaps or the tiles in the way move down). The tiles it did not move keep their order; each tile it
 * moved goes right before the first unmoved one that now reads after it, so packing again only closes
 * the gaps the drop left. Dropping a wide tile above a row of small tiles keeps that row below it, where
 * an order picked by position alone would pack the small tiles beside it. If packing then pulls the dropped
 * tile into a hole away from where it was dropped, the order that keeps it nearest is used ([nearestOrder]).
 * A drop within the tile's own row slides the tiles between along instead of swapping ([slidBlockOrder], [slidOrder]).
 */
internal fun packedOrderAfterDrop(
    placements: List<TilePlacement>,
    id: String,
    target: TileCell,
    columns: Int = START_GRID_COLUMNS,
): List<String> {
    val slid = slidBlockOrder(placements, id, target, columns) ?: slidOrder(placements, id, target, columns)
    if (slid != null) return slid
    val after = moveStartTile(placements, id, target, columns)
    if (after === placements) return placements.map { it.tile.id }
    val before = placements.associate { it.tile.id to it.cell }
    val (unmoved, moved) = after.partition { before[it.tile.id] == it.cell }
    val unmovedIds = unmoved.mapTo(HashSet()) { it.tile.id }
    val order = placements.map { it.tile }.filter { it.id in unmovedIds }.map { it.id }.toMutableList()
    val cells = after.associate { it.tile.id to it.cell }
    val reads = compareBy<TileCell>({ it.row }, { it.column })
    for (slot in moved.sortedWith(START_READING_ORDER)) {
        val index = order.indexOfFirst { it in unmovedIds && reads.compare(cells.getValue(it), slot.cell) > 0 }
        if (index < 0) order += slot.tile.id else order.add(index, slot.tile.id)
    }
    return nearestOrder(order, placements, id, cells.getValue(id), columns)
}

/**
 * The order after a drop of [id] along its own rows, onto tiles that lie completely in its way: everything it
 * passes moves over by its width, whatever row of it that is in. So a medium tile beside a block of four small
 * ones can go between their columns, or to the block's other side, and the block's rows stay rows. Null if a
 * tile sticks out of the way (a larger one, or half of a neighbor), or if packing wouldn't keep the result.
 */
private fun slidBlockOrder(placements: List<TilePlacement>, id: String, target: TileCell, columns: Int): List<String>? {
    val current = placements.firstOrNull { it.tile.id == id } ?: return null
    val landing = current.at(current.clampDropCell(target, placements.lastDropRow(id), columns))
    if (landing.row != current.row || landing.column == current.column) return null
    val towardStart = landing.column < current.column
    val way = if (towardStart) landing.column until current.column else current.endColumn until landing.endColumn
    val shift = if (towardStart) current.columnSpan else -current.columnSpan
    val (passed, others) = placements.filterNot { it.tile.id == id }.partition { slot ->
        slot.column <= way.last && slot.endColumn > way.first && slot.row < current.endRow && slot.endRow > current.row
    }
    val fits = passed.all { it.column >= way.first && it.endColumn - 1 <= way.last && it.isInRowsOf(current) }
    if (!fits || passed.none { it.overlaps(landing) }) return null
    val slid = (others + landing + passed.map { it.copy(column = it.column + shift) }).sortedWith(START_READING_ORDER)
    return if (packTiles(slid.map { it.tile }, columns) == slid) slid.map { it.tile.id } else null
}

/** Whether every row this tile covers is one [other] covers too. */
private fun TilePlacement.isInRowsOf(other: TilePlacement): Boolean = row >= other.row && endRow <= other.endRow

/**
 * The order after a drop of [id] on tiles of its own row: it goes before them when it came from their end side and
 * after them otherwise, so the tiles between slide over, as when inserting it there. Null if the drop is not
 * like that, or if sliding would shuffle other rows; a tile there may only close up by a row in its own columns.
 */
private fun slidOrder(placements: List<TilePlacement>, id: String, target: TileCell, columns: Int): List<String>? {
    val current = placements.firstOrNull { it.tile.id == id } ?: return null
    val landing = placements.landing(current, target, columns)
    val covered = placements.filter { it.tile.id != id && it.overlaps(landing) }
    if (covered.isEmpty() || (covered + landing).any { it.row != current.row }) return null
    val others = placements.filterNot { it.tile.id == id }
    val towardStart = landing.column < current.column
    val index = if (towardStart) others.indexOfFirst { it in covered } else others.indexOfLast { it in covered } + 1
    val slid = packTiles(others.take(index).map { it.tile } + current.tile + others.drop(index).map { it.tile }, columns)
    val before = placements.associate { it.tile.id to it.cell }
    val othersStay = slid.all { slot ->
        val old = before.getValue(slot.tile.id)
        val inRow = old.row == current.row && slot.row == current.row
        inRow || (slot.column == old.column && abs(slot.row - old.row) <= 1)
    }
    return if (othersStay) slid.map { it.tile.id } else null
}

/** How many cells packing may move a dropped tile away before another order is tried: as far as lining up does. */
private const val MAX_PACKING_SHIFT = 1

/**
 * [order], or if packing it puts the tile [id] clearly away from [target], the order with [id] at the list
 * position that packs it nearest to there, and among those the one that moves the fewest other tiles.
 */
private fun nearestOrder(
    order: List<String>,
    placements: List<TilePlacement>,
    id: String,
    target: TileCell,
    columns: Int,
): List<String> {
    val tiles = placements.associate { it.tile.id to it.tile }
    val before = placements.associate { it.tile.id to it.cell }

    fun packed(ids: List<String>) = packTiles(ids.map(tiles::getValue), columns)

    fun shift(packed: List<TilePlacement>): Int {
        val cell = packed.first { it.tile.id == id }.cell
        return abs(cell.column - target.column) + abs(cell.row - target.row)
    }

    if (shift(packed(order)) <= MAX_PACKING_SHIFT) return order
    val others = order - id
    val candidates = listOf(order) + (0..others.size).map { others.take(it) + id + others.drop(it) }
    return candidates.minWith(
        compareBy(
            { shift(packed(it)) },
            { ids -> packed(ids).count { before[it.tile.id] != it.cell } },
        ),
    )
}

/**
 * These tiles with the ones named in [order] put into that order within the list positions they
 * take, so tiles not named (hidden ones) keep their place; saved cells are dropped, as for any move
 * on the packed grid. Returns this list itself when the order does not change.
 */
internal fun List<Tile>.withVisibleOrder(order: List<String>): List<Tile> {
    val byId = associateBy { it.id }
    val next = order.filter { it in byId }.iterator()
    val named = order.toSet()
    val reordered = map { if (it.id in named && next.hasNext()) byId.getValue(next.next()) else it }
    return if (reordered.map { it.id } == map { it.id }) this else reordered.withoutStartCells()
}

/** This tile starting on [cell]. */
private fun TilePlacement.at(cell: TileCell): TilePlacement = copy(column = cell.column, row = cell.row)

/**
 * This dropped tile, moved by at most one cell each way so it lines up with the medium and bigger tiles of
 * [others] it lands on. The grid is 1x1 so small tiles fit anywhere, but a medium tile dropped half onto its
 * neighbors would push all of them aside and shuffle most of the screen. The nearest spot wins, then one that
 * moves fewer tiles, then the one further from [origin], so a nudge toward a neighbor reaches it. Drops on
 * free space or small tiles, and small tiles themselves, stay exactly where they are.
 *
 * @param lastRow the last row the tile may start on.
 */
private fun TilePlacement.linedUp(origin: TilePlacement, others: List<TilePlacement>, lastRow: Int, columns: Int): TilePlacement {
    if (cell == origin.cell || others.none { isOffsetFrom(it) }) return this
    val nearby = (-1..1).flatMap { dy -> (-1..1).map { dx -> TileCell(column + dx, row + dy) } }
        .filter { it.row in 0..lastRow && it.column in 0..lastColumn(tile, columns) && it != origin.cell }
        .map { at(it) }
    return nearby.minWith(
        compareBy<TilePlacement> { spot -> others.count { spot.isOffsetFrom(it) } }
            .thenBy { it.distanceTo(this) }
            .thenBy { spot -> others.count { it.overlaps(spot) } }
            .thenByDescending { it.distanceTo(origin) },
    )
}

/** Whether this tile covers part of [other] half a medium tile off, both being medium or bigger. */
private fun TilePlacement.isOffsetFrom(other: TilePlacement): Boolean =
    minOf(columnSpan, rowSpan, other.columnSpan, other.rowSpan) >= TileSize.Medium.rows && overlaps(other) &&
        ((column - other.column) % 2 != 0 || (row - other.row) % 2 != 0)

/** Cells between the starts of this tile and [other], along the grid. */
private fun TilePlacement.distanceTo(other: TilePlacement): Int = abs(column - other.column) + abs(row - other.row)

/** [target] kept inside the grid, at most [lastRow] for its top. */
private fun TilePlacement.clampDropCell(target: TileCell, lastRow: Int, columns: Int = START_GRID_COLUMNS): TileCell =
    TileCell(target.column.coerceIn(0, lastColumn(tile, columns)), target.row.coerceIn(0, lastRow))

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
    val lone = blocked.singleOrNull()
    val swap = lone?.copy(column = current.column, row = current.row)
    if (swap != null && swap.endColumn <= columns && result.none { it.overlaps(swap) }) {
        result += swap
        return result.withoutEmptyRows()
    }
    val traded = lone?.takeIf { it.hasFootprintOf(moved) }?.let { tradePlaces(stationary, current, moved, it) }
    if (traded != null) return traded.withoutEmptyRows()
    val aside = sidestep(blocked, current, moved)
    if (aside != null) return (stationary + moved + aside).withoutEmptyRows()
    if (blocked.isNotEmpty()) {
        val offset = moved.endRow - blocked.minOf { it.row }
        for (slot in blocked.sortedWith(START_READING_ORDER)) result.pushDown(slot, slot.row + offset)
    }
    return result.withoutEmptyRows()
}

/**
 * The [blocked] tiles moved into the space a tile leaves when it goes along its row from [current] to [moved]:
 * past its other side when it only moved partly away, else to where it was. Null for any other move or a resize, or if a
 * blocked tile sticks out from under [moved] and so wouldn't fit there.
 */
private fun sidestep(blocked: List<TilePlacement>, current: TilePlacement, moved: TilePlacement): List<TilePlacement>? {
    val distance = current.column - moved.column
    val isMove = moved.hasFootprintOf(current) && moved.row == current.row && distance != 0
    if (!isMove || blocked.isEmpty()) return null
    if (blocked.any { it.column < moved.column || it.endColumn > moved.endColumn || !it.isInRowsOf(moved) }) return null
    val shift = max(abs(distance), current.columnSpan)
    return blocked.map { it.copy(column = it.column + if (distance > 0) shift else -shift) }
}

/**
 * [stationary] with [moved] (the dropped tile, from [current]) and [lone] trading places: the dropped
 * tile takes [lone]'s cell and [lone] its old one. Null if that leaves an overlap.
 */
private fun tradePlaces(
    stationary: List<TilePlacement>,
    current: TilePlacement,
    moved: TilePlacement,
    lone: TilePlacement,
): List<TilePlacement>? {
    val dropped = moved.copy(column = lone.column, row = lone.row)
    val other = lone.copy(column = current.column, row = current.row)
    if (dropped.overlaps(other) || stationary.any { it.overlaps(dropped) || it.overlaps(other) }) return null
    return stationary + dropped + other
}

/**
 * Places [slot] in its column at [row] and pushes the tiles it lands on to just below it, the same
 * way. Everything moves down only, so this ends; tiles keep their column and their order within it.
 */
private fun MutableList<TilePlacement>.pushDown(slot: TilePlacement, row: Int) {
    val placed = slot.copy(row = row)
    val hit = filter { it.overlaps(placed) }
    removeAll(hit)
    add(placed)
    for (other in hit.sortedWith(START_READING_ORDER)) pushDown(other, placed.endRow)
}

/** Saves the drop at [target] and any displaced neighbors, leaving hidden tiles untouched. */
internal fun List<Tile>.withStartTileMoved(
    id: String,
    target: TileCell,
    visibleIds: Set<String>,
    columns: Int = START_GRID_COLUMNS,
): List<Tile> {
    val placements = placeStartTiles(filter { it.id in visibleIds }, columns)
    val updated = moveStartTile(placements, id, target, columns)
    return if (updated === placements) this else withStartCells(updated)
}

/**
 * Moves [id] by [delta] in reading order (for screen readers). A geometric drop can push a wider
 * neighbor down, leaving the two tiles in the same order, so the reordered tiles are assigned to the
 * existing slots instead, scanning forward only where a footprint no longer fits.
 */
internal fun List<Tile>.withStartTileMovedBy(
    id: String,
    delta: Int,
    visibleIds: Set<String>,
    columns: Int = START_GRID_COLUMNS,
): List<Tile> {
    val slots = placeStartTiles(filter { it.id in visibleIds }, columns).sortedWith(START_READING_ORDER)
    val from = slots.indexOfFirst { it.tile.id == id }
    if (from < 0) return this
    val to = (from + delta).coerceIn(0, slots.lastIndex)
    if (from == to) return this
    val ordered = slots.map { it.tile }.withTileMoved(id, to)
    val placed = mutableListOf<TilePlacement>()
    var next = 0
    for ((index, tile) in ordered.withIndex()) {
        val slot = slots[index]
        next = maxOf(next, slot.row * columns + slot.column.coerceAtMost(lastColumn(tile, columns)))
        while (true) {
            val candidate = TilePlacement(tile, next % columns, next / columns, columns)
            next++
            val fits = candidate.endColumn <= columns && placed.none { it.overlaps(candidate) }
            if (!fits) continue
            placed += candidate
            break
        }
    }
    return withStartCells(placed.withoutEmptyRows())
}

/** Resizes at the saved position when possible and saves any cells displaced by the new footprint. */
internal fun List<Tile>.withStartTileResized(
    id: String,
    size: TileSize,
    visibleIds: Set<String>,
    columns: Int = START_GRID_COLUMNS,
    span: TileSpan? = null,
): List<Tile> {
    val resized = withTileUpdated(id) { it.copy(size = size, span = span) }
    val visible = filter { it.id in visibleIds }
    if (visible.none { it.startCell != null }) return resized
    val placements = placeStartTiles(visible, columns)
    val current = placements.firstOrNull { it.tile.id == id } ?: return resized
    val tile = current.tile.copy(size = size, span = span)
    val adjusted = current.copy(tile = tile, column = current.column.coerceAtMost(lastColumn(tile, columns)))
    return resized.withStartCells(placeStartTileAt(placements, current, adjusted, columns))
}

/**
 * Saves the visible grid's cells and puts the visible tiles into [START_READING_ORDER] within the
 * list positions they already take, so hidden tiles keep their place and the default packing of the
 * stored order stays close to the arrangement. Hidden tiles forget their cells: when they come back
 * (an app reinstalled, a work profile resumed), they go below the arrangement like newly pinned tiles
 * instead of pushing aside tiles placed since.
 */
private fun List<Tile>.withStartCells(placements: List<TilePlacement>): List<Tile> {
    val cells = placements.associate { it.tile.id to it.cell }
    val ordered = placements.sortedWith(START_READING_ORDER).map { it.tile.id }.iterator()
    val byId = associateBy { it.id }
    return map { tile ->
        if (tile.id !in cells) {
            if (tile.startCell == null) tile else tile.copy(startCell = null)
        } else {
            val id = ordered.next()
            byId.getValue(id).copy(startCell = cells.getValue(id))
        }
    }
}

/**
 * These tiles with [widget] in the slot tile [id] at [size]. With [visibleIds] (the grid with gaps) the
 * size changes like a resize ([withStartTileResized]); otherwise in place.
 */
internal fun List<Tile>.withWidgetFilled(
    id: String,
    widget: TileKind.Widget,
    size: TileSize,
    visibleIds: Set<String>?,
    columns: Int = START_GRID_COLUMNS,
    span: TileSpan? = null,
): List<Tile> {
    val filled = withTileUpdated(id) { it.copy(kind = widget) }
    return when (visibleIds) {
        null -> filled.withTileUpdated(id) { it.copy(size = size, span = span) }
        else -> filled.withStartTileResized(id, size, visibleIds, columns, span)
    }
}

/** These tiles without saved cells, so they follow the default packing again; the same list if none had one. */
internal fun List<Tile>.withoutStartCells(): List<Tile> =
    if (none { it.startCell != null }) this else map { if (it.startCell == null) it else it.copy(startCell = null) }

/** The furthest start column that still fits the tile's width. */
private fun lastColumn(tile: Tile, columns: Int): Int = (columns - tile.columnsFor(columns)).coerceAtLeast(0)

/** Whether this tile covers as many columns and rows as [other]; freely sized tiles can differ within one [TileSize]. */
private fun TilePlacement.hasFootprintOf(other: TilePlacement): Boolean = columnSpan == other.columnSpan && rowSpan == other.rowSpan

/** Whether two tiles share any cells. */
private fun TilePlacement.overlaps(other: TilePlacement): Boolean =
    column < other.endColumn && other.column < endColumn && row < other.endRow && other.row < endRow

/** Finds room for this footprint in its own column, at its current row or below. */
private fun TilePlacement.firstFreeBelow(placed: List<TilePlacement>): TilePlacement {
    var slot = this
    while (true) {
        val blockers = placed.filter { it.overlaps(slot) }
        if (blockers.isEmpty()) return slot
        slot = slot.copy(row = blockers.maxOf { it.endRow })
    }
}

/** Removes fully empty rows. */
private fun List<TilePlacement>.withoutEmptyRows(): List<TilePlacement> {
    var occupiedThrough = 0
    var removed = 0
    return sortedWith(START_READING_ORDER).map { slot ->
        if (slot.row > occupiedThrough) removed += slot.row - occupiedThrough
        occupiedThrough = maxOf(occupiedThrough, slot.endRow)
        if (removed == 0) slot else slot.copy(row = slot.row - removed)
    }
}
