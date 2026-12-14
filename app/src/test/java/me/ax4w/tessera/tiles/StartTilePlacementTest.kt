// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.tiles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/** Tests the saved Start grid and the placement rules shared by preview and commit. */
class StartTilePlacementTest {

    @Test
    fun legacyLayoutsKeepTheirSlotsUntilATileActuallyMoves() {
        val tiles = tiles(TileSize.Small, TileSize.Small, TileSize.Wide)
        val packed = packTiles(tiles)
        assertEquals(packed, placeStartTiles(tiles))
        assertSame(tiles, tiles.withStartTileMoved("t0", packed.first().cell, visibleIds = tiles.map { it.id }.toSet()))
    }

    @Test
    fun accessibilityMovesPastAWiderNeighborInBothDirections() {
        val tiles = listOf(
            tile("small", TileSize.Small).copy(startCell = TileCell(0, 0)),
            tile("wide", TileSize.Wide).copy(startCell = TileCell(2, 0)),
            tile("hidden").copy(startCell = TileCell(0, 5)),
        )
        val ids = setOf("small", "wide")
        val later = tiles.withStartTileMovedBy("small", 1, ids)
        assertEquals(TileCell(0, 0), later.single { it.id == "wide" }.startCell)
        assertEquals(TileCell(4, 0), later.single { it.id == "small" }.startCell)
        // Stored in the new order, so the packed grid (gaps off) keeps it too.
        assertEquals(listOf("wide", "small", "hidden"), later.map { it.id })
        assertSame(tiles.last(), later.last())
        assertSame(later, later.withStartTileMovedBy("small", 1, ids))
        val earlier = later.withStartTileMovedBy("small", -1, ids)
        assertEquals(tiles, earlier)
    }

    @Test
    fun accessibilityMovesFollowVisualOrderAcrossMixedFootprints() {
        val tiles = tiles(TileSize.Small, TileSize.Wide, TileSize.Small, TileSize.Large, TileSize.Medium)
        val ids = tiles.mapTo(HashSet()) { it.id }
        val order = placeStartTiles(tiles).sortedWith(compareBy({ it.row }, { it.column })).map { it.tile.id }
        for (index in 0 until order.lastIndex) {
            val moved = tiles.withStartTileMovedBy(order[index], 1, ids)
            val expected = order.toMutableList().apply { add(index + 1, removeAt(index)) }
            assertEquals(expected, placeStartTiles(moved).map { it.tile.id })
        }
    }

    @Test
    fun mixedSizesCanLeaveGapsButBigTilesSnapToBlocks() {
        val tiles = listOf(
            tile("top", TileSize.Small).copy(startCell = TileCell(0, 0)),
            tile("wide", TileSize.Wide).copy(startCell = TileCell(2, 0)),
            tile("bottom", TileSize.Medium).copy(startCell = TileCell(0, 4)),
        )
        val ids = setOf("top", "wide", "bottom")
        val gap = placeStartTiles(tiles.withStartTileMoved("bottom", TileCell(4, 2), ids)).associate { it.tile.id to it.cell }
        assertEquals(mapOf("top" to TileCell(0, 0), "wide" to TileCell(2, 0), "bottom" to TileCell(4, 2)), gap)
        // A cell between two blocks snaps back onto one.
        val between = placeStartTiles(tiles.withStartTileMoved("bottom", TileCell(3, 3), ids)).associate { it.tile.id to it.cell }
        assertEquals(TileCell(2, 2), between["bottom"])
    }

    @Test
    fun smallTilesTakeAnyQuarterOfABlock() {
        val tiles = listOf(tile("small", TileSize.Small), tile("medium")).mapIndexed { i, t -> t.copy(startCell = TileCell(2 * i, 0)) }
        val moved = placeStartTiles(tiles.withStartTileMoved("small", TileCell(1, 1), setOf("small", "medium")))
        assertEquals(TileCell(1, 1), moved.single { it.tile.id == "small" }.cell)
    }

    /** Layouts saved with half-block offsets (an earlier version of this change) come back on the blocks. */
    @Test
    fun savedHalfBlockCellsSnapBackOntoTheBlocks() {
        val tiles = listOf(
            tile("left").copy(startCell = TileCell(1, 1)),
            tile("right", TileSize.Wide).copy(startCell = TileCell(2, 3)),
        )
        val cells = placeStartTiles(tiles).associate { it.tile.id to it.cell }
        assertEquals(mapOf("left" to TileCell(0, 0), "right" to TileCell(2, 2)), cells)
    }

    /** No empty row shows below a three-row widget, wherever it sits; the tiles under it start right below. */
    @Test
    fun aThreeRowWidgetLeavesNoEmptyRowBelowIt() {
        val tiles = listOf(tile("top"), tile("widget", TileSize.FullWidthTall), tile("medium"))
        val ids = tiles.mapTo(HashSet()) { it.id }
        assertEquals(listOf(TileCell(0, 0), TileCell(0, 2), TileCell(0, 5)), placeStartTiles(tiles).map { it.cell })
        // Dropped far below: one row under the rest, right below the widget on screen.
        val moved = tiles.withStartTileMoved("medium", TileCell(2, 99), ids)
        assertEquals(TileCell(2, 5), placeStartTiles(moved).single { it.tile.id == "medium" }.cell)
        // The widget moved to the top: the tiles below it follow right under it.
        val widgetUp = placeStartTiles(tiles.withStartTileMoved("widget", TileCell(0, 0), ids)).associate { it.tile.id to it.cell }
        assertEquals(mapOf("widget" to TileCell(0, 0), "top" to TileCell(0, 3), "medium" to TileCell(0, 5)), widgetUp)
    }

    /** A finger right under a left-out row targets the row below it on the block grid, never the empty row. */
    @Test
    fun dropCellsAddBackTheRowsLeftOutOnScreen() {
        val arranged = arrangeStartTiles(listOf(tile("widget", TileSize.FullWidthTall), tile("medium")))
        assertEquals(TileCell(2, 4), dropCell(arranged, TileSize.Medium, 2.2f, 3.1f))
        assertEquals(TileCell(3, 4), dropCell(arranged, TileSize.Small, 3.2f, 2.6f))
        assertEquals(TileCell(3, 2), dropCell(arranged, TileSize.Small, 3.2f, 2.4f))
        assertEquals(TileCell(0, 0), dropCell(arranged, TileSize.FullWidthTall, 0f, 0.4f))
    }

    /** The block grid keeps a lone empty row above big tiles; the screen leaves it out. */
    @Test
    fun aLoneEmptyRowStaysOnTheBlockGridButNotOnScreen() {
        val tiles = listOf(
            tile("small", TileSize.Small).copy(startCell = TileCell(0, 0)),
            tile("medium").copy(startCell = TileCell(2, 2)),
        )
        assertEquals(listOf(TileCell(0, 0), TileCell(2, 2)), arrangeStartTiles(tiles).map { it.cell })
        assertEquals(listOf(TileCell(0, 0), TileCell(2, 1)), placeStartTiles(tiles).map { it.cell })
    }

    /** As on Windows 10 Mobile: medium tiles right below a row of small tiles, a partly filled row keeps its gap. */
    @Test
    fun mediumTilesFollowARowOfSmallTilesDirectly() {
        val smalls = List(6) { tile("s$it", TileSize.Small).copy(startCell = TileCell(it, 0)) }
        val mediums = List(3) { tile("m$it").copy(startCell = TileCell(it * 2, 2)) }
        assertEquals(List(3) { TileCell(it * 2, 1) }, placeStartTiles(smalls + mediums).drop(6).map { it.cell })
        // A medium beside the small tiles reaches into the second row, so that row stays.
        val beside = smalls.take(4) + tile("beside").copy(startCell = TileCell(4, 0)) + mediums.take(2)
        assertEquals(listOf(TileCell(0, 2), TileCell(2, 2)), placeStartTiles(beside).takeLast(2).map { it.cell })
    }

    @Test
    fun movesStoreTheTilesInBlockOrderAndPackedMovesForgetTheCells() {
        val tiles = tiles(TileSize.Medium, TileSize.Medium, TileSize.Medium)
        val ids = tiles.mapTo(HashSet()) { it.id }
        val moved = tiles.withStartTileMoved("t0", TileCell(4, 2), ids)
        assertEquals(listOf("t1", "t2", "t0"), moved.map { it.id })
        assertEquals(List(3) { null }, moved.withoutStartCells().map { it.startCell })
        assertSame(tiles, tiles.withoutStartCells())
    }

    @Test
    fun droppingOnATileCanSwapTheirCellsWithoutMovingOtherTiles() {
        val tiles = tiles(TileSize.Medium, TileSize.Medium, TileSize.Medium)
        val moved = moveStartTile(arrangeStartTiles(tiles), "t0", TileCell(4, 0))
        val cells = moved.associate { it.tile.id to it.cell }
        assertEquals(mapOf("t0" to TileCell(4, 0), "t1" to TileCell(2, 0), "t2" to TileCell(0, 0)), cells)
    }

    @Test
    fun wideDropMovesOnlyOverlappingTilesBelowTheNewFootprint() {
        val tiles = listOf(
            tile("left").copy(startCell = TileCell(0, 0)),
            tile("middle").copy(startCell = TileCell(2, 0)),
            tile("right").copy(startCell = TileCell(4, 0)),
            tile("wide", TileSize.Wide).copy(startCell = TileCell(0, 2)),
        )
        val moved = moveStartTile(arrangeStartTiles(tiles), "wide", TileCell(-1, -1)).associate { it.tile.id to it.cell }
        assertEquals(
            mapOf("wide" to TileCell(0, 0), "right" to TileCell(4, 0), "left" to TileCell(0, 2), "middle" to TileCell(2, 2)),
            moved,
        )
    }

    /** A wide tile that can't take a medium tile's old spot lands right below it and pushes the rest down. */
    @Test
    fun aDisplacedTileLandsRightBelowTheDropAndPushesTheTilesBelowDown() {
        val tiles = listOf(
            tile("photos", TileSize.Wide).copy(startCell = TileCell(0, 0)),
            tile("folder").copy(startCell = TileCell(4, 0)),
            tile("web", TileSize.Wide).copy(startCell = TileCell(0, 2)),
            tile("phone").copy(startCell = TileCell(4, 2)),
            tile("messaging").copy(startCell = TileCell(0, 4)),
            tile("settings", TileSize.Small).copy(startCell = TileCell(2, 4)),
        )
        val cells = placeStartTiles(tiles.withStartTileMoved("folder", TileCell(0, 2), tiles.mapTo(HashSet()) { it.id }))
            .associate { it.tile.id to it.cell }
        assertEquals(
            mapOf(
                "photos" to TileCell(0, 0),
                "folder" to TileCell(0, 2),
                "phone" to TileCell(4, 2),
                "web" to TileCell(0, 4),
                "messaging" to TileCell(0, 6),
                "settings" to TileCell(2, 6),
            ),
            cells,
        )
    }

    @Test
    fun resizingSavesDisplacedPositionsAndNewTilesGoBelowTheArrangement() {
        val tiles = listOf(
            tile("left").copy(startCell = TileCell(0, 0)),
            tile("right").copy(startCell = TileCell(2, 0)),
        )
        val resized = tiles.withStartTileResized("left", TileSize.Wide, setOf("left", "right"))
        val cells = placeStartTiles(resized + tile("new")).associate { it.tile.id to it.cell }
        assertEquals(mapOf("left" to TileCell(0, 0), "right" to TileCell(2, 2), "new" to TileCell(0, 4)), cells)
        val shrunk = resized.withStartTileResized("left", TileSize.Small, setOf("left", "right"))
        // Row 1 is empty, but removing it alone would put the medium tile half a block off.
        assertEquals(TileCell(2, 2), shrunk.single { it.id == "right" }.startCell)
    }

    @Test
    fun draggingALoneTileDownCannotGrowTheGrid() {
        var tiles = listOf(tile("small", TileSize.Small))
        repeat(5) {
            tiles = tiles.withStartTileMoved("small", TileCell(it, 99), setOf("small"))
            val only = placeStartTiles(tiles).single()
            assertEquals(TileCell(it, 0), only.cell)
        }
    }

    @Test
    fun movingTilesPastEachOtherCannotBuildEmptyRowsAboveThem() {
        var tiles = listOf(tile("a", TileSize.Small), tile("b", TileSize.Small))
        repeat(6) { turn ->
            val id = if (turn % 2 == 0) "a" else "b"
            tiles = tiles.withStartTileMoved(id, TileCell(0, 99), setOf("a", "b"))
            assertEquals(listOf(0, 1), placeStartTiles(tiles).map { it.row })
        }
    }

    @Test
    fun aLargerTileSupportsTheNextRowAndKeepsPartialGaps() {
        val placed = arrangeStartTiles(
            listOf(
                tile("medium").copy(startCell = TileCell(2, 3)),
                tile("small", TileSize.Small).copy(startCell = TileCell(0, 7)),
            ),
        )
        assertEquals(listOf(TileCell(2, 0), TileCell(0, 2)), placed.map { it.cell })
        assertEquals(2, placed.lastDropRow("small"))
        val moved = moveStartTile(placed, "small", TileCell(4, 99))
        assertEquals(listOf(TileCell(2, 0), TileCell(4, 2)), moved.map { it.cell })
    }

    @Test
    fun invalidSavedRowsFallBackAndHugeDragOffsetsAreClamped() {
        val tile = tile("wide", TileSize.Wide).copy(startCell = TileCell(Int.MAX_VALUE, Int.MAX_VALUE))
        val grid = arrangeStartTiles(listOf(tile))
        assertEquals(TileCell(0, 0), grid.single().cell)
        val moved = moveStartTile(grid, tile.id, TileCell(Int.MAX_VALUE, Int.MAX_VALUE))
        assertEquals(TileCell(2, 0), moved.single().cell)
    }
}
