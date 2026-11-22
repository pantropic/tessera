// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.tiles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for [TileSize], in particular that widget-only sizes stay out of the normal cycle. */
class TileSizeTest {

    @Test
    fun appTilesCycleThroughTheOriginalFourSizes() {
        assertEquals(TileSize.Medium, TileSize.Small.next())
        assertEquals(TileSize.Wide, TileSize.Medium.next())
        assertEquals(TileSize.Large, TileSize.Wide.next())
        assertEquals(TileSize.Small, TileSize.Large.next())
    }

    @Test
    fun widgetOnlySizesAreSkippedAndStartOver() {
        assertEquals(setOf(TileSize.FullWidth, TileSize.FullWidthTall), TileSize.entries.filter { it.widgetOnly }.toSet())
        assertEquals(TileSize.Medium, TileSize.FullWidth.next())
        assertEquals(TileSize.Medium, TileSize.FullWidthTall.next())
    }

    @Test
    fun fullWidthSizesSpanTheWholeGrid() {
        assertEquals(START_GRID_COLUMNS, TileSize.FullWidth.columns)
        assertEquals(2, TileSize.FullWidth.rows)
        assertEquals(START_GRID_COLUMNS, TileSize.FullWidthTall.columns)
        assertEquals(3, TileSize.FullWidthTall.rows)
        assertFalse(TileSize.FullWidth.isSquare)
        assertTrue(TileSize.entries.filterNot { it.widgetOnly }.size == 4)
    }
}
