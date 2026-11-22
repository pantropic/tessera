// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.ui.geometry.Offset
import me.ax4w.tessera.tiles.Tile
import me.ax4w.tessera.tiles.TileSize.Medium
import me.ax4w.tessera.tiles.TileSize.Small
import me.ax4w.tessera.tiles.TileSize.Wide
import me.ax4w.tessera.tiles.tile
import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests for [reorderTarget], [storedIndexFor] and [autoScrollSpeed]. */
class TileReorderTest {

    /** 100px cells without gaps, so slot centers are easy to read. */
    private val metrics = GridMetrics(cellSize = 100f, gap = 0f)

    /** Six medium tiles: a, b, c on rows 0-1 and d, e, f on rows 2-3. */
    private val mediums = listOf("a", "b", "c", "d", "e", "f").map { tile(it) }

    /** The ids of these tiles, concatenated. */
    private fun List<Tile>.ids() = joinToString("") { it.id }

    @Test
    fun staysPutWhenHeldOverItsOwnSlot() {
        assertEquals(0, reorderTarget(mediums, "a", Offset(100f, 100f), metrics))
        assertEquals(4, reorderTarget(mediums, "e", Offset(300f, 300f), metrics))
    }

    @Test
    fun movesToTheSlotUnderTheTile() {
        assertEquals(5, reorderTarget(mediums, "a", Offset(500f, 300f), metrics))
        assertEquals(1, reorderTarget(mediums, "a", Offset(300f, 100f), metrics))
        assertEquals(0, reorderTarget(mediums, "f", Offset(100f, 100f), metrics))
    }

    @Test
    fun picksTheNearestSlotWhenBetweenSlots() {
        // Slightly closer to the slot of "c" (500, 100) than to that of "b" (300, 100).
        assertEquals(2, reorderTarget(mediums, "a", Offset(410f, 120f), metrics))
    }

    @Test
    fun farBelowTheGridMeansTheEnd() {
        assertEquals(5, reorderTarget(mediums, "b", Offset(500f, 2_000f), metrics))
    }

    @Test
    fun keepsTheCurrentIndexWhenSeveralIndexesGiveTheSameSlot() {
        // Two stacked wide tiles leave room at the end of row 0; the medium tile lands there both
        // at index 1 and at index 2.
        val tiles = listOf(tile("w1", Wide), tile("w2", Wide), tile("m", Medium))
        assertEquals(2, reorderTarget(tiles, "m", Offset(500f, 100f), metrics))
    }

    @Test
    fun prefersTheLowestIndexOnTiesOtherwise() {
        val tiles = listOf(tile("m", Medium), tile("w1", Wide), tile("w2", Wide))
        assertEquals(1, reorderTarget(tiles, "m", Offset(500f, 100f), metrics))
    }

    @Test
    fun aSmallTileDraggedWithinItsBlockTakesTheQuadrantUnderIt() {
        // One block (columns 0-1, rows 0-1): a, b on top, c, d below; 100px cells, no gaps.
        val smalls = listOf("a", "b", "c", "d").map { tile(it, Small) }
        assertEquals(3, reorderTarget(smalls, "a", Offset(150f, 150f), metrics))
        assertEquals(1, reorderTarget(smalls, "d", Offset(150f, 50f), metrics))
        assertEquals(2, reorderTarget(smalls, "b", Offset(50f, 150f), metrics))
    }

    @Test
    fun aSmallTileDraggedToAnotherBlockLandsInIt() {
        // Block one holds a-d; block two (columns 2-3) holds e, f. Without "a", block one is
        // b, c, d and block two starts with e, so the slots of block two follow from the index.
        val smalls = listOf("a", "b", "c", "d", "e", "f").map { tile(it, Small) }
        assertEquals(4, reorderTarget(smalls, "a", Offset(250f, 50f), metrics))
        assertEquals(5, reorderTarget(smalls, "a", Offset(350f, 50f), metrics))
    }

    @Test
    fun unknownTileHasNoTarget() {
        assertEquals(-1, reorderTarget(mediums, "x", Offset.Zero, metrics))
    }

    @Test
    fun storedIndexKeepsHiddenTilesInPlace() {
        val stored = listOf(tile("a"), tile("h"), tile("b"), tile("c"))
        val visible = stored.filterNot { it.id == "h" }

        fun moved(id: String, visibleIndex: Int) =
            stored.toMutableList().apply {
                val target = storedIndexFor(stored, visible, id, visibleIndex)
                val tile = first { it.id == id }
                remove(tile)
                add(target, tile)
            }.ids()

        assertEquals("hbac", moved("a", 1))
        assertEquals("cahb", moved("c", 0))
        assertEquals("hbca", moved("a", 2))
    }

    @Test
    fun storedIndexWithOnlyTheMovedTileVisibleKeepsItsPosition() {
        val stored = listOf(tile("h1"), tile("a"), tile("h2"))
        assertEquals(1, storedIndexFor(stored, listOf(tile("a")), "a", 0))
    }

    @Test
    fun autoScrollIsIdleAwayFromTheEdges() {
        assertEquals(0f, autoScrollSpeed(pointerY = 500f, viewportHeight = 1000f, edgeZone = 100f, maxSpeed = 50f))
    }

    @Test
    fun autoScrollRampsUpTowardsTheEdges() {
        assertEquals(-25f, autoScrollSpeed(50f, 1000f, 100f, 50f), 0.001f)
        assertEquals(-50f, autoScrollSpeed(0f, 1000f, 100f, 50f), 0.001f)
        assertEquals(25f, autoScrollSpeed(950f, 1000f, 100f, 50f), 0.001f)
        assertEquals(50f, autoScrollSpeed(1000f, 1000f, 100f, 50f), 0.001f)
    }

    @Test
    fun autoScrollIsCappedBeyondTheViewport() {
        assertEquals(-50f, autoScrollSpeed(-300f, 1000f, 100f, 50f), 0.001f)
        assertEquals(50f, autoScrollSpeed(1300f, 1000f, 100f, 50f), 0.001f)
    }
}
