// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.tiles

/** What a tile is colored with. */
sealed interface TilePaint {
    /** Its color role in the theme. */
    data object Theme : TilePaint

    /** One of the user's own colors. */
    data class Custom(val argb: Int) : TilePaint

    /** The color of the tile's app. */
    data object AppColor : TilePaint
}
