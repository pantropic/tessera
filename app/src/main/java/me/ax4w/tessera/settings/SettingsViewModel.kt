// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * State holder of the settings screen: exposes the current [LauncherSettings] and forwards
 * changes to the [SettingsRepository].
 */
class SettingsViewModel(private val repository: SettingsRepository) : ViewModel() {

    /** The current settings; starts with the defaults until DataStore has loaded. */
    val settings: StateFlow<LauncherSettings> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), LauncherSettings())

    /** Shows or hides the name on every tile. */
    fun setShowTileLabels(show: Boolean) {
        viewModelScope.launch { repository.setShowTileLabels(show) }
    }

    /** Sets how app tiles draw their icons. */
    fun setTileIconStyle(style: TileIconStyle) {
        viewModelScope.launch { repository.setTileIconStyle(style) }
    }

    /** Turns generated matching icons for apps without a themed one on or off. */
    fun setThemeAllAppIcons(enabled: Boolean) {
        viewModelScope.launch { repository.setThemeAllAppIcons(enabled) }
    }

    private companion object {
        /** Keeps the upstream flow alive across configuration changes. */
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
