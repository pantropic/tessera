// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.live

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import me.ax4w.tessera.tiles.Tile

/**
 * Something that can give tiles live content. Each source decides which tiles it serves (the
 * weather source serves the weather tile; later sources serve app tiles) and returns an empty list
 * for the rest, so sources can be combined without knowing each other.
 */
interface LiveSource {

    /**
     * The live faces of [tile], in the order they are shown after its front face; emits again
     * whenever they change. Empty if this source has nothing for the tile.
     */
    fun faces(tile: Tile): Flow<List<TileFace>>
}

/**
 * A [LiveSource] that joins the faces of several sources, in the order of [sources].
 *
 * @param sources the sources to ask.
 */
class CompositeLiveSource(private val sources: List<LiveSource>) : LiveSource {

    override fun faces(tile: Tile): Flow<List<TileFace>> =
        if (sources.isEmpty()) {
            flowOf(emptyList())
        } else {
            combine(sources.map { it.faces(tile) }) { lists -> lists.toList().flatten() }
        }
}
