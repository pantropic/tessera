// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import me.ax4w.tessera.tiles.TileColorRole

/**
 * Which palette colors the start screen's tiles, the apps in an open folder and the buttons below
 * the grid use. Stored by name.
 *
 * @property sharedRole the one color every tile gets, or null for the usual mix.
 */
enum class TileColorMode(val sharedRole: TileColorRole?) {
    /** The usual mix of the three tile colors, chosen so neighboring tiles differ. */
    Mixed(null),

    /** Every tile in the accent color. */
    Primary(TileColorRole.Primary),

    /** Every tile in the second tile color. */
    Secondary(TileColorRole.Secondary),

    /** Every tile in the third tile color. */
    Tertiary(TileColorRole.Tertiary),
    ;

    companion object {
        /** Reads the saved choice; a missing or unknown name means [Mixed]. */
        internal fun fromStored(name: String?): TileColorMode =
            entries.firstOrNull { it.name == name } ?: Mixed
    }
}
