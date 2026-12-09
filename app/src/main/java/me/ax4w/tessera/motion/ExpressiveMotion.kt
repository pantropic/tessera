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
 * The places expressive motion reaches; each has its own switch in settings. Stored by [name], so never
 * rename the entries. An effect added later starts out on, unless it is [onByDefault] false.
 *
 * @property onByDefault whether the effect is on until the user switches it off (stored in the set of
 *   turned-off effects); false for one the user opts into (stored in the set of turned-on effects), such as
 *   [OpenApps], which makes every launch wait for it.
 */
enum class ExpressiveEffect(val onByDefault: Boolean = true) {
    /** Live tiles grow a little while they show a live face, and faces pop in. */
    LiveTiles,

    /** A folder's panel springs open and its apps pop in one after the other. */
    Folders,

    /** The app list stretches under the finger when pulled down at its top and springs back. */
    PullToSearch,

    /** Tiles squish when pressed and bounce into place when moved, resized or reshaped. */
    Tiles,

    /**
     * Tiles spring in when the start screen comes back into view (unlock, return home), in a wave from the
     * chosen [WaveOrigin].
     */
    HomeEntrance,

    /** Before an app opens from a tile, the other tiles shrink away around it while it grows. Delays launches, so opt-in. */
    OpenApps(onByDefault = false),

    /** The app list's letter slider: letters bulge out in a wave around the thumb as it slides. */
    LetterSlider,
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
 * @property enabled the master switch; off keeps Tessera on its standard motion. Off here, for screens
 *   outside the launcher and previews; the stored setting defaults to on (`LauncherSettings`).
 * @property intensity how bouncy every effect is.
 * @property turnedOff effects on by default ([ExpressiveEffect.onByDefault]) that the user switched off.
 * @property turnedOn effects off by default that the user switched on.
 * @property openAppsDelayMillis how long [ExpressiveEffect.OpenApps] holds a launch while the tiles leave,
 *   one of [OPEN_APPS_DELAY_RANGE_MS] in steps of [OPEN_APPS_DELAY_STEP_MS].
 * @property waveOrigin where the tiles of [ExpressiveEffect.OpenApps] and [ExpressiveEffect.HomeEntrance]
 *   start moving from.
 */
data class ExpressiveMotion(
    val enabled: Boolean = false,
    val intensity: MotionIntensity = MotionIntensity.Default,
    val turnedOff: Set<ExpressiveEffect> = emptySet(),
    val turnedOn: Set<ExpressiveEffect> = emptySet(),
    val openAppsDelayMillis: Int = DEFAULT_OPEN_APPS_DELAY_MS,
    val waveOrigin: WaveOrigin = WaveOrigin.Default,
) {
    /** Whether [effect] animates expressively. */
    fun isOn(effect: ExpressiveEffect): Boolean = enabled && isChosen(effect)

    /** Whether [effect]'s own switch is on, whatever the master switch says. */
    private fun isChosen(effect: ExpressiveEffect): Boolean =
        if (effect.onByDefault) effect !in turnedOff else effect in turnedOn

    /** The intensity [effect] animates with, or null when it keeps the standard motion. */
    fun intensityFor(effect: ExpressiveEffect): MotionIntensity? = intensity.takeIf { isOn(effect) }

    /** How many effects are on (0 while the master switch is off). */
    val activeCount: Int get() = if (enabled) ExpressiveEffect.entries.count(::isChosen) else 0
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

/** Delay between two steps of the entrance's wave ([TileWave.step]). */
private const val ENTRANCE_STAGGER_MS = 30L

/** The most steps that wait for the one before them; tiles further away come in with the last, so tall screens don't drag on. */
private const val ENTRANCE_MAX_STAGGERED = 8

/**
 * How long a tile [step]s into the entrance's wave ([TileWave.step]) waits before it springs in, in
 * milliseconds: the first step at once, then one after the other.
 */
fun homeEntranceDelayMillis(step: Int): Long = step.coerceIn(0, ENTRANCE_MAX_STAGGERED) * ENTRANCE_STAGGER_MS

/** The longest [homeEntranceDelayMillis] any tile waits. */
val HOME_ENTRANCE_LONGEST_DELAY_MS: Long = ENTRANCE_MAX_STAGGERED * ENTRANCE_STAGGER_MS

/**
 * Which way (along the y axis, in units of [homeEntranceRiseDp]) a tile starts away from its place as it
 * springs in with [wave]: below it for a wave from the top, so it rises, above it for a wave from the
 * bottom, so it drops; a wave spreading from a point only grows the tiles back around it.
 */
fun homeEntranceRiseDirection(wave: TileWave): Float = when (wave.origin) {
    WaveOrigin.TopStart, WaveOrigin.TopEnd -> 1f
    WaveOrigin.BottomStart, WaveOrigin.BottomEnd -> -1f
    WaveOrigin.Tile, WaveOrigin.Center -> 0f
}

/** How long a tile takes to fade in once its turn comes. Shorter than its spring, so it is solid while it bounces. */
private const val ENTRANCE_FADE_MS = 150f

/** A tile's opacity [sinceTurnMillis] after its turn came (negative while it still waits): invisible, then a quick fade. */
fun homeEntranceAlpha(sinceTurnMillis: Float): Float = (sinceTurnMillis / ENTRANCE_FADE_MS).coerceIn(0f, 1f)

/**
 * A tile's cells on the start grid: [rows] by [columns] cells from [row], [column]. Lets motion that
 * spreads from one tile tell how far away every other tile is.
 */
data class GridArea(val row: Int, val column: Int, val rows: Int = 1, val columns: Int = 1) {

    /**
     * Which ring around [origin] this area is in: 0 for [origin] itself, 1 for areas touching or overlapping
     * it, then one more for every row or column of cells between them (whichever gap is wider).
     */
    fun ringsTo(origin: GridArea): Int {
        if (this == origin) return 0
        val rowGap = maxOf(row - (origin.row + origin.rows), origin.row - (row + rows))
        val columnGap = maxOf(column - (origin.column + origin.columns), origin.column - (column + columns))
        return maxOf(rowGap, columnGap).coerceAtLeast(0) + 1
    }
}

/**
 * Where the start screen's tiles start moving from, as an app opens ([ExpressiveEffect.OpenApps]) and as they
 * come back ([ExpressiveEffect.HomeEntrance]). Stored by [name], so never rename the entries; their order is
 * the settings list's. Start and end follow the layout direction, like the grid's columns.
 */
enum class WaveOrigin {
    /** Ring by ring from the tile an app opens from or closes into; with no such tile (unlocking), [TopStart]. */
    Tile,

    /** Ring by ring from the middle of the screen. */
    Center,

    /** In diagonals from the top-start corner of the screen. */
    TopStart,

    /** In diagonals from the top-end corner of the screen. */
    TopEnd,

    /** In diagonals from the bottom-start corner of the screen. */
    BottomStart,

    /** In diagonals from the bottom-end corner of the screen. */
    BottomEnd,
    ;

    companion object {
        /** The origin a fresh install starts with: the tapped tile, as before the choice existed. */
        val Default = Tile

        /** The origin stored as [name], or [Default] if [name] is null or unknown. */
        fun fromName(name: String?): WaveOrigin = entries.firstOrNull { it.name == name } ?: Default
    }
}

/**
 * The start grid's rows on screen, [topRow] to [bottomRow] (no further than the last row with tiles), across
 * all [columns]. Waves from a corner or the center start on screen, not at the ends of the grid.
 */
data class VisibleGrid(val topRow: Int, val bottomRow: Int, val columns: Int)

/**
 * A wave of tiles moving over [view] from [chosen], one step after the other ([step]).
 *
 * @param chosen the user's choice; [WaveOrigin.Tile] without a [tile] becomes [WaveOrigin.TopStart].
 * @param tile the tile an app opens from or closes into, if any.
 */
class TileWave(chosen: WaveOrigin, private val tile: GridArea?, private val view: VisibleGrid) {
    /** Where the wave actually starts. */
    val origin: WaveOrigin = if (chosen == WaveOrigin.Tile && tile == null) WaveOrigin.TopStart else chosen

    /**
     * How many steps after the first the tile covering [area] moves: from a tile or the center, 0 for the
     * rings touching it and one more per ring ([GridArea.ringsTo]); from a corner, the rows plus columns of
     * cells between the corner and the tile's nearest cell. Tiles past the screen's edge on the corner's
     * side count as on it.
     */
    fun step(area: GridArea): Int = when (origin) {
        WaveOrigin.Tile -> rings(area, tile!!)
        WaveOrigin.Center -> rings(area, view.center())
        WaveOrigin.TopStart, WaveOrigin.TopEnd, WaveOrigin.BottomStart, WaveOrigin.BottomEnd -> {
            val top = origin == WaveOrigin.TopStart || origin == WaveOrigin.TopEnd
            val start = origin == WaveOrigin.TopStart || origin == WaveOrigin.BottomStart
            val rowsAway = if (top) area.row - view.topRow else view.bottomRow - (area.row + area.rows - 1)
            val columnsAway = if (start) area.column else view.columns - (area.column + area.columns)
            rowsAway.coerceAtLeast(0) + columnsAway.coerceAtLeast(0)
        }
    }

    /** The [step] of the tile furthest away on screen, always in one of the screen's corners. */
    fun longestStep(): Int {
        val lastColumn = view.columns - 1
        return maxOf(
            maxOf(step(GridArea(view.topRow, 0)), step(GridArea(view.topRow, lastColumn))),
            maxOf(step(GridArea(view.bottomRow, 0)), step(GridArea(view.bottomRow, lastColumn))),
        )
    }

    private fun rings(area: GridArea, origin: GridArea): Int = (area.ringsTo(origin) - 1).coerceAtLeast(0)
}

/** The middle of the screen's cells: one row or column where their count is odd, the middle two where it is even. */
private fun VisibleGrid.center(): GridArea {
    val rows = (bottomRow - topRow + 1).coerceAtLeast(1)
    return GridArea(
        row = topRow + (rows - 1) / 2,
        column = (columns - 1) / 2,
        rows = 2 - rows % 2,
        columns = 2 - columns % 2,
    )
}

/** How much the other tiles shrink as an app opens from a tile, at [MotionIntensity.Lively]. */
private const val LAUNCH_EXIT_DEPTH = 0.2f

/** The scale the other tiles shrink to (while they fade out) as an app opens from a tile. */
fun launchExitScale(intensity: MotionIntensity): Float = (1f - LAUNCH_EXIT_DEPTH * intensity.amplitude).coerceAtLeast(0.4f)

/** How much the tapped tile grows as its app opens, at [MotionIntensity.Lively]. */
private const val LAUNCH_GROW = 0.06f

/**
 * The scale the tapped tile grows to as its app opens; also where it starts when the start screen comes
 * back, so it settles from there as the other tiles return.
 */
fun launchGrowScale(intensity: MotionIntensity): Float = 1f + LAUNCH_GROW * intensity.amplitude

/** Delay between two steps of the tiles leaving as an app opens, while the wave has few of them. */
private const val LAUNCH_EXIT_STAGGER_MS = 25L

/** The most steps that wait for the one before them; a longer wave shares their time, since the launch must not wait long. */
private const val LAUNCH_EXIT_MAX_STAGGERED = 3

/** How long one tile takes to leave once its turn comes. */
private const val LAUNCH_EXIT_TILE_MS = 130f

/**
 * How long the tiles' exit lasts on its own timeline, in milliseconds. The launch actually waits the
 * user's [ExpressiveMotion.openAppsDelayMillis], which [launchExitTimeline] stretches this to.
 */
const val LAUNCH_EXIT_TOTAL_MS: Float = LAUNCH_EXIT_MAX_STAGGERED * LAUNCH_EXIT_STAGGER_MS + LAUNCH_EXIT_TILE_MS

/** The launch delays the user can choose for "Opening apps": a tenth of a second to half a second. */
val OPEN_APPS_DELAY_RANGE_MS = 100..500

/** Distance between two choosable launch delays: the slider's fixed points (0.1 s, 0.2 s, …). */
const val OPEN_APPS_DELAY_STEP_MS = 100

/** The launch delay until the user picks another, close to the exit's own length. */
const val DEFAULT_OPEN_APPS_DELAY_MS = 200

/**
 * A stored launch delay made valid: missing values take the default, others are put on the nearest
 * fixed point inside [OPEN_APPS_DELAY_RANGE_MS], so an old or hand-edited value never breaks launching.
 */
fun openAppsDelayMillis(stored: Int?): Int {
    if (stored == null) return DEFAULT_OPEN_APPS_DELAY_MS
    val snapped = ((stored + OPEN_APPS_DELAY_STEP_MS / 2) / OPEN_APPS_DELAY_STEP_MS) * OPEN_APPS_DELAY_STEP_MS
    return snapped.coerceIn(OPEN_APPS_DELAY_RANGE_MS)
}

/**
 * Where the exit is on its own timeline ([LAUNCH_EXIT_TOTAL_MS] long) [elapsedMillis] into a launch held
 * for [delayMillis]: the whole exit plays out in the chosen time, slower or faster than its own pace.
 */
fun launchExitTimeline(elapsedMillis: Float, delayMillis: Int): Float =
    (elapsedMillis * LAUNCH_EXIT_TOTAL_MS / delayMillis.coerceAtLeast(1)).coerceIn(0f, LAUNCH_EXIT_TOTAL_MS)

/**
 * How long a tile [step]s into the exit's wave ([TileWave.step]) waits before it leaves, when the wave's
 * furthest tile is [longestStep] steps in: the first step at once, then one after the other, all within
 * [LAUNCH_EXIT_MAX_STAGGERED] steps' time, so a long wave from a corner is quicker per step.
 */
fun launchExitDelayMillis(step: Int, longestStep: Int): Float {
    val steps = longestStep.coerceAtLeast(LAUNCH_EXIT_MAX_STAGGERED)
    return step.coerceIn(0, steps).toFloat() * LAUNCH_EXIT_MAX_STAGGERED * LAUNCH_EXIT_STAGGER_MS / steps
}

/**
 * How far a leaving tile is on its way out [sinceTurnMillis] after its turn came (negative while it still
 * waits), from 0 (in place) to 1 (gone): it speeds up as it goes, like something leaving the screen.
 */
fun launchExitProgress(sinceTurnMillis: Float): Float {
    val t = (sinceTurnMillis / LAUNCH_EXIT_TILE_MS).coerceIn(0f, 1f)
    return t * t
}

/**
 * How far the tapped tile has grown [elapsedMillis] into the launch, from 0 to 1 over the whole
 * [LAUNCH_EXIT_TOTAL_MS]: quickly at first, then easing into its size as the app opens.
 */
fun launchGrowProgress(elapsedMillis: Float): Float {
    val t = (elapsedMillis / LAUNCH_EXIT_TOTAL_MS).coerceIn(0f, 1f)
    return 1f - (1f - t) * (1f - t)
}

/** How many letters away from the thumb the letter slider's wave reaches. */
private const val SLIDER_WAVE_REACH = 3f

/**
 * How much a letter [distance] letters away from the thumb bulges out, from 1 (under the thumb) to 0
 * ([SLIDER_WAVE_REACH] away and further): a smooth hump, so letters swell and settle as the thumb passes.
 */
fun sliderBulge(distance: Float): Float {
    val reach = kotlin.math.abs(distance) / SLIDER_WAVE_REACH
    return (1f - reach * reach).coerceAtLeast(0f)
}

/** How much the letter under the thumb grows at [MotionIntensity.Lively]. */
private const val SLIDER_GROW = 0.5f

/** The scale of a slider letter that bulges by [bulge] ([sliderBulge]). */
fun sliderLetterScale(bulge: Float, intensity: MotionIntensity): Float = 1f + SLIDER_GROW * intensity.amplitude * bulge

/** How far (in dp) the letter under the thumb moves out towards the list, at [MotionIntensity.Lively]. */
private const val SLIDER_SHIFT_DP = 18f

/** How far (in dp) a slider letter that bulges by [bulge] moves out of the slider, towards the list. */
fun sliderLetterShiftDp(bulge: Float, intensity: MotionIntensity): Float = SLIDER_SHIFT_DP * intensity.amplitude * bulge
