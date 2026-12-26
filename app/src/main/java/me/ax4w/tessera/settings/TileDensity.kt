// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import me.ax4w.tessera.tiles.START_GRID_COLUMNS

/**
 * Start screen density, persisted by name.
 *
 * @property columns number of unit columns across the screen.
 */
enum class TileDensity(val columns: Int) {
    /** Two medium tiles per row. */
    Large(4),

    /** Three medium tiles per row, the original layout. */
    Medium(START_GRID_COLUMNS),

    /** Four medium tiles per row. */
    Dense(8),
    ;

    companion object {
        /** Reads a stored choice, keeping the original layout for missing or unknown values. */
        fun fromName(name: String?): TileDensity = entries.firstOrNull { it.name == name } ?: Medium
    }
}
