// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.tiles

import kotlin.math.abs
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests the saved Start grid and the placement rules shared by preview and commit. */
class StartTilePlacementTest {

    @Test
    fun layoutsWithoutSavedCellsKeepTheirSlotsUntilATileActuallyMoves() {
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
        // The hidden tile keeps its place in the list but forgets its cell, so it goes below the
        // arrangement when it comes back instead of pushing tiles placed since.
        assertNull(later.last().startCell)
        assertSame(later, later.withStartTileMovedBy("small", 1, ids))
        val earlier = later.withStartTileMovedBy("small", -1, ids)
        assertEquals(tiles.dropLast(1), earlier.dropLast(1))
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
    fun mixedSizesCanLeaveGapsAndStartOnAnyCell() {
        val tiles = listOf(
            tile("top", TileSize.Small).copy(startCell = TileCell(0, 0)),
            tile("wide", TileSize.Wide).copy(startCell = TileCell(2, 0)),
            tile("bottom", TileSize.Medium).copy(startCell = TileCell(0, 4)),
        )
        val ids = setOf("top", "wide", "bottom")
        val gap = placeStartTiles(tiles.withStartTileMoved("bottom", TileCell(4, 2), ids)).associate { it.tile.id to it.cell }
        assertEquals(mapOf("top" to TileCell(0, 0), "wide" to TileCell(2, 0), "bottom" to TileCell(4, 2)), gap)
        // Any cell works, also one between where two medium tiles would sit; rows stop below the grid.
        val between = placeStartTiles(tiles.withStartTileMoved("bottom", TileCell(3, 3), ids)).associate { it.tile.id to it.cell }
        assertEquals(TileCell(3, 2), between["bottom"])
    }

    @Test
    fun smallTilesTakeAnyCell() {
        val tiles = listOf(tile("small", TileSize.Small), tile("medium")).mapIndexed { i, t -> t.copy(startCell = TileCell(2 * i, 0)) }
        val moved = placeStartTiles(tiles.withStartTileMoved("small", TileCell(1, 1), setOf("small", "medium")))
        assertEquals(TileCell(1, 1), moved.single { it.tile.id == "small" }.cell)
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
    fun movesStoreTheTilesInReadingOrderAndPackedMovesForgetTheCells() {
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
        // Row 1 is empty now, so it goes and the medium tile moves up.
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

    /** Without gaps: a wide tile dropped on a row of small tiles goes above it, the row stays a row. */
    @Test
    fun aPackedDropAboveARowOfSmallTilesPushesTheRowDown() {
        val tiles = tiles(TileSize.Small, TileSize.Small, TileSize.Small, TileSize.Small, TileSize.Medium, TileSize.Wide)
        val packed = packTiles(tiles)
        assertEquals(TileCell(0, 1), packed.last().cell)
        val order = packedOrderAfterDrop(packed, "t5", TileCell(0, 0))
        assertEquals(listOf("t5", "t4", "t0", "t1", "t2", "t3"), order)
        val byId = tiles.associateBy { it.id }
        val cells = packTiles(order.map(byId::getValue)).associate { it.tile.id to it.cell }
        assertEquals(TileCell(0, 0), cells["t5"])
        assertEquals(TileCell(4, 0), cells["t4"])
        assertEquals((0..3).map { TileCell(it, 2) }, listOf("t0", "t1", "t2", "t3").map(cells::getValue))
    }

    /** A later tile that filled a hole above earlier ones stays there: picking a tile up changes nothing. */
    @Test
    fun aPackedDropInPlaceKeepsTheOrder() {
        val tiles = tiles(TileSize.Small, TileSize.Small, TileSize.Small, TileSize.Wide, TileSize.Medium)
        val packed = packTiles(tiles)
        // abc.mm / wwwwmm: the medium tile filled the hole beside the small row, above the wide one.
        assertEquals(TileCell(4, 0), packed.last().cell)
        assertEquals(tiles.map { it.id }, packedOrderAfterDrop(packed, "t0", TileCell(0, 0)))
    }

    /** A swap of two small tiles leaves a tile that filled a hole above earlier ones in place. */
    @Test
    fun aPackedSwapMovesOnlyTheSwappedTiles() {
        val tiles = tiles(TileSize.Small, TileSize.Small, TileSize.Small, TileSize.Wide, TileSize.Medium)
        val packed = packTiles(tiles)
        val order = packedOrderAfterDrop(packed, "t0", TileCell(1, 0))
        val byId = tiles.associateBy { it.id }
        val before = packed.associate { it.tile.id to it.cell }
        val after = packTiles(order.map(byId::getValue)).associate { it.tile.id to it.cell }
        assertEquals(before - "t0" - "t1", after - "t0" - "t1")
        assertEquals(TileCell(1, 0), after["t0"])
        assertEquals(TileCell(0, 0), after["t1"])
    }

    @Test
    fun aVisibleOrderKeepsHiddenTilesInPlaceAndForgetsCells() {
        val tiles = listOf(tile("a"), tile("hidden"), tile("b").copy(startCell = TileCell(0, 2)), tile("c"))
        val reordered = tiles.withVisibleOrder(listOf("c", "a", "b"))
        assertEquals(listOf("c", "hidden", "a", "b"), reordered.map { it.id })
        assertEquals(null, reordered.single { it.id == "b" }.startCell)
        assertSame(tiles, tiles.withVisibleOrder(listOf("a", "b", "c")))
    }

    /** Nudging a tile onto part of a same-size neighbor swaps the two; nothing else moves. */
    @Test
    fun aNudgeOntoASameSizeNeighborSwapsThem() {
        val packed = packTiles(tiles(TileSize.Medium, TileSize.Medium, TileSize.Medium))
        assertEquals(listOf("t1", "t0", "t2"), packedOrderAfterDrop(packed, "t0", TileCell(1, 0)))
        val ids = setOf("t0", "t1", "t2")
        val arranged = tiles(TileSize.Medium, TileSize.Medium, TileSize.Medium).mapIndexed { i, t ->
            t.copy(startCell = TileCell(2 * i, 0))
        }
        val cells = placeStartTiles(arranged.withStartTileMoved("t0", TileCell(1, 0), ids)).associate { it.tile.id to it.cell }
        assertEquals(mapOf("t0" to TileCell(2, 0), "t1" to TileCell(0, 0), "t2" to TileCell(4, 0)), cells)
    }

    /** Tiles pushed down together keep their order in the column. */
    @Test
    fun tilesPushedDownKeepTheirOrder() {
        val tiles = listOf(
            tile("y", TileSize.Small).copy(startCell = TileCell(0, 0)),
            tile("z", TileSize.Small).copy(startCell = TileCell(0, 1)),
            tile("m").copy(startCell = TileCell(2, 1)),
        )
        val cells = placeStartTiles(tiles.withStartTileMoved("m", TileCell(0, 0), setOf("y", "z", "m"))).associate { it.tile.id to it.cell }
        assertEquals(mapOf("m" to TileCell(0, 0), "y" to TileCell(0, 2), "z" to TileCell(0, 3)), cells)
    }

    /** With gaps, a filled widget slot grows like a resize: the slot stays, the neighbor in its way moves. */
    @Test
    fun aFilledWidgetSlotPushesItsNeighborLikeAResize() {
        val tiles = listOf(
            tile("left").copy(startCell = TileCell(0, 0)),
            tile("mid").copy(startCell = TileCell(2, 0)),
            Tile("slot", TileKind.Widget("slot"), TileSize.Medium, startCell = TileCell(4, 0)),
        )
        val widget = TileKind.Widget("slot", appWidgetId = 7)
        val filled = tiles.withWidgetFilled("slot", widget, TileSize.Wide, setOf("left", "mid", "slot"))
        val cells = placeStartTiles(filled).associate { it.tile.id to it.cell }
        assertEquals(TileCell(2, 0), cells["slot"])
        assertEquals(TileCell(2, 2), cells["mid"])
        assertEquals(widget, filled.single { it.id == "slot" }.kind)
        // Without gaps the size just changes in place.
        assertEquals(TileSize.Wide, tiles.withWidgetFilled("slot", widget, TileSize.Wide, null).single { it.id == "slot" }.size)
    }

    /** [placements] as text, one letter per cell, so a failing arrangement can be read. */
    private fun picture(placements: List<TilePlacement>, columns: Int): String =
        (0 until placements.rowCount()).joinToString("\n") { row ->
            (0 until columns).joinToString("") { column ->
                placements.firstOrNull { column in it.column until it.endColumn && row in it.row until it.endRow }?.tile?.id ?: "."
            }
        }

    /** The row tile [id] starts on in [placements]. */
    private fun cellRow(placements: List<TilePlacement>, id: String): Int = placements.single { it.tile.id == id }.row

    /** The packed grid of [tiles] after a drop of [id] on [cell]. */
    private fun packedAfterDrop(tiles: List<Tile>, id: String, cell: TileCell, columns: Int): List<TilePlacement> {
        val byId = tiles.associateBy { it.id }
        return packTiles(packedOrderAfterDrop(packTiles(tiles, columns), id, cell, columns).map(byId::getValue), columns)
    }

    /**
     * A medium tile dropped half onto its neighbors lines up with them and swaps with one. Without that, a drop
     * one cell off moved every tile of the screen.
     */
    @Test
    fun aDropHalfOntoSameSizeTilesOnlySwapsTwo() {
        for (columns in listOf(4, 6, 8)) {
            val tiles = ('a'..'x').map { tile(it.toString()) }
            val before = packTiles(tiles, columns).associate { it.tile.id to it.cell }
            for (row in 0..5) {
                for (column in 0..columns - 2) {
                    val target = TileCell(column, row)
                    val packed = packedAfterDrop(tiles, "f", target, columns)
                    val gaps = moveStartTile(placeStartTiles(tiles, columns), "f", target, columns)
                    for (after in listOf(packed, gaps)) {
                        val moved = after.filter { before.getValue(it.tile.id) != it.cell }.map { it.tile.id }
                        // Without gaps a drop in the tile's own row slides the tiles between; everything else stays.
                        val slid = after === packed && moved.all { before.getValue(it).row == before.getValue("f").row } &&
                            cellRow(after, "f") == before.getValue("f").row
                        assertTrue("f to $target on $columns columns moved $moved:\n${picture(after, columns)}", slid || moved.size <= 2)
                        val cell = after.single { it.tile.id == "f" }.cell
                        assertTrue(abs(cell.column - column) <= 1 && abs(cell.row - row) <= 1)
                    }
                }
            }
        }
    }

    /** Within its row a tile is inserted: the ones between slide over, in their order, and the row below stays. */
    @Test
    fun aDropInTheSameRowSlidesTheTilesBetween() {
        val tiles = listOf(tile("a"), tile("s", TileSize.Small), tile("b"), tile("c", TileSize.Wide), tile("d"))
        assertEquals("bbaas.\nbbaadd\nccccdd\ncccc..", picture(packedAfterDrop(tiles, "b", TileCell(0, 0), 6), 6))
        assertEquals("sbbaa.\n.bbaa.\nccccdd\nccccdd", picture(packedAfterDrop(tiles, "a", TileCell(3, 0), 6), 6))
        // With gaps, tiles stay where they were put: the two swap.
        val gaps = moveStartTile(placeStartTiles(tiles), "b", TileCell(0, 0))
        assertEquals("bbsaa.\nbb.aa.\nccccdd\nccccdd", picture(gaps, 6))
    }

    /** A medium tile beside a block of four small ones: it goes between their columns or past them, from either side. */
    @Test
    fun aDropIntoABlockOfSmallTilesSplitsItsColumns() {
        val small = TileSize.Small
        val after = listOf(tile("a", small), tile("b", small), tile("m"), tile("n"), tile("c", small), tile("d", small), tile("o"))
        assertEquals("abmmnn\ncdmmnn\noo....\noo....", picture(packTiles(after), 6))
        val before = listOf(tile("m"), tile("a", small), tile("b", small), tile("n"), tile("c", small), tile("d", small), tile("o"))
        assertEquals("mmabnn\nmmcdnn\noo....\noo....", picture(packTiles(before), 6))
        val far = listOf(tile("a", small), tile("b", small), tile("n"), tile("m"), tile("c", small), tile("d", small), tile("o"))
        val split = "ammbnn\ncmmdnn\noo....\noo...."
        for (tiles in listOf(after, before)) {
            assertEquals(split, picture(packedAfterDrop(tiles, "m", TileCell(1, 0), 6), 6))
            assertEquals(split, picture(moveStartTile(placeStartTiles(tiles), "m", TileCell(1, 0)), 6))
        }
        assertEquals(split, picture(packedAfterDrop(far, "m", TileCell(1, 0), 6), 6))
        // Dropped on the whole block, the two change places.
        val swapped = "mmabnn\nmmcdnn\noo....\noo...."
        assertEquals(swapped, picture(packedAfterDrop(after, "m", TileCell(0, 0), 6), 6))
        assertEquals(swapped, picture(moveStartTile(placeStartTiles(after), "m", TileCell(0, 0)), 6))
    }

    /** Packing must not pull the dropped tile into a hole elsewhere: the tile after it fills that one instead. */
    @Test
    fun aDroppedTileStaysNearTheFingerWhenThereIsAHoleAbove() {
        val sizes = listOf("Small", "Small", "Medium", "Medium", "Small", "Wide", "Large", "Medium", "Medium", "Medium", "FullWidth")
        val tiles = sizes.mapIndexed { index, size -> tile(('a' + index).toString(), TileSize.valueOf(size)) }
        val after = packedAfterDrop(tiles, "h", TileCell(4, 3), columns = 8)
        val cell = after.single { it.tile.id == "h" }.cell
        assertTrue(picture(after, columns = 8), abs(cell.column - 4) + abs(cell.row - 3) <= 1)
    }

    /** Between tiles there is no neighbor to line up with: with gaps, a drop on free space stays on its cell. */
    @Test
    fun aDropOnFreeSpaceOrSmallTilesIsNotMoved() {
        val tiles = listOf(
            tile("a").copy(startCell = TileCell(0, 0)),
            tile("s", TileSize.Small).copy(startCell = TileCell(4, 0)),
            tile("m").copy(startCell = TileCell(0, 2)),
        )
        val placed = placeStartTiles(tiles)
        assertEquals(TileCell(3, 1), moveStartTile(placed, "m", TileCell(3, 1)).single { it.tile.id == "m" }.cell)
        assertEquals(TileCell(3, 0), moveStartTile(placed, "m", TileCell(3, 0)).single { it.tile.id == "m" }.cell)
    }

    /** Whatever is dropped wherever: no tile is lost, none overlap and none leave the grid. */
    @Test
    fun everyDropAndResizeLeavesAValidGrid() {
        val random = Random(SEED)
        for (columns in listOf(4, 6, 8)) {
            repeat(ROUNDS) {
                var tiles = List(random.nextInt(2, 14)) { Tile("t$it", TileKind.Widget("t$it"), TileSize.entries.random(random)) }
                val ids = tiles.mapTo(HashSet()) { it.id }
                repeat(6) {
                    val id = ids.random(random)
                    val cell = TileCell(random.nextInt(-2, columns + 2), random.nextInt(-2, 20))
                    assertValid(packedAfterDrop(tiles.withoutStartCells(), id, cell, columns), ids, columns)
                    tiles = when (random.nextInt(3)) {
                        0 -> tiles.withStartTileResized(id, TileSize.entries.random(random), ids, columns)
                        1 -> tiles.withStartTileMovedBy(id, random.nextInt(-2, 3), ids, columns)
                        else -> tiles.withStartTileMoved(id, cell, ids, columns)
                    }
                    assertValid(placeStartTiles(tiles, columns), ids, columns)
                }
            }
        }
    }

    /** Fails unless [placements] hold every one of [ids] once, inside [columns], without overlaps. */
    private fun assertValid(placements: List<TilePlacement>, ids: Set<String>, columns: Int) {
        assertEquals(ids.sorted(), placements.map { it.tile.id }.sorted())
        val cells = placements.flatMap { slot ->
            (slot.row until slot.endRow).flatMap { row -> (slot.column until slot.endColumn).map { TileCell(it, row) } }
        }
        assertEquals("tiles overlap", cells.size, cells.toSet().size)
        assertTrue(cells.all { it.column in 0 until columns && it.row >= 0 })
    }

    private companion object {
        /** Fixed, so a failure can be repeated. */
        const val SEED = 5

        /** Layouts tried per grid width. */
        const val ROUNDS = 300
    }
}
