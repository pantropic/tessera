// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.ui.geometry.Offset
import kotlin.math.abs
import me.ax4w.tessera.tiles.START_GRID_COLUMNS
import me.ax4w.tessera.tiles.Tile
import me.ax4w.tessera.tiles.packTiles
import me.ax4w.tessera.tiles.withTileMoved

/** Squared-distance tolerance under which two candidate slots count as equally close. */
private const val TIE_EPSILON = 0.5f

/**
 * Picks the list index for a tile being dragged.
 *
 * Every index is tried: the dragged tile is moved there, the grid re-packed, and the index whose
 * resulting slot center lies closest to [draggedCenter] wins. Candidates are computed from the
 * other tiles only, so the answer depends on the finger position alone and cannot oscillate as
 * the preview reflows. On ties the tile's current index is kept, otherwise the lowest one wins.
 *
 * @param tiles tiles in their current (possibly preview) order, including the dragged one.
 * @param draggedId id of the dragged tile.
 * @param draggedCenter center of the dragged tile in grid pixels (see [GridMetrics]).
 * @return the target index, or -1 if [draggedId] is not in [tiles].
 */
fun reorderTarget(
    tiles: List<Tile>,
    draggedId: String,
    draggedCenter: Offset,
    metrics: GridMetrics,
    columns: Int = START_GRID_COLUMNS,
): Int {
    val current = tiles.indexOfFirst { it.id == draggedId }
    if (current < 0) return -1
    var best = current
    var bestDistance = Float.POSITIVE_INFINITY
    for (index in tiles.indices) {
        // Packing is first-fit in order, so tiles after the candidate cannot affect its slot.
        val prefix = tiles.withTileMoved(draggedId, index).subList(0, index + 1)
        val slot = metrics.boundsOf(packTiles(prefix, columns).last())
        val distance = (slot.center - draggedCenter).getDistanceSquared()
        val tie = abs(distance - bestDistance) <= TIE_EPSILON
        if (distance < bestDistance - TIE_EPSILON || (tie && index == current)) {
            best = index
            bestDistance = distance
        }
    }
    return best
}

/**
 * Translates a move within the [visible] tiles into the index [TileRepository.move] expects for
 * the full [stored] list, which may contain hidden tiles (apps that are currently not installed).
 *
 * The moved tile lands right before the visible tile that will follow it, or right after the last
 * visible tile when moved to the end, so hidden tiles keep their position relative to the rest.
 *
 * @param visibleIndex target index among the visible tiles, counted without the moved tile.
 * @return target index among the stored tiles, counted without the moved tile.
 */
fun storedIndexFor(stored: List<Tile>, visible: List<Tile>, id: String, visibleIndex: Int): Int {
    val storedRest = stored.filterNot { it.id == id }
    val visibleRest = visible.filterNot { it.id == id }
    if (visibleRest.isEmpty()) return stored.indexOfFirst { it.id == id }.coerceAtLeast(0)
    val index = visibleIndex.coerceIn(0, visibleRest.size)
    return if (index < visibleRest.size) {
        storedRest.indexOfFirst { it.id == visibleRest[index].id }
    } else {
        storedRest.indexOfFirst { it.id == visibleRest.last().id } + 1
    }
}

/**
 * Speed for scrolling the grid while a tile is dragged near the viewport edges.
 *
 * Inside an [edgeZone] at the top or bottom the speed ramps linearly up to [maxSpeed] at the very
 * edge; elsewhere it is zero.
 *
 * @param pointerY finger position relative to the top of the viewport.
 * @return pixels per second; negative scrolls up, positive scrolls down.
 */
fun autoScrollSpeed(pointerY: Float, viewportHeight: Float, edgeZone: Float, maxSpeed: Float): Float {
    if (edgeZone <= 0f) return 0f
    return when {
        pointerY < edgeZone -> -maxSpeed * ((edgeZone - pointerY) / edgeZone).coerceAtMost(1f)
        pointerY > viewportHeight - edgeZone ->
            maxSpeed * ((pointerY - (viewportHeight - edgeZone)) / edgeZone).coerceAtMost(1f)
        else -> 0f
    }
}
