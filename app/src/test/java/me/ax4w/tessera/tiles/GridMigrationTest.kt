// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.tiles

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import me.ax4w.tessera.tiles.TileSize.Large
import me.ax4w.tessera.tiles.TileSize.Medium
import me.ax4w.tessera.tiles.TileSize.Small
import me.ax4w.tessera.tiles.TileSize.Wide
import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests for [inOneByOneGridOrder] and the layout version that triggers it. */
class GridMigrationTest {

    private fun List<TilePlacement>.cells() = associate { it.tile.id to it.cell }

    /**
     * A real start screen from the 2×2 grid: a large tile, rows of medium tiles, and two blocks of
     * four small tiles beside a wide and between two medium tiles. Reordered, the 1×1 grid shows it
     * exactly as before.
     */
    @Test
    fun aFullLayoutFromThe2x2GridLooksTheSameOnThe1x1Grid() {
        val stored = listOf(
            tile("spotify", Large), tile("weather"), tile("ai"), tile("car"), tile("finance"), tile("social"),
            tile("screentime", Wide), tile("phone", Small), tile("plant", Small), tile("link", Small), tile("ring", Small),
            tile("photos"), tile("aurora", Small), tile("calendar", Small), tile("mail", Small), tile("firefox", Small),
            tile("clock"),
        )
        val expected = mapOf(
            "spotify" to TileCell(0, 0), "weather" to TileCell(4, 0), "ai" to TileCell(4, 2),
            "car" to TileCell(0, 4), "finance" to TileCell(2, 4), "social" to TileCell(4, 4),
            "screentime" to TileCell(0, 6), "phone" to TileCell(4, 6), "plant" to TileCell(5, 6),
            "link" to TileCell(4, 7), "ring" to TileCell(5, 7),
            "photos" to TileCell(0, 8), "aurora" to TileCell(2, 8), "calendar" to TileCell(3, 8),
            "mail" to TileCell(2, 9), "firefox" to TileCell(3, 9), "clock" to TileCell(4, 8),
        )
        assertEquals(expected, packTiles(stored.inOneByOneGridOrder()).cells())
    }

    @Test
    fun foldersAppsTakeTheReadingOrderOfTheirOld2x2Placement() {
        val apps = listOf("a", "b", "c", "d").map { FolderApp(appKey(it), size = Small) } + FolderApp(appKey("e"))
        val folder = Tile("f", TileKind.Folder("f", "F", apps))
        val migrated = listOf(folder).inOneByOneGridOrder().single().kind as TileKind.Folder
        // Old: a b in row 0, c d in row 1, e beside them; read row by row.
        assertEquals(listOf("a", "b", "e", "c", "d").map(::appKey), migrated.apps.map { it.app })
    }

    @Test
    fun onlyLayoutsWithoutAGridVersionAreReordered() {
        val tiles = """[
            {"id":"s1","kind":{"type":"app","app":{"packageName":"s1","className":"c","userSerial":0}},"size":"Small"},
            {"id":"s2","kind":{"type":"app","app":{"packageName":"s2","className":"c","userSerial":0}},"size":"Small"},
            {"id":"s3","kind":{"type":"app","app":{"packageName":"s3","className":"c","userSerial":0}},"size":"Small"},
            {"id":"m","kind":{"type":"app","app":{"packageName":"m","className":"c","userSerial":0}},"size":"Medium"}
        ]"""
        val old = TileLayoutSerializer.fromJson(Json.parseToJsonElement("""{"tiles":$tiles,"seeded":true}""").jsonObject)
        assertEquals(listOf("s1", "s2", "m", "s3"), old.tiles.map { it.id })
        assertEquals(ONE_BY_ONE_GRID_VERSION, old.gridVersion)
        val current = TileLayoutSerializer.fromJson(Json.parseToJsonElement("""{"tiles":$tiles,"gridVersion":2}""").jsonObject)
        assertEquals(listOf("s1", "s2", "s3", "m"), current.tiles.map { it.id })
    }

    @Test
    fun reorderingTwiceChangesNothing() {
        val stored = tiles(Medium, Small, Small, Small, Small, Wide, Small, Medium)
        val once = stored.inOneByOneGridOrder()
        assertEquals(packTiles(once).cells(), packTiles(once).cells())
        assertEquals(stored.map { it.id }.toSet(), once.map { it.id }.toSet())
    }
}
