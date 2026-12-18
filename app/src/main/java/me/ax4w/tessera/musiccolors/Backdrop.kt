// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.musiccolors

import me.ax4w.tessera.colorthemes.ColorMath
import me.ax4w.tessera.colorthemes.SeedColors

/**
 * One soft, round pool of color in a background, fading out at its edge, placed relative to the screen so
 * the same plan fits every screen size.
 *
 * @property x where its center is, as a share of the width.
 * @property y where its center is, as a share of the height.
 * @property radius how far it reaches, as a share of the width.
 * @property accent which of the three cover colors it takes, 0 to 2.
 * @property soft whether it takes that color's softer version, closer to the background.
 */
data class GlowPool(val x: Float, val y: Float, val radius: Float, val accent: Int, val soft: Boolean)

/**
 * The whole background of one song: pools of the cover's colors over the background color, back to front.
 *
 * Only this soft glow for now: Material shapes and a mosaic were tried and dropped, and any style that
 * comes back must stay calm behind tiles with any colors, light and dark, since there is no picker.
 */
data class BackdropPlan(val pools: List<GlowPool>) {

    companion object {
        /** How many pools a background has. */
        private const val POOLS = 6

        /** Smallest and largest pool radius, as a share of the width. */
        private const val RADIUS_MIN = 0.55f
        private const val RADIUS_MAX = 1.05f

        /** How far a pool may wander up from its even spot down the screen, as a share of the height. */
        private const val DRIFT_UP = 0.04f

        /** How far a pool may wander down from its even spot, as a share of the height; more than up, so the bottom fills too. */
        private const val DRIFT_DOWN = 0.16f

        /** The pools' colors in order, as (accent, soft): every cover color shows, the first one twice. */
        private val POOL_COLORS = listOf(0 to false, 1 to true, 1 to false, 2 to false, 0 to true, 0 to false)

        /** The background laid out by [random] (seeded by the song): pools spread from top to bottom, each a little off its even spot. */
        fun of(random: SeededRandom): BackdropPlan = BackdropPlan(
            POOL_COLORS.mapIndexed { index, (accent, soft) ->
                GlowPool(
                    x = random.nextFloat(),
                    y = index.toFloat() / POOLS + random.nextFloat(-DRIFT_UP, DRIFT_DOWN),
                    radius = random.nextFloat(RADIUS_MIN, RADIUS_MAX),
                    accent = accent,
                    soft = soft,
                )
            },
        )
    }
}

/**
 * The colors a background is drawn in: the cover's palette for light or dark ([SeedColors.palette], missing
 * colors as shades of the first), so it matches the tiles when they follow the cover too, plus a softer
 * version of each accent.
 *
 * @property background behind everything.
 * @property accents the three cover colors.
 * @property softAccents each cover color moved toward [background].
 */
data class BackdropColors(val background: Int, val accents: List<Int>, val softAccents: List<Int>) {

    /** The color [pool] is drawn in. */
    fun of(pool: GlowPool): Int = (if (pool.soft) softAccents else accents)[pool.accent.coerceIn(accents.indices)]

    companion object {
        /** How far a soft accent stays from the background, toward its accent: a little under halfway. */
        private const val SOFT_SHARE = 0.45f

        /** The colors for [coverColors] (from [SeedColors.fromPixels]) in a light or [dark] Tessera. */
        fun of(coverColors: List<Int>, dark: Boolean): BackdropColors {
            val palette = SeedColors.palette(coverColors, dark, shadeMissing = true)
            val accents = listOf(palette.primary, palette.secondary, palette.tertiary)
            return BackdropColors(
                background = palette.background,
                accents = accents,
                softAccents = accents.map { ColorMath.blend(palette.background, it, SOFT_SHARE) },
            )
        }
    }
}
