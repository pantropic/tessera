// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import android.graphics.Rect
import android.os.Bundle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.ax4w.tessera.apps.AppEntry
import me.ax4w.tessera.apps.AppKey
import me.ax4w.tessera.apps.AppRepository
import me.ax4w.tessera.live.LiveSource
import me.ax4w.tessera.live.TileFace
import me.ax4w.tessera.photos.GalleryApps
import me.ax4w.tessera.photos.PhotoRepository
import me.ax4w.tessera.photos.PhotoTileState
import me.ax4w.tessera.settings.SettingsRepository
import me.ax4w.tessera.tiles.Tile
import me.ax4w.tessera.tiles.TileRepository
import me.ax4w.tessera.tiles.TileShape
import me.ax4w.tessera.tiles.withTileMoved
import me.ax4w.tessera.tiles.withTileUpdated
import me.ax4w.tessera.weather.WeatherRepository

/**
 * State holder for the start screen.
 *
 * Combines the stored layout, the installed apps, the edit-mode state, the launcher settings and the
 * weather state into one [StartUiState]. Layout edits are applied to a local copy first and then persisted, so
 * the grid reacts in the same frame instead of waiting for the DataStore round trip (which would
 * make a dropped tile briefly jump back to its old slot).
 */
class StartViewModel(
    private val appRepository: AppRepository,
    private val tileRepository: TileRepository,
    settingsRepository: SettingsRepository,
    private val weatherRepository: WeatherRepository,
    private val liveSource: LiveSource,
    private val galleryApps: GalleryApps,
    private val photoRepository: PhotoRepository,
    private val starterLayout: StarterLayout,
) : ViewModel() {

    /** Latest stored tiles, including optimistic local edits; null until first loaded. */
    private val storedTiles = MutableStateFlow<List<Tile>?>(null)

    /** Selection and drag state; see [EditState]. */
    private val edit = MutableStateFlow(EditState())

    /** What the photo slideshow needs to present gallery tiles. */
    private val photoState: Flow<PhotoTileState> =
        combine(galleryApps.info, photoRepository.access, photoRepository.promptSuppressed, ::PhotoTileState)

    /** The screen's state. */
    val uiState: StateFlow<StartUiState> = combine(
        storedTiles.filterNotNull(),
        appRepository.apps.map { it.labels() },
        edit,
        settingsRepository.settings,
        combine(weatherRepository.state, photoState) { weather, photos -> weather to photos },
    ) { tiles, labels, edit, settings, (weather, photos) ->
        buildStartUiState(tiles, labels, edit, settings, weather, photos)
    }
        .stateIn(viewModelScope, SharingStarted.Eagerly, StartUiState())

    init {
        viewModelScope.launch { tileRepository.tiles.collect { storedTiles.value = it } }
        viewModelScope.launch { seedStarterLayout() }
    }

    /** The live faces of [tile], in the order they follow its front face; see [LiveSource]. */
    fun faces(tile: Tile): Flow<List<TileFace>> = liveSource.faces(tile)

    /** Called whenever the launcher becomes visible: brings the weather up to date. */
    fun onForeground() {
        viewModelScope.launch { weatherRepository.onForeground() }
        viewModelScope.launch { galleryApps.refresh() }
        photoRepository.refreshAccess()
    }

    /** Called with the outcome of the photo permission request: access may be granted, or refused. */
    fun onPhotoPermissionResult() = photoRepository.onPermissionResult()

    /** Launches [app], animating from [sourceBounds] with [options]. */
    fun launch(app: AppKey, sourceBounds: Rect?, options: Bundle?) {
        appRepository.launch(app, sourceBounds, options)
    }

    /** Enters edit mode with [id] selected, or moves the selection to [id]. */
    fun select(id: String) {
        edit.value = EditState(selectedTileId = id)
    }

    /** Handles a tap in edit mode: selects [id], or leaves edit mode if it is already selected. */
    fun toggleSelection(id: String) {
        if (edit.value.selectedTileId == id) exitEditMode() else select(id)
    }

    /** Leaves edit mode, dropping any drag in progress without moving the tile. */
    fun exitEditMode() {
        edit.value = EditState()
    }

    /** Removes the tile [id] from the start screen; leaves edit mode if it was selected. */
    fun unpin(id: String) {
        if (edit.value.selectedTileId == id) exitEditMode()
        editTiles({ tiles -> tiles.filterNot { it.id == id } }) { tileRepository.unpin(id) }
    }

    /** Switches the tile [id] to the next size in the [me.ax4w.tessera.tiles.TileSize.next] cycle. */
    fun cycleSize(id: String) {
        val size = storedTiles.value?.firstOrNull { it.id == id }?.size?.next() ?: return
        editTile(id, { it.copy(size = size) }) { tileRepository.resize(id, size) }
    }

    /** Opens the shape picker for the tile [id], selecting it (and entering edit mode) if needed. */
    fun openShapePicker(id: String) {
        edit.value = EditState(selectedTileId = id, pickingShape = true)
    }

    /** Closes the shape picker; the tile stays selected. */
    fun closeShapePicker() {
        edit.update { it.copy(pickingShape = false) }
    }

    /** Gives the tile [id] the [shape]; the tile morphs into it. */
    fun setShape(id: String, shape: TileShape) {
        editTile(id, { it.copy(shape = shape) }) { tileRepository.setShape(id, shape) }
    }

    /** Switches the photo slideshow of the tile [id] on or off. */
    fun setPhotoSlideshow(id: String, enabled: Boolean) {
        editTile(id, { it.copy(photoSlideshow = enabled) }) { tileRepository.setPhotoSlideshow(id, enabled) }
    }

    /** Moves the tile [id] by [delta] positions among the visible tiles (for accessibility). */
    fun moveBy(id: String, delta: Int) {
        val visible = visibleTiles(storedTiles.value ?: return, currentLabels())
        val from = visible.indexOfFirst { it.id == id }
        if (from >= 0) moveVisible(id, (from + delta).coerceIn(0, visible.lastIndex))
    }

    /** Starts dragging [id]; selects it and enters edit mode if needed. */
    fun startDrag(id: String) {
        val visible = visibleTiles(storedTiles.value ?: return, currentLabels())
        val index = visible.indexOfFirst { it.id == id }
        if (index >= 0) edit.value = EditState(selectedTileId = id, dragTargetIndex = index)
    }

    /** Updates where the dragged tile would land, as an index among the visible tiles. */
    fun updateDragTarget(index: Int) {
        edit.update { if (it.dragTargetIndex == null) it else it.copy(dragTargetIndex = index) }
    }

    /** Drops the dragged tile at its current target; the tile stays selected. */
    fun endDrag() {
        val state = edit.value
        val id = state.selectedTileId ?: return
        val index = state.dragTargetIndex ?: return
        // Commit first: re-applying the preview move to the committed order is a no-op, so the
        // grid never shows the old order in between.
        moveVisible(id, index)
        edit.value = state.copy(dragTargetIndex = null)
    }

    /**
     * Moves [id] to [visibleIndex] among the visible tiles, keeping hidden tiles in place.
     * Does nothing (and writes nothing) if the tile is already there.
     */
    private fun moveVisible(id: String, visibleIndex: Int) {
        val stored = storedTiles.value ?: return
        val target = storedIndexFor(stored, visibleTiles(stored, currentLabels()), id, visibleIndex)
        if (stored.indexOfFirst { it.id == id } == target) return
        editTiles({ it.withTileMoved(id, target) }) { tileRepository.move(id, target) }
    }

    /** Applies [local] to the in-memory tiles immediately and runs [persist] in the background. */
    private fun editTiles(local: (List<Tile>) -> List<Tile>, persist: suspend () -> Unit) {
        storedTiles.update { tiles -> tiles?.let(local) }
        viewModelScope.launch { persist() }
    }

    /** Like [editTiles], for a change to the single tile [id]. */
    private fun editTile(id: String, local: (Tile) -> Tile, persist: suspend () -> Unit) {
        editTiles({ tiles -> tiles.withTileUpdated(id, local) }, persist)
    }

    /** Creates the starter layout on first run, once the app list is available to resolve it. */
    private suspend fun seedStarterLayout() {
        if (tileRepository.layout.first().seeded) return
        val apps = appRepository.apps.first { it.isNotEmpty() }
        val starter = withContext(Dispatchers.IO) { starterLayout.build(apps) }
        tileRepository.seedIfNeeded { starter }
    }

    /** App labels for the currently installed apps. */
    private fun currentLabels(): Map<AppKey, String> = appRepository.apps.value.labels()

    /** App labels by key; empty while the app list is still loading. */
    private fun List<AppEntry>.labels(): Map<AppKey, String> = associate { it.key to it.label }
}
