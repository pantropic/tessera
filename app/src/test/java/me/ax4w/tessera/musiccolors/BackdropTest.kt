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

    private fun plan(seed: Long) = BackdropPlan.of(SeededRandom(seed))

    /** The same song always gets the same background. */
    @Test
    fun theSameSeedGivesTheSamePlan() {
        assertEquals(plan(99L), plan(99L))
    }

    @Test
    fun differentSeedsGiveDifferentPlans() {
        assertTrue(plan(1L) != plan(2L))
    }

    /** Pools in every cover color, spread from the top of the screen to the bottom. */
    @Test
    fun poolsShowEveryCoverColorDownTheScreen() {
        for (seed in 0L..20L) {
            val pools = plan(seed).pools
            assertEquals(setOf(0, 1, 2), pools.map { it.accent }.toSet())
            assertTrue(pools.all { it.x in 0f..1f && it.y in -0.1f..1f && it.radius > 0.5f })
            assertTrue(pools.first().y < 0.2f && pools.last().y > 0.75f)
        }
    }

    /** The background matches the tiles: the same palette the theme makes from the cover. */
    @Test
    fun colorsComeFromTheCoversPalette() {
        for (dark in listOf(false, true)) {
            val palette = SeedColors.palette(listOf(blue, red, green), dark, shadeMissing = true)
            val colors = BackdropColors.of(listOf(blue, red, green), dark)
            assertEquals(palette.background, colors.background)
            assertEquals(listOf(palette.primary, palette.secondary, palette.tertiary), colors.accents)
        }
    }

    /** A soft accent lies between the background and its accent, so soft pools recede. */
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
    fun aPoolTakesItsAccentOrItsSoftVersion() {
        val colors = BackdropColors.of(listOf(blue, red, green), dark = true)
        val pool = GlowPool(0.5f, 0.5f, 0.6f, accent = 1, soft = false)
        assertEquals(colors.accents[1], colors.of(pool))
        assertEquals(colors.softAccents[1], colors.of(pool.copy(soft = true)))
    }
}
