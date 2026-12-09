// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import android.content.Intent
import android.graphics.Rect
import android.os.Bundle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import me.ax4w.tessera.R
import me.ax4w.tessera.apps.AppEntry
import me.ax4w.tessera.apps.AppKey
import me.ax4w.tessera.apps.AppRepository
import me.ax4w.tessera.apps.HiddenApps
import me.ax4w.tessera.settings.SettingsRepository
import me.ax4w.tessera.tiles.FolderApp
import me.ax4w.tessera.tiles.OWN_TILES
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.TileRepository
import me.ax4w.tessera.tiles.sanitizeFolderName
import me.ax4w.tessera.tiles.tileId

/**
 * Holds the app list state and forwards user actions to the repositories.
 *
 * The state is a plain [MutableStateFlow] updated synchronously on query changes, so the text
 * field never sees a stale value (which would make the cursor jump).
 *
 * The list holds Tessera's own tiles ([OWN_TILES]) in their own section above the apps; search
 * matches both.
 *
 * It also owns which row is open as an options card ([AppListUiState.expanded]): searching and
 * every action (launching, pinning, opening app info) close it again.
 *
 * Choosing apps for a folder is a mode of this state ([AppListUiState.selection]): tapping toggles
 * apps, and "New folder" or "Add to folder" puts the chosen ones into a folder and ends the mode.
 *
 * Apps the user hid ([SettingsRepository] holds them) are left out of the sections and of search,
 * which also keeps them out of the jump grid and of folder selection. The start screen is untouched.
 *
 * @param getString resolves a string resource; used for the names of Tessera's own tiles and the
 *   default folder name.
 */
class AppListViewModel(
    private val appRepository: AppRepository,
    private val tileRepository: TileRepository,
    private val settingsRepository: SettingsRepository,
    private val getString: (Int) -> String,
) : ViewModel() {

    private val _state = MutableStateFlow(AppListUiState())

    /** The single immutable UI state. */
    val state: StateFlow<AppListUiState> = _state.asStateFlow()

    /** Tessera's own tiles, listed first; fixed for the lifetime of the list. */
    private val ownTiles: List<ListEntry> = OWN_TILES.map { ListEntry.OwnTile(it, getString(it.label)) }

    /** Own tiles followed by the installed apps, the order search ranks within equal matches. */
    private var entries: List<ListEntry> = ownTiles

    /** Loads the shortcuts of the open card; replaced when another card opens. */
    private var shortcutsJob: Job? = null

    /** Every installed app, hidden or not. */
    private var installedApps: List<AppEntry> = emptyList()

    /** The apps the user hid. */
    private var hidden: Set<AppKey> = emptySet()

    init {
        viewModelScope.launch {
            appRepository.apps.collect { list ->
                installedApps = list
                rebuild()
            }
        }
        viewModelScope.launch {
            settingsRepository.settings.map { HiddenApps.decodeAll(it.hiddenApps) }.distinctUntilChanged().collect {
                hidden = it
                rebuild()
            }
        }
        viewModelScope.launch {
            tileRepository.tiles.collect { tiles ->
                _state.update {
                    it.copy(
                        pinnedKinds = tiles.mapTo(mutableSetOf()) { tile -> tile.kind },
                        folders = tiles.folderRefs(),
                        appFolders = tiles.foldersByApp(),
                    )
                }
            }
        }
    }

    /** Recomputes the sections, jump targets and search results from the installed apps minus the hidden ones. */
    private fun rebuild() {
        val apps = HiddenApps.visible(installedApps, hidden) { it.key }.map(ListEntry::App)
        entries = ownTiles + apps
        val sections = sectionsWithTiles(ownTiles, apps) { it.label }
        _state.update {
            it.copy(
                sections = sections,
                availableSections = sections.mapTo(mutableSetOf()) { section -> section.id },
                results = search(it.query),
                // An uninstalled or hidden app's card has nothing left to show.
                expanded = it.expanded?.takeIf { open -> entries.any { entry -> entry.key == open.key } },
            )
        }
    }

    /** Updates the search text and recomputes the ranked results; closes an open card. */
    fun onQueryChange(query: String) {
        if (query != _state.value.query) collapse()
        _state.update { it.copy(query = query, results = search(query)) }
    }

    /** Clears the search text, returning to the sectioned list. */
    fun clearQuery() = onQueryChange("")

    /**
     * Opens [entry]'s row as an options card, closing any other. For an app it loads the shortcuts
     * in the background; the card shows right away and the shortcuts appear once loaded.
     */
    fun expand(entry: ListEntry) {
        if (_state.value.expanded?.key == entry.key) return
        shortcutsJob?.cancel()
        _state.update { it.copy(expanded = ExpandedEntry(entry.key)) }
        if (entry !is ListEntry.App) return
        shortcutsJob = viewModelScope.launch {
            val shortcuts = appRepository.shortcuts.load(entry.app.key)
            _state.update { state ->
                val open = state.expanded?.takeIf { it.key == entry.key } ?: return@update state
                state.copy(expanded = open.copy(shortcuts = shortcuts))
            }
        }
    }

    /** Starts choosing apps for a folder; closes an open card. */
    fun startSelection() {
        collapse()
        _state.update { it.copy(selection = emptyList()) }
    }

    /** Stops choosing apps and forgets the choice. */
    fun stopSelection() {
        _state.update { it.copy(selection = null) }
    }

    /** Toggles [entry] in the choice; entries that cannot go into a folder (Tessera's tiles) are ignored. */
    fun toggleSelected(entry: ListEntry) {
        val app = entry.selectableApp() ?: return
        _state.update { state -> state.selection?.let { state.copy(selection = it.toggled(app)) } ?: state }
    }

    /**
     * Creates a folder called [name] (the default name if it is blank) from the chosen apps and
     * stops choosing. Chosen apps that are pinned move into the folder.
     */
    fun createFolder(name: String) {
        val apps = _state.value.selection?.takeIf { it.isNotEmpty() } ?: return
        val clean = sanitizeFolderName(name, getString(R.string.folder_default_name))
        viewModelScope.launch { tileRepository.createFolder(clean, apps) }
        _state.update { it.copy(selection = null, message = FolderMessage.Created(clean)) }
    }

    /** Adds the chosen apps to [folder] and stops choosing. */
    fun addToFolder(folder: FolderRef) {
        val apps = _state.value.selection?.takeIf { it.isNotEmpty() } ?: return
        viewModelScope.launch { tileRepository.addToFolder(folder.tileId, apps) }
        _state.update { it.copy(selection = null, message = FolderMessage.Added(folder.name, apps.size)) }
    }

    /** Takes [entry]'s app out of its folder; it returns to the grid only if it came from there. Closes the card. */
    fun removeFromFolder(entry: ListEntry) {
        collapse()
        val app = entry.selectableApp() ?: return
        val folder = _state.value.appFolders[app] ?: return
        viewModelScope.launch { tileRepository.removeFromFolder(FolderApp(app).tileId(folder.tileId)) }
    }

    /** Hides [entry]'s app from the list and tells the user, with Undo; the start screen keeps its tile. Closes the card. */
    fun hide(entry: AppEntry) {
        collapse()
        viewModelScope.launch { settingsRepository.setAppHidden(entry.key, hidden = true) }
        _state.update { it.copy(hideMessage = HiddenMessage(entry.key, entry.label)) }
    }

    /** Shows [key] in the list again, for Undo. */
    fun unhide(key: AppKey) {
        viewModelScope.launch { settingsRepository.setAppHidden(key, hidden = false) }
    }

    /** Asks for a new name for [entry]'s app; closes the card. */
    fun startRename(entry: AppEntry) {
        collapse()
        _state.update { it.copy(renaming = entry) }
    }

    /**
     * Gives the app being renamed the name [name], shown in the list and on its tiles; a blank name gives
     * it back its own. Closes the dialog.
     */
    fun rename(name: String) {
        val app = _state.value.renaming ?: return
        viewModelScope.launch { settingsRepository.setAppName(app.key, name, app.originalLabel) }
        stopRename()
    }

    /** Closes the rename dialog without changing the name. */
    fun stopRename() {
        _state.update { it.copy(renaming = null) }
    }

    /** The user has seen [message]; forget it. */
    fun hideMessageShown(message: HiddenMessage) {
        _state.update { if (it.hideMessage == message) it.copy(hideMessage = null) else it }
    }

    /** The user has seen [message]; forget it. */
    fun messageShown(message: FolderMessage) {
        _state.update { if (it.message == message) it.copy(message = null) else it }
    }

    /** Closes the open options card, if any. */
    fun collapse() {
        shortcutsJob?.cancel()
        _state.update { it.copy(expanded = null) }
    }

    /** Launches [key]; [sourceBounds] and [options] drive the open animation. Closes the card. */
    fun launch(key: AppKey, sourceBounds: Rect? = null, options: Bundle? = null) {
        collapse()
        appRepository.launch(key, sourceBounds, options)
    }

    /** Launches the shortcut [shortcutId] of [key]'s app, animated like [launch]. Closes the card. */
    fun launchShortcut(key: AppKey, shortcutId: String, sourceBounds: Rect? = null, options: Bundle? = null) {
        collapse()
        appRepository.shortcuts.launch(key, shortcutId, sourceBounds, options)
    }

    /**
     * Acts on the best search match like a tap, for the keyboard "Go" action: launches an app, or
     * opens the options card of one of Tessera's own tiles.
     */
    fun openTopResult() {
        when (val top = _state.value.results.firstOrNull()) {
            is ListEntry.App -> launch(top.app.key)
            is ListEntry.OwnTile -> expand(top)
            null -> Unit
        }
    }

    /**
     * Pins [entry] to the start screen (appending a tile of its default size), or removes its tile
     * if it is already pinned. A widget entry is never pinned: every call adds a new empty widget
     * slot. Closes the card.
     */
    fun togglePin(entry: ListEntry) {
        collapse()
        val kind = entry.tileKind
        val pinned = _state.value.isPinned(entry)
        viewModelScope.launch {
            when {
                kind is TileKind.Widget -> tileRepository.pinWidgetSlot()
                pinned -> tileRepository.unpinKind(kind)
                else -> tileRepository.pin(kind)
            }
        }
    }

    /** Opens the system app info page for [key]. Closes the card. */
    fun openAppInfo(key: AppKey, sourceBounds: Rect? = null) {
        collapse()
        appRepository.openAppInfo(key, sourceBounds)
    }

    /**
     * Closes the card and returns the uninstall dialog intent for [key], to be started from an
     * Activity; null if unavailable.
     */
    fun prepareUninstall(key: AppKey): Intent? {
        collapse()
        return appRepository.uninstallIntent(key)
    }

    /** Ranked matches of [query] among Tessera's own tiles and the current apps. */
    private fun search(query: String): List<ListEntry> = searchRanked(entries, query, alias = { it.searchAlias }) { it.label }
}
