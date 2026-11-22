// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.live

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import me.ax4w.tessera.tiles.Tile
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.folderChildTiles

/** The folder's badge: the children's notification counts added up, or no face at all while there are none. */
fun folderBadgeFaces(childFaces: List<List<TileFace>>): List<TileFace> {
    val total = childFaces.sumOf { faces -> faces.filterIsInstance<NotificationBadge>().sumOf { it.count } }
    return if (total > 0) listOf(NotificationBadge(total)) else emptyList()
}

/**
 * Gives a folder tile the notification badge of its apps: the sum of their counts. It asks [children]
 * for each app's faces as if the app were a tile of its own, so it follows the same rules (the
 * notification display setting, access) without knowing them. A folder does not cycle its apps'
 * message previews or show a cover: its face is the grid of icons, and only the count surfaces.
 *
 * @param children the source that serves app tiles; must not be (or contain) this source.
 */
class FolderLiveSource(private val children: LiveSource) : LiveSource {

    override fun faces(tile: Tile): Flow<List<TileFace>> {
        if (tile.kind !is TileKind.Folder) return flowOf(emptyList())
        val childTiles = tile.folderChildTiles()
        if (childTiles.isEmpty()) return flowOf(emptyList())
        return combine(childTiles.map { children.faces(it) }) { lists -> folderBadgeFaces(lists.toList()) }
            .distinctUntilChanged()
    }
}
