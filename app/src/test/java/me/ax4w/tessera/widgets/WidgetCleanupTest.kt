// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.widgets

import me.ax4w.tessera.tiles.Tile
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.TileSize
import me.ax4w.tessera.tiles.WidgetProvider
import me.ax4w.tessera.tiles.tile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/** Tests for [cleanUpWidgets], the decision about which widget ids and slots to repair. */
class WidgetCleanupTest {

    private val clock = WidgetProvider("com.example.clock", "com.example.clock.Widget", 0)
    private val notes = WidgetProvider("com.example.notes", "com.example.notes.Widget", 0)

    private fun filled(id: String, appWidgetId: Int, provider: WidgetProvider?, size: TileSize = TileSize.Wide) =
        Tile(id, TileKind.Widget(id, appWidgetId, provider), size)

    private fun empty(id: String) = Tile(id, TileKind.Widget(id))

    private val everythingInstalled: (WidgetProvider) -> Boolean = { true }

    @Test
    fun aConsistentLayoutChangesNothing() {
        val tiles = listOf(tile("app"), filled("a", 1, clock), empty("b"))
        val cleanup = cleanUpWidgets(tiles, hostIds = listOf(1), isProviderAvailable = everythingInstalled)
        assertEquals(tiles, cleanup.tiles)
        assertEquals(emptyList<Int>(), cleanup.idsToDelete)
    }

    @Test
    fun hostIdsNoSlotReferencesAreDeleted() {
        val tiles = listOf(filled("a", 1, clock))
        val cleanup = cleanUpWidgets(tiles, hostIds = listOf(1, 2, 3), isProviderAvailable = everythingInstalled)
        assertEquals(listOf(2, 3), cleanup.idsToDelete)
        assertEquals(tiles, cleanup.tiles)
    }

    @Test
    fun anEmptyLayoutDeletesEveryHostId() {
        assertEquals(listOf(4, 5), cleanUpWidgets(emptyList(), listOf(4, 5), isProviderAvailable = everythingInstalled).idsToDelete)
    }

    @Test
    fun aSlotWhoseAppWasUninstalledBecomesAnEmptySlotAndItsIdIsDeleted() {
        val tiles = listOf(filled("a", 1, clock, TileSize.FullWidth), filled("b", 2, notes))
        val cleanup = cleanUpWidgets(tiles, hostIds = listOf(1, 2)) { it != clock }
        assertEquals(listOf(1), cleanup.idsToDelete)
        // The slot stays where it was, with its size, but holds no widget.
        assertEquals(Tile("a", TileKind.Widget("a"), TileSize.FullWidth), cleanup.tiles[0])
        assertSame(tiles[1], cleanup.tiles[1])
    }

    @Test
    fun anUninstalledProvidersIdIsDeletedEvenIfTheHostForgotIt() {
        val cleanup = cleanUpWidgets(listOf(filled("a", 1, clock)), hostIds = emptyList()) { false }
        assertEquals(listOf(1), cleanup.idsToDelete)
    }

    @Test
    fun aSlotWithoutARecordedProviderIsLeftAlone() {
        val tiles = listOf(filled("a", 1, provider = null))
        val cleanup = cleanUpWidgets(tiles, hostIds = listOf(1)) { false }
        assertEquals(tiles, cleanup.tiles)
        assertEquals(emptyList<Int>(), cleanup.idsToDelete)
    }

    @Test
    fun idsBeingBoundAreKept() {
        val cleanup = cleanUpWidgets(
            listOf(filled("a", 1, clock)),
            hostIds = listOf(1, 7),
            keepIds = setOf(7),
            isProviderAvailable = everythingInstalled,
        )
        assertEquals(emptyList<Int>(), cleanup.idsToDelete)
    }

    @Test
    fun theSameIdIsNeverListedTwice() {
        val cleanup = cleanUpWidgets(listOf(filled("a", 1, clock)), hostIds = listOf(1, 1)) { false }
        assertEquals(listOf(1), cleanup.idsToDelete)
    }
}
