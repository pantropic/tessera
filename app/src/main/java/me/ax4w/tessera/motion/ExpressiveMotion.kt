// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.motion

import kotlin.math.exp
import kotlin.math.min

/*
 * Expressive motion: an opt-in layer of springier, bouncier animations on top of the Material
 * motion scheme Tessera uses everywhere. One intensity drives every effect (so the setting stays a
 * single slider) and each effect can be turned off on its own. Pure, so the numbers are unit-tested;
 * the composables that apply them live in ExpressiveMotionUi.kt.
 */

/**
 * How much bounce expressive motion adds, from barely there to rubbery. Stored by [name], so never
 * rename the entries; their order is the slider's.
 *
 * @property dampingRatio damping of the effects' springs: lower overshoots further and wobbles longer
 *   (1 would not overshoot at all; the Material expressive scheme uses 0.6 to 0.9).
 * @property amplitude how large the effects are (how far a live tile grows, how deep a press goes),
 *   relative to [Lively].
 */
enum class MotionIntensity(val dampingRatio: Float, val amplitude: Float) {
    /** A hint of overshoot. */
    Gentle(dampingRatio = 0.7f, amplitude = 0.6f),

    /** Clearly springy without getting in the way; the default. */
    Lively(dampingRatio = 0.55f, amplitude = 1f),

    /** Bounces you notice. */
    Bouncy(dampingRatio = 0.42f, amplitude = 1.4f),

    /** Rubbery and playful. */
    Wild(dampingRatio = 0.3f, amplitude = 1.8f),
    ;

    companion object {
        /** The intensity a fresh install starts with. */
        val Default = Lively

        /** The intensity stored as [name], or [Default] if [name] is null or unknown. */
        fun fromName(name: String?): MotionIntensity = entries.firstOrNull { it.name == name } ?: Default

        /** The intensity at slider position [index], clamped to the ends. */
        fun atIndex(index: Int): MotionIntensity = entries[index.coerceIn(0, entries.lastIndex)]
    }
}

/**
 * The places expressive motion reaches; each has its own switch in settings. Stored by [name] in the
 * set of turned-off effects, so never rename the entries. An effect added later starts out on.
 */
enum class ExpressiveEffect {
    /** Live tiles grow a little while they show a live face, and faces pop in. */
    LiveTiles,

    /** A folder's panel springs open and its apps pop in one after the other. */
    Folders,

    /** The app list stretches under the finger when pulled down at its top and springs back. */
    PullToSearch,

    /** Tiles squish when pressed and bounce into place when moved, resized or reshaped. */
    Tiles,

    /** Tiles spring in, in a wave from the top, when the start screen comes back into view (unlock, return home). */
    HomeEntrance,
    ;

    companion object {
        /** The effects named in [names]; names this build does not know are skipped. */
        fun decodeAll(names: Set<String>): Set<ExpressiveEffect> = entries.filterTo(mutableSetOf()) { it.name in names }

        /** [effects] as stored names. */
        fun encodeAll(effects: Set<ExpressiveEffect>): Set<String> = effects.mapTo(mutableSetOf()) { it.name }
    }
}

/**
 * The user's expressive motion choice.
 *
 * @property enabled the master switch; off keeps Tessera on its standard motion.
 * @property intensity how bouncy every effect is.
 * @property turnedOff effects the user switched off while expressive motion is on.
 */
data class ExpressiveMotion(
    val enabled: Boolean = false,
    val intensity: MotionIntensity = MotionIntensity.Default,
    val turnedOff: Set<ExpressiveEffect> = emptySet(),
) {
    /** Whether [effect] animates expressively. */
    fun isOn(effect: ExpressiveEffect): Boolean = enabled && effect !in turnedOff

    /** The intensity [effect] animates with, or null when it keeps the standard motion. */
    fun intensityFor(effect: ExpressiveEffect): MotionIntensity? = intensity.takeIf { isOn(effect) }

    /** How many effects are on (0 while the master switch is off). */
    val activeCount: Int get() = if (enabled) ExpressiveEffect.entries.count { it !in turnedOff } else 0
}

/** Share of its shorter side a live tile grows by at [MotionIntensity.Lively]. */
private const val LIVE_GROW_FRACTION = 0.04f

/**
 * The scale a tile grows to while it shows a live face: a few percent, more with more [intensity],
 * but never more than [maxGrowPx] on each side, so big tiles don't reach into their neighbors.
 *
 * @param tileSidePx the tile's shorter side, in pixels.
 * @param maxGrowPx the most the tile may grow past each edge, in pixels (half the grid's gap).
 */
fun liveTileScale(intensity: MotionIntensity, tileSidePx: Float, maxGrowPx: Float): Float {
    if (tileSidePx <= 0f) return 1f
    val fraction = LIVE_GROW_FRACTION * intensity.amplitude
    return 1f + min(fraction, 2f * maxGrowPx.coerceAtLeast(0f) / tileSidePx)
}

/** How much a pressed tile shrinks at [MotionIntensity.Lively], as a share of its size. */
private const val PRESS_DEPTH = 0.07f

/** The scale a pressed tile squishes to: deeper than the standard press, more with more [intensity]. */
fun pressedTileScale(intensity: MotionIntensity): Float = 1f - PRESS_DEPTH * intensity.amplitude

/** How much smaller a live face starts as it pops in, at [MotionIntensity.Lively]. */
private const val FACE_POP_DEPTH = 0.12f

/** The scale a live face starts from as it pops in, before springing to full size. */
fun faceEnterScale(intensity: MotionIntensity): Float = 1f - FACE_POP_DEPTH * intensity.amplitude

/** How small an app in a folder's panel starts as it pops in, at [MotionIntensity.Lively]. */
private const val FOLDER_POP_DEPTH = 0.35f

/** The scale an app in an opening folder starts from before springing to full size. */
fun folderAppEnterScale(intensity: MotionIntensity): Float = (1f - FOLDER_POP_DEPTH * intensity.amplitude).coerceAtLeast(0.2f)

/** Delay between two apps popping in, so an opening folder fills like a wave. */
private const val FOLDER_POP_STAGGER_MS = 15L

/** The most apps that wait for the one before them; the rest pop in together, so big folders don't drag on. */
private const val FOLDER_POP_MAX_STAGGERED = 8

/** How long the app at [index] in an opening folder waits before it pops in, in milliseconds. */
fun folderAppEnterDelayMillis(index: Int): Long = index.coerceIn(0, FOLDER_POP_MAX_STAGGERED) * FOLDER_POP_STAGGER_MS

/** Least damping of a folder's spring, where it still settles after one clear overshoot. */
private const val FOLDER_MIN_DAMPING = 0.3f

/** How much of an intensity's damping a folder's spring adds to [FOLDER_MIN_DAMPING]. */
private const val FOLDER_DAMPING_SHARE = 0.5f

/**
 * Damping of an opening folder's spring: it opens past its size and settles back in one bounce
 * rather than wobbling, so even [MotionIntensity.Wild] stays brisk (0.45, about 20 % overshoot;
 * [MotionIntensity.Gentle] 0.65, about 7 %).
 */
fun folderDampingRatio(intensity: MotionIntensity): Float = FOLDER_MIN_DAMPING + FOLDER_DAMPING_SHARE * intensity.dampingRatio

/** Share of the list's pull the search bar stretches by. */
private const val SEARCH_STRETCH_SHARE = 0.6f

/** The most the search bar squashes on a rebound, as a share of its height. */
private const val SEARCH_SQUASH_LIMIT = 0.15f

/**
 * How much taller the search bar is drawn while the list below it is [stretchPx] away from its
 * place: it grows with a pull, and shrinks a little (at most [SEARCH_SQUASH_LIMIT] of [barHeightPx])
 * while a bouncy release overshoots upwards.
 */
fun searchBarStretch(stretchPx: Float, barHeightPx: Float): Float =
    (stretchPx * SEARCH_STRETCH_SHARE).coerceAtLeast(-SEARCH_SQUASH_LIMIT * barHeightPx.coerceAtLeast(0f))

/**
 * How far the app list follows a finger that pulled [pulledPx] past the list's top: one to one at
 * first, then ever more resistant, never further than [limitPx] (a rubber band).
 */
fun rubberBand(pulledPx: Float, limitPx: Float): Float {
    if (pulledPx <= 0f || limitPx <= 0f) return 0f
    return limitPx * (1f - exp(-pulledPx / limitPx))
}

/** How much smaller a tile starts as it springs in on the way home, at [MotionIntensity.Lively]. */
private const val ENTRANCE_DEPTH = 0.25f

/** The scale a tile starts from as it springs in when the start screen comes back into view. */
fun homeEntranceStartScale(intensity: MotionIntensity): Float = (1f - ENTRANCE_DEPTH * intensity.amplitude).coerceAtLeast(0.3f)

/** How far below its place a tile starts as it springs in, in dp at [MotionIntensity.Lively]. */
private const val ENTRANCE_RISE_DP = 24f

/** How far below its place (in dp) a tile starts as it springs in: it rises as it grows. */
fun homeEntranceRiseDp(intensity: MotionIntensity): Float = ENTRANCE_RISE_DP * intensity.amplitude

/** Delay between two diagonals of the entrance's wave. */
private const val ENTRANCE_STAGGER_MS = 30L

/** The most diagonals that wait for the one before them; tiles further down come in with the last, so tall screens don't drag on. */
private const val ENTRANCE_MAX_STAGGERED = 8

/**
 * How long a tile waits before it springs in, in milliseconds: tiles enter in diagonal waves from the
 * top-start corner of what's on screen, [row] rows below the top visible row and [column] columns in.
 * Rows above the screen go first.
 */
fun homeEntranceDelayMillis(row: Int, column: Int): Long =
    (row.coerceAtLeast(0) + column.coerceAtLeast(0)).coerceAtMost(ENTRANCE_MAX_STAGGERED) * ENTRANCE_STAGGER_MS

/** The longest [homeEntranceDelayMillis] any tile waits. */
val HOME_ENTRANCE_LONGEST_DELAY_MS: Long = ENTRANCE_MAX_STAGGERED * ENTRANCE_STAGGER_MS

/** How long a tile takes to fade in once its turn comes. Shorter than its spring, so it is solid while it bounces. */
private const val ENTRANCE_FADE_MS = 150f

/** A tile's opacity [sinceTurnMillis] after its turn came (negative while it still waits): invisible, then a quick fade. */
fun homeEntranceAlpha(sinceTurnMillis: Float): Float = (sinceTurnMillis / ENTRANCE_FADE_MS).coerceIn(0f, 1f)
