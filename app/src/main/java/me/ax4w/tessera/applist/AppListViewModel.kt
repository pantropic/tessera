// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import android.content.Intent
import android.graphics.Rect
import android.os.Bundle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
 */
class AppListViewModel(
    private val appRepository: AppRepository,
    private val tileRepository: TileRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(AppListUiState())

    /** The single immutable UI state. */
    val state: StateFlow<AppListUiState> = _state.asStateFlow()

    private var apps: List<AppEntry> = emptyList()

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

    /** Updates the search text and recomputes the ranked results. */
    fun onQueryChange(query: String) {
        _state.update { it.copy(query = query, results = search(query)) }
    }

    /** Clears the search text, returning to the sectioned list. */
    fun clearQuery() = onQueryChange("")

    /** Launches [key]; [sourceBounds] and [options] drive the open animation. */
    fun launch(key: AppKey, sourceBounds: Rect? = null, options: Bundle? = null) {
        appRepository.launch(key, sourceBounds, options)
    }

    /** Launches the best search match, for the keyboard "Go" action. */
    fun launchTopResult() {
        _state.value.results.firstOrNull()?.let { launch(it.key) }
    }

    /** Pins [key] to the start screen, or removes its tile if it is already pinned. */
    fun togglePin(key: AppKey) {
        val pinned = key in _state.value.pinnedApps
        viewModelScope.launch {
            if (pinned) tileRepository.unpinApp(key) else tileRepository.pin(TileKind.App(key))
        }
    }

    /** Opens the system app info page for [key]. */
    fun openAppInfo(key: AppKey, sourceBounds: Rect? = null) {
        appRepository.openAppInfo(key, sourceBounds)
    }

    /** The uninstall dialog intent for [key], to be started from an Activity; null if unavailable. */
    fun uninstallIntent(key: AppKey): Intent? = appRepository.uninstallIntent(key)

    /** Ranked matches of [query] among the current apps. */
    private fun search(query: String): List<AppEntry> = searchRanked(apps, query) { it.label }
}
