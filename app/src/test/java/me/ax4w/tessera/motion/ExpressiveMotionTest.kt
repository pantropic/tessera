// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.motion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for the pure side of expressive motion: the choice, its storage and its numbers. */
class ExpressiveMotionTest {

    /** Off by default, at the default intensity, with every effect ready to go once switched on. */
    @Test
    fun offByDefaultWithEveryEffectReady() {
        val motion = ExpressiveMotion()
        assertFalse(motion.enabled)
        assertEquals(MotionIntensity.Lively, motion.intensity)
        assertEquals(0, motion.activeCount)
        for (effect in ExpressiveEffect.entries) assertNull(motion.intensityFor(effect))
        val on = motion.copy(enabled = true)
        assertEquals(ExpressiveEffect.entries.size, on.activeCount)
        for (effect in ExpressiveEffect.entries) assertEquals(MotionIntensity.Lively, on.intensityFor(effect))
    }

    /** A turned-off effect keeps the standard motion while the others stay expressive. */
    @Test
    fun turnedOffEffectsKeepStandardMotion() {
        val motion = ExpressiveMotion(enabled = true, intensity = MotionIntensity.Wild, turnedOff = setOf(ExpressiveEffect.Folders))
        assertNull(motion.intensityFor(ExpressiveEffect.Folders))
        assertEquals(MotionIntensity.Wild, motion.intensityFor(ExpressiveEffect.LiveTiles))
        assertEquals(ExpressiveEffect.entries.size - 1, motion.activeCount)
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

    /** Tiles enter in diagonal waves from the top-start corner, capped so far tiles don't wait long. */
    @Test
    fun homeEntranceWavesFromTheTopStart() {
        assertEquals(0L, homeEntranceDelayMillis(row = 0, column = 0))
        // Same diagonal, same moment.
        assertEquals(homeEntranceDelayMillis(row = 1, column = 0), homeEntranceDelayMillis(row = 0, column = 1))
        assertTrue(homeEntranceDelayMillis(row = 1, column = 1) > homeEntranceDelayMillis(row = 1, column = 0))
        // Rows above the screen go first; rows far below wait no longer than the last wave.
        assertEquals(0L, homeEntranceDelayMillis(row = -4, column = 0))
        assertEquals(HOME_ENTRANCE_LONGEST_DELAY_MS, homeEntranceDelayMillis(row = 40, column = 3))
    }

    /** A tile stays invisible while it waits, then fades in quickly and stays solid. */
    @Test
    fun homeEntranceFadesInOnItsTurn() {
        assertEquals(0f, homeEntranceAlpha(-50f), 0f)
        assertEquals(0f, homeEntranceAlpha(0f), 0f)
        assertEquals(0.5f, homeEntranceAlpha(75f), 0.0001f)
        assertEquals(1f, homeEntranceAlpha(1_000f), 0f)
    }
}
