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
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import me.ax4w.tessera.apps.AppEntry
import me.ax4w.tessera.apps.AppKey
import me.ax4w.tessera.apps.AppRepository
import me.ax4w.tessera.apps.AppShortcut
import me.ax4w.tessera.apps.HandlerApps
import me.ax4w.tessera.apps.HandlerInfo
import me.ax4w.tessera.apps.ShortcutKey
import me.ax4w.tessera.live.LiveSource
import me.ax4w.tessera.live.TileFace
import me.ax4w.tessera.media.MediaCommand
import me.ax4w.tessera.media.MediaSessionRepository
import me.ax4w.tessera.photos.PhotoRepository
import me.ax4w.tessera.photos.PhotoTileState
import me.ax4w.tessera.settings.SettingsRepository
import me.ax4w.tessera.tiles.FolderApp
import me.ax4w.tessera.tiles.ONE_BY_ONE_GRID_VERSION
import me.ax4w.tessera.tiles.Tile
import me.ax4w.tessera.tiles.TileCell
import me.ax4w.tessera.tiles.TileColorChoice
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.TileLayout
import me.ax4w.tessera.tiles.TileRepository
import me.ax4w.tessera.tiles.TileShape
import me.ax4w.tessera.tiles.TileSpan
import me.ax4w.tessera.tiles.cell
import me.ax4w.tessera.tiles.findFolderChild
import me.ax4w.tessera.tiles.folderChildTiles
import me.ax4w.tessera.tiles.lookUpShortcuts
import me.ax4w.tessera.tiles.nextSize
import me.ax4w.tessera.tiles.packTiles
import me.ax4w.tessera.tiles.packedOrderAfterDrop
import me.ax4w.tessera.tiles.pinnedShortcuts
import me.ax4w.tessera.tiles.sanitizeFolderName
import me.ax4w.tessera.tiles.withFolderChildMoved
import me.ax4w.tessera.tiles.withFolderChildRemoved
import me.ax4w.tessera.tiles.withFolderChildUpdated
import me.ax4w.tessera.tiles.withFolderRenamed
import me.ax4w.tessera.tiles.withFolderUngrouped
import me.ax4w.tessera.tiles.withStartTileMoved
import me.ax4w.tessera.tiles.withStartTileMovedBy
import me.ax4w.tessera.tiles.withStartTileResized
import me.ax4w.tessera.tiles.withTileMoved
import me.ax4w.tessera.tiles.withTileMovedToFolder
import me.ax4w.tessera.tiles.withTileTurnedIntoFolder
import me.ax4w.tessera.tiles.withTileUpdated
import me.ax4w.tessera.tiles.withVisibleOrder
import me.ax4w.tessera.tiles.withWidgetFilled
import me.ax4w.tessera.tiles.withoutStartCells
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
import me.ax4w.tessera.widgets.defaultWidgetSpan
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
    private val otherLiveApps: List<HandlerApps>,
    private val mediaSessions: MediaSessionRepository,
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
    private val launchableShortcuts: StateFlow<Map<ShortcutKey, String>?> = storedTiles.filterNotNull()
        .lookUpShortcuts(appRepository.shortcutRevision) { appRepository.shortcuts.resolve(it) }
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
        // A layout from before the 1×1 grid shows only once it is reordered, so it never flashes in a new arrangement.
        viewModelScope.launch {
            tileRepository.layout.collect { layout ->
                storedTiles.value = layout.tiles.takeIf { layout.gridVersion >= ONE_BY_ONE_GRID_VERSION }
            }
        }
        viewModelScope.launch {
            tileRepository.layout.filter { it.gridVersion < ONE_BY_ONE_GRID_VERSION }.collect { migrateGrid(it) }
        }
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

    /** The live faces of [tile], in the order they follow its front face; see [LiveSource]. Worked out off the main thread. */
    fun faces(tile: Tile): Flow<List<TileFace>> = liveSource.faces(tile).flowOn(Dispatchers.Default)

    /** Called whenever the launcher becomes visible: brings the weather up to date. */
    fun onForeground() {
        viewModelScope.launch { weatherRepository.onForeground() }
        viewModelScope.launch { galleryApps.refresh() }
        viewModelScope.launch { clockApps.refresh() }
        otherLiveApps.forEach { viewModelScope.launch { it.refresh() } }
        photoRepository.refreshAccess()
    }

    /** Passes [command] from a tile's media buttons to the player of [packageName]. */
    fun controlMedia(packageName: String, command: MediaCommand) = mediaSessions.control(packageName, command)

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

    /** Moves the grid tile [id] into the folder tile [folderId]. */
    fun moveToFolder(id: String, folderId: String) {
        if (edit.value.selectedTileId == id) exitEditMode()
        editTiles({ it.withTileMovedToFolder(id, folderId) }) { tileRepository.moveToFolder(id, folderId) }
    }

    /** Turns the grid tile [id] into a folder called [name] (cleaned up, or [fallbackName] if blank) that holds it; it stays selected. */
    fun turnIntoFolder(id: String, name: String, fallbackName: String) {
        val clean = sanitizeFolderName(name, fallbackName)
        editTiles({ it.withTileTurnedIntoFolder(id, clean) }) { tileRepository.turnIntoFolder(id, clean) }
    }

    /** Takes the app or shortcut [childId] out of its open folder; it returns to its old grid spot if it came from the grid. */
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

    /**
     * Leaves edit mode, dropping any drag in progress without moving the tile. Also removes a slot the home menu
     * added that is still waiting for a widget.
     */
    fun exitEditMode() {
        val unused = slotFromMenu
        slotFromMenu = null
        edit.value = EditState()
        unused?.let(::unpin)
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
        if (uiState.value.tileGaps) {
            val visibleIds = uiState.value.tiles.mapTo(HashSet()) { it.tile.id }
            val columns = uiState.value.grid.columns
            editTiles({ it.withStartTileResized(id, size, visibleIds, columns) }) {
                tileRepository.resizeOnStart(id, size, visibleIds, columns)
            }
        } else {
            editTile(id, { it.copy(size = size, span = null) }) { tileRepository.resize(id, size) }
        }
    }

    /** Gives the grid tile [id] the freely chosen footprint [span]. */
    fun setSpan(id: String, span: TileSpan) {
        val size = span.contentSize()
        if (uiState.value.tileGaps) {
            val visibleIds = uiState.value.tiles.mapTo(HashSet()) { it.tile.id }
            val columns = uiState.value.grid.columns
            editTiles({ it.withStartTileResized(id, size, visibleIds, columns, span) }) {
                tileRepository.resizeOnStart(id, size, visibleIds, columns, span)
            }
        } else {
            editTile(id, { it.copy(size = size, span = span) }) { tileRepository.resize(id, size, span) }
        }
    }

    /** The widget slot added from the home menu, removed again if its picker is dismissed. */
    private var slotFromMenu: String? = null

    /** The same slot while its picked widget is being allowed and set up. */
    private var pendingMenuSlot: String? = null

    /** Adds a widget slot and opens the widget picker on it. */
    fun addWidgetFromMenu() {
        viewModelScope.launch {
            val id = tileRepository.pinWidgetSlot()
            storedTiles.filterNotNull().first { tiles -> tiles.any { it.id == id } }
            openWidgetPicker(id)
            slotFromMenu = id
        }
    }

    /** The user closed the widget picker without choosing. */
    fun dismissWidgetPicker() {
        val unused = slotFromMenu?.takeIf { it == edit.value.selectedTileId }
        slotFromMenu = null
        closeWidgetPicker()
        unused?.let(::unpin)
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
        pendingMenuSlot = slotFromMenu?.takeIf { it == slot }
        slotFromMenu = null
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
            // A slot the home menu added only for this widget goes away again.
            BindStep.Cancelled -> pendingMenuSlot?.let(::unpin)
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
        val measured = uiState.value.grid
        val span = defaultWidgetSpan(facts.limits, measured)
        val size = span.contentSize()
        unsavedWidgetIds += done.appWidgetId
        // With gaps, the new size moves the tiles in its way, as a resize does.
        val visibleIds = uiState.value.takeIf {
            it.tileGaps
        }?.let { visibleSiblings(storedTiles.value.orEmpty(), tile.id).mapTo(HashSet()) { it.id } }
        val columns = measured.columns
        editTiles({ it.withWidgetFilled(tile.id, kind, size, visibleIds, columns, span) }) {
            tileRepository.fillWidgetSlot(tile.id, kind, size, visibleIds, columns, span)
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

    /** Gives the tile [id] a [color] of its own, or lets it follow the settings again (null). */
    fun setTileColor(id: String, color: TileColorChoice?) {
        editAppTile(id, { it.copy(color = color) }) { it.copy(color = color) }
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
     * else the visible grid tiles.
     */
    private fun visibleSiblings(stored: List<Tile>, id: String): List<Tile> {
        val visible = visibleTiles(stored, currentLabels(), launchableShortcuts.value)
        val folderId = stored.findFolderChild(id)?.first?.id ?: return visible
        return visible.firstOrNull { it.id == folderId }?.folderChildTiles().orEmpty()
    }

    /**
     * Moves the tile [id] by [delta] positions among its visible siblings (for accessibility): in the
     * order of the packed grid or its folder, or in reading order on a grid with gaps.
     */
    fun moveBy(id: String, delta: Int) {
        val stored = storedTiles.value ?: return
        val visible = visibleSiblings(stored, id)
        if (stored.findFolderChild(id) == null && uiState.value.tileGaps) {
            val ids = visible.mapTo(HashSet()) { it.id }
            val columns = uiState.value.grid.columns
            saveGridMove(stored, stored.withStartTileMovedBy(id, delta, ids, columns)) {
                tileRepository.moveOnStartBy(id, delta, ids, columns)
            }
            return
        }
        val from = visible.indexOfFirst { it.id == id }
        if (from >= 0) moveVisible(id, (from + delta).coerceIn(0, visible.lastIndex))
    }

    /** Starts dragging [id]; selects it and enters edit mode if needed. */
    fun startDrag(id: String) {
        val stored = storedTiles.value ?: return
        val ui = uiState.value
        // The grid reflows without the panel while a grid tile is dragged; an app inside the panel
        // is reordered within it, so the panel stays.
        val inFolder = stored.findFolderChild(id) != null
        if (!inFolder) closeFolder()
        val target = if (!inFolder) {
            ui.tileOf(id)?.placement?.cell?.let(DragTarget::Cell)
        } else {
            visibleSiblings(stored, id).indexOfFirst { it.id == id }.takeIf { it >= 0 }?.let(DragTarget::Index)
        }
        if (target != null) edit.value = EditState(selectedTileId = id, dragTarget = target)
    }

    /** Updates where the dragged tile would land; ignored unless a drag of the same kind is running. */
    internal fun updateDragTarget(target: DragTarget) {
        edit.update { state ->
            val current = state.dragTarget
            if (current == null || current::class != target::class) state else state.copy(dragTarget = target)
        }
    }

    /** Drops the dragged tile at its current target; the tile stays selected. */
    fun endDrag() {
        val state = edit.value
        val id = state.selectedTileId ?: return
        // Commit first, then clear the target in the same frame, so the grid never shows the old layout
        // in between.
        when (val target = state.dragTarget ?: return) {
            is DragTarget.Index -> moveVisible(id, target.index)
            is DragTarget.Cell -> if (uiState.value.tileGaps) moveVisibleGridTile(id, target.cell) else movePackedGridTile(id, target.cell)
        }
        edit.value = state.copy(dragTarget = null)
    }

    /**
     * Moves [id] to [visibleIndex] among its visible siblings (grid tiles, or the apps of its
     * folder), keeping hidden ones in place. Does nothing (and writes nothing) if the tile is
     * already there.
     */
    private fun moveVisible(id: String, visibleIndex: Int) {
        val stored = storedTiles.value ?: return
        val folder = stored.findFolderChild(id)?.first
        if (folder != null) {
            val children = folder.folderChildTiles()
            val target = storedIndexFor(children, visibleSiblings(stored, id), id, visibleIndex)
            if (children.indexOfFirst { it.id == id } == target) return
            editTiles({ it.withFolderChildMoved(id, target) }) { tileRepository.moveFolderChild(id, target) }
            return
        }
        val target = storedIndexFor(stored, visibleSiblings(stored, id), id, visibleIndex)
        if (stored.indexOfFirst { it.id == id } == target) return
        // The packed grid ignores saved cells; dropping them lets a later switch to gaps start from this order.
        editTiles({ it.withTileMoved(id, target).withoutStartCells() }) { tileRepository.move(id, target) }
    }

    /** Saves a drop on the grid with gaps, keeping the cells of tiles that are currently hidden. */
    private fun moveVisibleGridTile(id: String, cell: TileCell) {
        val stored = storedTiles.value ?: return
        val ids = visibleSiblings(stored, id).mapTo(HashSet()) { it.id }
        val columns = uiState.value.grid.columns
        saveGridMove(stored, stored.withStartTileMoved(id, cell, ids, columns)) {
            tileRepository.moveOnStart(id, cell, ids, columns)
        }
    }

    /** Saves a drop on the packed grid as the new order of the visible tiles (see [packedOrderAfterDrop]). */
    private fun movePackedGridTile(id: String, cell: TileCell) {
        val stored = storedTiles.value ?: return
        val columns = uiState.value.grid.columns
        val order = packedOrderAfterDrop(packTiles(visibleSiblings(stored, id), columns), id, cell, columns)
        saveGridMove(stored, stored.withVisibleOrder(order)) { tileRepository.reorderVisible(order) }
    }

    /** Grid moves return the original list when nothing moved; skips the write then. */
    private fun saveGridMove(stored: List<Tile>, updated: List<Tile>, persist: suspend () -> Unit) {
        if (updated === stored) return
        storedTiles.value = updated
        viewModelScope.launch { persist() }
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

    /**
     * Reorders [layout] (from before the 1×1 grid, also a restored old backup) so it looks as it did. The
     * old grid packed only the tiles it showed, so this waits for the app list (briefly: without it every
     * app tile counts) and looks up the pinned shortcuts itself, since [launchableShortcuts] needs tiles.
     */
    private suspend fun migrateGrid(layout: TileLayout) {
        val apps = withTimeoutOrNull(MIGRATION_APP_WAIT_MS) { appRepository.apps.first { it.isNotEmpty() } }.orEmpty()
        val shortcuts = appRepository.shortcuts.resolve(layout.tiles.pinnedShortcuts())
        tileRepository.migrateToOneByOneGrid { tiles -> visibleTiles(tiles, apps.labels(), shortcuts) }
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

/** How long a layout from before the 1×1 grid waits for the app list before it is reordered anyway. */
private const val MIGRATION_APP_WAIT_MS = 5_000L
