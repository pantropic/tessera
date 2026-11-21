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
            themeAllAppIcons = prefs[Keys.THEME_ALL_APP_ICONS] ?: defaults.themeAllAppIcons,
            livePhotos = prefs[Keys.LIVE_PHOTOS] ?: defaults.livePhotos,
            liveMedia = prefs[Keys.LIVE_MEDIA] ?: defaults.liveMedia,
        )
    }

    /** Shows or hides the name on every tile. */
    suspend fun setShowTileLabels(show: Boolean) {
        store.edit { it[Keys.SHOW_TILE_LABELS] = show }
    }

    /** Turns generated matching icons for apps without a themed one on or off. */
    suspend fun setThemeAllAppIcons(enabled: Boolean) {
        store.edit { it[Keys.THEME_ALL_APP_ICONS] = enabled }
    }

    /** Turns the photo slideshow on gallery app tiles on or off. */
    suspend fun setLivePhotos(enabled: Boolean) {
        store.edit { it[Keys.LIVE_PHOTOS] = enabled }
    }

    /** Turns now-playing info on media app tiles on or off. */
    suspend fun setLiveMedia(enabled: Boolean) {
        store.edit { it[Keys.LIVE_MEDIA] = enabled }
    }

    /** DataStore keys. Their names are persisted, so never rename them. */
    private object Keys {
        val SHOW_TILE_LABELS = booleanPreferencesKey("show_tile_labels")
        val THEME_ALL_APP_ICONS = booleanPreferencesKey("theme_all_app_icons")
        val LIVE_PHOTOS = booleanPreferencesKey("live_photos")
        val LIVE_MEDIA = booleanPreferencesKey("live_media")
    }
}
