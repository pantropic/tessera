// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests the blur-behind decision and the radius that follows the pager swipe. */
class AppListBlurTest {

    /** The blur needs both the setting and the system's permission; either one missing means none. */
    @Test
    fun enabledOnlyWhenSettingAndSystemAgree() {
        assertTrue(appListBlurActive(enabled = true, crossWindowBlurEnabled = true))
        assertFalse(appListBlurActive(enabled = false, crossWindowBlurEnabled = true))
        assertFalse(appListBlurActive(enabled = true, crossWindowBlurEnabled = false))
    }

    /** No blur on the start screen; the full radius once the app list is in place. */
    @Test
    fun radiusFollowsThePagerProgress() {
        assertEquals(0, appListBlurRadius(progress = 0f, maxRadiusPx = 40))
        assertEquals(40, appListBlurRadius(progress = 1f, maxRadiusPx = 40))
        assertEquals(20, appListBlurRadius(progress = 0.5f, maxRadiusPx = 40))
    }

    /** The progress snaps to the nearest of the four levels, so a swipe changes the window only a few times. */
    @Test
    fun radiusMovesInSteps() {
        assertEquals(0, appListBlurRadius(progress = 0.12f, maxRadiusPx = 40))
        assertEquals(10, appListBlurRadius(progress = 0.13f, maxRadiusPx = 40))
        assertEquals(10, appListBlurRadius(progress = 0.33f, maxRadiusPx = 40))
        assertEquals(30, appListBlurRadius(progress = 0.8f, maxRadiusPx = 40))
        val radii = (0..100).map { appListBlurRadius(progress = it / 100f, maxRadiusPx = 105) }.toSet()
        assertEquals(setOf(0, 26, 53, 79, 105), radii)
    }

    /** With one level per pixel of progress resolution the radius rounds to whole pixels. */
    @Test
    fun radiusIsRoundedToWholePixels() {
        assertEquals(13, appListBlurRadius(progress = 0.33f, maxRadiusPx = 40, steps = 100))
        assertEquals(14, appListBlurRadius(progress = 0.35f, maxRadiusPx = 40, steps = 100))
    }

    /** Overshoot from a fling is clamped, so the radius stays within 0..max. */
    @Test
    fun radiusIsClampedToTheMaximum() {
        assertEquals(0, appListBlurRadius(progress = -0.4f, maxRadiusPx = 40))
        assertEquals(40, appListBlurRadius(progress = 1.7f, maxRadiusPx = 40))
    }

    /** Without a blur radius to reach for (no max), nothing is blurred. */
    @Test
    fun noRadiusForNoMaximum() {
        assertEquals(0, appListBlurRadius(progress = 1f, maxRadiusPx = 0))
        assertEquals(0, appListBlurRadius(progress = 0.5f, maxRadiusPx = -10))
        assertEquals(0, appListBlurRadius(progress = 1f, maxRadiusPx = 40, steps = 0))
    }
}
