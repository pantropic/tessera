// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.apps

import kotlin.math.abs
import kotlin.math.max

/**
 * Pixel bounds of a glyph within a square mask, in pixels; [right] and [bottom] are exclusive.
 */
internal data class GlyphBounds(val left: Int, val top: Int, val right: Int, val bottom: Int) {

    /** The longer of the two sides, in pixels. */
    val extent: Int get() = max(right - left, bottom - top)
}

/**
 * Pure decision logic for turning an adaptive icon's foreground layer into a monochrome
 * silhouette. Free of Android types so it can be unit-tested; [AppIconLoader] does the drawing.
 *
 * Pixels are ARGB `Int`s as returned by `Bitmap.getPixels` (not premultiplied). A *mask* is such
 * an array whose alpha channel is the silhouette and whose color channels are zero, so it can be
 * written straight back into a bitmap and drawn with a tint color filter. Every array describes a
 * square image of `size × size` pixels covering the icon's visible (cropped) area.
 */
internal object IconSilhouette {

    /**
     * Source alpha at or below which a pixel is dropped. Removes the soft drop shadows and glows
     * many foreground layers carry (typically 10–25 % alpha), which would otherwise smear the
     * silhouette.
     */
    const val ALPHA_FLOOR = 0x40

    /**
     * Source alpha at or above which a pixel becomes fully opaque. Between [ALPHA_FLOOR] and this
     * value alpha ramps linearly, which keeps anti-aliased edges smooth instead of binarising them.
     */
    const val ALPHA_CEIL = 0xC0

    /**
     * Largest per-channel difference at which two colors count as the same. Used to detect a
     * uniform background layer and to knock its color out of the foreground.
     */
    const val COLOR_TOLERANCE = 24

    /** Masks covering less of the visible area than this are (near-)empty and rejected. */
    const val MIN_COVERAGE = 0.03f

    /**
     * Masks covering more of the visible area than this are blobs and rejected. Reference points:
     * a full-bleed foreground covers 100 %, a disc filling the visible area 78.5 %, and a disc
     * filling the 66dp adaptive-icon safe zone 66 % — all plates with a logo drawn on them, whose
     * silhouette is just a shape. Real glyphs stay far below: a themed glyph spans roughly the
     * central 50–60 % of the width, i.e. at most ~36 % of the area even when solid.
     */
    const val MAX_COVERAGE = 0.6f

    /**
     * Longer side of the glyph's bounding box, as a fraction of the visible size, that
     * [normalizingScale] aims for. Matches the central ~50–60 % themed glyphs typically occupy;
     * foreground art is usually drawn larger (up to the 66dp safe zone, ~92 %).
     */
    const val TARGET_EXTENT = 0.55f

    /** Strongest shrink [normalizingScale] applies, so normalization stays a modest correction. */
    const val MIN_SCALE = 0.6f

    /** Strongest enlargement [normalizingScale] applies, so small art is not blown up. */
    const val MAX_SCALE = 1.25f

    /**
     * Returns the common color of [pixels] when every pixel is opaque and within
     * [COLOR_TOLERANCE] of the first one (a solid background layer), or null otherwise.
     */
    fun uniformColor(pixels: IntArray): Int? {
        val reference = pixels.firstOrNull() ?: return null
        val uniform = pixels.all { alpha(it) >= ALPHA_CEIL && sameColor(it, reference) }
        return if (uniform) reference else null
    }

    /**
     * Maps a source alpha to mask alpha: 0 at or below [ALPHA_FLOOR], 255 at or above
     * [ALPHA_CEIL], linear in between.
     */
    fun maskAlpha(sourceAlpha: Int): Int = when {
        sourceAlpha <= ALPHA_FLOOR -> 0
        sourceAlpha >= ALPHA_CEIL -> 0xFF
        else -> (sourceAlpha - ALPHA_FLOOR) * 0xFF / (ALPHA_CEIL - ALPHA_FLOOR)
    }

    /**
     * Converts foreground [pixels] into a mask in place (see [maskAlpha]).
     *
     * Pixels matching [knockout] within [COLOR_TOLERANCE] become transparent. Pass the color of a
     * solid background layer: foreground pixels of that color are invisible in the real icon and
     * usually are cut-outs (a camera lens, the counter of a letter) that should stay holes.
     */
    fun toMask(pixels: IntArray, knockout: Int?) {
        for (i in pixels.indices) {
            val pixel = pixels[i]
            val hidden = knockout != null && sameColor(pixel, knockout)
            pixels[i] = if (hidden) 0 else maskAlpha(alpha(pixel)) shl 24
        }
    }

    /** Fraction of the [mask] area that is opaque, counting partial alpha proportionally. */
    fun coverage(mask: IntArray): Float {
        if (mask.isEmpty()) return 0f
        val total = mask.fold(0L) { sum, pixel -> sum + alpha(pixel) }
        return total.toFloat() / (0xFF.toLong() * mask.size)
    }

    /**
     * Bounds of the pixels in the square [mask] of side [size] that are at least half opaque, or
     * null if there are none. The threshold keeps faint anti-aliasing fringes out of the box.
     */
    fun bounds(mask: IntArray, size: Int): GlyphBounds? {
        var left = size
        var top = size
        var right = 0
        var bottom = 0
        for (y in 0 until size) {
            for (x in 0 until size) {
                if (alpha(mask[y * size + x]) < HALF_OPAQUE) continue
                if (x < left) left = x
                if (x >= right) right = x + 1
                if (y < top) top = y
                if (y >= bottom) bottom = y + 1
            }
        }
        return if (right > left) GlyphBounds(left, top, right, bottom) else null
    }

    /**
     * Scale about the image center that brings a glyph with [bounds] in a square of side [size]
     * to [TARGET_EXTENT], clamped to [MIN_SCALE]..[MAX_SCALE] and never so large that the glyph
     * would be pushed out of the image.
     */
    fun normalizingScale(bounds: GlyphBounds, size: Int): Float {
        val wanted = (TARGET_EXTENT * size / bounds.extent).coerceIn(MIN_SCALE, MAX_SCALE)
        val center = size / 2f
        val reach = maxOf(
            center - bounds.left,
            bounds.right - center,
            center - bounds.top,
            bounds.bottom - center,
        )
        return minOf(wanted, center / reach)
    }

    /**
     * Decides whether the square [mask] of side [size] is a usable silhouette.
     *
     * @return the [normalizingScale] to draw it with, or null if the mask is (near-)empty or a
     *   blob (see [MIN_COVERAGE] and [MAX_COVERAGE]).
     */
    fun silhouetteScale(mask: IntArray, size: Int): Float? {
        if (coverage(mask) !in MIN_COVERAGE..MAX_COVERAGE) return null
        val bounds = bounds(mask, size) ?: return null
        return normalizingScale(bounds, size)
    }

    /** Alpha channel of an ARGB pixel. */
    private fun alpha(pixel: Int): Int = pixel ushr 24

    /** Whether the color channels of [a] and [b] each differ by at most [COLOR_TOLERANCE]. */
    private fun sameColor(a: Int, b: Int): Boolean =
        sameChannel(a, b, shift = 16) && sameChannel(a, b, shift = 8) && sameChannel(a, b, shift = 0)

    /** Whether the 8-bit channel at [shift] of [a] and [b] differs by at most [COLOR_TOLERANCE]. */
    private fun sameChannel(a: Int, b: Int, shift: Int): Boolean =
        abs((a shr shift and 0xFF) - (b shr shift and 0xFF)) <= COLOR_TOLERANCE

    /** Mask alpha from which a pixel counts towards the glyph's [bounds]. */
    private const val HALF_OPAQUE = 0x80
}
