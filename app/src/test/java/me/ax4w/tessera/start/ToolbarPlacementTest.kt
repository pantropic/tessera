// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolbarPlacementTest {

    private fun spots(top: Float, bottom: Float) =
        toolbarSpots(top, bottom, height = 60f, gap = 20f, safeTop = 50f, safeBottom = 950f)

    @Test
    fun goesBelowTheTileWhereItFits() {
        val spots = spots(100f, 300f)
        assertTrue(spots.useBelow)
        assertEquals(320f, spots.below)
    }

    @Test
    fun goesAboveATileAtTheBottom() {
        val spots = spots(700f, 900f)
        assertFalse(spots.useBelow)
        assertEquals(620f, spots.above)
    }

    @Test
    fun staysOnScreenOverATileThatLeavesNoRoom() {
        val spots = spots(60f, 940f)
        assertTrue(spots.useBelow)
        assertEquals(890f, spots.below)
    }

    @Test
    fun staysOnScreenWhenTheTileIsScrolledAway() {
        assertEquals(50f, spots(-400f, -200f).below)
    }

    @Test
    fun isCenteredOnTheTileButKeepsFromTheSides() {
        assertEquals(400f, toolbarStart(500f, 200f, 1000f, 16f))
        assertEquals(16f, toolbarStart(50f, 200f, 1000f, 16f))
        assertEquals(784f, toolbarStart(990f, 200f, 1000f, 16f))
    }
}
