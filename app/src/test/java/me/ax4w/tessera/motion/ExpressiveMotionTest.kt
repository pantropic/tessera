// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.motion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for the pure side of expressive motion: the choice, its storage and its numbers. */
class ExpressiveMotionTest {

    /** Off without the master switch, at the default intensity; once on, every effect but the opt-in ones runs. */
    @Test
    fun masterSwitchStartsEveryEffectButOptInOnes() {
        val motion = ExpressiveMotion()
        assertFalse(motion.enabled)
        assertEquals(MotionIntensity.Lively, motion.intensity)
        assertEquals(0, motion.activeCount)
        for (effect in ExpressiveEffect.entries) assertNull(motion.intensityFor(effect))
        val on = motion.copy(enabled = true)
        val byDefault = ExpressiveEffect.entries.filter { it.onByDefault }
        assertEquals(byDefault.size, on.activeCount)
        for (effect in ExpressiveEffect.entries) {
            assertEquals(if (effect.onByDefault) MotionIntensity.Lively else null, on.intensityFor(effect))
        }
    }

    /** Opening apps delays launches, so it waits for the user's go; turned on, it runs with the master switch. */
    @Test
    fun openAppsIsOptIn() {
        assertFalse(ExpressiveEffect.OpenApps.onByDefault)
        val on = ExpressiveMotion(enabled = true)
        assertNull(on.intensityFor(ExpressiveEffect.OpenApps))
        val chosen = on.copy(turnedOn = setOf(ExpressiveEffect.OpenApps))
        assertEquals(MotionIntensity.Lively, chosen.intensityFor(ExpressiveEffect.OpenApps))
        assertEquals(ExpressiveEffect.entries.size, chosen.activeCount)
        assertNull(chosen.copy(enabled = false).intensityFor(ExpressiveEffect.OpenApps))
    }

    /** A turned-off effect keeps the standard motion while the others stay expressive. */
    @Test
    fun turnedOffEffectsKeepStandardMotion() {
        val motion = ExpressiveMotion(enabled = true, intensity = MotionIntensity.Wild, turnedOff = setOf(ExpressiveEffect.Folders))
        assertNull(motion.intensityFor(ExpressiveEffect.Folders))
        assertEquals(MotionIntensity.Wild, motion.intensityFor(ExpressiveEffect.LiveTiles))
        assertEquals(ExpressiveEffect.entries.count { it.onByDefault } - 1, motion.activeCount)
    }

    /** Intensities round-trip through their names; unknown or missing names fall back to the default. */
    @Test
    fun intensityIsStoredByName() {
        for (intensity in MotionIntensity.entries) assertEquals(intensity, MotionIntensity.fromName(intensity.name))
        assertEquals(MotionIntensity.Default, MotionIntensity.fromName(null))
        assertEquals(MotionIntensity.Default, MotionIntensity.fromName("Ludicrous"))
    }

    /** Slider positions map onto the intensities in order, clamped at the ends. */
    @Test
    fun sliderPositionsPickIntensities() {
        assertEquals(MotionIntensity.Gentle, MotionIntensity.atIndex(0))
        assertEquals(MotionIntensity.Wild, MotionIntensity.atIndex(MotionIntensity.entries.lastIndex))
        assertEquals(MotionIntensity.Gentle, MotionIntensity.atIndex(-3))
        assertEquals(MotionIntensity.Wild, MotionIntensity.atIndex(99))
    }

    /** Each step up the slider bounces more: less damping, larger effects; every spring still settles. */
    @Test
    fun higherIntensitiesBounceMore() {
        MotionIntensity.entries.zipWithNext().forEach { (lower, higher) ->
            assertTrue(higher.dampingRatio < lower.dampingRatio)
            assertTrue(higher.amplitude > lower.amplitude)
        }
        for (intensity in MotionIntensity.entries) assertTrue(intensity.dampingRatio in 0.1f..1f)
    }

    /** Turned-off effects round-trip through their names; names from a newer build are dropped. */
    @Test
    fun turnedOffEffectsAreStoredByName() {
        val off = setOf(ExpressiveEffect.Tiles, ExpressiveEffect.PullToSearch)
        assertEquals(off, ExpressiveEffect.decodeAll(ExpressiveEffect.encodeAll(off)))
        assertEquals(setOf(ExpressiveEffect.Tiles), ExpressiveEffect.decodeAll(setOf("Tiles", "Confetti")))
    }

    /** A live tile grows a few percent, more with more bounce, but never past half the gap on a side. */
    @Test
    fun liveTilesGrowWithinTheGap() {
        val small = liveTileScale(MotionIntensity.Lively, tileSidePx = 200f, maxGrowPx = 100f)
        assertEquals(1.04f, small, 0.0001f)
        assertTrue(liveTileScale(MotionIntensity.Wild, 200f, 100f) > small)
        // A big tile with a narrow gap: 4 px more on each side at most.
        val big = liveTileScale(MotionIntensity.Wild, tileSidePx = 800f, maxGrowPx = 4f)
        assertEquals(1f + 8f / 800f, big, 0.0001f)
        assertEquals(1f, liveTileScale(MotionIntensity.Wild, tileSidePx = 0f, maxGrowPx = 4f), 0f)
    }

    /** An expressive press goes deeper than the standard 0.96, more so with more bounce. */
    @Test
    fun pressesSquishDeeperWithMoreBounce() {
        MotionIntensity.entries.zipWithNext().forEach { (lower, higher) ->
            assertTrue(pressedTileScale(higher) < pressedTileScale(lower))
        }
        for (intensity in MotionIntensity.entries) assertTrue(pressedTileScale(intensity) in 0.8f..0.96f)
    }

    /** Pop-ins start smaller but always visible. */
    @Test
    fun popInsStartSmallerButVisible() {
        for (intensity in MotionIntensity.entries) {
            assertTrue(faceEnterScale(intensity) in 0.5f..1f)
            assertTrue(folderAppEnterScale(intensity) in 0.2f..1f)
        }
    }

    /** Apps in an opening folder follow each other closely; past the first few they come together. */
    @Test
    fun folderAppsPopInAWave() {
        assertEquals(0L, folderAppEnterDelayMillis(0))
        assertTrue(folderAppEnterDelayMillis(1) > 0L)
        assertEquals(folderAppEnterDelayMillis(8), folderAppEnterDelayMillis(30))
    }

    /** The rubber band follows almost one to one at first, resists more and more, and never passes its limit. */
    @Test
    fun rubberBandResistsAndStaysWithinItsLimit() {
        assertEquals(0f, rubberBand(0f, 100f), 0f)
        assertEquals(0f, rubberBand(-20f, 100f), 0f)
        assertEquals(9.5f, rubberBand(10f, 100f), 0.1f)
        val far = rubberBand(1_000f, 100f)
        assertTrue(far < 100f && far > 99f)
        assertTrue(rubberBand(200f, 100f) - rubberBand(100f, 100f) < rubberBand(100f, 100f) - rubberBand(0f, 100f))
    }

    /** Folders bounce once and settle: never as loose as the other effects at Wild, still bouncier with more intensity. */
    @Test
    fun foldersBounceOnceAndSettle() {
        MotionIntensity.entries.zipWithNext().forEach { (lower, higher) ->
            assertTrue(folderDampingRatio(higher) < folderDampingRatio(lower))
        }
        assertTrue(folderDampingRatio(MotionIntensity.Wild) > MotionIntensity.Wild.dampingRatio)
        assertTrue(folderDampingRatio(MotionIntensity.Bouncy) > MotionIntensity.Bouncy.dampingRatio)
        for (intensity in MotionIntensity.entries) assertTrue(folderDampingRatio(intensity) in 0.4f..0.7f)
    }

    /** The search bar stretches by part of the pull, and squashes only a little on a rebound. */
    @Test
    fun searchBarStretchesWithThePullAndSquashesALittle() {
        assertEquals(0f, searchBarStretch(0f, barHeightPx = 150f), 0f)
        assertEquals(60f, searchBarStretch(100f, barHeightPx = 150f), 0.001f)
        assertEquals(-6f, searchBarStretch(-10f, barHeightPx = 150f), 0.001f)
        assertEquals(-22.5f, searchBarStretch(-500f, barHeightPx = 150f), 0.001f)
    }

    /** The home entrance starts tiles smaller and lower the bouncier it is, never vanishingly small. */
    @Test
    fun homeEntranceGrowsWithIntensity() {
        assertEquals(0.75f, homeEntranceStartScale(MotionIntensity.Lively), 0.0001f)
        assertEquals(24f, homeEntranceRiseDp(MotionIntensity.Lively), 0.0001f)
        MotionIntensity.entries.zipWithNext().forEach { (lower, higher) ->
            assertTrue(homeEntranceStartScale(higher) < homeEntranceStartScale(lower))
            assertTrue(homeEntranceRiseDp(higher) > homeEntranceRiseDp(lower))
        }
        for (intensity in MotionIntensity.entries) assertTrue(homeEntranceStartScale(intensity) >= 0.3f)
    }

    /** The entrance's first step comes at once, then one after the other, capped so far tiles don't wait long. */
    @Test
    fun homeEntranceStaggersItsSteps() {
        assertEquals(0L, homeEntranceDelayMillis(0))
        assertEquals(0L, homeEntranceDelayMillis(-3))
        assertTrue(homeEntranceDelayMillis(2) > homeEntranceDelayMillis(1))
        assertEquals(HOME_ENTRANCE_LONGEST_DELAY_MS, homeEntranceDelayMillis(100))
    }

    /** Six columns, rows 2 to 7 on screen. */
    private val screen = VisibleGrid(topRow = 2, bottomRow = 7, columns = 6)

    /** From the top-start corner, tiles step in diagonals of the screen; rows above the screen go first. */
    @Test
    fun waveFromTheTopStartStepsInDiagonals() {
        val wave = TileWave(WaveOrigin.TopStart, tile = null, view = screen)
        assertEquals(0, wave.step(GridArea(row = 2, column = 0)))
        // Same diagonal, same step.
        assertEquals(wave.step(GridArea(row = 3, column = 0)), wave.step(GridArea(row = 2, column = 1)))
        assertEquals(2, wave.step(GridArea(row = 3, column = 1)))
        assertEquals(0, wave.step(GridArea(row = -4, column = 0)))
        assertEquals(5 + 5, wave.longestStep())
    }

    /** From the bottom-end corner, a big tile counts from its cell nearest the corner. */
    @Test
    fun waveFromTheBottomEndCountsFromTheNearestCell() {
        val wave = TileWave(WaveOrigin.BottomEnd, tile = null, view = screen)
        assertEquals(0, wave.step(GridArea(row = 7, column = 5)))
        assertEquals(0, wave.step(GridArea(row = 6, column = 4, rows = 2, columns = 2)))
        assertEquals(1, wave.step(GridArea(row = 7, column = 4)))
        assertEquals(5 + 5, wave.step(GridArea(row = 2, column = 0)))
        // Rows below the screen count as its last.
        assertEquals(0, wave.step(GridArea(row = 12, column = 5)))
        val other = TileWave(WaveOrigin.TopEnd, tile = null, view = screen)
        assertEquals(0, other.step(GridArea(row = 2, column = 5)))
        assertEquals(5, other.step(GridArea(row = 2, column = 0)))
        assertEquals(0, TileWave(WaveOrigin.BottomStart, tile = null, view = screen).step(GridArea(row = 7, column = 0)))
    }

    /** From the center, the middle cells step first, then ring by ring outward. */
    @Test
    fun waveFromTheCenterSpreadsInRings() {
        // Six rows (2 to 7) and six columns: the middle is rows 4 and 5, columns 2 and 3.
        val wave = TileWave(WaveOrigin.Center, tile = null, view = screen)
        assertEquals(0, wave.step(GridArea(row = 4, column = 2)))
        assertEquals(0, wave.step(GridArea(row = 5, column = 3)))
        assertEquals(0, wave.step(GridArea(row = 3, column = 1)))
        assertEquals(1, wave.step(GridArea(row = 2, column = 0)))
        assertEquals(1, wave.longestStep())
        // An odd count has one middle row.
        val odd = TileWave(WaveOrigin.Center, tile = null, view = VisibleGrid(topRow = 0, bottomRow = 4, columns = 5))
        assertEquals(0, odd.step(GridArea(row = 2, column = 2)))
        assertEquals(1, odd.step(GridArea(row = 0, column = 2)))
    }

    /** From a tile, its neighbors step first; without a tile (unlocking), the wave comes from the top-start corner. */
    @Test
    fun waveFromTheTileFallsBackToTheTop() {
        val tile = GridArea(row = 4, column = 2, rows = 2, columns = 2)
        val wave = TileWave(WaveOrigin.Tile, tile = tile, view = screen)
        assertEquals(WaveOrigin.Tile, wave.origin)
        assertEquals(0, wave.step(tile))
        assertEquals(0, wave.step(GridArea(row = 3, column = 1)))
        assertEquals(1, wave.step(GridArea(row = 2, column = 0)))
        val unlock = TileWave(WaveOrigin.Tile, tile = null, view = screen)
        assertEquals(WaveOrigin.TopStart, unlock.origin)
        assertEquals(0, unlock.step(GridArea(row = 2, column = 0)))
        // A chosen corner keeps the tapped tile only for its own grow; the wave ignores it.
        assertEquals(0, TileWave(WaveOrigin.TopStart, tile = tile, view = screen).step(GridArea(row = 2, column = 0)))
    }

    /** Tiles rise into place from a wave from the top, drop from one from the bottom, and only grow around a point. */
    @Test
    fun entranceMovesWithTheWave() {
        fun direction(origin: WaveOrigin) = homeEntranceRiseDirection(TileWave(origin, tile = GridArea(0, 0), view = screen))
        assertEquals(1f, direction(WaveOrigin.TopStart), 0f)
        assertEquals(1f, direction(WaveOrigin.TopEnd), 0f)
        assertEquals(-1f, direction(WaveOrigin.BottomStart), 0f)
        assertEquals(-1f, direction(WaveOrigin.BottomEnd), 0f)
        assertEquals(0f, direction(WaveOrigin.Center), 0f)
        assertEquals(0f, direction(WaveOrigin.Tile), 0f)
        assertEquals(1f, homeEntranceRiseDirection(TileWave(WaveOrigin.Tile, tile = null, view = screen)), 0f)
    }

    /** Stored origins decode by name; a missing or unknown one is the tapped tile. */
    @Test
    fun waveOriginDecodesTolerantly() {
        assertEquals(WaveOrigin.BottomEnd, WaveOrigin.fromName("BottomEnd"))
        assertEquals(WaveOrigin.Tile, WaveOrigin.fromName(null))
        assertEquals(WaveOrigin.Tile, WaveOrigin.fromName("Sideways"))
        assertEquals(WaveOrigin.Tile, ExpressiveMotion().waveOrigin)
    }

    /** A tile stays invisible while it waits, then fades in quickly and stays solid. */
    @Test
    fun homeEntranceFadesInOnItsTurn() {
        assertEquals(0f, homeEntranceAlpha(-50f), 0f)
        assertEquals(0f, homeEntranceAlpha(0f), 0f)
        assertEquals(0.5f, homeEntranceAlpha(75f), 0.0001f)
        assertEquals(1f, homeEntranceAlpha(1_000f), 0f)
    }

    /** Rings count outward from a tile: itself, then touching tiles, then one more per row or column between. */
    @Test
    fun ringsCountOutwardFromATile() {
        val origin = GridArea(row = 2, column = 1, rows = 2, columns = 2)
        assertEquals(0, origin.ringsTo(origin))
        // Touching on a side or a corner.
        assertEquals(1, GridArea(row = 2, column = 0).ringsTo(origin))
        assertEquals(1, GridArea(row = 4, column = 3).ringsTo(origin))
        assertEquals(1, GridArea(row = 0, column = 1, rows = 2, columns = 2).ringsTo(origin))
        // A row in between; the wider gap counts.
        assertEquals(2, GridArea(row = 5, column = 1).ringsTo(origin))
        assertEquals(4, GridArea(row = 7, column = 3).ringsTo(origin))
        // A tile of another size at the same corner is not the origin.
        assertEquals(1, GridArea(row = 2, column = 1).ringsTo(origin))
    }

    /** Opening an app, the other tiles shrink further the bouncier it is, and the tapped one grows a little. */
    @Test
    fun launchExitDepthGrowsWithIntensity() {
        assertEquals(0.8f, launchExitScale(MotionIntensity.Lively), 0.0001f)
        assertEquals(1.06f, launchGrowScale(MotionIntensity.Lively), 0.0001f)
        MotionIntensity.entries.zipWithNext().forEach { (lower, higher) ->
            assertTrue(launchExitScale(higher) < launchExitScale(lower))
            assertTrue(launchGrowScale(higher) > launchGrowScale(lower))
        }
        for (intensity in MotionIntensity.entries) assertTrue(launchExitScale(intensity) >= 0.4f)
    }

    /** The launch waits about a fifth of a second, and every step is gone by then, however long the wave. */
    @Test
    fun launchExitIsShortAndFinishesEveryStep() {
        assertTrue(LAUNCH_EXIT_TOTAL_MS <= 250f)
        assertEquals(0f, launchExitDelayMillis(0, longestStep = 3), 0f)
        assertTrue(launchExitDelayMillis(2, longestStep = 3) > launchExitDelayMillis(1, longestStep = 3))
        // A short wave keeps its pace; a long one shares the same time, so its last step leaves with a short one's.
        assertEquals(launchExitDelayMillis(1, longestStep = 1), launchExitDelayMillis(1, longestStep = 3), 0f)
        assertEquals(launchExitDelayMillis(3, longestStep = 3), launchExitDelayMillis(10, longestStep = 10), 0.0001f)
        assertTrue(launchExitDelayMillis(1, longestStep = 10) < launchExitDelayMillis(1, longestStep = 3))
        for (longest in 0..20) {
            for (step in 0..25) {
                assertEquals(1f, launchExitProgress(LAUNCH_EXIT_TOTAL_MS - launchExitDelayMillis(step, longest)), 0f)
            }
        }
    }

    /** A leaving tile waits, then speeds up on its way out; the tapped tile grows quickly, then eases in. */
    @Test
    fun launchExitEasesOutAndGrowEasesIn() {
        assertEquals(0f, launchExitProgress(-20f), 0f)
        assertEquals(0f, launchExitProgress(0f), 0f)
        assertTrue(launchExitProgress(65f) < 0.5f)
        assertEquals(0f, launchGrowProgress(0f), 0f)
        assertTrue(launchGrowProgress(LAUNCH_EXIT_TOTAL_MS / 2) > 0.5f)
        assertEquals(1f, launchGrowProgress(LAUNCH_EXIT_TOTAL_MS), 0f)
    }

    /** The slider's wave peaks under the thumb, falls off evenly on both sides and ends a few letters away. */
    @Test
    fun sliderWavePeaksUnderTheThumb() {
        assertEquals(1f, sliderBulge(0f), 0f)
        assertEquals(sliderBulge(-1f), sliderBulge(1f), 0f)
        assertTrue(sliderBulge(1f) > sliderBulge(2f))
        assertEquals(0f, sliderBulge(3f), 0f)
        assertEquals(0f, sliderBulge(10f), 0f)
        assertEquals(1f, sliderLetterScale(0f, MotionIntensity.Wild), 0f)
        assertEquals(0f, sliderLetterShiftDp(0f, MotionIntensity.Wild), 0f)
        assertTrue(sliderLetterScale(1f, MotionIntensity.Bouncy) > sliderLetterScale(1f, MotionIntensity.Gentle))
    }

    /** A missing delay takes the default; others land on the nearest fixed point inside the range. */
    @Test
    fun openAppsDelaySnapsToFixedPoints() {
        assertEquals(DEFAULT_OPEN_APPS_DELAY_MS, openAppsDelayMillis(null))
        assertEquals(DEFAULT_OPEN_APPS_DELAY_MS, ExpressiveMotion().openAppsDelayMillis)
        assertEquals(300, openAppsDelayMillis(300))
        assertEquals(200, openAppsDelayMillis(240))
        assertEquals(300, openAppsDelayMillis(250))
        assertEquals(OPEN_APPS_DELAY_RANGE_MS.first, openAppsDelayMillis(0))
        assertEquals(OPEN_APPS_DELAY_RANGE_MS.first, openAppsDelayMillis(-500))
        assertEquals(OPEN_APPS_DELAY_RANGE_MS.last, openAppsDelayMillis(10_000))
        for (delay in OPEN_APPS_DELAY_RANGE_MS step OPEN_APPS_DELAY_STEP_MS) assertEquals(delay, openAppsDelayMillis(delay))
    }

    /** The whole exit plays out in the chosen delay, whatever it is, and never runs past its end. */
    @Test
    fun launchExitStretchesToTheChosenDelay() {
        for (delay in OPEN_APPS_DELAY_RANGE_MS step OPEN_APPS_DELAY_STEP_MS) {
            assertEquals(0f, launchExitTimeline(0f, delay), 0f)
            assertEquals(LAUNCH_EXIT_TOTAL_MS / 2, launchExitTimeline(delay / 2f, delay), 0.01f)
            assertEquals(LAUNCH_EXIT_TOTAL_MS, launchExitTimeline(delay.toFloat(), delay), 0.01f)
            assertEquals(LAUNCH_EXIT_TOTAL_MS, launchExitTimeline(delay * 3f, delay), 0f)
        }
        assertTrue(launchExitTimeline(100f, 500) < launchExitTimeline(100f, 100))
    }
}
