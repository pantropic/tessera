// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import me.ax4w.tessera.tiles.TileSize
import me.ax4w.tessera.tiles.packTiles
import me.ax4w.tessera.tiles.tile
import me.ax4w.tessera.tiles.tiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Tests for the pure panel layout in `PanelLayout.kt`. */
class PanelLayoutTest {

    private val metrics = GridMetrics(cellSize = 100f, gap = 10f)

    private fun inline(row: Int) = PanelSpot(row, overlay = false)

    private fun floating(row: Int) = PanelSpot(row, overlay = true)

    @Test
    fun thePanelFollowsTheRowAfterTheFolder() {
        // Three medium tiles fill row 0-1; the fourth starts a new band at row 2.
        val placements = packTiles(tiles(TileSize.Medium, TileSize.Medium, TileSize.Medium, TileSize.Medium))
        assertEquals(inline(2), panelSpot(placements, "t1"))
        assertEquals(inline(4), panelSpot(placements, "t3"))
    }

    @Test
    fun aTallNeighbourMakesThePanelFloatRightUnderTheFolder() {
        // A large tile (rows 0-3) beside a medium one (rows 0-1): the panel can't go between rows 1
        // and 2 without cutting the large tile, so it floats over it from row 2.
        val placements = packTiles(listOf(tile("big", TileSize.Large), tile("small", TileSize.Medium)))
        assertEquals(floating(2), panelSpot(placements, "small"))
    }

    @Test
    fun aTallNeighbourInALaterBandFloatsToo() {
        val placements = packTiles(
            listOf(tile("a", TileSize.Wide), tile("b", TileSize.Medium), tile("c", TileSize.Large), tile("d", TileSize.Medium)),
        )
        // a: rows 0-1 cols 0-3, b: rows 0-1 cols 4-5, c: rows 2-5 cols 0-3, d: rows 2-3 cols 4-5 beside c.
        assertEquals(floating(4), panelSpot(placements, "d"))
        assertEquals(inline(2), panelSpot(placements, "b"))
    }

    @Test
    fun aSmallFolderNeverLetsThePanelSplitItsBlock() {
        // The folder is the first small of a block spanning rows 0-1; the panel goes below row 1.
        val placements = packTiles(tiles(TileSize.Small, TileSize.Small, TileSize.Medium))
        assertEquals(inline(2), panelSpot(placements, "t0"))
        assertEquals(inline(2), panelSpot(placements, "t2"))
    }

    @Test
    fun aFolderBelowASixByThreeWidgetOpensRightUnderItsBlock() {
        // The widget ends at row 3, so blocks below it span rows 3-4 and the panel goes to row 5.
        val placements = packTiles(tiles(TileSize.FullWidthTall, TileSize.Small, TileSize.Medium))
        assertEquals(inline(5), panelSpot(placements, "t1"))
        assertEquals(inline(5), panelSpot(placements, "t2"))
    }

    @Test
    fun aFloatingPanelPushesNothingAndOnlyGrowsTheGridPastItsEnd() {
        val placements = packTiles(listOf(tile("big", TileSize.Large), tile("small", TileSize.Medium), tile("next", TileSize.Medium)))
        val plan = planPanel(placements, "small", metrics, childRows = 2, chrome = 60f)!!
        assertEquals(true, plan.overlay)
        assertEquals(listOf(0f, 0f, 0f), placements.map { plan.shiftOf(it) })
        // Top at 220, 270 tall: ends at 490, past a grid 430 tall by 60; inside a taller grid it adds nothing.
        assertEquals(60f, plan.extraHeight(gridHeight = 430f, panelTop = 220f), 0.001f)
        assertEquals(0f, plan.extraHeight(gridHeight = 1_000f, panelTop = 220f), 0f)
    }

    @Test
    fun anUnknownFolderHasNoPanel() {
        assertNull(panelSpot(packTiles(tiles(TileSize.Medium)), "nope"))
        assertNull(planPanel(packTiles(tiles(TileSize.Medium)), "nope", metrics, 2, 50f))
    }

    @Test
    fun tilesFromTheInsertionRowDownSlideByThePanelAndTheGap() {
        val placements = packTiles(tiles(TileSize.Medium, TileSize.Medium, TileSize.Medium, TileSize.Medium, TileSize.Medium))
        val plan = planPanel(placements, "t0", metrics, childRows = 2, chrome = 60f)!!
        // 60 chrome + two rows of 100 with one gap of 10.
        assertEquals(270f, plan.height, 0f)
        assertEquals(280f, plan.shift, 0f)
        assertEquals(2, plan.insertionRow)
        assertEquals(listOf(0f, 0f, 0f, 280f, 280f), placements.map { plan.shiftOf(it) })
        assertEquals(280f, plan.extraHeight(gridHeight = 430f, panelTop = 220f), 0f)
    }

    @Test
    fun noChildRowsLeavesOnlyTheChrome() {
        assertEquals(60f, panelHeight(metrics, 0, 60f), 0f)
    }

    @Test
    fun scrollingRevealsTheBottomButKeepsTheTopVisible() {
        // Fits already.
        assertEquals(0f, scrollToRevealPanel(100f, 300f, scroll = 0f, viewportBottom = 800f, safeTop = 50f, margin = 16f), 0f)
        // Needs 116 to show the bottom plus margin; the top has room to move up.
        assertEquals(116f, scrollToRevealPanel(600f, 900f, scroll = 0f, viewportBottom = 800f, safeTop = 50f, margin = 16f), 0f)
        // A panel taller than the screen only scrolls until its top sits below the safe area.
        assertEquals(534f, scrollToRevealPanel(600f, 2000f, scroll = 0f, viewportBottom = 800f, safeTop = 50f, margin = 16f), 0f)
        // Never scrolls back.
        assertEquals(0f, scrollToRevealPanel(100f, 300f, scroll = 500f, viewportBottom = 800f, safeTop = 50f, margin = 16f), 0f)
    }

    @Test
    fun panelDragsStayInsideTheChildrenArea() {
        val bounds = panelDragBounds(metrics, childRows = 2, tileSize = Size(210f, 210f))
        // Six columns of 100 with gaps of 10 are 650 wide; two rows are 210 tall.
        assertEquals(Rect(0f, 0f, 440f, 0f), bounds)
        assertEquals(Offset(0f, 0f), clampToBounds(Offset(-30f, -5f), bounds))
        assertEquals(Offset(440f, 0f), clampToBounds(Offset(900f, 300f), bounds))
        assertEquals(Offset(100f, 0f), clampToBounds(Offset(100f, 50f), bounds))
    }
}
