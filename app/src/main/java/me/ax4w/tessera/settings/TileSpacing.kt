// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

/**
 * How far apart the start screen's tiles sit.
 *
 * Stored by [name]; the names are persisted, so never rename them.
 *
 * @property gapDp space between neighboring grid cells, in dp. The cells (and so every tile)
 *   shrink or grow to fit the same screen width, which is also what widgets are sized from.
 */
enum class TileSpacing(val gapDp: Int) {
    /** Tiles close together. */
    Compact(4),

    /** The default look. */
    Normal(8),

    /** Tiles with air between them. */
    Roomy(14),
    ;

    companion object {
        /** The spacing stored as [name], or [default] if [name] is null or unknown. */
        fun fromName(name: String?, default: TileSpacing = Normal): TileSpacing =
            entries.firstOrNull { it.name == name } ?: default
    }
}
