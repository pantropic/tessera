// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.tiles

/**
 * Returns a copy of this list with the tile [id] moved to [toIndex], where [toIndex] counts
 * positions in the list *without* that tile (the same rule as [TileRepository.move]), and onto
 * [pane] if given. The index is clamped; an unknown [id] returns the list unchanged.
 */
fun List<Tile>.withTileMoved(id: String, toIndex: Int, pane: TilePane? = null): List<Tile> {
    val from = indexOfFirst { it.id == id }
    if (from < 0) return this
    val tile = this[from].let { if (pane == null) it else it.copy(pane = pane) }
    return toMutableList().apply {
        removeAt(from)
        add(toIndex.coerceIn(0, size), tile)
    }
}

/**
 * Returns a copy of this list with [tile], which is not in it yet, added at [toIndex] (clamped, and
 * counted like [withTileMoved]). An app has one place, so an app that sits in a folder is taken out
 * of it first ([withAppTakenOutOfFolders]); [toIndex] counts the list after that.
 */
fun List<Tile>.withTileAdded(tile: Tile, toIndex: Int): List<Tile> =
    withAppTakenOutOfFolders(tile.kind).toMutableList().apply { add(toIndex.coerceIn(0, size), tile) }

/**
 * Returns a copy of this list with the tile [id] replaced by [transform] applied to it.
 * An unknown [id] returns an equal list.
 */
fun List<Tile>.withTileUpdated(id: String, transform: (Tile) -> Tile): List<Tile> =
    map { if (it.id == id) transform(it) else it }
