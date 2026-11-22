// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

/**
 * A part of the settings screen that other screens can open directly: the screen scrolls to it.
 * Passed to [SettingsActivity] by name, so never rename the entries.
 */
enum class SettingsTarget {
    /** The live tiles section: slideshow, now playing and forecast switches. */
    LiveTiles,

    /** The weather section: location, units and the data credit. */
    Weather,
    ;

    companion object {
        /** The target stored as [name], or null if [name] is null or unknown. */
        fun fromName(name: String?): SettingsTarget? = entries.firstOrNull { it.name == name }
    }
}
