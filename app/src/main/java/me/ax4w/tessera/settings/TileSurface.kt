// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

/**
 * How the start screen's tiles and an open folder's panel cover the wallpaper (the "Tile look"
 * setting). Only used with [BackgroundMode.Wallpaper]: over a solid background every tile is solid.
 *
 * Stored by [name]; the names are persisted, so never rename them.
 *
 * @property seeThrough whether the wallpaper shows through the tile's color.
 */
enum class TileSurface(val seeThrough: Boolean) {
    /** Tiles in their full color. */
    Solid(seeThrough = false),

    /** Tiles let the wallpaper shine through. */
    Glass(seeThrough = true),

    /**
     * Like milky glass: a little more opaque than [Glass], with a pale veil, a sheen and a thin edge. No real
     * blur: the system only blurs whole windows for apps, never the wallpaper behind one shape.
     */
    Milky(seeThrough = true),
    ;

    companion object {
        /**
         * Reads the saved choice. Before this setting, a "Glass tiles" switch was stored as
         * [legacyGlass]: it decides while no choice is stored, so nobody's tiles change look.
         */
        internal fun decode(name: String?, legacyGlass: Boolean?): TileSurface =
            entries.firstOrNull { it.name == name } ?: if (legacyGlass == true) Glass else Solid
    }
}
