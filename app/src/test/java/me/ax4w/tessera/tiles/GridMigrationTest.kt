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
        assertEquals(expected, packTiles(stored.inOneByOneGridOrder(stored)).cells())
    }

    @Test
    fun foldersAppsTakeTheReadingOrderOfTheirOld2x2Placement() {
        val apps = listOf("a", "b", "c", "d").map { FolderApp(TileKind.App(appKey(it)), size = Small) } + FolderApp(appKey("e"))
        val folder = Tile("f", TileKind.Folder("f", "F", apps))
        val migrated = listOf(folder).inOneByOneGridOrder(listOf(folder)).single().kind as TileKind.Folder
        // Old: a b in row 0, c d in row 1, e beside them; read row by row.
        assertEquals(listOf("a", "b", "e", "c", "d").map(::appKey), migrated.apps.map { it.app })
    }

    /**
     * The old grid packed only the tiles it showed: a hidden tile (an uninstalled app) keeps its place
     * in the list and the shown ones take the reading order they had.
     */
    @Test
    fun hiddenTilesDoNotCountForTheOldPlacement() {
        val stored = listOf(tile("a"), tile("b"), tile("c", Wide), tile("d", Wide), tile("e"), tile("f", Wide))
        val visible = stored.filter { it.id != "b" && it.id != "f" }
        // Old, shown: a c / d e (two full rows).
        val migrated = stored.inOneByOneGridOrder(visible)
        assertEquals(listOf("a", "b", "c", "d", "e", "f"), migrated.map { it.id })
        val shown = migrated.filter { it.id != "b" && it.id != "f" }
        assertEquals(
            mapOf("a" to TileCell(0, 0), "c" to TileCell(2, 0), "d" to TileCell(0, 2), "e" to TileCell(4, 2)),
            packTiles(shown).cells(),
        )
    }

    @Test
    fun aFoldersHiddenAppsKeepTheirPlace() {
        val apps = listOf(FolderApp(TileKind.App(appKey("gone")), size = Small)) +
            listOf("a", "b", "c", "d").map { FolderApp(TileKind.App(appKey(it)), size = Small) } + FolderApp(appKey("e"))
        val folder = Tile("f", TileKind.Folder("f", "F", apps))
        val shown = folder.copy(kind = (folder.kind as TileKind.Folder).copy(apps = apps.drop(1)))
        val migrated = listOf(folder).inOneByOneGridOrder(listOf(shown)).single().kind as TileKind.Folder
        assertEquals(listOf("gone", "a", "b", "e", "c", "d").map(::appKey), migrated.apps.map { it.app })
    }

    @Test
    fun aLayoutWithSavedCellsStaysAsItIs() {
        val stored = tiles(Small, Small, Small, Medium).mapIndexed { i, t -> t.copy(startCell = TileCell(i, 0)) }
        assertEquals(stored, stored.inOneByOneGridOrder(stored))
    }

    @Test
    fun aLayoutWithoutAGridVersionIsFromTheOldGrid() {
        val tiles = """[{"id":"s1","kind":{"type":"app","app":{"packageName":"s1","className":"c","userSerial":0}},"size":"Small"}]"""
        val old = TileLayoutSerializer.fromJson(Json.parseToJsonElement("""{"tiles":$tiles,"seeded":true}""").jsonObject)
        assertEquals(LEGACY_GRID_VERSION, old.gridVersion)
        val current = TileLayoutSerializer.fromJson(Json.parseToJsonElement("""{"tiles":$tiles,"gridVersion":2}""").jsonObject)
        assertEquals(ONE_BY_ONE_GRID_VERSION, current.gridVersion)
        assertEquals(ONE_BY_ONE_GRID_VERSION, TileLayout().gridVersion)
    }
}
