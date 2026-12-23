// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.tiles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for the pure folder edits in `FolderOps.kt`. */
class FolderOpsTest {

    /** Ids of [this] tiles, in order. */
    private fun List<Tile>.ids() = map { it.id }

    /** The apps of the folder tile [id]. */
    private fun List<Tile>.childApps(id: String) =
        (first { it.id == id }.kind as TileKind.Folder).apps.map { it.app }

    private val a = appKey("a")
    private val b = appKey("b")
    private val c = appKey("c")
    private val d = appKey("d")

    @Test
    fun creatingAFolderMovesPinnedTilesInAndKeepsTheirOrderAndSettings() {
        val tiles = listOf(tile("a", TileSize.Large).copy(photoSlideshow = true, clockFace = false), tile("x"), tile("b", TileSize.Small))
        val result = tiles.withFolderCreated("f", "Work", listOf(b, a, d), TileShape.Flower)
        assertEquals(listOf("x", "f"), result.ids())
        val folder = result.last()
        assertEquals(TileSize.Medium, folder.size)
        assertEquals(TileShape.Flower, folder.shape)
        val kind = folder.kind as TileKind.Folder
        assertEquals("f", kind.folderId)
        assertEquals("Work", kind.name)
        assertEquals(listOf(b, a, d), kind.apps.map { it.app })
        // Small stays small, large is clamped, the slideshow and clock choices survive, new apps get defaults.
        assertEquals(TileSize.Small, kind.apps[0].size)
        assertEquals(TileSize.Medium, kind.apps[1].size)
        assertEquals(true, kind.apps[1].photoSlideshow)
        assertEquals(false, kind.apps[1].clockFace)
        assertEquals(FolderApp(d), kind.apps[2])
    }

    @Test
    fun creatingWithoutAppsOrWithDuplicatesIsSafe() {
        val tiles = listOf(tile("x"))
        assertEquals(tiles, tiles.withFolderCreated("f", "F", emptyList()))
        assertEquals(listOf(a), tiles.withFolderCreated("f", "F", listOf(a, a)).childApps("f"))
    }

    @Test
    fun appsMoveBetweenFoldersAndEmptiedFoldersDisappear() {
        val first = listOf(tile("x")).withFolderCreated("f1", "One", listOf(a, b))
        val second = first.withFolderCreated("f2", "Two", listOf(a, b))
        assertEquals(listOf("x", "f2"), second.ids())
        val third = first.withFolderCreated("f3", "Three", listOf(b))
        assertEquals(listOf(a), third.childApps("f1"))
        assertEquals(listOf(b), third.childApps("f3"))
    }

    @Test
    fun addingDedupesAndMovesPinnedTilesInAfterTheCurrentChildren() {
        val tiles = listOf(tile("c"), tile("d")).withFolderCreated("f", "F", listOf(a, b))
        val result = tiles.withAppsAddedToFolder("f", listOf(b, c, c))
        assertEquals(listOf("d", "f"), result.ids())
        assertEquals(listOf(a, b, c), result.childApps("f"))
    }

    @Test
    fun addingToAnUnknownFolderOrNothingChangesNothing() {
        val tiles = listOf(tile("a")).withFolderCreated("f", "F", listOf(b))
        assertEquals(tiles, tiles.withAppsAddedToFolder("nope", listOf(a)))
        assertEquals(tiles, tiles.withAppsAddedToFolder("f", listOf(b)))
    }

    @Test
    fun removingAChildThatCameFromTheGridRestoresItsSpotSizeAndShape() {
        val pinned = tile("a", TileSize.Large).copy(shape = TileShape.Circle, photoSlideshow = true, clockFace = false)
        val tiles = listOf(tile("x"), pinned, tile("y")).withFolderCreated("f", "F", listOf(a, b))
        // x, y, f: the folder child a remembers index 1.
        val childId = FolderApp(a).tileId("f")
        val result = tiles.withFolderChildRemoved(childId)
        assertEquals(listOf("x", childId, "y", "f"), result.ids())
        val restored = result[1]
        assertEquals(TileKind.App(a), restored.kind)
        assertEquals(TileSize.Large, restored.size)
        assertEquals(TileShape.Circle, restored.shape)
        assertEquals(true, restored.photoSlideshow)
        assertEquals(false, restored.clockFace)
        assertEquals(listOf(b), result.childApps("f"))
    }

    @Test
    fun removingAChildThatCameFromTheAppListLeavesNoTile() {
        val tiles = listOf(tile("x")).withFolderCreated("f", "F", listOf(a, b))
        val result = tiles.withFolderChildRemoved(FolderApp(a).tileId("f"))
        assertEquals(listOf("x", "f"), result.ids())
        assertEquals(listOf(b), result.childApps("f"))
    }

    @Test
    fun theRestoredIndexIsClampedToTheCurrentList() {
        val tiles = listOf(tile("x"), tile("y"), tile("z"), tile("a")).withFolderCreated("f", "F", listOf(a, b))
        // a was at index 3; two tiles disappear before it returns.
        val shorter = tiles.filterNot { it.id == "x" || it.id == "y" }
        val childId = FolderApp(a).tileId("f")
        assertEquals(listOf("z", "f", childId), shorter.withFolderChildRemoved(childId).ids())
    }

    @Test
    fun removingTheLastChildDropsTheFolderAndRestoresTheTile() {
        val tiles = listOf(tile("x"), tile("a", TileSize.Small)).withFolderCreated("f", "F", listOf(a))
        val childId = FolderApp(a).tileId("f")
        val result = tiles.withFolderChildRemoved(childId)
        assertEquals(listOf("x", childId), result.ids())
        assertEquals(TileSize.Small, result.last().size)
    }

    @Test
    fun movingBetweenFoldersKeepsTheRememberedOrigin() {
        // An app back from a folder keeps its size and shape, but not its old cell on the grid with
        // gaps: the grid may have changed since, so it goes below the arrangement.
        val pinned = tile("a", TileSize.Wide).copy(startCell = TileCell(2, 1))
        val tiles = listOf(tile("x"), pinned).withFolderCreated("f1", "One", listOf(a, b))
            .withFolderCreated("f2", "Two", listOf(c))
        val moved = tiles.withAppsAddedToFolder("f2", listOf(a))
        val child = (moved.first { it.id == "f2" }.kind as TileKind.Folder).apps.first { it.app == a }
        assertEquals(GridOrigin(1, TileSize.Wide, null), child.origin)
        val result = moved.withFolderChildRemoved(child.tileId("f2"))
        assertNull(result[1].startCell)
        assertEquals(TileSize.Wide, result[1].size)
    }

    @Test
    fun unpinningAChildRemovesItEntirely() {
        val tiles = listOf(tile("x")).withFolderCreated("f", "F", listOf(a, b))
        val result = tiles.withFolderChildRemoved(FolderApp(a).tileId("f"), backToGrid = false)
        assertEquals(listOf("x", "f"), result.ids())
        assertEquals(listOf(b), result.childApps("f"))
    }

    @Test
    fun movingAChildReordersOnlyItsFolderAndClamps() {
        val tiles = listOf(tile("x")).withFolderCreated("f", "F", listOf(a, b, c))
        assertEquals(listOf(b, c, a), tiles.withFolderChildMoved(FolderApp(a).tileId("f"), 2).childApps("f"))
        assertEquals(listOf(c, a, b), tiles.withFolderChildMoved(FolderApp(c).tileId("f"), -5).childApps("f"))
        assertEquals(listOf(a, c, b), tiles.withFolderChildMoved(FolderApp(b).tileId("f"), 99).childApps("f"))
        assertEquals(listOf("x", "f"), tiles.withFolderChildMoved(FolderApp(a).tileId("f"), 1).ids())
        assertEquals(tiles, tiles.withFolderChildMoved("nope", 0))
    }

    @Test
    fun removingAnUnknownChildChangesNothing() {
        val tiles = listOf(tile("x")).withFolderCreated("f", "F", listOf(a))
        assertEquals(tiles, tiles.withFolderChildRemoved("nope"))
    }

    @Test
    fun ungroupingInsertsTheChildrenInOrderAtTheFoldersPosition() {
        val tiles = listOf(tile("x")).withFolderCreated("f", "F", listOf(c, a, b)) + tile("y")
        val result = tiles.withFolderUngrouped("f")
        assertEquals(
            listOf("x", FolderApp(c).tileId("f"), FolderApp(a).tileId("f"), FolderApp(b).tileId("f"), "y"),
            result.ids(),
        )
        assertEquals(listOf(c, a, b), result.drop(1).take(3).map { (it.kind as TileKind.App).app })
    }

    /** With gaps, the first app takes the folder's cell; the rest go below the arrangement. */
    @Test
    fun ungroupingPutsTheFirstAppOnTheFoldersCell() {
        val tiles = listOf(tile("x")).withFolderCreated("f", "F", listOf(c, a, b))
            .map { if (it.id == "f") it.copy(startCell = TileCell(2, 4)) else it }
        val result = tiles.withFolderUngrouped("f")
        assertEquals(listOf(null, TileCell(2, 4), null, null), result.map { it.startCell })
    }

    @Test
    fun ungroupingRestoresSizeAndShapeOfChildrenThatCameFromTheGrid() {
        val pinned = tile("b", TileSize.Wide).copy(shape = TileShape.Circle)
        val tiles = listOf(pinned).withFolderCreated("f", "F", listOf(a, b))
        val result = tiles.withFolderUngrouped("f")
        assertEquals(TileSize.Medium, result[0].size)
        assertNull(result[0].shape)
        assertEquals(TileSize.Wide, result[1].size)
        assertEquals(TileShape.Circle, result[1].shape)
    }

    @Test
    fun ungroupingDoesNotDuplicateAnAppThatIsPinnedAgain() {
        // The inconsistent state: a folder holding an app that also has a tile.
        val tiles = listOf(tile("a"), tile("x"), Tile("f", TileKind.Folder("f", "F", listOf(FolderApp(a), FolderApp(b)))))
        val result = tiles.withFolderUngrouped("f")
        assertEquals(listOf("a", "x", FolderApp(b).tileId("f")), result.ids())
    }

    @Test
    fun renamingTrimsAndKeepsTheOldNameForBlankInput() {
        val tiles = listOf(tile("x")).withFolderCreated("f", "Old", listOf(a))
        assertEquals("New", (tiles.withFolderRenamed("f", "  New  ").last().kind as TileKind.Folder).name)
        assertEquals("Old", (tiles.withFolderRenamed("f", "   ").last().kind as TileKind.Folder).name)
    }

    @Test
    fun sanitizingNamesTrimsCutsAndFallsBack() {
        assertEquals("Games", sanitizeFolderName("  Games ", "Folder"))
        assertEquals("Folder", sanitizeFolderName("", "Folder"))
        assertEquals(FOLDER_NAME_MAX_LENGTH, sanitizeFolderName("x".repeat(100), "Folder").length)
    }

    @Test
    fun childUpdatesChangeOnlyThatChild() {
        val tiles = listOf(tile("x")).withFolderCreated("f", "F", listOf(a, b))
        val result = tiles.withFolderChildUpdated(FolderApp(b).tileId("f")) { it.nextSize() }
        val apps = (result.last().kind as TileKind.Folder).apps
        assertEquals(listOf(TileSize.Medium, TileSize.Small), apps.map { it.size })
        assertEquals(TileSize.Medium, FolderApp(TileKind.App(a), TileSize.Small).nextSize().size)
    }

    @Test
    fun aShortcutMovesIntoAFolderBesideAppsAndBackToItsSpot() {
        val site = Tile("s", shortcut("site"), TileSize.Wide, TileShape.Circle)
        val tiles = listOf(tile("x"), site, tile("y")).withFolderCreated("f", "F", listOf(a))
        val moved = tiles.withTileMovedToFolder("s", "f")
        assertEquals(listOf("x", "y", "f"), moved.ids())
        val child = moved.last().folderChildTiles().last()
        assertEquals(shortcut("site"), child.kind)
        assertEquals(TileSize.Medium, child.size)
        val back = moved.withFolderChildRemoved(child.id)
        assertEquals(listOf("x", child.id, "y", "f"), back.ids())
        assertEquals(TileSize.Wide, back[1].size)
        assertEquals(TileShape.Circle, back[1].shape)
    }

    /** Nothing else lists a shortcut, so taking it out of a folder must never lose it. */
    @Test
    fun aShortcutWithoutARememberedSpotReturnsToTheEndOfTheGrid() {
        val child = FolderApp(shortcut("site"))
        val tiles = listOf(Tile("f", TileKind.Folder("f", "F", listOf(child, FolderApp(a)))), tile("x"))
        assertEquals(listOf("f", "x", child.tileId("f")), tiles.withFolderChildRemoved(child.tileId("f")).ids())
        assertEquals(listOf("f", "x"), tiles.withFolderChildRemoved(child.tileId("f"), backToGrid = false).ids())
    }

    @Test
    fun aShortcutTileTurnsIntoAFolderInItsPlace() {
        val site = Tile("s", shortcut("site"), TileSize.Small, TileShape.Circle, startCell = TileCell(2, 1))
        val result = listOf(tile("x"), site, tile("y")).withTileTurnedIntoFolder("s", "Web")
        assertEquals(listOf("x", "s", "y"), result.ids())
        val folder = result[1]
        assertEquals("Web", (folder.kind as TileKind.Folder).name)
        assertEquals(site.copy(kind = folder.kind), folder)
        assertEquals(shortcut("site"), folder.folderChildTiles().single().kind)
        val back = result.withFolderUngrouped("s")
        assertEquals(site.copy(id = back[1].id), back[1])
    }

    @Test
    fun anAppTileMovesIntoAFolderWithItsChoicesOrTurnsIntoOne() {
        val pinned = tile("b", TileSize.Large).copy(photoSlideshow = true, clockFace = false)
        val tiles = listOf(pinned).withFolderCreated("f", "F", listOf(a))
        val moved = tiles.withTileMovedToFolder("b", "f")
        assertEquals(listOf(a, b), moved.childApps("f"))
        val child = (moved.single().kind as TileKind.Folder).apps.last()
        assertEquals(listOf(true, false), listOf(child.photoSlideshow, child.clockFace))
        val turned = tiles.withTileTurnedIntoFolder("b", "New")
        assertEquals(listOf("b", "f"), turned.ids())
        assertEquals(listOf(b), turned.childApps("b"))
        assertEquals(TileSize.Large, turned.first().size)
    }

    @Test
    fun onlyAppsAndShortcutsMoveIntoExistingFolders() {
        val tiles = listOf(Tile("w", TileKind.Weather), Tile("s", shortcut("site"))).withFolderCreated("f", "F", listOf(a))
        assertEquals(tiles, tiles.withTileMovedToFolder("w", "f"))
        assertEquals(tiles, tiles.withTileMovedToFolder("f", "f"))
        assertEquals(tiles, tiles.withTileMovedToFolder("s", "nope"))
        assertEquals(tiles, tiles.withTileTurnedIntoFolder("w", "F"))
    }

    /** Pinned again under a new label, it is still the same shortcut: one place only. */
    @Test
    fun aShortcutIsNeverInAFolderTwice() {
        val folder = TileKind.Folder("f", "F", listOf(FolderApp(shortcut("site", "Old"))))
        val tiles = listOf(Tile("s", shortcut("site", "New")), Tile("f", folder))
        assertEquals(listOf(shortcut("site", "New")), tiles.withTileMovedToFolder("s", "f").single().folderChildTiles().map { it.kind })
        assertEquals(listOf("s"), tiles.withFolderUngrouped("f").ids())
    }

    /** Pinning a shortcut again adds nothing wherever it is; an app in a folder may get a tile again. */
    @Test
    fun aShortcutInAFolderCountsAsPinnedAndAnAppThereDoesNot() {
        val folder = Tile("f", TileKind.Folder("f", "F", listOf(FolderApp(a), FolderApp(shortcut("inside", "Old")))))
        val tiles = listOf(tile("b"), Tile("s", shortcut("grid", "Old")), folder)
        assertTrue(tiles.hasPinned(shortcut("inside", "New")))
        assertTrue(tiles.hasPinned(shortcut("grid", "New")))
        assertTrue(tiles.hasPinned(TileKind.App(b)))
        assertFalse(tiles.hasPinned(shortcut("other")))
        assertFalse(tiles.hasPinned(TileKind.App(a)))
    }

    @Test
    fun pinnedShortcutsAreFoundOnTheGridAndInFolders() {
        val folder = Tile("f", TileKind.Folder("f", "F", listOf(FolderApp(a), FolderApp(shortcut("inside")))))
        assertEquals(setOf(shortcut("grid"), shortcut("inside")), listOf(tile("x"), Tile("s", shortcut("grid")), folder).pinnedShortcuts())
    }

    @Test
    fun emptyFoldersAreDropped() {
        val tiles = listOf(tile("x"), Tile("f", TileKind.Folder("f", "F")))
        assertEquals(listOf("x"), tiles.withEmptyFoldersDropped().ids())
    }

    @Test
    fun childTileIdsAreStableAndResolveBack() {
        val tiles = listOf(tile("x")).withFolderCreated("f", "F", listOf(a, b))
        val child = tiles.last().folderChildTiles()[1]
        assertEquals(FolderApp(b).tileId("f"), child.id)
        assertEquals("f", tiles.findFolderChild(child.id)?.first?.id)
        assertNull(tiles.findFolderChild("nope"))
        assertTrue(tile("x").folderChildTiles().isEmpty())
    }
}
