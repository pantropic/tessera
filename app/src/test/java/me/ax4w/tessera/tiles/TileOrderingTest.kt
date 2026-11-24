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
}
