// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.apps

import kotlin.math.abs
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

    /**
     * Share of its bounding box the opaque artwork must fill to count as sitting on a plate. A
     * square plate fills it completely; a round logo only about 79 %, so logos never qualify.
     */
    const val PLATE_FILL = 0.9f

    /** Share of the whole image a plate's bounding box must cover; small square glyphs aren't plates. */
    const val PLATE_AREA = 0.5f

    /** Share of the opaque pixels the plate's own tone (± [PLATE_TOLERANCE]) must make up. */
    const val PLATE_SHARE = 0.35f

    /**
     * Source alpha at or below which a pixel is dropped. Older icons draw long drop shadows and
     * glows in faint, semi-transparent pixels; a themed glyph is flat, so they would only show up
     * as a ghostly square. Alpha above it is rescaled to the full range, keeping antialiased edges.
     */
    const val FAINT_ALPHA = 0x50

    /**
     * Share of the opaque pixels that must lie outside the plate's tone for it to count as a
     * plate. Below it the "plate" would erase (almost) everything, so the artwork is a plain
     * shape (a light rounded square, say) and stays a solid silhouette instead of going blank.
     */
    const val MIN_INK_SHARE = 0.01f

    /** Luminance levels around the plate's tone that still count as plate. */
    const val PLATE_TOLERANCE = 24

    /** Perceptual luminance (Rec. 709 weights) of an ARGB [pixel], 0..255; alpha is ignored. */
    fun luminance(pixel: Int): Int {
        val r = pixel shr 16 and 0xFF
        val g = pixel shr 8 and 0xFF
        val b = pixel and 0xFF
        return (54 * r + 183 * g + 19 * b) shr 8
    }

    /**
     * How [apply] turns luminance into mask tone: either [flat] (a solid silhouette, source alpha
     * kept) or a [tones] table mapping each luminance 0..255 to a tone 0..255. Decided once by
     * [analyze], so redrawing the same artwork at another size cannot change the outcome.
     */
    class DuotoneStyle internal constructor(val flat: Boolean, internal val tones: IntArray)

    /**
     * Converts the artwork in [pixels] into a duotone mask in place: [analyze] followed by
     * [apply]. Use the two steps separately when the same artwork is drawn more than once.
     *
     * @param width the image width in pixels; rows are [width] pixels long.
     */
    fun toMask(pixels: IntArray, width: Int) = apply(pixels, analyze(pixels, width))

    /**
     * Decides how the artwork in [pixels] becomes a mask. Each pixel's alpha will become its
     * source alpha times a tone in 0..1, where the tone is the pixel's darkness (1 - luminance)
     * stretched so that the 2nd to 98th percentile of the opaque pixels fills the whole range,
     * then lifted by [GAMMA]. Special cases:
     *
     * - Artwork with no tonal range (a flat single colour, see [MIN_RANGE]) becomes a full
     *   silhouette: source alpha is kept.
     * - Light artwork on a dark ground (mean luminance above the middle) is inverted, using
     *   luminance instead of darkness, because its white glyph is the thing to show.
     * - Artwork drawn on a plate (a near-square opaque area covering most of the image, mostly in
     *   one tone, as some apps put a coloured square into their foreground) treats that tone as the
     *   background: a pixel's tone is its distance from the plate's luminance, so the plate
     *   vanishes and everything drawn on it, lighter or darker, shows. A "plate" with no ink on it
     *   (see [MIN_INK_SHARE]) is the artwork itself, not a plate.
     * - Transparent pixels stay transparent and do not take part in the statistics; faint ones
     *   (shadows, glows, see [FAINT_ALPHA]) are dropped by [apply].
     *
     * Analyze the artwork once, at a size where it is not enlarged: whether something looks like
     * a plate depends on how much of the canvas it fills.
     *
     * @param width the image width in pixels; rows are [width] pixels long.
     */
    fun analyze(pixels: IntArray, width: Int): DuotoneStyle {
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
        if (count == 0) return DuotoneStyle(flat = false, tones = IntArray(LEVELS))
        val low = percentile(histogram, count, LOW_PERCENTILE)
        val high = percentile(histogram, count, HIGH_PERCENTILE)
        // A plate goes first: marks on it may be too few to widen the percentile range.
        val plate = if (histogram.count { it > 0 } > 1) plateTone(pixels, width, histogram, count) else null
        val tones = if (plate != null) {
            plateToneTable(plate, histogram, count)
        } else {
            toneTable(low, high, inverted = sum / count > LIGHT_MEAN)
        }
        return DuotoneStyle(flat = plate == null && high - low < MIN_RANGE, tones = tones)
    }

    /** Writes the duotone mask for [style] over [pixels] in place; see [analyze]. */
    fun apply(pixels: IntArray, style: DuotoneStyle) {
        for (i in pixels.indices) {
            val pixel = pixels[i]
            val alpha = ((alpha(pixel) - FAINT_ALPHA).coerceAtLeast(0) * 0xFF) / (0xFF - FAINT_ALPHA)
            val tone = if (style.flat) 0xFF else style.tones[luminance(pixel)]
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

    /**
     * The luminance of the plate the artwork is drawn on, or null if it has none: the opaque
     * pixels must fill most of their bounding box ([PLATE_FILL]), that box must cover most of the
     * image ([PLATE_AREA]), one tone must dominate ([PLATE_SHARE]), and something must be drawn on
     * it ([MIN_INK_SHARE]).
     */
    private fun plateTone(pixels: IntArray, width: Int, histogram: IntArray, count: Int): Int? {
        if (width <= 0) return null
        var left = width
        var top = Int.MAX_VALUE
        var right = -1
        var bottom = -1
        for (i in pixels.indices) {
            if (alpha(pixels[i]) < OPAQUE_THRESHOLD) continue
            val x = i % width
            val y = i / width
            if (x < left) left = x
            if (x > right) right = x
            if (y < top) top = y
            if (y > bottom) bottom = y
        }
        val boxArea = (right - left + 1).toLong() * (bottom - top + 1)
        if (boxArea < PLATE_AREA * pixels.size || count < PLATE_FILL * boxArea) return null
        var bestTone = 0
        var bestCount = 0
        for (tone in 0 until LEVELS) {
            val near = (maxOf(0, tone - PLATE_TOLERANCE)..minOf(LEVELS - 1, tone + PLATE_TOLERANCE)).sumOf { histogram[it] }
            if (near > bestCount) {
                bestCount = near
                bestTone = tone
            }
        }
        if (bestCount < PLATE_SHARE * count) return null
        val ink = count - bestCount
        return if (ink >= MIN_INK_SHARE * count) bestTone else null
    }

    /**
     * Maps every luminance to a mask tone 0..255 by its distance from the [plate] tone: tones
     * within [PLATE_TOLERANCE] vanish, and the 98th percentile of the opaque pixels' distances is
     * fully opaque. Lifted by [GAMMA] like [toneTable].
     */
    private fun plateToneTable(plate: Int, histogram: IntArray, count: Int): IntArray {
        val distances = IntArray(LEVELS)
        for (level in histogram.indices) distances[abs(level - plate)] += histogram[level]
        val reach = percentile(distances, count, HIGH_PERCENTILE).coerceAtLeast(PLATE_TOLERANCE + MIN_RANGE)
        return IntArray(LEVELS) { luminance ->
            val distance = (abs(luminance - plate) - PLATE_TOLERANCE).coerceAtLeast(0)
            val stretched = (distance.toDouble() / (reach - PLATE_TOLERANCE)).coerceIn(0.0, 1.0)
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
