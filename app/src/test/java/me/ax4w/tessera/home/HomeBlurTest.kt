// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.home

import me.ax4w.tessera.settings.BackgroundMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests which home pages blur and the window radius that follows the pager swipe. */
class HomeBlurTest {

    private val listOnly = HomeBlur(start = false, appList = true)
    private val startOnly = HomeBlur(start = true, appList = false)
    private val both = HomeBlur(start = true, appList = true)
    private val none = HomeBlur(start = false, appList = false)

    /** Each page follows its own switch while the system allows blur. */
    @Test
    fun eachPageFollowsItsSwitch() {
        assertEquals(both, homeBlur(startBlur = true, appListBlur = true, BackgroundMode.Wallpaper, crossWindowBlurEnabled = true))
        assertEquals(listOnly, homeBlur(startBlur = false, appListBlur = true, BackgroundMode.Wallpaper, crossWindowBlurEnabled = true))
        assertEquals(startOnly, homeBlur(startBlur = true, appListBlur = false, BackgroundMode.Wallpaper, crossWindowBlurEnabled = true))
        assertEquals(none, homeBlur(startBlur = false, appListBlur = false, BackgroundMode.Wallpaper, crossWindowBlurEnabled = true))
    }

    /** A solid start background hides the wallpaper, so only the app list may still blur. */
    @Test
    fun solidStartBackgroundNeverBlurs() {
        assertEquals(listOnly, homeBlur(startBlur = true, appListBlur = true, BackgroundMode.SolidColor, crossWindowBlurEnabled = true))
    }

    /** Without the system's permission nothing blurs, whatever the switches say. */
    @Test
    fun systemCanTurnAllBlurOff() {
        val blur = homeBlur(startBlur = true, appListBlur = true, BackgroundMode.Wallpaper, crossWindowBlurEnabled = false)
        assertEquals(none, blur)
        assertFalse(blur.any)
        assertTrue(listOnly.any)
    }

    /** Glass tiles need the start screen blur: with it they follow their switch, without it they stay solid. */
    @Test
    fun glassTilesNeedTheStartBlur() {
        fun glass(startBlur: Boolean, mode: BackgroundMode = BackgroundMode.Wallpaper, system: Boolean = true) =
            homeBlur(startBlur, appListBlur = false, mode, crossWindowBlurEnabled = system, glassTiles = true).glassTiles
        assertTrue(glass(startBlur = true))
        assertFalse(glass(startBlur = false))
        assertFalse(glass(startBlur = true, mode = BackgroundMode.SolidColor))
        assertFalse(glass(startBlur = true, system = false))
        assertFalse(homeBlur(startBlur = true, appListBlur = false, BackgroundMode.Wallpaper, crossWindowBlurEnabled = true).glassTiles)
    }

    /** App list only: no blur on the start screen, the full radius once the app list is in place. */
    @Test
    fun appListRadiusFollowsThePagerProgress() {
        assertEquals(0, homeBlurRadius(listOnly, progress = 0f, maxRadiusPx = 40))
        assertEquals(40, homeBlurRadius(listOnly, progress = 1f, maxRadiusPx = 40))
        assertEquals(20, homeBlurRadius(listOnly, progress = 0.5f, maxRadiusPx = 40))
    }

    /** The progress snaps to the nearest of the four levels, so a swipe changes the window only a few times. */
    @Test
    fun appListRadiusMovesInSteps() {
        assertEquals(0, homeBlurRadius(listOnly, progress = 0.12f, maxRadiusPx = 40))
        assertEquals(10, homeBlurRadius(listOnly, progress = 0.13f, maxRadiusPx = 40))
        assertEquals(10, homeBlurRadius(listOnly, progress = 0.33f, maxRadiusPx = 40))
        assertEquals(30, homeBlurRadius(listOnly, progress = 0.8f, maxRadiusPx = 40))
        val radii = (0..100).map { homeBlurRadius(listOnly, progress = it / 100f, maxRadiusPx = 105) }.toSet()
        assertEquals(setOf(0, 26, 53, 79, 105), radii)
    }

    /** With fine enough steps the radius rounds to whole pixels. */
    @Test
    fun appListRadiusIsRoundedToWholePixels() {
        assertEquals(13, homeBlurRadius(listOnly, progress = 0.33f, maxRadiusPx = 40, steps = 100))
        assertEquals(14, homeBlurRadius(listOnly, progress = 0.35f, maxRadiusPx = 40, steps = 100))
    }

    /** Overshoot from a fling is clamped, so the radius stays within 0..max. */
    @Test
    fun appListRadiusIsClamped() {
        assertEquals(0, homeBlurRadius(listOnly, progress = -0.4f, maxRadiusPx = 40))
        assertEquals(40, homeBlurRadius(listOnly, progress = 1.7f, maxRadiusPx = 40))
    }

    /** A blurred start screen keeps the full radius on both pages, so swiping never touches the window. */
    @Test
    fun blurredStartKeepsTheFullRadius() {
        for (blur in listOf(startOnly, both)) {
            for (progress in listOf(0f, 0.3f, 0.5f, 1f)) assertEquals(40, homeBlurRadius(blur, progress, maxRadiusPx = 40))
        }
    }

    /** Nothing blurred, no maximum or no steps all mean no radius. */
    @Test
    fun noRadiusWithoutBlur() {
        assertEquals(0, homeBlurRadius(none, progress = 1f, maxRadiusPx = 40))
        assertEquals(0, homeBlurRadius(both, progress = 1f, maxRadiusPx = 0))
        assertEquals(0, homeBlurRadius(listOnly, progress = 0.5f, maxRadiusPx = -10))
        assertEquals(0, homeBlurRadius(listOnly, progress = 1f, maxRadiusPx = 40, steps = 0))
    }
}
