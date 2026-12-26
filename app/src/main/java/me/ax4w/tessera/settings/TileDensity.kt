// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

/**
 * Start screen density, persisted by name.
 *
 * @property columns number of unit columns across the screen.
 */
enum class TileDensity(val columns: Int) {
    /** Two medium tiles per row. */
    Large(4),

    /** Three medium tiles per row, the original layout. */
    Medium(6),

    /** Four medium tiles per row. */
    Dense(8),
    ;

    companion object {
        /** Reads a stored choice, keeping the original layout for missing or unknown values. */
        fun fromName(name: String?): TileDensity = entries.firstOrNull { it.name == name } ?: Medium
    }
}
