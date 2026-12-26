// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import me.ax4w.tessera.tiles.TileSize

/**
 * How many medium tiles fit side by side on the start screen, stored by name.
 *
 * @property count the number of medium tiles.
 */
enum class TilesPerRow(val count: Int) {
    /** Two big tiles; badges grow with them, and the start buttons may sit beside them. */
    Two(2),

    /** The default. */
    Three(3),

    /** Four small tiles. */
    Four(4),
    ;

    /** Number of unit columns of the grid. */
    val columns: Int get() = count * TileSize.Medium.columns

    companion object {
        /** The choice stored as [name], or [default] if [name] is null or unknown. */
        fun fromName(name: String?, default: TilesPerRow = Three): TilesPerRow = entries.firstOrNull { it.name == name } ?: default
    }
}
