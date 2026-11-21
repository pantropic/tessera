// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

/**
 * All user preferences of the launcher, as one immutable snapshot.
 *
 * Add new settings here with a default value; [SettingsRepository] maps each field to a
 * DataStore key.
 *
 * @property showTileLabels whether tiles show their name. Screen readers announce tiles either way.
 * @property themeAllAppIcons whether apps without a themed icon get a generated matching one
 *   instead of their colored icon.
 */
data class LauncherSettings(
    val showTileLabels: Boolean = true,
    val themeAllAppIcons: Boolean = true,
)
