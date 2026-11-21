// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/**
 * Reads and writes [LauncherSettings].
 *
 * Backed by DataStore Preferences, so changes made on the settings screen reach the start
 * screen immediately through [settings].
 */
class SettingsRepository(context: Context) {

    private val store = context.settingsStore

    /** The current settings; emits again after every change. */
    val settings: Flow<LauncherSettings> = store.data.map { prefs ->
        val defaults = LauncherSettings()
        LauncherSettings(
            showTileLabels = prefs[Keys.SHOW_TILE_LABELS] ?: defaults.showTileLabels,
        )
    }

    /** Shows or hides the name on every tile. */
    suspend fun setShowTileLabels(show: Boolean) {
        store.edit { it[Keys.SHOW_TILE_LABELS] = show }
    }

    /** DataStore keys. Their names are persisted, so never rename them. */
    private object Keys {
        val SHOW_TILE_LABELS = booleanPreferencesKey("show_tile_labels")
    }
}
