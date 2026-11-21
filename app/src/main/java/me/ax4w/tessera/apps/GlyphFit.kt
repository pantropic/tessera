// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.apps

import kotlin.math.max

/**
 * Pixel bounds of a glyph within a square image, in pixels; [right] and [bottom] are exclusive.
 */
internal data class GlyphBounds(val left: Int, val top: Int, val right: Int, val bottom: Int) {

    /** The longer of the two sides, in pixels. */
    val extent: Int get() = max(right - left, bottom - top)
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
         * which Tessera's own tiles (Clock, Weather, Photos) use: their glyphs span 20 of 24dp.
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
