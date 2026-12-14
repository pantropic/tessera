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

    @Test
    fun thePanelFollowsTheRowAfterTheFolder() {
        // Three medium tiles fill row 0-1; the fourth starts a new band at row 2.
        val placements = packTiles(tiles(TileSize.Medium, TileSize.Medium, TileSize.Medium, TileSize.Medium))
        assertEquals(2, panelInsertionRow(placements, "t1"))
        assertEquals(4, panelInsertionRow(placements, "t3"))
    }

    @Test
    fun aTallNeighbourMovesDownWithEverythingBelowThePanel() {
        // A large tile (rows 0-3) beside a medium folder (rows 0-1), a medium below the folder (rows 2-3)
        // and one more after both (row 4): the panel opens right below the folder, at row 2.
        val placements = packTiles(
            listOf(
                tile("big", TileSize.Large),
                tile("folder", TileSize.Medium),
                tile("under", TileSize.Medium),
                tile("after", TileSize.Medium),
            ),
        )
        assertEquals(2, panelInsertionRow(placements, "folder"))
        assertEquals(0, panelMovingTop(placements, 2))
        val plan = planPanel(placements, "folder", metrics, childRows = 2, chrome = 60f)!!
        // The large tile starts two rows (220 px) above the panel, so everything that moves goes down
        // by the panel (270), its gap (10) and those 220: the large tile lands right below the panel.
        assertEquals(220f, plan.lift, 0f)
        assertEquals(500f, plan.shift, 0f)
        assertEquals(
            mapOf("big" to 500f, "folder" to 0f, "under" to 500f, "after" to 500f),
            placements.associate { it.tile.id to plan.shiftOf(it) },
        )
        val bigTop = placements.first { it.tile.id == "big" }.let { metrics.cellOffset(it.row) + plan.shiftOf(it) }
        assertEquals(metrics.cellOffset(plan.insertionRow) + plan.height + plan.gap, bigTop, 0.001f)
    }

    @Test
    fun aTallNeighbourInALaterBandMovesToo() {
        val placements = packTiles(
            listOf(tile("a", TileSize.Wide), tile("b", TileSize.Medium), tile("c", TileSize.Large), tile("d", TileSize.Medium)),
        )
        // a: rows 0-1 cols 0-3, b: rows 0-1 cols 4-5, c: rows 2-5 cols 0-3, d: rows 2-3 cols 4-5 beside c.
        assertEquals(4, panelInsertionRow(placements, "d"))
        assertEquals(2, panelMovingTop(placements, 4))
        assertEquals(6, panelMovingTop(placements, 6))
    }

    @Test
    fun thePanelOpensRightBelowTheFolderRow() {
        // A small folder beside a medium tile: the panel goes right below the folder's row, and the
        // medium tile reaching across it moves down with the rest (see panelMovingTop).
        val placements = packTiles(tiles(TileSize.Small, TileSize.Small, TileSize.Medium))
        assertEquals(1, panelInsertionRow(placements, "t0"))
        assertEquals(0, panelMovingTop(placements, 1))
        assertEquals(2, panelInsertionRow(placements, "t2"))
    }

    @Test
    fun aFolderBelowASixByThreeWidgetOpensRightUnderIt() {
        // The widget ends at row 3, the small folder takes row 3, the medium beside it rows 3-4.
        val placements = packTiles(tiles(TileSize.FullWidthTall, TileSize.Small, TileSize.Medium))
        assertEquals(4, panelInsertionRow(placements, "t1"))
        assertEquals(5, panelInsertionRow(placements, "t2"))
    }

    @Test
    fun anUnknownFolderHasNoPanel() {
        assertNull(panelInsertionRow(packTiles(tiles(TileSize.Medium)), "nope"))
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
