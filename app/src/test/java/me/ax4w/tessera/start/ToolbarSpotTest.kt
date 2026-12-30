// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolbarSpotTest {

    private val safe = Rect(10f, 0f, 390f, 800f)

    private fun spot(tile: Rect) = toolbarSpot(tile, length = 250f, thickness = 60f, gap = 20f, safe = safe)

    @Test
    fun goesBelowTheTileWhereItFits() {
        assertEquals(ToolbarSpot(Offset(75f, 420f), upright = false), spot(Rect(100f, 300f, 300f, 400f)))
    }

    @Test
    fun staysOutOfTheTopOfTheScreen() {
        assertEquals(200f, spot(Rect(100f, 20f, 200f, 100f)).topStart.y)
        assertEquals(200f, spot(Rect(100f, -400f, 200f, -300f)).topStart.y)
    }

    @Test
    fun keepsFromTheSides() {
        assertEquals(10f, spot(Rect(10f, 300f, 60f, 350f)).topStart.x)
        assertEquals(140f, spot(Rect(340f, 300f, 390f, 350f)).topStart.x)
    }

    @Test
    fun standsBesideATileAtTheBottomOnTheRoomierSide() {
        assertEquals(ToolbarSpot(Offset(150f, 530f), upright = true), spot(Rect(10f, 650f, 130f, 780f)))
        assertEquals(ToolbarSpot(Offset(190f, 530f), upright = true), spot(Rect(270f, 650f, 390f, 780f)))
    }

    @Test
    fun goesAboveAWideTileAtTheBottom() {
        assertEquals(ToolbarSpot(Offset(75f, 570f), upright = false), spot(Rect(10f, 650f, 390f, 780f)))
    }

    @Test
    fun liesOverATileThatLeavesNoRoom() {
        val spot = spot(Rect(10f, 5f, 390f, 795f))
        assertFalse(spot.upright)
        assertEquals(740f, spot.topStart.y)
    }

    @Test
    fun theUprightToolbarNeverLeavesTheScreen() {
        val spot = spot(Rect(10f, 700f, 130f, 900f))
        assertTrue(spot.upright)
        assertEquals(550f, spot.topStart.y)
    }
}
