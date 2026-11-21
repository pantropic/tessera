// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.tiles

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import me.ax4w.tessera.R

/**
 * Glyph and name of one of Tessera's own tile kinds, shared by the start screen (placeholder
 * face) and the app list (where these tiles can be pinned).
 *
 * @property kind the tile kind described.
 * @property icon the kind's glyph.
 * @property label the kind's name, also its accessibility label.
 */
data class OwnTileInfo(
    val kind: TileKind,
    @param:DrawableRes val icon: Int,
    @param:StringRes val label: Int,
)

/** Glyph and name of this kind if it is one of Tessera's own tiles; null for app tiles. */
fun TileKind.ownTileInfo(): OwnTileInfo? = when (this) {
    is TileKind.App -> null
    TileKind.Weather -> OwnTileInfo(this, R.drawable.ic_tile_weather, R.string.start_tile_weather)
}

/**
 * Every one of Tessera's own tile kinds, in the order the app list offers them. A new kind gets an
 * entry here as well as in [ownTileInfo].
 */
val OWN_TILES: List<OwnTileInfo> = listOf(TileKind.Weather).mapNotNull { it.ownTileInfo() }
