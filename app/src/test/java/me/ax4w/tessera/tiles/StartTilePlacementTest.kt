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
        assertEquals(TileCell(0, 0), later[1].startCell)
        assertEquals(TileCell(4, 0), later[0].startCell)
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
    fun mixedSizesCanLeaveGapsAtIndividualCells() {
        val tiles = listOf(
            tile("top", TileSize.Small).copy(startCell = TileCell(0, 0)),
            tile("wide", TileSize.Wide).copy(startCell = TileCell(2, 0)),
            tile("bottom", TileSize.Medium).copy(startCell = TileCell(0, 4)),
        )
        val moved = tiles.withStartTileMoved("bottom", TileCell(1, 2), setOf("top", "wide", "bottom"))
        val cells = placeStartTiles(moved).associate { it.tile.id to it.cell }
        assertEquals(mapOf("top" to TileCell(0, 0), "wide" to TileCell(2, 0), "bottom" to TileCell(1, 2)), cells)
    }

    @Test
    fun droppingOnATileCanSwapTheirCellsWithoutMovingOtherTiles() {
        val tiles = tiles(TileSize.Medium, TileSize.Medium, TileSize.Medium)
        val moved = moveStartTile(placeStartTiles(tiles), "t0", TileCell(4, 0))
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
        val moved = moveStartTile(placeStartTiles(tiles), "wide", TileCell(-1, -1)).associate { it.tile.id to it.cell }
        assertEquals(
            mapOf("wide" to TileCell(0, 0), "right" to TileCell(4, 0), "left" to TileCell(0, 2), "middle" to TileCell(2, 2)),
            moved,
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
        assertEquals(TileCell(2, 1), shrunk.single { it.id == "right" }.startCell)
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
        val placed = placeStartTiles(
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
        val grid = placeStartTiles(listOf(tile))
        assertEquals(TileCell(0, 0), grid.single().cell)
        val moved = moveStartTile(grid, tile.id, TileCell(Int.MAX_VALUE, Int.MAX_VALUE))
        assertEquals(TileCell(2, 0), moved.single().cell)
    }
}
