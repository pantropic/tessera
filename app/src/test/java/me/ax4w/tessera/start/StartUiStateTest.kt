// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import me.ax4w.tessera.tiles.Tile
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.appKey
import me.ax4w.tessera.tiles.tile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for [visibleTiles] and [buildStartUiState]. */
class StartUiStateTest {

    private val clock = Tile("clock", TileKind.Clock)
    private val stored = listOf(clock, tile("a"), tile("gone"), tile("b"))
    private val labels = mapOf(appKey("a") to "App A", appKey("b") to "App B")

    /** The ids of the tiles in this state, in order. */
    private fun StartUiState.ids() = tiles.map { it.tile.id }

    @Test
    fun everythingIsVisibleWhileAppsAreLoading() {
        assertEquals(stored, visibleTiles(stored, emptyMap()))
    }

    @Test
    fun uninstalledAppTilesAreHiddenOnceAppsLoaded() {
        assertEquals(listOf("clock", "a", "b"), visibleTiles(stored, labels).map { it.id })
    }

    @Test
    fun appTilesCarryTheirLabels() {
        val state = buildStartUiState(stored, labels, EditState())
        assertEquals(listOf(null, "App A", "App B"), state.tiles.map { it.appLabel })
        assertEquals(2, state.rowCount)
    }

    @Test
    fun selectionOfAMissingTileMeansNoEditMode() {
        val state = buildStartUiState(stored, labels, EditState(selectedTileId = "gone"))
        assertNull(state.selectedTileId)
        assertFalse(state.inEditMode)
    }

    @Test
    fun dragPreviewReordersButKeepsColors() {
        val resting = buildStartUiState(stored, labels, EditState(selectedTileId = "b"))
        val dragging = buildStartUiState(stored, labels, EditState(selectedTileId = "b", dragTargetIndex = 0))

        assertEquals(listOf("b", "clock", "a"), dragging.ids())
        assertTrue(dragging.isDragging)
        assertFalse(resting.isDragging)
        assertEquals(
            resting.tiles.associate { it.tile.id to it.colorRole },
            dragging.tiles.associate { it.tile.id to it.colorRole },
        )
    }

    @Test
    fun committedMoveMatchesThePreview() {
        val preview = buildStartUiState(stored, labels, EditState(selectedTileId = "b", dragTargetIndex = 0))
        val committedStored = listOf(tile("b"), clock, tile("a"), tile("gone"))
        val committed = buildStartUiState(committedStored, labels, EditState(selectedTileId = "b", dragTargetIndex = 0))
        assertEquals(preview.ids(), committed.ids())
    }
}
