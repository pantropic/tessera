// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import me.ax4w.tessera.apps.AppKey
import me.ax4w.tessera.tiles.FolderApp
import me.ax4w.tessera.tiles.OWN_TILES
import me.ax4w.tessera.tiles.Tile
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.appKey
import me.ax4w.tessera.tiles.tile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Tests for the pure folder selection logic in `FolderSelection.kt`. */
class FolderSelectionTest {

    private val a = appKey("a")
    private val b = appKey("b")
    private val c = appKey("c")

    private val games = Tile("g", TileKind.Folder("g", "Games", listOf(FolderApp(a), FolderApp(b))))
    private val work = Tile("w", TileKind.Folder("w", "Work", listOf(FolderApp(c))))

    @Test
    fun tappingTogglesAndKeepsTheOrderOfTaps() {
        val selection = emptyList<AppKey>().toggled(b).toggled(a).toggled(c)
        assertEquals(listOf(b, a, c), selection)
        assertEquals(listOf(b, c), selection.toggled(a))
        assertEquals(listOf(b, c, a), selection.toggled(a).toggled(a))
    }

    @Test
    fun tesseraTilesCannotBeSelected() {
        // Apps map to their key; building an app entry needs an Android UserHandle, which unit tests lack.
        OWN_TILES.forEach { assertNull(ListEntry.OwnTile(it, "Own").selectableApp()) }
    }

    @Test
    fun foldersAreListedInOrderWithTheirCounts() {
        val refs = listOf(tile("x"), games, work).folderRefs()
        assertEquals(listOf("g", "w"), refs.map { it.tileId })
        assertEquals(listOf(2, 1), refs.map { it.appCount })
        assertEquals(listOf(listOf(a, b), listOf(c)), refs.map { ref -> ref.preview.map { it.app } })
        assertEquals(emptyList<FolderRef>(), listOf(tile("x")).folderRefs())
    }

    @Test
    fun appsKnowTheirFolder() {
        val byApp = listOf(tile("x"), games, work).foldersByApp()
        assertEquals("Games", byApp[b]?.name)
        assertEquals("Work", byApp[c]?.name)
        assertNull(byApp[appKey("x")])
    }
}
