// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import me.ax4w.tessera.apps.AppKey
import me.ax4w.tessera.tiles.FolderApp
import me.ax4w.tessera.tiles.Tile
import me.ax4w.tessera.tiles.TileKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests choosing the tile a closing app shrinks into. */
class CloseTargetTest {

    private fun app(id: String, pkg: String, cls: String = "$pkg.Main", user: Long = 0) =
        Tile(id, TileKind.App(AppKey(pkg, cls, user)))

    private fun folder(id: String, vararg apps: AppKey) =
        Tile(id, TileKind.Folder(id, "Folder", apps.map { FolderApp(it) }))

    private fun target(tiles: List<Tile>, pkg: String, cls: String = "$pkg.Main", user: Long = 0) =
        closeTarget(tiles, pkg, cls, user)?.tileId

    /** The tile of the very activity wins over an earlier tile of another activity of the same app. */
    @Test
    fun `exact activity wins over the same package`() {
        val tiles = listOf(app("settings-other", "com.a", cls = "com.a.Other"), app("main", "com.a"))
        assertEquals("main", target(tiles, "com.a"))
    }

    /** A window whose activity no tile starts still lands on its app's tile. */
    @Test
    fun `same package is the fallback`() {
        val tiles = listOf(app("x", "com.b"), app("a", "com.a", cls = "com.a.Launcher"))
        assertEquals("a", target(tiles, "com.a", cls = "com.a.Main"))
    }

    /** An app inside a folder lands on the folder, but its own tile is preferred. */
    @Test
    fun `folders hold their apps`() {
        val inFolder = folder("f", AppKey("com.a", "com.a.Main", 0))
        assertEquals("f", target(listOf(inFolder, app("x", "com.b")), "com.a"))
        assertEquals("a", target(listOf(inFolder, app("a", "com.a")), "com.a"))
    }

    /** Another profile's copy of the app is not the app; nothing pinned means no target. */
    @Test
    fun `other profiles and missing apps have no target`() {
        assertNull(target(listOf(app("work", "com.a", user = 10)), "com.a", user = 0))
        assertNull(target(listOf(folder("f", AppKey("com.a", "com.a.Main", 10))), "com.a", user = 0))
        assertNull(target(listOf(app("x", "com.b"), Tile("w", TileKind.Weather)), "com.a"))
    }

    /** Only a tile wholly inside the window is a landing spot. */
    @Test
    fun `tiles must be wholly on screen`() {
        assertTrue(isWhollyOnScreen(10f, 100f, 300f, 400f, width = 1080f, height = 2400f))
        assertFalse(isWhollyOnScreen(10f, 2300f, 300f, 2600f, width = 1080f, height = 2400f))
        assertFalse(isWhollyOnScreen(10f, -50f, 300f, 250f, width = 1080f, height = 2400f))
        assertFalse(isWhollyOnScreen(10f, 100f, 10f, 100f, width = 1080f, height = 2400f))
    }

    /** The kind of match comes with the tile. */
    @Test
    fun `each target says how well it matches`() {
        val tiles = listOf(app("other", "com.a", cls = "com.a.Other"), folder("f", AppKey("com.b", "com.b.Main", 0)))
        assertEquals(CloseTarget("other", CloseMatch.App), closeTarget(tiles, "com.a", "com.a.Main", 0))
        assertEquals(CloseTarget("f", CloseMatch.Folder), closeTarget(tiles, "com.b", "com.b.Main", 0))
    }

    /** A better match wins on either grid; of two equal matches the main grid's does. */
    @Test
    fun `ranks put the match first and the main grid second`() {
        val ranks = listOf(
            closeRank(CloseMatch.Activity, mainGrid = true),
            closeRank(CloseMatch.Activity, mainGrid = false),
            closeRank(CloseMatch.App, mainGrid = true),
            closeRank(CloseMatch.App, mainGrid = false),
            closeRank(CloseMatch.Folder, mainGrid = true),
            closeRank(CloseMatch.Folder, mainGrid = false),
        )
        assertEquals(ranks.sorted(), ranks)
        assertEquals(ranks.size, ranks.toSet().size)
    }

    /** A layout from before the screen changed (unfolded or turned with the app open) is no place to land. */
    @Test
    fun `only a layout for the current window counts`() {
        assertTrue(isLaidOutFor(1080, 2424, 1080, 2424))
        assertFalse(isLaidOutFor(1080, 2424, 2076, 2152))
        assertFalse(isLaidOutFor(1080, 2424, 2424, 1080))
    }
}
