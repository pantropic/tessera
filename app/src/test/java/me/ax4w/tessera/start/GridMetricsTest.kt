// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import me.ax4w.tessera.tiles.TileCell
import me.ax4w.tessera.tiles.TilePlacement
import me.ax4w.tessera.tiles.TileSize
import me.ax4w.tessera.tiles.tile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for [GridMetrics]. */
class GridMetricsTest {

    @Test
    fun editTargetsShareAMenuOnlyWhenTheyWouldOverlap() {
        for (gap in listOf(4f, 8f, 14f)) {
            val dense = GridMetrics.forWidth(width = 328f, gap = gap, columns = 8)
            assertTrue(needsEditMenu(dense.cellSize, target = 48f, overflow = 16f))
            assertFalse(needsEditMenu(dense.spanExtent(2), target = 48f, overflow = 16f))
        }
        assertTrue(needsEditMenu(shortSide = 63f, target = 48f, overflow = 16f))
        assertFalse(needsEditMenu(shortSide = 64f, target = 48f, overflow = 16f))
    }

    @Test
    fun cellPositionCountsCellsWithTheirGaps() {
        val metrics = GridMetrics(cellSize = 46f, gap = 4f)
        assertEquals(Offset(0.98f, 1.86f), metrics.cellPosition(Offset(49f, 93f)))
        assertEquals(Offset.Zero, GridMetrics(cellSize = 0f, gap = 0f).cellPosition(Offset(5f, 5f)))
    }

    @Test
    fun cellSizeSplitsTheWidthAfterGaps() {
        val metrics = GridMetrics.forWidth(width = 640f, gap = 8f)
        assertEquals(100f, metrics.cellSize, 0.001f)
        assertEquals(640f, metrics.spanExtent(6), 0.001f)
    }

    @Test
    fun spansIncludeTheGapsBetweenCells() {
        val metrics = GridMetrics(cellSize = 100f, gap = 8f)
        assertEquals(0f, metrics.spanExtent(0), 0.001f)
        assertEquals(100f, metrics.spanExtent(1), 0.001f)
        assertEquals(208f, metrics.spanExtent(2), 0.001f)
        assertEquals(424f, metrics.spanExtent(4), 0.001f)
    }

    @Test
    fun boundsFollowColumnAndRow() {
        val metrics = GridMetrics(cellSize = 100f, gap = 8f)
        val bounds = metrics.boundsOf(TilePlacement(tile("w", TileSize.Wide), column = 2, row = 1))
        assertEquals(Rect(Offset(216f, 108f), Size(424f, 208f)), bounds)
    }

    @Test
    fun aDropCellStaysUntilTheTileIsClearlyPastIt() {
        val metrics = GridMetrics(cellSize = 90f, gap = 10f)
        val start = TileCell(0, 0)
        assertEquals(start, metrics.dropCell(Offset(60f, 0f), start))
        assertEquals(TileCell(1, 0), metrics.dropCell(Offset(75f, 0f), start))
        assertEquals(TileCell(1, 0), metrics.dropCell(Offset(40f, 0f), TileCell(1, 0)))
        assertEquals(start, metrics.dropCell(Offset(25f, 0f), TileCell(1, 0)))
        assertEquals(TileCell(1, 2), metrics.dropCell(Offset(100f, 200f), null))
    }
}
