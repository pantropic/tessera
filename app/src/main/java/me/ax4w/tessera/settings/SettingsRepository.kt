// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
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
            tileIconStyle = TileIconStyle.fromName(prefs[Keys.TILE_ICON_STYLE], defaults.tileIconStyle),
            themeAllAppIcons = prefs[Keys.THEME_ALL_APP_ICONS] ?: defaults.themeAllAppIcons,
        )
    }

    /** Shows or hides the name on every tile. */
    suspend fun setShowTileLabels(show: Boolean) {
        store.edit { it[Keys.SHOW_TILE_LABELS] = show }
    }

    /** Sets how app tiles draw their icons. */
    suspend fun setTileIconStyle(style: TileIconStyle) {
        store.edit { it[Keys.TILE_ICON_STYLE] = style.name }
    }

    /** Turns generated matching icons for apps without a themed one on or off. */
    suspend fun setThemeAllAppIcons(enabled: Boolean) {
        store.edit { it[Keys.THEME_ALL_APP_ICONS] = enabled }
    }

    /** DataStore keys. Their names are persisted, so never rename them. */
    private object Keys {
        val SHOW_TILE_LABELS = booleanPreferencesKey("show_tile_labels")
        val TILE_ICON_STYLE = stringPreferencesKey("tile_icon_style")
        val THEME_ALL_APP_ICONS = booleanPreferencesKey("theme_all_app_icons")
    }
}
