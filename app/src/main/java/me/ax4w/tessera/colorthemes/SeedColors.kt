// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.colorthemes

import kotlin.math.abs

/**
 * Making a whole theme from a few colors the user likes: one picked color, or the main colors of a
 * photo ([fromPixels]). Like Material's own seed colors, but with Tessera's seven-color palettes and
 * our own HSV math, free of Android types so it is unit-tested.
 *
 * The seeds keep their hues; saturation and brightness are set so the variant reads well: soft,
 * bright accents on a near-black background when dark, deeper ones on a near-white background when
 * light. Background and text are tinted with the first seed's hue, so even they belong to the theme.
 */
object SeedColors {

    /** How many accents a theme has: its three tile colors. */
    const val ACCENTS = 3

    /** Below this saturation a seed counts as grey: its hue means nothing. */
    private const val GREY_SATURATION = 0.12f

    /** Hue steps from the first seed to the missing accents when fewer than [ACCENTS] seeds are given. */
    private val ACCENT_HUE_OFFSETS = floatArrayOf(0f, 60f, -60f)

    /** Pixels less saturated than this are not counted as a photo's colors. */
    private const val PHOTO_MIN_SATURATION = 0.2f

    /** Pixels darker than this are not counted as a photo's colors. */
    private const val PHOTO_MIN_VALUE = 0.2f

    /** Width of the hue buckets a photo's colors are counted in, in degrees. */
    private const val HUE_BUCKET = 15f

    /** Hues of a photo's colors at least this far apart count as different colors, in degrees. */
    private const val MIN_HUE_DISTANCE = 35f

    /**
     * Share of a photo's pixels that must be colorful for its colors to count. Below it the photo is black and
     * white with a few tinted spots (skin, a reflection, noise), and those spots alone gave a colorful theme
     * (seen with a black-and-white album cover); it counts as grey instead.
     */
    private const val MIN_COLORFUL_SHARE = 0.03f

    /** A photo color needs at least this share of the strongest one's weight to become a seed. */
    private const val MIN_SHARE = 0.08f

    /** Degrees in the full hue circle. */
    private const val FULL_CIRCLE = 360f

    /** The red used for errors, whatever the seeds: errors should look like errors. */
    private const val ERROR_HUE = 350f

    /**
     * How one variant turns a hue into its colors.
     *
     * @property accentSaturation the range accent saturation is kept in.
     * @property accentValue brightness of a colorful accent.
     * @property shadeValues brightness of each accent made as a shade of the first seed's hue (`shadeMissing`),
     *   far enough apart to tell tiles apart.
     * @property greyAccentValues brightness of each grey accent, far enough apart to tell tiles apart, like
     *   [BuiltInColorTheme.Monochrome]'s greys.
     */
    private data class Variant(
        val accentSaturation: ClosedFloatingPointRange<Float>,
        val accentValue: Float,
        val shadeValues: List<Float>,
        val greyAccentValues: List<Float>,
        val background: Hsv,
        val text: Hsv,
        val mutedText: Hsv,
        val error: Hsv,
    )

    private val Light = Variant(
        accentSaturation = 0.5f..0.85f,
        accentValue = 0.68f,
        shadeValues = listOf(0.68f, 0.5f, 0.84f),
        greyAccentValues = listOf(0.2f, 0.35f, 0.52f),
        background = Hsv(0f, 0.05f, 0.98f),
        text = Hsv(0f, 0.35f, 0.22f),
        mutedText = Hsv(0f, 0.2f, 0.42f),
        error = Hsv(ERROR_HUE, 0.85f, 0.78f),
    )

    private val Dark = Variant(
        accentSaturation = 0.3f..0.6f,
        accentValue = 0.92f,
        shadeValues = listOf(0.92f, 0.7f, 0.5f),
        greyAccentValues = listOf(0.9f, 0.67f, 0.42f),
        background = Hsv(0f, 0.25f, 0.12f),
        text = Hsv(0f, 0.08f, 0.92f),
        mutedText = Hsv(0f, 0.12f, 0.7f),
        error = Hsv(ERROR_HUE, 0.45f, 0.95f),
    )

    /**
     * The light or [dark] palette made from [seeds], in order of importance: the first becomes the
     * accent, the next two the second and third tile colors. Missing ones are the first one's hue
     * turned a little both ways, or with [shadeMissing] lighter and darker shades of it; grey seeds give
     * greys of different brightness instead.
     *
     * @param seeds one to [ACCENTS] opaque colors; more are ignored.
     * @param shadeMissing whether missing accents are shades of the first seed rather than new hues: for a
     *   picture whose colors should be shown as they are (a playing cover), where new hues would be colors
     *   it doesn't have.
     */
    fun palette(seeds: List<Int>, dark: Boolean, shadeMissing: Boolean = false): PaletteColors {
        require(seeds.isNotEmpty()) { "A theme needs at least one seed color" }
        val variant = if (dark) Dark else Light
        val first = ColorMath.toHsv(seeds.first())
        val accents = (0 until ACCENTS).map { index ->
            val seed = seeds.getOrNull(index)?.let(ColorMath::toHsv)
            when {
                seed != null -> accent(seed, variant, index)
                shadeMissing -> shade(first, variant, index)
                else -> accent(first.copy(hue = first.hue + ACCENT_HUE_OFFSETS[index]), variant, index)
            }
        }
        // Grey seeds have no hue to tint the neutrals with, so they stay plain grey.
        val tint = if (first.saturation < GREY_SATURATION) 0f else 1f
        fun neutral(hsv: Hsv) = ColorMath.fromHsv(hsv.copy(hue = first.hue, saturation = hsv.saturation * tint))
        return PaletteColors(
            background = neutral(variant.background),
            text = neutral(variant.text),
            mutedText = neutral(variant.mutedText),
            primary = accents[0],
            secondary = accents[1],
            tertiary = accents[2],
            error = ColorMath.fromHsv(variant.error),
        )
    }

    /** The [index]th accent as a shade of [first]: its hue at that slot's brightness; greys stay greys. */
    private fun shade(first: Hsv, variant: Variant, index: Int): Int =
        if (first.saturation < GREY_SATURATION) {
            accent(first, variant, index)
        } else {
            ColorMath.fromHsv(
                Hsv(first.hue, first.saturation.coerceIn(variant.accentSaturation), variant.shadeValues[index]),
            )
        }

    /** One accent from [seed]: its hue, with the variant's saturation and brightness. */
    private fun accent(seed: Hsv, variant: Variant, index: Int): Int =
        if (seed.saturation < GREY_SATURATION) {
            ColorMath.fromHsv(Hsv(0f, 0f, variant.greyAccentValues[index]))
        } else {
            ColorMath.fromHsv(
                Hsv(seed.hue, seed.saturation.coerceIn(variant.accentSaturation), variant.accentValue),
            )
        }

    /**
     * The main colors of a photo, for [palette]: up to [ACCENTS] clearly different hues, the most
     * present first. Colorful pixels count more than dull ones; greys, near-black and near-white
     * pixels don't count. A photo without color, or with only a few colorful spots ([MIN_COLORFUL_SHARE]),
     * gives its average, which is (nearly) grey.
     *
     * @param pixels the photo's pixels as ARGB; a small copy of it is plenty.
     * @return at least one color, unless [pixels] is empty.
     */
    fun fromPixels(pixels: IntArray): List<Int> {
        if (pixels.isEmpty()) return emptyList()
        val buckets = (FULL_CIRCLE / HUE_BUCKET).toInt()
        val weights = FloatArray(buckets)
        val sums = Array(buckets) { FloatArray(3) }
        var colorful = 0
        for (pixel in pixels) {
            val hsv = ColorMath.toHsv(pixel)
            if (hsv.saturation < PHOTO_MIN_SATURATION || hsv.value < PHOTO_MIN_VALUE) continue
            colorful++
            val bucket = (hsv.hue / HUE_BUCKET).toInt().coerceIn(0, buckets - 1)
            val weight = hsv.saturation * hsv.value
            weights[bucket] += weight
            sums[bucket][0] += ColorMath.red(pixel) * weight
            sums[bucket][1] += ColorMath.green(pixel) * weight
            sums[bucket][2] += ColorMath.blue(pixel) * weight
        }
        val strongest = weights.maxOrNull() ?: 0f
        if (strongest == 0f || colorful < pixels.size * MIN_COLORFUL_SHARE) return listOf(average(pixels))
        val picked = mutableListOf<Int>()
        for (bucket in weights.indices.sortedByDescending { weights[it] }) {
            if (picked.size == ACCENTS || weights[bucket] < strongest * MIN_SHARE) break
            val sum = sums[bucket]
            val weight = weights[bucket]
            val color = ColorMath.rgb((sum[0] / weight).toInt(), (sum[1] / weight).toInt(), (sum[2] / weight).toInt())
            val hue = ColorMath.toHsv(color).hue
            if (picked.all { hueDistance(ColorMath.toHsv(it).hue, hue) >= MIN_HUE_DISTANCE }) picked += color
        }
        return picked
    }

    /** The average of [pixels], channel by channel. */
    private fun average(pixels: IntArray): Int {
        var red = 0L
        var green = 0L
        var blue = 0L
        for (pixel in pixels) {
            red += ColorMath.red(pixel)
            green += ColorMath.green(pixel)
            blue += ColorMath.blue(pixel)
        }
        val count = pixels.size
        return ColorMath.rgb((red / count).toInt(), (green / count).toInt(), (blue / count).toInt())
    }

    /** How far apart two hues are around the circle, 0 to 180 degrees. */
    private fun hueDistance(a: Float, b: Float): Float {
        val d = abs(a - b).mod(FULL_CIRCLE)
        return minOf(d, FULL_CIRCLE - d)
    }
}
