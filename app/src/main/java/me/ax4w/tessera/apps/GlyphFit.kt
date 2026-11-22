// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.apps

import kotlin.math.max

/**
 * Pixel bounds of a glyph within a square image, in pixels; [right] and [bottom] are exclusive.
 */
internal data class GlyphBounds(val left: Int, val top: Int, val right: Int, val bottom: Int) {

    /** The longer of the two sides, in pixels. */
    val extent: Int get() = max(right - left, bottom - top)

    companion object {
        /** Alpha from which a pixel counts towards the bounds; keeps faint anti-aliasing fringes out. */
        private const val HALF_OPAQUE = 0x80

        /**
         * Bounds of the pixels in the square ARGB image [pixels] of side [size] that are at least
         * half opaque, or null if there are none. Only alpha is read.
         */
        fun of(pixels: IntArray, size: Int): GlyphBounds? {
            var left = size
            var top = size
            var right = 0
            var bottom = 0
            for (y in 0 until size) {
                for (x in 0 until size) {
                    if ((pixels[y * size + x] ushr 24) < HALF_OPAQUE) continue
                    if (x < left) left = x
                    if (x >= right) right = x + 1
                    if (y < top) top = y
                    if (y >= bottom) bottom = y + 1
                }
            }
            return if (right > left) GlyphBounds(left, top, right, bottom) else null
        }
    }
}

/**
 * How to redraw a glyph so that every tile icon has the same visual size: scale by [scale] about
 * the glyph's own center ([centerX], [centerY], in source pixels) and place that center in the
 * middle of the image.
 *
 * Themed-icon layers leave a wide, app-specific margin around their glyph, so drawn as-is they
 * look much smaller than Tessera's own tile icons and differ from app to app.
 */
internal data class GlyphFit(val scale: Float, val centerX: Float, val centerY: Float) {

    companion object {
        /**
         * Longer side of a fitted glyph, as a fraction of the image. Matches Material Symbols,
         * which Tessera's own tiles (Weather) use: their glyphs span 20 of 24dp.
         */
        const val TARGET_EXTENT = 0.8f

        /**
         * Strongest enlargement, so tiny art (a dot, a thin wordmark) is not blown up. The glyph
         * always fits: [TARGET_EXTENT] is below 1, and it is centered.
         */
        const val MAX_SCALE = 2f

        /** The fit that centers a glyph with [bounds] in a square of side [size] at [TARGET_EXTENT]. */
        fun of(bounds: GlyphBounds, size: Int): GlyphFit = GlyphFit(
            scale = minOf(TARGET_EXTENT * size / bounds.extent, MAX_SCALE),
            centerX = (bounds.left + bounds.right) / 2f,
            centerY = (bounds.top + bounds.bottom) / 2f,
        )
    }
}
