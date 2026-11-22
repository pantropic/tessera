// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.tiles

import me.ax4w.tessera.tiles.TileSize.Large
import me.ax4w.tessera.tiles.TileSize.Medium
import me.ax4w.tessera.tiles.TileSize.Small
import me.ax4w.tessera.tiles.TileSize.Wide
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for [packTiles] and [rowCount]. */
class TilePackingTest {

    /** A mixed layout that exercises back-filling and alignment. */
    private val mixed = tiles(Wide, Small, Medium, Large, Small, Small, Medium, Wide, Small, Large, Small, Medium)

    @Test
    fun emptyInputPacksToNothing() {
        assertTrue(packTiles(emptyList()).isEmpty())
        assertEquals(0, emptyList<TilePlacement>().rowCount())
    }

    @Test
    fun firstTileStartsAtOrigin() {
        for (size in TileSize.entries) {
            val first = packTiles(tiles(size, Medium)).first()
            assertEquals(0, first.column)
            assertEquals(0, first.row)
        }
    }

    @Test
    fun aFullWidthTileTakesAWholeRow() {
        val placements = packTiles(tiles(Medium, TileSize.FullWidth, Small))
        assertEquals(0, placements.of("t0").column)
        // The wide tile cannot start beside the medium one, so it moves to the first free full row.
        assertEquals(0, placements.of("t1").column)
        assertEquals(2, placements.of("t1").row)
        assertEquals(2, placements.of("t1").rowSpan)
        assertEquals(6, placements.of("t1").columnSpan)
        // The small tile back-fills the free space next to the medium tile.
        assertEquals(2, placements.of("t2").column)
        assertEquals(0, placements.of("t2").row)
    }

    @Test
    fun fullWidthTilesStackAndCountTheirRows() {
        val placements = packTiles(tiles(TileSize.FullWidth, TileSize.FullWidthTall, TileSize.FullWidth))
        assertEquals(listOf(0, 2, 5), placements.map { it.row })
        assertEquals(7, placements.rowCount())
    }

    @Test
    fun fullWidthTilesStayInsideNarrowerGrids() {
        val placement = packTiles(tiles(TileSize.FullWidth), columns = 4).single()
        assertEquals(0, placement.column)
        assertEquals(0, placement.row)
    }

    @Test
    fun keepsInputOrder() {
        assertEquals(mixed, packTiles(mixed).map { it.tile })
    }

    @Test
    fun tilesStayInsideTheGrid() {
        for (placement in packTiles(mixed)) {
            assertTrue(placement.column >= 0 && placement.row >= 0)
            assertTrue(placement.endColumn <= START_GRID_COLUMNS)
        }
    }

    @Test
    fun tilesNeverOverlap() {
        val placements = packTiles(mixed)
        val taken = mutableSetOf<Pair<Int, Int>>()
        for (placement in placements) {
            for (row in placement.row until placement.endRow) {
                for (column in placement.column until placement.endColumn) {
                    assertTrue("cell ($column, $row) used twice", taken.add(column to row))
                }
            }
        }
    }

    @Test
    fun mediumTilesFillRowsOfThree() {
        val placements = packTiles(tiles(Medium, Medium, Medium, Medium))
        assertEquals(listOf(0 to 0, 2 to 0, 4 to 0, 0 to 2), placements.map { it.column to it.row })
    }

    @Test
    fun smallTilesBackFillHolesLeftByWideTiles() {
        // The wide tiles fill columns 0-3 of rows 0-3; the medium goes to columns 4-5 of rows 0-1,
        // leaving columns 4-5 of rows 2-3 free. The small tiles fill exactly that hole.
        val placements = packTiles(tiles(Wide, Medium, Wide, Small, Small, Small, Small))
        assertEquals(4 to 0, placements.of("t1").let { it.column to it.row })
        assertEquals(0 to 2, placements.of("t2").let { it.column to it.row })
        assertEquals(
            listOf(4 to 2, 5 to 2, 4 to 3, 5 to 3),
            listOf("t3", "t4", "t5", "t6").map { id -> placements.of(id).let { it.column to it.row } },
        )
        assertEquals(4, placements.rowCount())
    }

    @Test
    fun laterSmallTileFillsGapAboveEarlierTiles() {
        // Two stacked wide tiles leave columns 4-5 empty; the small tile goes to the top of that
        // hole, above the second wide tile even though it comes after it in the list.
        val placements = packTiles(tiles(Wide, Wide, Small))
        assertEquals(0 to 2, placements.of("t1").let { it.column to it.row })
        assertEquals(4 to 0, placements.of("t2").let { it.column to it.row })
    }

    @Test
    fun multiColumnTilesStartOnEvenColumns() {
        val placements = packTiles(tiles(Small, Medium, Small, Wide, Small, Medium, Large, Small, Wide))
        for (placement in placements.filter { it.columnSpan >= 2 }) {
            assertEquals("${placement.tile.id} at column ${placement.column}", 0, placement.column % 2)
        }
    }

    @Test
    fun mediumAfterSmallSkipsToNextEvenColumn() {
        val placements = packTiles(tiles(Small, Medium))
        assertEquals(2, placements.of("t1").column)
        assertEquals(0, placements.of("t1").row)
    }

    @Test
    fun rowCountCoversTheTallestColumn() {
        assertEquals(2, packTiles(tiles(Medium)).rowCount())
        assertEquals(6, packTiles(tiles(Large, Medium, Medium, Medium)).rowCount())
        assertEquals(1, packTiles(tiles(Small, Small, Small)).rowCount())
    }

    @Test
    fun spansWiderThanTheGridAreClamped() {
        val placements = packTiles(tiles(Large, Large), columns = 3)
        assertEquals(0 to 0, placements[0].column to placements[0].row)
        assertEquals(0 to 4, placements[1].column to placements[1].row)
    }

    @Test
    fun packingIsDeterministic() {
        assertEquals(packTiles(mixed), packTiles(mixed))
    }

    @Test
    fun coversMatchesTheTileArea() {
        val placement = packTiles(tiles(Wide)).single()
        assertTrue(placement.covers(3, 1))
        assertFalse(placement.covers(4, 0))
        assertFalse(placement.covers(0, 2))
    }
}
