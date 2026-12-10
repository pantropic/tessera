// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import android.graphics.Rect
import android.os.Bundle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.ax4w.tessera.apps.AppEntry
import me.ax4w.tessera.apps.AppKey
import me.ax4w.tessera.apps.AppRepository
import me.ax4w.tessera.apps.AppShortcut
import me.ax4w.tessera.apps.HandlerApps
import me.ax4w.tessera.apps.HandlerInfo
import me.ax4w.tessera.apps.ShortcutKey
import me.ax4w.tessera.live.LiveSource
import me.ax4w.tessera.live.TileFace
import me.ax4w.tessera.photos.PhotoRepository
import me.ax4w.tessera.photos.PhotoTileState
import me.ax4w.tessera.settings.SettingsRepository
import me.ax4w.tessera.tiles.FolderApp
import me.ax4w.tessera.tiles.Tile
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.TilePane
import me.ax4w.tessera.tiles.TileRepository
import me.ax4w.tessera.tiles.TileShape
import me.ax4w.tessera.tiles.findFolderChild
import me.ax4w.tessera.tiles.folderChildTiles
import me.ax4w.tessera.tiles.nextSize
import me.ax4w.tessera.tiles.withAppTakenOutOfFolders
import me.ax4w.tessera.tiles.withFolderChildMoved
import me.ax4w.tessera.tiles.withFolderChildRemoved
import me.ax4w.tessera.tiles.withFolderChildUpdated
import me.ax4w.tessera.tiles.withFolderRenamed
import me.ax4w.tessera.tiles.withFolderUngrouped
import me.ax4w.tessera.tiles.withTileAdded
import me.ax4w.tessera.tiles.withTileMoved
import me.ax4w.tessera.tiles.withTileUpdated
import me.ax4w.tessera.weather.WeatherRepository
import me.ax4w.tessera.weather.WeatherState
import me.ax4w.tessera.widgets.BindStep
import me.ax4w.tessera.widgets.GridDp
import me.ax4w.tessera.widgets.WidgetAppGroup
import me.ax4w.tessera.widgets.WidgetBinder
import me.ax4w.tessera.widgets.WidgetHost
import me.ax4w.tessera.widgets.WidgetProviderEntry
import me.ax4w.tessera.widgets.WidgetRequest
import me.ax4w.tessera.widgets.allowedWidgetSizes
import me.ax4w.tessera.widgets.closestAllowedSize
import me.ax4w.tessera.widgets.nextWidgetSize

/**
 * State holder for the start screen.
 *
 * Combines the stored layout, the installed apps, the edit-mode state, the launcher settings and the
 * weather state into one [StartUiState]. Layout edits are applied to a local copy first and then persisted, so
 * the grid reacts in the same frame instead of waiting for the DataStore round trip (which would
 * make a dropped tile briefly jump back to its old slot).
 *
 * It also drives widget slots: the picker's providers, the binding flow ([WidgetBinder]) whose
 * activity-bound steps go out through [widgetRequests], and the cleanup of widget ids and of slots
 * whose app is gone.
 */
class StartViewModel(
    private val appRepository: AppRepository,
    private val tileRepository: TileRepository,
    private val settingsRepository: SettingsRepository,
    private val weatherRepository: WeatherRepository,
    private val liveSource: LiveSource,
    private val galleryApps: HandlerApps,
    private val clockApps: HandlerApps,
    private val photoRepository: PhotoRepository,
    private val starterLayout: StarterLayout,
    private val widgetHost: WidgetHost,
) : ViewModel() {

    /** Latest stored tiles, including optimistic local edits; null until first loaded. */
    private val storedTiles = MutableStateFlow<List<Tile>?>(null)

    /**
     * The launchable pinned shortcuts and their current labels; null until first looked up. It is
     * looked up again when the shortcut tiles or the installed packages and shortcuts change.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val launchableShortcuts: StateFlow<Map<ShortcutKey, String>?> = combine(
        storedTiles.filterNotNull().map { tiles -> tiles.mapNotNullTo(linkedSetOf()) { it.kind as? TileKind.Shortcut } },
        appRepository.shortcutRevision,
    ) { shortcutTiles, _ -> shortcutTiles }
        .distinctUntilChanged()
        .mapLatest { shortcutTiles -> appRepository.shortcuts.resolve(shortcutTiles) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Selection and drag state; see [EditState]. */
    private val edit = MutableStateFlow(EditState())

    /** The folder tile whose panel is open, or null; one at a time. */
    private val openFolderId = MutableStateFlow<String?>(null)

    /** The grid's cell metrics in dp, reported by the screen once it has measured itself. */
    private val grid = MutableStateFlow(GridDp.Typical)

    /** Walks a picked widget through binding and configuration. */
    private val binder = WidgetBinder(widgetHost)

    /** Ids of widgets that are bound but whose slot is not saved yet, which cleanup must not free. */
    private val unsavedWidgetIds = mutableSetOf<Int>()

    private val _widgetRequests = Channel<WidgetRequest>(Channel.BUFFERED)

    /** Steps of the widget binding flow that the screen must perform with an activity. */
    val widgetRequests: Flow<WidgetRequest> = _widgetRequests.receiveAsFlow()

    private val _widgetProviders = MutableStateFlow<List<WidgetAppGroup>?>(null)

    /** The widgets the picker lists, grouped by app; null until first loaded. */
    val widgetProviders: StateFlow<List<WidgetAppGroup>?> = _widgetProviders

    /** What the photo slideshow needs to present gallery tiles. */
    private val photoState: Flow<PhotoTileState> =
        combine(galleryApps.info, photoRepository.access, photoRepository.promptSuppressed, ::PhotoTileState)

    /** Everything else the screen's state is built from ([combine] takes at most five flows). */
    private val screenInputs: Flow<ScreenInputs> = combine(
        weatherRepository.state,
        photoState,
        grid,
        openFolderId,
        combine(launchableShortcuts, clockApps.info, ::Pair),
    ) { weather, photos, grid, openFolderId, (shortcuts, clock) ->
        ScreenInputs(weather, photos, grid, openFolderId, shortcuts, clock)
    }

    /** The screen's state. */
    val uiState: StateFlow<StartUiState> = combine(
        storedTiles.filterNotNull(),
        appRepository.apps.map { it.labels() },
        edit,
        settingsRepository.settings,
        screenInputs,
    ) { tiles, labels, edit, settings, inputs ->
        buildStartUiState(
            tiles, labels, edit, settings, inputs.weather, inputs.photos, inputs.grid,
            widgets = { widget -> widget.appWidgetId?.let(widgetHost::factsOf) },
            openFolderId = inputs.openFolderId,
            shortcuts = inputs.shortcuts,
            clockApps = inputs.clockApps,
        )
    }
        .stateIn(viewModelScope, SharingStarted.Eagerly, StartUiState())

    init {
        viewModelScope.launch { tileRepository.tiles.collect { storedTiles.value = it } }
        viewModelScope.launch { seedStarterLayout() }
        viewModelScope.launch { widgetHost.configureResults.collect { handle(binder.onConfigureResult(it)) } }
        // Whenever the app list changes (startup, installs, uninstalls) widgets may have lost their app.
        viewModelScope.launch {
            appRepository.apps.filter { it.isNotEmpty() }.collect { cleanUpWidgets() }
        }
    }

    override fun onCleared() {
        binder.cancel()
    }

    /**
     * The shortcuts of the app [tile] for its buttons, all of them (the tile shows as many as fit), in the
     * app's order; looked up again when the app's shortcuts change. Empty for any other kind of tile.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun shortcuts(tile: Tile): Flow<List<AppShortcut>> {
        val app = (tile.kind as? TileKind.App)?.app ?: return flowOf(emptyList())
        return appRepository.shortcutRevision
            .mapLatest { appRepository.shortcuts.load(app, limit = Int.MAX_VALUE, withIcons = false) }
            .distinctUntilChanged()
    }

    /** The live faces of [tile], in the order they follow its front face; see [LiveSource]. */
    fun faces(tile: Tile): Flow<List<TileFace>> = liveSource.faces(tile)

    /** Called whenever the launcher becomes visible: brings the weather up to date. */
    fun onForeground() {
        viewModelScope.launch { weatherRepository.onForeground() }
        viewModelScope.launch { galleryApps.refresh() }
        viewModelScope.launch { clockApps.refresh() }
        photoRepository.refreshAccess()
    }

    /** Launches [app], animating from [sourceBounds] with [options]; an open folder closes. */
    fun launch(app: AppKey, sourceBounds: Rect?, options: Bundle?) {
        closeFolder()
        appRepository.launch(app, sourceBounds, options)
    }

    /** Launches the pinned [shortcut], animating from [sourceBounds] with [options]; an open folder closes. */
    fun launchShortcut(shortcut: ShortcutKey, sourceBounds: Rect?, options: Bundle?) {
        closeFolder()
        appRepository.shortcuts.launch(shortcut, sourceBounds, options)
    }

    /** Opens the panel of the folder tile [id], or closes it if it is the open one. Only one folder is open at a time. */
    fun toggleFolder(id: String) {
        openFolderId.update { if (it == id) null else id }
    }

    /** Closes the open folder's panel, if any. */
    fun closeFolder() {
        openFolderId.value = null
    }

    /** The installed app [key] with its shown and own names, or null if it is not installed. */
    fun appEntry(key: AppKey): AppEntry? = appRepository.apps.value.firstOrNull { it.key == key }

    /**
     * Names the app [key] [name] everywhere (its tiles and the app list); a blank name gives it back its
     * own. Nothing happens if the app is not installed.
     */
    fun renameApp(key: AppKey, name: String) {
        val app = appEntry(key) ?: return
        viewModelScope.launch { settingsRepository.setAppName(key, name, app.originalLabel) }
    }

    /** Renames the folder tile [id]; a blank [name] keeps the current one. */
    fun renameFolder(id: String, name: String) {
        editTiles({ it.withFolderRenamed(id, name) }) { tileRepository.renameFolder(id, name) }
    }

    /** Dissolves the folder tile [id]: its apps return to the grid in its place. */
    fun ungroupFolder(id: String) {
        if (openFolderId.value == id) closeFolder()
        if (edit.value.selectedTileId == id) exitEditMode()
        editTiles({ it.withFolderUngrouped(id) }) { tileRepository.ungroupFolder(id) }
    }

    /** Takes the app [childId] out of its open folder; it returns to its old grid spot if it came from the grid. */
    fun removeFromFolder(childId: String) {
        if (edit.value.selectedTileId == childId) exitEditMode()
        editTiles({ it.withFolderChildRemoved(childId) }) { tileRepository.removeFromFolder(childId) }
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

    /**
     * Removes the tile [id] from the start screen; leaves edit mode if it was selected. A widget
     * in the slot is deleted from the widget host.
     */
    fun unpin(id: String) {
        if (edit.value.selectedTileId == id) exitEditMode()
        if (storedTiles.value?.findFolderChild(id) != null) {
            editTiles({ it.withFolderChildRemoved(id, backToGrid = false) }) { tileRepository.removeFromFolder(id, backToGrid = false) }
            return
        }
        val widgetId = (storedTiles.value?.firstOrNull { it.id == id }?.kind as? TileKind.Widget)?.appWidgetId
        editTiles({ tiles -> tiles.filterNot { it.id == id } }) {
            tileRepository.unpin(id)
            widgetId?.let(widgetHost::deleteId)
        }
    }

    /**
     * Switches the tile [id] to its next size: the next one its widget allows for a widget slot,
     * else the next in the [me.ax4w.tessera.tiles.TileSize.next] cycle.
     */
    fun cycleSize(id: String) {
        if (storedTiles.value?.findFolderChild(id) != null) {
            editTiles({ it.withFolderChildUpdated(id, FolderApp::nextSize) }) {
                tileRepository.updateFolderChild(id, FolderApp::nextSize)
            }
            return
        }
        val tile = uiState.value.tiles.firstOrNull { it.tile.id == id } ?: return
        val size = tile.allowedSizes?.let { nextWidgetSize(tile.tile.size, it) } ?: tile.tile.size.next()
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

    /** Records the grid's cell size in dp, which decides the sizes widgets may take. */
    fun onGridMeasured(gridDp: GridDp) {
        grid.value = gridDp
    }

    /**
     * Opens the widget picker for the slot [id], selecting it (and entering edit mode) if needed,
     * and (re)loads the providers in the background.
     */
    fun openWidgetPicker(id: String) {
        edit.value = EditState(selectedTileId = id, pickingWidget = true)
        viewModelScope.launch { _widgetProviders.value = widgetHost.providers() }
    }

    /** Closes the widget picker; the slot stays selected. */
    fun closeWidgetPicker() {
        edit.update { it.copy(pickingWidget = false) }
    }

    /** The user picked [entry] in the widget picker: binds it and puts it into the selected slot. */
    fun pickWidget(entry: WidgetProviderEntry) {
        val slot = edit.value.selectedTileId ?: return
        closeWidgetPicker()
        handle(binder.begin(slot, entry))
    }

    /** The bind permission dialog ended; [allowed] is whether the user agreed. */
    fun onWidgetBindResult(allowed: Boolean) = handle(binder.onBindResult(allowed))

    /** Carries out what the binding flow asked for next. */
    private fun handle(step: BindStep) {
        when (step) {
            is BindStep.Needs -> _widgetRequests.trySend(step.request)
            is BindStep.Done -> fillSlot(step)
            BindStep.Cancelled -> Unit
        }
    }

    /**
     * Puts the bound widget into its slot, resizing the slot to the nearest size the widget allows.
     * A widget that was in the slot before is deleted once the new one is saved.
     */
    private fun fillSlot(done: BindStep.Done) {
        val tile = storedTiles.value?.firstOrNull { it.id == done.tileId }
        val slot = tile?.kind as? TileKind.Widget
        val facts = widgetHost.factsOf(done.appWidgetId)
        if (tile == null || slot == null || facts == null) {
            widgetHost.deleteId(done.appWidgetId)
            return
        }
        val kind = TileKind.Widget(slot.slotId, done.appWidgetId, done.provider)
        val size = closestAllowedSize(tile.size, allowedWidgetSizes(facts.limits, grid.value))
        unsavedWidgetIds += done.appWidgetId
        editTile(tile.id, { it.copy(kind = kind, size = size) }) {
            tileRepository.fillWidgetSlot(tile.id, kind, size)
            unsavedWidgetIds -= done.appWidgetId
            slot.appWidgetId?.let(widgetHost::deleteId)
        }
    }

    /**
     * Frees widget ids that no slot uses and turns slots whose app was uninstalled back into empty
     * slots, so nothing leaks. An id that is being bound right now, or that a slot is about to
     * save, is left alone.
     */
    private suspend fun cleanUpWidgets() {
        val installed = widgetHost.installedProviders()
        val keep = unsavedWidgetIds + listOfNotNull(binder.pendingId)
        val ids = tileRepository.cleanUpWidgets(widgetHost.hostIds(), { it in installed }, keep)
        ids.forEach(widgetHost::deleteId)
    }

    /** Gives the tile [id] the [shape]; the tile morphs into it. */
    fun setShape(id: String, shape: TileShape) {
        editTile(id, { it.copy(shape = shape) }) { tileRepository.setShape(id, shape) }
    }

    /** Switches the photo slideshow of the tile [id] on or off. */
    fun setPhotoSlideshow(id: String, enabled: Boolean) {
        editAppTile(id, { it.copy(photoSlideshow = enabled) }) { it.copy(photoSlideshow = enabled) }
    }

    /** Switches the clock face (the time in place of the icon) of the tile [id] on or off. */
    fun setClockFace(id: String, enabled: Boolean) {
        editAppTile(id, { it.copy(clockFace = enabled) }) { it.copy(clockFace = enabled) }
    }

    /**
     * Changes the app tile [id] with [tile] or, for an app inside a folder, its entry in the folder with
     * [child]: the two places an app tile's own choices are kept.
     */
    private fun editAppTile(id: String, tile: (Tile) -> Tile, child: (FolderApp) -> FolderApp) {
        if (storedTiles.value?.findFolderChild(id) != null) {
            editTiles({ it.withFolderChildUpdated(id, child) }) { tileRepository.updateFolderChild(id, child) }
        } else {
            editTile(id, tile) { tileRepository.updateTile(id, tile) }
        }
    }

    /** Switches the app tile [id]'s shortcut buttons on or off ([show]) and keeps its shortcuts [hidden] off them. */
    fun setTileShortcuts(id: String, show: Boolean, hidden: Set<String>) {
        editTile(id, { it.copy(showShortcuts = show, hiddenShortcuts = hidden) }) { tileRepository.setTileShortcuts(id, show, hidden) }
    }

    /**
     * The visible tiles [id] is ordered among: the visible apps of its folder for a folder child,
     * else the visible tiles of [pane] (by default the grid the tile is on).
     */
    private fun visibleSiblings(stored: List<Tile>, id: String, pane: TilePane? = null): List<Tile> {
        val visible = visibleTiles(stored, currentLabels(), launchableShortcuts.value)
        val folderId = stored.findFolderChild(id)?.first?.id
            ?: return visible.filter { it.pane == (pane ?: stored.firstOrNull { tile -> tile.id == id }?.pane) }
        return visible.firstOrNull { it.id == folderId }?.folderChildTiles().orEmpty()
    }

    /** Moves the tile [id] by [delta] positions among its visible siblings (for accessibility). */
    fun moveBy(id: String, delta: Int) {
        val visible = visibleSiblings(storedTiles.value ?: return, id)
        val from = visible.indexOfFirst { it.id == id }
        if (from >= 0) moveVisible(id, (from + delta).coerceIn(0, visible.lastIndex))
    }

    /**
     * Moves the grid tile [id] to the end of the other grid of an unfolded screen (for
     * accessibility; dragging it across the crease does the same with a chosen position).
     */
    fun moveToOtherPane(id: String) {
        val tile = storedTiles.value?.firstOrNull { it.id == id } ?: return
        val other = if (tile.pane == TilePane.Main) TilePane.Extra else TilePane.Main
        moveVisible(id, Int.MAX_VALUE, other)
    }

    /** Starts dragging [id]; selects it and enters edit mode if needed. */
    fun startDrag(id: String) {
        val stored = storedTiles.value ?: return
        // The grid reflows without the panel while a grid tile is dragged; an app inside the panel
        // is reordered within it, so the panel stays.
        if (stored.findFolderChild(id) == null) closeFolder()
        val visible = visibleSiblings(stored, id)
        val index = visible.indexOfFirst { it.id == id }
        if (index >= 0) edit.value = EditState(selectedTileId = id, dragTargetIndex = index)
    }

    /**
     * Starts dragging a tile for [kind] in from the app list beside the grid (an unfolded screen; see
     * [EditState.incoming]): an app's or Weather's grid tile if it has one, else a new tile, which a
     * widget entry always gets. It is not over the grid yet, so it has no target until
     * [updateDragTarget].
     *
     * @return the dragged tile, or null while the layout is still loading.
     */
    fun startDragIn(kind: TileKind): Tile? {
        val stored = storedTiles.value ?: return null
        closeFolder()
        val tile = stored.firstOrNull { it.kind == kind && kind !is TileKind.Widget } ?: tileRepository.newTile(kind)
        edit.value = EditState(selectedTileId = tile.id, incoming = tile)
        return tile
    }

    /**
     * Updates where the dragged tile would land: an index among the visible tiles of [pane] (the
     * grid it is over), or of the grid it was last over if [pane] is null.
     */
    fun updateDragTarget(index: Int, pane: TilePane? = null) {
        edit.update {
            if (it.dragTargetIndex == null && it.incoming == null) {
                it
            } else {
                it.copy(dragTargetIndex = index, dragTargetPane = pane ?: it.dragTargetPane)
            }
        }
    }

    /** The tile dragged in from the app list left the grid again: it would land nowhere for now. */
    fun clearDragTarget() {
        edit.update { if (it.incoming == null) it else it.copy(dragTargetIndex = null, dragTargetPane = null) }
    }

    /**
     * Drops the dragged tile at its current target; the tile stays selected. A tile dragged in from
     * the app list lands there too and leaves edit mode, or changes nothing if it was not over a grid.
     */
    fun endDrag() {
        val state = edit.value
        state.incoming?.let { incoming ->
            state.dragTargetIndex?.let { index -> dropIn(incoming, index, state.dragTargetPane ?: incoming.pane) }
            edit.value = EditState()
            return
        }
        val id = state.selectedTileId ?: return
        val index = state.dragTargetIndex ?: return
        // Commit first: re-applying the preview move to the committed order is a no-op, so the
        // grid never shows the old order in between.
        moveVisible(id, index, state.dragTargetPane)
        edit.value = state.copy(dragTargetIndex = null, dragTargetPane = null)
    }

    /**
     * Moves [id] to [visibleIndex] among its visible siblings (the tiles of its grid, or the apps of
     * its folder), keeping hidden ones in place. A grid tile given another [pane] moves onto that
     * grid, [visibleIndex] then counting that grid's tiles. Does nothing (and writes nothing) if the
     * tile is already there.
     */
    private fun moveVisible(id: String, visibleIndex: Int, pane: TilePane? = null) {
        val stored = storedTiles.value ?: return
        val folder = stored.findFolderChild(id)?.first
        if (folder != null) {
            val children = folder.folderChildTiles()
            val target = storedIndexFor(children, visibleSiblings(stored, id), id, visibleIndex)
            if (children.indexOfFirst { it.id == id } == target) return
            editTiles({ it.withFolderChildMoved(id, target) }) { tileRepository.moveFolderChild(id, target) }
            return
        }
        val tile = stored.firstOrNull { it.id == id } ?: return
        val targetPane = pane ?: tile.pane
        val target = storedIndexFor(stored, visibleSiblings(stored, id, targetPane), id, visibleIndex)
        if (stored.indexOf(tile) == target && tile.pane == targetPane) return
        editTiles({ it.withTileMoved(id, target, targetPane) }) { tileRepository.move(id, target, targetPane) }
    }

    /**
     * Puts the tile dragged in from the app list at [visibleIndex] among the visible tiles of [pane]:
     * a tile that is already on a grid moves there, a new one is added (its app leaving any folder).
     */
    private fun dropIn(tile: Tile, visibleIndex: Int, pane: TilePane) {
        val stored = storedTiles.value ?: return
        if (stored.any { it.id == tile.id }) return moveVisible(tile.id, visibleIndex, pane)
        val placed = tile.copy(pane = pane)
        val base = stored.withAppTakenOutOfFolders(tile.kind)
        val siblings = visibleTiles(base, currentLabels(), launchableShortcuts.value).filter { it.pane == pane }
        val target = storedIndexFor(base, siblings, tile.id, visibleIndex)
        editTiles({ it.withTileAdded(placed, target) }) { tileRepository.add(placed, target) }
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

/** What the start screen state needs besides the tiles, apps, edit state and settings. */
private data class ScreenInputs(
    val weather: WeatherState,
    val photos: PhotoTileState,
    val grid: GridDp,
    val openFolderId: String?,
    val shortcuts: Map<ShortcutKey, String>?,
    val clockApps: HandlerInfo,
)
