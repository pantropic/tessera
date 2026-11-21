// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

/**
 * How app tiles draw their icons.
 *
 * Stored by [name]; the names are persisted, so never rename them.
 */
enum class TileIconStyle {
    /** The app's monochrome icon in the tile's content color. */
    Themed,

    /** The app's regular colored icon. */
    Colored,
    ;

    companion object {
        /** The style stored as [name], or [default] if [name] is null or unknown. */
        fun fromName(name: String?, default: TileIconStyle = Themed): TileIconStyle =
            entries.firstOrNull { it.name == name } ?: default
    }
}

/**
 * All user preferences of the launcher, as one immutable snapshot.
 *
 * Add new settings here with a default value; [SettingsRepository] maps each field to a
 * DataStore key.
 *
 * @property showTileLabels whether tiles show their name. Screen readers announce tiles either way.
 * @property tileIconStyle how app tiles draw their icons.
 * @property themeAllAppIcons whether apps without a themed icon get a generated matching one; only
 *   relevant for [TileIconStyle.Themed].
 */
data class LauncherSettings(
    val showTileLabels: Boolean = true,
    val tileIconStyle: TileIconStyle = TileIconStyle.Themed,
    val themeAllAppIcons: Boolean = true,
)
