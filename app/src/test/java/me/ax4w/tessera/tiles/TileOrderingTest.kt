// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.tiles

import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests for [withTileMoved]. */
class TileOrderingTest {

    private val abcd = listOf(tile("a"), tile("b"), tile("c"), tile("d"))

    /** The ids of these tiles, concatenated. */
    private fun List<Tile>.ids() = joinToString("") { it.id }

    @Test
    fun movesForwardAndBackward() {
        assertEquals("bcad", abcd.withTileMoved("a", 2).ids())
        assertEquals("dabc", abcd.withTileMoved("d", 0).ids())
    }

    @Test
    fun indexCountsPositionsWithoutTheMovedTile() {
        assertEquals("bcda", abcd.withTileMoved("a", 3).ids())
    }

    @Test
    fun clampsOutOfRangeIndexes() {
        assertEquals("bcda", abcd.withTileMoved("a", 99).ids())
        assertEquals("cabd", abcd.withTileMoved("c", -5).ids())
    }

    @Test
    fun unknownIdLeavesListUnchanged() {
        assertEquals(abcd, abcd.withTileMoved("x", 1))
    }

    @Test
    fun aMoveCanChangeTheGrid() {
        val moved = listOf(tile("a"), tile("b"), tile("c")).withTileMoved("a", 1, TilePane.Extra)
        assertEquals(listOf("b", "a", "c"), moved.map { it.id })
        assertEquals(TilePane.Extra, moved[1].pane)
        assertEquals(TilePane.Main, listOf(tile("a")).withTileMoved("a", 0).single().pane)
    }

    @Test
    fun anAddedTileIsInsertedAtItsIndexOnItsGrid() {
        val added = listOf(tile("a"), tile("b")).withTileAdded(tile("n").copy(pane = TilePane.Extra), 1)
        assertEquals(listOf("a", "n", "b"), added.map { it.id })
        assertEquals(TilePane.Extra, added[1].pane)
        assertEquals(listOf("a", "n"), listOf(tile("a")).withTileAdded(tile("n"), 9).map { it.id })
    }

    @Test
    fun addingAnAppThatIsInAFolderTakesItOutOfTheFolder() {
        val tiles = listOf(tile("a"), tile("b"), tile("c")).withFolderCreated("f", "Work", listOf(appKey("b"), appKey("c")))
        val added = tiles.withTileAdded(tile("b"), 0)
        assertEquals(listOf("b", "a", "f"), added.map { it.id })
        assertEquals(listOf(appKey("c")), (added.last().kind as TileKind.Folder).apps.map { it.app })
    }
}
