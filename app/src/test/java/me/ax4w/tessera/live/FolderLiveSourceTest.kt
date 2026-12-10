// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.live

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import me.ax4w.tessera.tiles.FolderApp
import me.ax4w.tessera.tiles.Tile
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.appKey
import me.ax4w.tessera.tiles.folderChildTiles
import me.ax4w.tessera.tiles.tile
import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests for the folder badge: [folderBadgeFaces] and [FolderLiveSource]. */
class FolderLiveSourceTest {

    private val folder =
        Tile("f", TileKind.Folder("f", "F", listOf(FolderApp(appKey("a")), FolderApp(appKey("b")), FolderApp(appKey("c")))))

    /** A source that gives each app tile a badge with the count named in [counts] (by package). */
    private fun source(counts: Map<String, Int>) = object : LiveSource {
        override fun faces(tile: Tile): Flow<List<TileFace>> {
            val count = counts[(tile.kind as? TileKind.App)?.app?.packageName] ?: 0
            return flowOf(if (count > 0) listOf(NotificationFace("t", "x"), NotificationBadge(count)) else emptyList())
        }
    }

    @Test
    fun badgeIsTheSumOfTheChildrenAndNothingElse() = runTest {
        val faces = FolderLiveSource(source(mapOf("com.example.a" to 2, "com.example.c" to 5))).faces(folder).first()
        assertEquals(listOf<TileFace>(NotificationBadge(7)), faces)
    }

    @Test
    fun noNotificationsMeansNoFaces() = runTest {
        assertEquals(emptyList<TileFace>(), FolderLiveSource(source(emptyMap())).faces(folder).first())
    }

    @Test
    fun childrenAreAskedAsTheAppTilesTheyAre() = runTest {
        val asked = mutableListOf<String>()
        val spy = object : LiveSource {
            override fun faces(tile: Tile): Flow<List<TileFace>> {
                asked += tile.id
                return flowOf(emptyList())
            }
        }
        FolderLiveSource(spy).faces(folder).first()
        assertEquals(folder.folderChildTiles().map { it.id }, asked)
    }

    @Test
    fun otherTilesAndEmptyFoldersGetNothing() = runTest {
        val folders = FolderLiveSource(source(mapOf("com.example.a" to 3)))
        assertEquals(emptyList<TileFace>(), folders.faces(tile("a")).first())
        assertEquals(emptyList<TileFace>(), folders.faces(Tile("e", TileKind.Folder("e", "E"))).first())
    }
}
