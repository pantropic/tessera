// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.musiccolors

import me.ax4w.tessera.colorthemes.ColorMath
import me.ax4w.tessera.colorthemes.SeedColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests planning a song's background and its colors. */
class BackdropTest {

    private val blue = 0xFF3A7BD5.toInt()
    private val red = 0xFFD0312D.toInt()
    private val green = 0xFF2E9E4F.toInt()

    private fun plan(mood: CoverMood, seed: Long) = BackdropPlan.of(mood, SeededRandom(seed))

    /** The same song always gets the same background. */
    @Test
    fun theSameSeedGivesTheSamePlan() {
        assertEquals(plan(CoverMood.Between, 99L), plan(CoverMood.Between, 99L))
    }

    private fun styleCounts(mood: CoverMood) = (0L until 400L).groupingBy { plan(mood, it).style }.eachCount()

    /** Calm covers lean toward the soft glow, yet shapes still show up: the mood tilts, it doesn't decide. */
    @Test
    fun aCalmCoverMostlyGetsASoftGlow() {
        val counts = styleCounts(CoverMood.Calm)
        assertTrue(counts.getValue(BackdropStyle.Glow) > 2 * counts.getValue(BackdropStyle.Shapes))
    }

    @Test
    fun aVividCoverMostlyGetsShapes() {
        val counts = styleCounts(CoverMood.Vivid)
        assertTrue(counts.getValue(BackdropStyle.Shapes) > 2 * counts.getValue(BackdropStyle.Glow))
    }

    /** In between, every style is about as likely. */
    @Test
    fun inBetweenEveryStyleIsAsLikely() {
        val counts = styleCounts(CoverMood.Between)
        assertEquals(BackdropStyle.entries.toSet(), counts.keys)
        assertTrue(counts.values.all { it in 150..250 })
    }

    @Test
    fun aGlowIsMadeOfPoolsInEveryCoverColor() {
        val items = (0L..20L).map { plan(CoverMood.Calm, it) }.first { it.style == BackdropStyle.Glow }.items
        assertTrue(items.isNotEmpty())
        assertTrue(items.all { it.shape == BackdropShape.Glow })
        assertEquals(setOf(0, 1, 2), items.map { it.accent }.toSet())
    }

    /** Shapes use Material outlines only, take turns with the cover colors and stay roughly on screen. */
    @Test
    fun shapesAreMaterialShapesSpreadDownTheScreen() {
        for (seed in 0L..20L) {
            val items = plan(CoverMood.Vivid, seed).takeIf { it.style == BackdropStyle.Shapes }?.items ?: continue
            assertTrue(items.none { it.shape == BackdropShape.Glow })
            assertEquals(setOf(0, 1, 2), items.map { it.accent }.toSet())
            assertTrue(items.all { it.x in -0.2f..1.2f && it.y in -0.1f..1.1f && it.radius > 0f })
            assertTrue(items.zipWithNext().all { (a, b) -> a.y < b.y })
        }
    }

    /** The background matches the tiles: the same palette the theme makes from the cover. */
    @Test
    fun colorsComeFromTheCoversPalette() {
        for (dark in listOf(false, true)) {
            val palette = SeedColors.palette(listOf(blue, red, green), dark)
            val colors = BackdropColors.of(listOf(blue, red, green), dark)
            assertEquals(palette.background, colors.background)
            assertEquals(listOf(palette.primary, palette.secondary, palette.tertiary), colors.accents)
        }
    }

    /** A soft accent lies between the background and its accent, so soft shapes recede. */
    @Test
    fun softAccentsLieBetweenBackgroundAndAccent() {
        for (dark in listOf(false, true)) {
            val colors = BackdropColors.of(listOf(blue, red, green), dark)
            colors.accents.zip(colors.softAccents).forEach { (accent, soft) ->
                val background = ColorMath.luminance(colors.background)
                val low = minOf(background, ColorMath.luminance(accent))
                val high = maxOf(background, ColorMath.luminance(accent))
                assertTrue(ColorMath.luminance(soft) in low..high)
            }
        }
    }

    @Test
    fun anItemTakesItsAccentOrItsSoftVersion() {
        val colors = BackdropColors.of(listOf(blue, red, green), dark = true)
        val item = BackdropItem(BackdropShape.Circle, 0.5f, 0.5f, 0.2f, 0f, accent = 1, soft = false)
        assertEquals(colors.accents[1], colors.of(item))
        assertEquals(colors.softAccents[1], colors.of(item.copy(soft = true)))
    }
}
