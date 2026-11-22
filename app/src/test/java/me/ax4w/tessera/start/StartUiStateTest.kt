// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import me.ax4w.tessera.photos.GalleryInfo
import me.ax4w.tessera.photos.PhotoAccess
import me.ax4w.tessera.photos.PhotoTileState
import me.ax4w.tessera.settings.LauncherSettings
import me.ax4w.tessera.tiles.Tile
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.TileShape
import me.ax4w.tessera.tiles.TileSize
import me.ax4w.tessera.tiles.appKey
import me.ax4w.tessera.tiles.tile
import me.ax4w.tessera.weather.WeatherState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for [visibleTiles] and [buildStartUiState]. */
class StartUiStateTest {

    private val weather = Tile("weather", TileKind.Weather)
    private val stored = listOf(weather, tile("a"), tile("gone"), tile("b"))
    private val labels = mapOf(appKey("a") to "App A", appKey("b") to "App B")

    /** The ids of the tiles in this state, in order. */
    private fun StartUiState.ids() = tiles.map { it.tile.id }

    @Test
    fun everythingIsVisibleWhileAppsAreLoading() {
        assertEquals(stored, visibleTiles(stored, emptyMap()))
    }

    @Test
    fun uninstalledAppTilesAreHiddenOnceAppsLoaded() {
        assertEquals(listOf("weather", "a", "b"), visibleTiles(stored, labels).map { it.id })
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

        assertEquals(listOf("b", "weather", "a"), dragging.ids())
        assertTrue(dragging.isDragging)
        assertFalse(resting.isDragging)
        assertEquals(
            resting.tiles.associate { it.tile.id to it.colorRole },
            dragging.tiles.associate { it.tile.id to it.colorRole },
        )
    }

    @Test
    fun shapePickerIsOpenOnlyForAVisibleSelectedTile() {
        val picking = buildStartUiState(stored, labels, EditState(selectedTileId = "a", pickingShape = true))
        assertTrue(picking.isPickingShape)
        assertEquals("a", picking.selectedTile?.tile?.id)

        val gone = buildStartUiState(stored, labels, EditState(selectedTileId = "gone", pickingShape = true))
        assertFalse(gone.isPickingShape)
        assertNull(gone.selectedTile)
    }

    @Test
    fun labelSettingIsPassedThrough() {
        assertTrue(buildStartUiState(stored, labels, EditState()).showTileLabels)
        assertFalse(buildStartUiState(stored, labels, EditState(), LauncherSettings(showTileLabels = false)).showTileLabels)
    }

    @Test
    fun tilesCarryTheirEffectiveShape() {
        val gem = TileShape.Gem
        val shaped = listOf(weather, tile("a").copy(shape = gem), tile("b", TileSize.Wide).copy(shape = gem))
        val state = buildStartUiState(shaped, labels, EditState())
        assertEquals(listOf(TileShape.Sunny, TileShape.Gem, TileShape.Squircle), state.tiles.map { it.shape })
    }

    @Test
    fun committedMoveMatchesThePreview() {
        val preview = buildStartUiState(stored, labels, EditState(selectedTileId = "b", dragTargetIndex = 0))
        val committedStored = listOf(tile("b"), weather, tile("a"), tile("gone"))
        val committed = buildStartUiState(committedStored, labels, EditState(selectedTileId = "b", dragTargetIndex = 0))
        assertEquals(preview.ids(), committed.ids())
    }

    @Test
    fun weatherTileAsksForALocationOrPermissionOnly() {
        fun promptOf(state: WeatherState) =
            buildStartUiState(stored, labels, EditState(), weather = state).tiles.map { it.prompt }

        assertEquals(listOf(TilePrompt.SetLocation, null, null), promptOf(WeatherState.NoLocation))
        assertEquals(listOf(TilePrompt.AllowLocation, null, null), promptOf(WeatherState.NeedsPermission))
        assertEquals(listOf(null, null, null), promptOf(WeatherState.Loading))
        assertEquals(listOf(null, null, null), promptOf(WeatherState.Error))
    }

    private val photoState = PhotoTileState(
        gallery = GalleryInfo(defaultPackage = appKey("a").packageName, viewerPackages = setOf(appKey("a").packageName, appKey("b").packageName)),
        access = PhotoAccess.None,
    )

    @Test
    fun galleryTilesPromptForPhotoAccessAndImageViewersGetTheSwitch() {
        val state = buildStartUiState(stored, labels, EditState(), photos = photoState)
        val byId = state.tiles.associateBy { it.tile.id }
        assertEquals(TilePrompt.ShowPhotos, byId.getValue("a").prompt)
        assertNull(byId.getValue("b").prompt)
        assertEquals(true, byId.getValue("a").slideshowChoice)
        assertEquals(false, byId.getValue("b").slideshowChoice)
        assertNull(byId.getValue("weather").slideshowChoice)
    }

    @Test
    fun withAccessOrTheGlobalSettingOffThereIsNoPhotoPrompt() {
        val granted = buildStartUiState(stored, labels, EditState(), photos = photoState.copy(access = PhotoAccess.Full))
        assertNull(granted.tiles.single { it.tile.id == "a" }.prompt)
        val off = buildStartUiState(stored, labels, EditState(), LauncherSettings(livePhotos = false), photos = photoState)
        assertNull(off.tiles.single { it.tile.id == "a" }.prompt)
        assertNull(off.tiles.single { it.tile.id == "a" }.slideshowChoice)
    }
}
