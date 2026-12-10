// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import me.ax4w.tessera.motion.GridArea
import me.ax4w.tessera.tiles.START_GRID_COLUMNS
import me.ax4w.tessera.tiles.TilePane
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Tests for the coordinate math of the two grids of an unfolded screen ([gridToRoot], [rootToGrid], [paneAt]). */
class StartSpreadTest {

    /** Two 1000px halves; each grid's cells start 20px in and 100px down. */
    private val extraGrid = Rect(20f, 100f, 980f, 900f)
    private val mainGrid = Rect(1020f, 50f, 1980f, 900f)
    private val viewports = mapOf(TilePane.Extra to Rect(0f, 0f, 1000f, 2000f), TilePane.Main to Rect(1000f, 0f, 2000f, 2000f))

    @Test
    fun gridPointsMapToTheRootAndBackInBothDirections() {
        val point = Offset(30f, 40f)
        assertEquals(Offset(1050f, 90f), gridToRoot(point, mainGrid, rtl = false))
        assertEquals(Offset(1950f, 90f), gridToRoot(point, mainGrid, rtl = true))
        for (rtl in listOf(false, true)) {
            assertEquals(point, rootToGrid(gridToRoot(point, mainGrid, rtl), mainGrid, rtl))
        }
    }

    @Test
    fun aTileCornerCarriedOverKeepsItsPlaceOnScreen() {
        // A corner 10px past the main grid's start edge, i.e. 10px into the crease side of the extra grid.
        val corner = Offset(-30f, 0f)
        val carried = rootToGrid(gridToRoot(corner, mainGrid, rtl = false), extraGrid, rtl = false)
        assertEquals(Offset(970f, -50f), carried)
    }

    @Test
    fun theGridUnderAPointIsTheOneWhosePageCoversIt() {
        assertEquals(TilePane.Extra, paneAt(Offset(999f, 500f), viewports))
        assertEquals(TilePane.Main, paneAt(Offset(1000f, 500f), viewports))
        assertNull(paneAt(Offset(2500f, 500f), viewports))
    }

    /** The extra grid's tiles lie before the main grid's columns, the main grid's after the extra grid's, matched on screen. */
    @Test
    fun areasMapAcrossTheCrease() {
        val columns = START_GRID_COLUMNS
        val onExtra = GridArea(row = 5, column = columns - 1)
        assertEquals(GridArea(row = 2, column = -1), onExtra.acrossCrease(TilePane.Extra, fromTopRow = 3, toTopRow = 0))
        val onMain = GridArea(row = 0, column = 0, rows = 2, columns = 2)
        assertEquals(
            GridArea(row = 4, column = columns, rows = 2, columns = 2),
            onMain.acrossCrease(TilePane.Main, fromTopRow = 0, toTopRow = 4),
        )
    }

    /** A tile beside the crease is one ring from the other grid's tiles touching the crease, and never their origin. */
    @Test
    fun ringsRunOnAcrossTheCrease() {
        val columns = START_GRID_COLUMNS
        val launched = GridArea(row = 0, column = columns - 1).acrossCrease(TilePane.Extra, fromTopRow = 0, toTopRow = 0)
        assertEquals(1, GridArea(row = 0, column = 0).ringsTo(launched))
        assertEquals(2, GridArea(row = 0, column = 1).ringsTo(launched))
    }
}
