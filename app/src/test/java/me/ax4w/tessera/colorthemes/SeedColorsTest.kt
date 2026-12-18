// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.colorthemes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests making themes from seed colors and finding a photo's main colors. */
class SeedColorsTest {

    private val blue = 0xFF3A7BD5.toInt()
    private val red = 0xFFD0312D.toInt()
    private val green = 0xFF2E9E4F.toInt()
    private val grey = 0xFF808080.toInt()

    private fun palettes(seeds: List<Int>) = listOf(SeedColors.palette(seeds, dark = false), SeedColors.palette(seeds, dark = true))

    private fun hueDistance(a: Int, b: Int): Float {
        val d = kotlin.math.abs(ColorMath.toHsv(a).hue - ColorMath.toHsv(b).hue).mod(360f)
        return minOf(d, 360f - d)
    }

    /** The picked color stays recognizable: the accent keeps its hue in both variants. */
    @Test
    fun theAccentKeepsTheSeedsHue() {
        for (palette in palettes(listOf(blue))) {
            assertTrue(hueDistance(palette.primary, blue) < 2f)
        }
    }

    /** One seed still gives three tile colors that tell tiles apart, also for a grey seed. */
    @Test
    fun oneSeedGivesThreeDifferentTileColors() {
        for (seed in listOf(blue, grey)) {
            for (palette in palettes(listOf(seed))) {
                assertEquals("$seed", 3, setOf(palette.primary, palette.secondary, palette.tertiary).size)
            }
        }
    }

    /** Given seeds become the tile colors in order. */
    @Test
    fun seedsBecomeTheTileColorsInOrder() {
        val palette = SeedColors.palette(listOf(blue, red, green), dark = true)
        assertTrue(hueDistance(palette.primary, blue) < 2f)
        assertTrue(hueDistance(palette.secondary, red) < 2f)
        assertTrue(hueDistance(palette.tertiary, green) < 2f)
    }

    /** The light variant is light and the dark one dark, so they follow the light/dark setting. */
    @Test
    fun variantsMatchTheirNames() {
        for (seed in listOf(blue, red, grey, ColorMath.WHITE, ColorMath.BLACK)) {
            assertFalse(SeedColors.palette(listOf(seed), dark = false).deriveScheme().isDark)
            assertTrue(SeedColors.palette(listOf(seed), dark = true).deriveScheme().isDark)
        }
    }

    /** Text reaches WCAG AA on the background and on every tile color, whatever the seed. */
    @Test
    fun textIsReadableOnEveryTile() {
        val seeds = listOf(blue, red, green, grey, 0xFFFFEB3B.toInt(), ColorMath.WHITE, ColorMath.BLACK)
        for (seed in seeds) {
            for (palette in palettes(listOf(seed))) {
                val scheme = palette.deriveScheme()
                assertTrue(ColorMath.contrast(scheme.onBackground, scheme.background) >= 4.5)
                for (accent in listOf(scheme.primary, scheme.secondary, scheme.tertiary)) {
                    assertTrue(ColorMath.contrast(accent.onContainer, accent.container) >= 4.5)
                }
            }
        }
    }

    /** A grey seed has no hue, so the neutrals stay plain grey rather than picking up red (hue 0). */
    @Test
    fun aGreySeedGivesPlainGreyNeutrals() {
        val palette = SeedColors.palette(listOf(grey), dark = true)
        for (color in listOf(palette.background, palette.text, palette.mutedText)) {
            assertEquals(0f, ColorMath.toHsv(color).saturation)
        }
    }

    /** The color a photo shows most comes first; a smaller but clear second color follows. */
    @Test
    fun aPhotosMainColorsComeMostPresentFirst() {
        val pixels = IntArray(70) { blue } + IntArray(30) { red }
        val seeds = SeedColors.fromPixels(pixels)
        assertEquals(2, seeds.size)
        assertTrue(hueDistance(seeds[0], blue) < 5f)
        assertTrue(hueDistance(seeds[1], red) < 5f)
    }

    /** Close shades count as one color, so the tiles don't get three near-identical blues. */
    @Test
    fun closeShadesAreOneColor() {
        val pixels = IntArray(50) { blue } + IntArray(50) { 0xFF3A86D5.toInt() }
        assertEquals(1, SeedColors.fromPixels(pixels).size)
    }

    /** White, black and grey pixels are background, not color; a speck of color doesn't count either. */
    @Test
    fun dullPixelsAndSpecksDontCount() {
        val pixels = IntArray(500) { ColorMath.WHITE } + IntArray(500) { grey } + IntArray(100) { green } + IntArray(1) { red }
        val seeds = SeedColors.fromPixels(pixels)
        assertEquals(1, seeds.size)
        assertTrue(hueDistance(seeds[0], green) < 5f)
    }

    /** A photo without any color still gives a theme: its average grey. */
    @Test
    fun aColorlessPhotoGivesItsAverageGrey() {
        val seeds = SeedColors.fromPixels(IntArray(10) { ColorMath.WHITE } + IntArray(10) { ColorMath.BLACK })
        assertEquals(listOf(ColorMath.rgb(127, 127, 127)), seeds)
    }

    @Test
    fun anEmptyPhotoGivesNoColors() {
        assertTrue(SeedColors.fromPixels(IntArray(0)).isEmpty())
    }

    /** A black-and-white photo with a few tinted spots (lips, a reflection) makes a grey theme, not a pink one. */
    @Test
    fun aFewColorfulSpotsDontColorABlackAndWhitePhoto() {
        val darkGrey = 0xFF303030.toInt()
        val lightGrey = 0xFFB0B0B0.toInt()
        val pink = 0xFFD08090.toInt()
        val photo = IntArray(1_000) { i ->
            if (i < 10) {
                pink
            } else if (i % 2 == 0) {
                darkGrey
            } else {
                lightGrey
            }
        }
        val seeds = SeedColors.fromPixels(photo)
        assertEquals(1, seeds.size)
        assertTrue(ColorMath.toHsv(seeds.single()).saturation < 0.12f)
        val palette = SeedColors.palette(seeds, dark = true)
        for (accent in listOf(palette.primary, palette.secondary, palette.tertiary)) {
            assertEquals(0f, ColorMath.toHsv(accent).saturation)
        }
    }

    /** A cover with one color keeps to it: the other tile colors are shades of its hue, not new hues. */
    @Test
    fun shadingMissingAccentsKeepsTheSeedsHue() {
        for (dark in listOf(false, true)) {
            val palette = SeedColors.palette(listOf(blue), dark, shadeMissing = true)
            val accents = listOf(palette.primary, palette.secondary, palette.tertiary)
            assertTrue(accents.all { hueDistance(it, blue) < 2f })
            assertEquals(3, accents.map { ColorMath.toHsv(it).value }.toSet().size)
        }
    }
}
