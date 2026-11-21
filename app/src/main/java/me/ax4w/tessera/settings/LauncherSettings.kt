// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

/**
 * All user preferences of the launcher, as one immutable snapshot.
 *
 * Add new settings here with a default value; [SettingsRepository] maps each field to a
 * DataStore key.
 *
 * @property themeMode light, dark, or following the device.
 * @property showTileLabels whether tiles show their name. Screen readers announce tiles either way.
 * @property themeAllAppIcons whether apps without a themed icon get a generated matching one
 *   instead of their colored icon.
 * @property livePhotos whether gallery app tiles cycle through the device's photos; off keeps
 *   them static. Read by the photo slideshow (milestone 7); until then it only persists.
 * @property liveMedia whether a media app's tile shows what it's playing; off keeps it static.
 *   Read by the media sessions source (milestone 6); until then it only persists.
 */
data class LauncherSettings(
    val themeMode: ThemeMode = ThemeMode.System,
    val showTileLabels: Boolean = true,
    val themeAllAppIcons: Boolean = true,
    val livePhotos: Boolean = true,
    val liveMedia: Boolean = true,
)
