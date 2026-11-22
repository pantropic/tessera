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
import kotlin.random.Random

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
        // The full-width tile separates: the small tile starts a new block right below it.
        assertEquals(0, placements.of("t2").column)
        assertEquals(4, placements.of("t2").row)
    }

    @Test
    fun fullWidthTilesStackAndCountTheirRows() {
        val placements = packTiles(tiles(TileSize.FullWidth, TileSize.FullWidthTall, TileSize.FullWidth))
        // The 6×3 widget keeps its real height and the next full-width tile follows directly.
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
        assertEquals(2, packTiles(tiles(Small, Small, Small)).rowCount())
    }

    @Test
    fun spansWiderThanTheGridAreClamped() {
        val placements = packTiles(tiles(Large, Large), columns = 3)
        assertEquals(0 to 0, placements[0].column to placements[0].row)
        assertEquals(0 to 4, placements[1].column to placements[1].row)
    }

    /** Position of the tile [id] as a column to row pair. */
    private fun List<TilePlacement>.cellOf(id: String) = of(id).let { it.column to it.row }

    @Test
    fun smallsClusterInABlockBesideAMedium() {
        val placements = packTiles(tiles(Small, Small, Small, Medium))
        assertEquals(listOf(0 to 0, 1 to 0, 0 to 1, 2 to 0), listOf("t0", "t1", "t2", "t3").map { placements.cellOf(it) })
    }

    @Test
    fun fourSmallsFillExactlyOneCell() {
        val placements = packTiles(tiles(Small, Small, Small, Small))
        assertEquals(listOf(0 to 0, 1 to 0, 0 to 1, 1 to 1), placements.map { it.column to it.row })
        assertEquals(2, placements.rowCount())
    }

    @Test
    fun theFifthSmallOpensASecondBlock() {
        val placements = packTiles(tiles(Small, Small, Small, Small, Small, Small))
        assertEquals(2 to 0, placements.cellOf("t4"))
        assertEquals(3 to 0, placements.cellOf("t5"))
    }

    @Test
    fun aMediumBetweenSmallsDoesNotCloseTheOpenBlock() {
        val placements = packTiles(tiles(Small, Medium, Small, Small, Small, Small))
        assertEquals(0 to 0, placements.cellOf("t0"))
        assertEquals(2 to 0, placements.cellOf("t1"))
        assertEquals(1 to 0, placements.cellOf("t2"))
        assertEquals(0 to 1, placements.cellOf("t3"))
        assertEquals(1 to 1, placements.cellOf("t4"))
        // The block is full now, so the next small opens a new one beside the medium.
        assertEquals(4 to 0, placements.cellOf("t5"))
    }

    @Test
    fun largeAndSmallsShareTheGrid() {
        val placements = packTiles(tiles(Large, Small, Small, Small, Small, Small))
        assertEquals(0 to 0, placements.cellOf("t0"))
        assertEquals(listOf(4 to 0, 5 to 0, 4 to 1, 5 to 1), listOf("t1", "t2", "t3", "t4").map { placements.cellOf(it) })
        assertEquals(4 to 2, placements.cellOf("t5"))
    }

    @Test
    fun wideTilesStartOnEvenCellsAroundSmalls() {
        val placements = packTiles(tiles(Small, Wide, Wide))
        assertEquals(0 to 0, placements.cellOf("t0"))
        // The wide tile fits beside the block (columns 2-5); the next one needs a free row pair.
        assertEquals(2 to 0, placements.cellOf("t1"))
        assertEquals(0 to 2, placements.cellOf("t2"))
    }

    @Test
    fun multiCellTilesStartOnEvenRows() {
        val placements = packTiles(tiles(Medium, Medium, Medium, Small, Medium, Wide, Small, Large, Small, Medium))
        for (placement in placements.filter { it.tile.size != Small }) {
            assertEquals("${placement.tile.id} at row ${placement.row}", 0, placement.row % 2)
        }
    }

    @Test
    fun aSixByThreeWidgetRestartsTheAlignmentRightBelowIt() {
        val placements = packTiles(tiles(TileSize.FullWidthTall, Medium, Small, Small))
        assertEquals(0 to 0, placements.cellOf("t0"))
        assertEquals(3, placements.of("t0").rowSpan)
        assertEquals(0 to 3, placements.cellOf("t1"))
        assertEquals(2 to 3, placements.cellOf("t2"))
        assertEquals(3 to 3, placements.cellOf("t3"))
    }

    @Test
    fun stackedSixByThreeWidgetsLeaveNoGap() {
        val placements = packTiles(tiles(TileSize.FullWidthTall, TileSize.FullWidthTall))
        assertEquals(listOf(0, 3), placements.map { it.row })
        assertEquals(6, placements.rowCount())
    }

    @Test
    fun aFullWidthTileClosesTheOpenSmallBlock() {
        val placements = packTiles(tiles(Small, TileSize.FullWidthTall, Small))
        assertEquals(0 to 0, placements.cellOf("t0"))
        assertEquals(0 to 2, placements.cellOf("t1"))
        assertEquals(0 to 5, placements.cellOf("t2"))
    }

    @Test
    fun alignmentFollowsTheLastFullWidthTile() {
        val placements = packTiles(tiles(TileSize.FullWidthTall, Medium, Medium, Medium, Medium))
        assertEquals(listOf(3, 3, 3, 5), placements.drop(1).map { it.row })
        val aligned = packTiles(tiles(TileSize.FullWidthTall, Medium))
        assertEquals(5, aligned.alignToBlockRow(5))
        assertEquals(5, aligned.alignToBlockRow(4))
        assertEquals(3, aligned.alignToBlockRow(3))
    }

    @Test
    fun randomListsNeverOverlapAndStayInsideTheGrid() {
        val random = Random(42)
        repeat(300) {
            val list = tiles(*Array(random.nextInt(1, 30)) { TileSize.entries[random.nextInt(TileSize.entries.size)] })
            val taken = mutableSetOf<Pair<Int, Int>>()
            for (placement in packTiles(list)) {
                assertTrue(placement.column >= 0 && placement.row >= 0)
                assertTrue(placement.endColumn <= START_GRID_COLUMNS)
                if (placement.tile.size != Small) assertEquals(0, placement.column % 2)
                for (row in placement.row until placement.endRow) {
                    for (column in placement.column until placement.endColumn) {
                        assertTrue("cell ($column, $row) used twice", taken.add(column to row))
                    }
                }
            }
        }
    }

    @Test
    fun folderChildrenPackLikeTheStartGrid() {
        // Folder panels pack their children with the same function on the same six columns.
        val children = tiles(Small, Small, Small, Medium)
        assertEquals(packTiles(children), packTiles(children, START_GRID_COLUMNS))
        assertEquals(2 to 0, packTiles(children, START_GRID_COLUMNS).cellOf("t3"))
    }

    @Test
    fun smallsSkipQuadrantsOutsideAnOddWidthGrid() {
        val placements = packTiles(tiles(Small, Small, Small, Small), columns = 3)
        assertTrue(placements.all { it.endColumn <= 3 })
        assertEquals(4, placements.map { it.column to it.row }.toSet().size)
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
