// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.musiccolors

import me.ax4w.tessera.colorthemes.ColorMath
import me.ax4w.tessera.colorthemes.SeedColors

/**
 * A kind of background drawn behind the tiles while music plays, and the [mood] of cover it suits best. The
 * song picks one, leaning toward those that suit its cover ([BackdropPlan.of]); there is no setting for it.
 *
 * Every style must stay calm enough behind tiles with any colors, light and dark: nobody can switch away
 * from one that doesn't.
 */
enum class BackdropStyle(val mood: CoverMood) {
    /** Large, soft pools of the cover's colors. */
    Glow(CoverMood.Calm),

    /** Big Material shapes (cookies, clovers, pills) in the cover's colors, cut off at the edges. */
    Shapes(CoverMood.Vivid),
    ;

    /**
     * How likely this style is for a cover of [mood], against the others: [SUITING_WEIGHT] times as likely
     * when it suits the mood, even for [CoverMood.Between]. Never zero, so every style shows up with every
     * kind of cover: most covers lean one way, and a mood that decided alone gave them all the same style.
     */
    fun weight(mood: CoverMood): Int = if (mood == this.mood) SUITING_WEIGHT else 1

    private companion object {
        /** How much more likely a style is when it suits the cover's mood. */
        const val SUITING_WEIGHT = 3
    }
}

/** The outline of one [BackdropItem]. All but [Glow] and [Pill] are Material shapes. */
enum class BackdropShape {
    /** A soft, round pool of color that fades out at its edge. */
    Glow,
    Circle,
    Cookie4,
    Cookie6,
    Cookie9,
    Cookie12,
    Clover4,
    Sunny,
    Flower,
    Puffy,
    SoftBurst,

    /** A rounded bar twice as long as it is thick. */
    Pill,
}

/**
 * One shape of a background, placed relative to the screen so the same plan fits every screen size.
 *
 * @property shape its outline.
 * @property x where its center is, as a share of the width (may lie outside 0 to 1: cut off at the edge).
 * @property y where its center is, as a share of the height (may lie outside 0 to 1).
 * @property radius half its size, as a share of the width.
 * @property rotation how far it is turned, in degrees.
 * @property accent which of the three cover colors it takes, 0 to 2.
 * @property soft whether it takes that color's softer version, closer to the background.
 */
data class BackdropItem(
    val shape: BackdropShape,
    val x: Float,
    val y: Float,
    val radius: Float,
    val rotation: Float,
    val accent: Int,
    val soft: Boolean,
)

/**
 * The whole background of one song: its [style] and the [items] drawn over the background color, back to
 * front.
 */
data class BackdropPlan(val style: BackdropStyle, val items: List<BackdropItem>) {

    companion object {
        /** How many pools of color a [BackdropStyle.Glow] background has. */
        private const val GLOW_POOLS = 6

        /** Smallest and largest pool radius, as a share of the width. */
        private const val GLOW_RADIUS_MIN = 0.55f
        private const val GLOW_RADIUS_MAX = 1.05f

        /** How far a pool may wander up from its even spot down the screen, as a share of the height. */
        private const val GLOW_DRIFT_UP = 0.04f

        /** How far a pool may wander down from its even spot, as a share of the height; more than up, so the bottom fills too. */
        private const val GLOW_DRIFT_DOWN = 0.16f

        /** The pools' colors in order, as (accent, soft): every cover color shows, the first one twice. */
        private val GLOW_COLORS = listOf(0 to false, 1 to true, 1 to false, 2 to false, 0 to true, 0 to false)

        /** How many shapes a [BackdropStyle.Shapes] background has. */
        private const val SHAPE_COUNT = 7

        /** Smallest and largest shape radius, as a share of the width. */
        private const val SHAPE_RADIUS_MIN = 0.18f
        private const val SHAPE_RADIUS_MAX = 0.48f

        /** How far past each side a shape's center may lie, as a share of the width: shapes get cut off. */
        private const val SHAPE_OVERHANG = 0.1f

        /** How far a shape may wander from its even spot down the screen, as a share of the height. */
        private const val SHAPE_DRIFT = 0.12f

        /** The Material shapes a [BackdropStyle.Shapes] background picks from. */
        private val SHAPE_OUTLINES = BackdropShape.entries - BackdropShape.Glow

        /** A full turn, in degrees. */
        private const val FULL_TURN = 360f

        /**
         * The background for a cover of [mood], from [random] (seeded by the song): first the style, leaning
         * toward those that suit the mood ([BackdropStyle.weight]), then where everything goes.
         */
        fun of(mood: CoverMood, random: SeededRandom): BackdropPlan {
            val style = random.pickWeighted(BackdropStyle.entries) { it.weight(mood) }
            val items = when (style) {
                BackdropStyle.Glow -> glow(random)
                BackdropStyle.Shapes -> shapes(random)
            }
            return BackdropPlan(style, items)
        }

        /** Pools of color spread from top to bottom, each a little off its even spot. */
        private fun glow(random: SeededRandom): List<BackdropItem> = GLOW_COLORS.mapIndexed { index, (accent, soft) ->
            BackdropItem(
                shape = BackdropShape.Glow,
                x = random.nextFloat(),
                y = index.toFloat() / GLOW_POOLS + random.nextFloat(-GLOW_DRIFT_UP, GLOW_DRIFT_DOWN),
                radius = random.nextFloat(GLOW_RADIUS_MIN, GLOW_RADIUS_MAX),
                rotation = 0f,
                accent = accent,
                soft = soft,
            )
        }

        /**
         * Shapes spread from top to bottom, every other one soft, the cover colors taking turns, each placed
         * anywhere across (some cut off at the edges) and turned any way.
         */
        private fun shapes(random: SeededRandom): List<BackdropItem> = List(SHAPE_COUNT) { index ->
            BackdropItem(
                shape = random.pick(SHAPE_OUTLINES),
                x = random.nextFloat(-SHAPE_OVERHANG, 1f + SHAPE_OVERHANG),
                y = (index + 0.5f) / SHAPE_COUNT + random.nextFloat(-SHAPE_DRIFT / 2, SHAPE_DRIFT / 2),
                radius = random.nextFloat(SHAPE_RADIUS_MIN, SHAPE_RADIUS_MAX),
                rotation = random.nextFloat(0f, FULL_TURN),
                accent = index % SeedColors.ACCENTS,
                soft = index % 2 == 1,
            )
        }
    }
}

/**
 * The colors a background is drawn in: the cover's palette for light or dark ([SeedColors.palette]), so it
 * matches the tiles when they follow the cover too, plus a softer version of each accent.
 *
 * @property background behind everything.
 * @property accents the three cover colors.
 * @property softAccents each cover color moved toward [background].
 */
data class BackdropColors(val background: Int, val accents: List<Int>, val softAccents: List<Int>) {

    /** The color [item] is drawn in. */
    fun of(item: BackdropItem): Int = (if (item.soft) softAccents else accents)[item.accent.coerceIn(accents.indices)]

    companion object {
        /** How far a soft accent stays from the background, toward its accent: a little under halfway. */
        private const val SOFT_SHARE = 0.45f

        /** The colors for [coverColors] (from [SeedColors.fromPixels]) in a light or [dark] Tessera. */
        fun of(coverColors: List<Int>, dark: Boolean): BackdropColors {
            val palette = SeedColors.palette(coverColors, dark)
            val accents = listOf(palette.primary, palette.secondary, palette.tertiary)
            return BackdropColors(
                background = palette.background,
                accents = accents,
                softAccents = accents.map { ColorMath.blend(palette.background, it, SOFT_SHARE) },
            )
        }
    }
}
