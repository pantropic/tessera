// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.tiles

import org.junit.Assert.assertEquals
import org.junit.Test

class TileSpanTest {

    private fun tile(id: String, columns: Int, rows: Int) =
        Tile(id, TileKind.Weather, TileSpan(columns, rows).contentSize(), span = TileSpan(columns, rows))

    @Test
    fun `free sizes pick a content layout`() {
        assertEquals(TileSize.Small, TileSpan(1, 4).contentSize())
        assertEquals(TileSize.Medium, TileSpan(3, 3).contentSize())
        assertEquals(TileSize.Wide, TileSpan(5, 2).contentSize())
        assertEquals(TileSize.Large, TileSpan(6, 4).contentSize())
    }

    @Test
    fun `packing uses the free footprint`() {
        val placed = packTiles(listOf(tile("a", 3, 3), tile("b", 3, 1), tile("c", 6, 1)))
        assertEquals(listOf(0 to 0, 3 to 0, 0 to 3), placed.map { it.column to it.row })
        assertEquals(listOf(3 to 3, 3 to 1, 6 to 1), placed.map { it.columnSpan to it.rowSpan })
    }

    @Test
    fun `a footprint is kept inside the grid`() {
        val placed = packTiles(listOf(tile("a", 6, 9)), columns = 4).single()
        assertEquals(4 to MAX_SPAN_ROWS, placed.columnSpan to placed.rowSpan)
    }

    @Test
    fun `every free size has a shape it allows`() {
        for (columns in 1..6) {
            for (rows in 1..MAX_SPAN_ROWS) {
                val tile = tile("a", columns, rows)
                assert(effectiveShape(tile) in allowedShapes(tile))
            }
        }
    }
}
