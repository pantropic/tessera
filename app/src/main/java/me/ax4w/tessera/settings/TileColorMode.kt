// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import me.ax4w.tessera.tiles.TileColorRole

/**
 * The palette color shared by tiles and the buttons below the grid.
 *
 * @property sharedRole color for the whole grid, or null to vary tile colors by position.
 */
enum class TileColorMode(val sharedRole: TileColorRole?) {
    /** Variety using the grid's normal per-tile color assignment. */
    Random(null),

    /** Use the palette's primary container. */
    Primary(TileColorRole.Primary),

    /** Use the palette's secondary container. */
    Secondary(TileColorRole.Secondary),

    /** Use the palette's tertiary container. */
    Tertiary(TileColorRole.Tertiary),
    ;

    companion object {
        /** Reads the saved choice, defaulting to Random for a missing or unknown name. */
        internal fun fromStored(name: String?): TileColorMode =
            entries.firstOrNull { it.name == name } ?: Random
    }
}
