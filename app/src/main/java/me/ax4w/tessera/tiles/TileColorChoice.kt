// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.tiles

import kotlinx.serialization.Serializable
import me.ax4w.tessera.settings.TileColorSource

/**
 * The color the user gave a single tile, whatever the color settings say.
 *
 * @property source where the color comes from.
 * @property slot which of the user's own colors, for [TileColorSource.Custom].
 */
@Serializable
data class TileColorChoice(val source: TileColorSource, val slot: Int = 0)

/** What a tile with this choice is colored with; null, for following the settings, without one or if its own color was removed. */
fun TileColorChoice?.paint(ownColors: List<Int>): TilePaint? = when (this?.source) {
    null -> null
    TileColorSource.Theme -> TilePaint.Theme
    TileColorSource.Custom -> ownColors.getOrNull(slot)?.let(TilePaint::Custom)
    TileColorSource.Apps -> TilePaint.AppColor
}
