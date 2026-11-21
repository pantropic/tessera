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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import me.ax4w.tessera.apps.AppEntry
import me.ax4w.tessera.apps.AppKey
import me.ax4w.tessera.apps.AppRepository
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.TileRepository

/**
 * Holds the app list state and forwards user actions to the repositories.
 *
 * The state is a plain [MutableStateFlow] updated synchronously on query changes, so the text
 * field never sees a stale value (which would make the cursor jump).
 *
 * It also owns which row is open as an options card ([AppListUiState.expanded]): searching and
 * every action (launching, pinning, opening app info) close it again.
 */
class AppListViewModel(
    private val appRepository: AppRepository,
    private val tileRepository: TileRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(AppListUiState())

    /** The single immutable UI state. */
    val state: StateFlow<AppListUiState> = _state.asStateFlow()

    private var apps: List<AppEntry> = emptyList()

    /** Loads the shortcuts of the open card; replaced when another card opens. */
    private var shortcutsJob: Job? = null

    init {
        viewModelScope.launch {
            appRepository.apps.collect { list ->
                apps = list
                val sections = groupIntoSections(list) { it.label }
                _state.update {
                    it.copy(
                        sections = sections,
                        availableLetters = sections.mapTo(mutableSetOf()) { section -> section.letter },
                        results = search(it.query),
                        // An uninstalled app's card has nothing left to show.
                        expanded = it.expanded?.takeIf { open -> list.any { app -> app.key == open.key } },
                    )
                }
            }
        }
        viewModelScope.launch {
            tileRepository.tiles
                .map { tiles -> tiles.mapNotNullTo(mutableSetOf()) { (it.kind as? TileKind.App)?.app } }
                .collect { pinned -> _state.update { it.copy(pinnedApps = pinned) } }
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
     * Opens [key]'s row as an options card, closing any other, and loads its shortcuts in the
     * background; the card shows right away and the shortcuts appear once loaded.
     */
    fun expand(key: AppKey) {
        if (_state.value.expanded?.key == key) return
        shortcutsJob?.cancel()
        _state.update { it.copy(expanded = ExpandedApp(key)) }
        shortcutsJob = viewModelScope.launch {
            val shortcuts = appRepository.shortcuts.load(key)
            _state.update { state ->
                val open = state.expanded?.takeIf { it.key == key } ?: return@update state
                state.copy(expanded = open.copy(shortcuts = shortcuts))
            }
        }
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

    /** Launches the best search match, for the keyboard "Go" action. */
    fun launchTopResult() {
        _state.value.results.firstOrNull()?.let { launch(it.key) }
    }

    /** Pins [key] to the start screen, or removes its tile if it is already pinned. Closes the card. */
    fun togglePin(key: AppKey) {
        collapse()
        val pinned = key in _state.value.pinnedApps
        viewModelScope.launch {
            if (pinned) tileRepository.unpinApp(key) else tileRepository.pin(TileKind.App(key))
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

    /** Ranked matches of [query] among the current apps. */
    private fun search(query: String): List<AppEntry> = searchRanked(apps, query) { it.label }
}
