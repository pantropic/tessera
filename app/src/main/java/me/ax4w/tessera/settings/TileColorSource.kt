// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

/** Where the tiles' colors come from. The names are stored. */
enum class TileColorSource {
    /** The wallpaper or the chosen color theme. */
    Theme,

    /** The user's own colors, repeated over the tiles in order. */
    Custom,

    /** Each app tile takes its app's color. */
    Apps,
}

/** The most colors a user's own set holds. */
const val MAX_CUSTOM_TILE_COLORS = 5

/** The set "My colors" starts with. */
val DEFAULT_CUSTOM_TILE_COLORS = listOf(0xFF1E6F5C.toInt(), 0xFF3D5A80.toInt(), 0xFF8A4F7D.toInt())
