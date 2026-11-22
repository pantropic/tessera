// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.apps

import kotlin.math.pow

/**
 * Pure logic for turning an app icon's artwork into a monochrome mask for apps without a themed
 * icon: a "duotone" in which the artwork's own light and dark areas decide how much of the tile's
 * on-colour shows, so inner detail survives instead of collapsing into a silhouette. Free of
 * Android types so it can be unit-tested; [AppIconLoader] does the drawing.
 *
 * Pixels are ARGB `Int`s as returned by `Bitmap.getPixels` (not premultiplied). The result has
 * zero colour channels and carries everything in alpha, so it can be written straight back into a
 * bitmap and drawn with a tint color filter, exactly like a real themed icon.
 */
internal object IconDuotone {

    /** Source alpha from which a pixel counts as part of the artwork when measuring its tones. */
    const val OPAQUE_THRESHOLD = 0x80

    /**
     * Smallest spread (in luminance levels, 0..255) between the 2nd and 98th percentile that still
     * counts as a tonal range. Artwork flatter than this is one colour, and becomes a solid
     * silhouette; stretching noise would only make speckles.
     */
    const val MIN_RANGE = 24

    /** Fraction of opaque pixels ignored at the dark end when stretching, so outliers do not flatten the range. */
    const val LOW_PERCENTILE = 0.02f

    /** Fraction of opaque pixels at or below the light end of the stretched range. */
    const val HIGH_PERCENTILE = 0.98f

    /**
     * Exponent applied to the stretched tone. Below 1 it lifts the mid-tones, so gradients keep
     * body instead of turning into a muddy, mostly transparent smear.
     */
    const val GAMMA = 0.8

    /** Mean luminance above which artwork counts as light-on-dark and is inverted. */
    private const val LIGHT_MEAN = 127

    /** Perceptual luminance (Rec. 709 weights) of an ARGB [pixel], 0..255; alpha is ignored. */
    fun luminance(pixel: Int): Int {
        val r = pixel shr 16 and 0xFF
        val g = pixel shr 8 and 0xFF
        val b = pixel and 0xFF
        return (54 * r + 183 * g + 19 * b) shr 8
    }

    /**
     * Converts the artwork in [pixels] into a duotone mask in place.
     *
     * Each pixel's alpha becomes its source alpha times a tone in 0..1, where the tone is the
     * pixel's darkness (1 − luminance) stretched so that the 2nd to 98th percentile of the opaque
     * pixels fills the whole range, then lifted by [GAMMA]. Special cases:
     *
     * - Artwork with no tonal range (a flat single colour, see [MIN_RANGE]) becomes a full
     *   silhouette: source alpha is kept.
     * - Light artwork on a dark ground (mean luminance above the middle) is inverted, using
     *   luminance instead of darkness, because its white glyph is the thing to show.
     * - Transparent pixels stay transparent and do not take part in the statistics.
     */
    fun toMask(pixels: IntArray) {
        val histogram = IntArray(LEVELS)
        var count = 0
        var sum = 0L
        for (pixel in pixels) {
            if (alpha(pixel) < OPAQUE_THRESHOLD) continue
            val luminance = luminance(pixel)
            histogram[luminance]++
            sum += luminance
            count++
        }
        if (count == 0) {
            pixels.fill(0)
            return
        }
        val low = percentile(histogram, count, LOW_PERCENTILE)
        val high = percentile(histogram, count, HIGH_PERCENTILE)
        val tones = toneTable(low, high, inverted = sum / count > LIGHT_MEAN)
        val flat = high - low < MIN_RANGE
        for (i in pixels.indices) {
            val pixel = pixels[i]
            val alpha = alpha(pixel)
            val tone = if (flat) 0xFF else tones[luminance(pixel)]
            pixels[i] = (alpha * tone / 0xFF) shl 24
        }
    }

    /**
     * Maps every luminance to a mask tone 0..255: stretched between [low] and [high], inverted
     * for light artwork, and lifted by [GAMMA].
     */
    private fun toneTable(low: Int, high: Int, inverted: Boolean): IntArray {
        val range = (high - low).coerceAtLeast(1)
        return IntArray(LEVELS) { luminance ->
            val position = (luminance - low).toDouble() / range
            val stretched = (if (inverted) position else 1 - position).coerceIn(0.0, 1.0)
            (stretched.pow(GAMMA) * 0xFF + 0.5).toInt()
        }
    }

    /** Smallest luminance at or below which at least [fraction] of the [count] counted pixels lie. */
    private fun percentile(histogram: IntArray, count: Int, fraction: Float): Int {
        val target = fraction * count
        var cumulative = 0
        for (level in histogram.indices) {
            cumulative += histogram[level]
            if (cumulative >= target) return level
        }
        return histogram.lastIndex
    }

    /** Alpha channel of an ARGB pixel. */
    private fun alpha(pixel: Int): Int = pixel ushr 24

    private const val LEVELS = 256
}
