// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

/**
 * A settings topic that other screens can open directly, on its own page (see [SettingsPage.forTarget]).
 * Passed to [SettingsActivity] by name, so never rename the entries.
 */
enum class SettingsTarget {
    /** The Live tiles page: notifications, slideshow, now playing and forecast. */
    LiveTiles,

    /** The Weather page: location and units. */
    Weather,
    ;

    companion object {
        /** The target stored as [name], or null if [name] is null or unknown. */
        fun fromName(name: String?): SettingsTarget? = entries.firstOrNull { it.name == name }
    }
}
