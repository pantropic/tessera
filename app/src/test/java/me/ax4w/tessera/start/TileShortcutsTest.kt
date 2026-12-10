// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import me.ax4w.tessera.apps.AppKey
import me.ax4w.tessera.apps.AppShortcut
import me.ax4w.tessera.tiles.Tile
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.TileSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests which tiles show their app's shortcuts and where the buttons go. */
class TileShortcutsTest {

    private val roundedSquare = TileFaceFrame(centered = 0f, safeScale = 0.9f)
    private val circle = TileFaceFrame(centered = 1f, safeScale = 0.7f)

    private fun app(size: TileSize) = Tile("a", TileKind.App(AppKey("com.a", "com.a.Main", 0)), size)

    /** Only large app tiles have room, and only while the setting is on. */
    @Test
    fun `only large app tiles show shortcuts`() {
        assertTrue(tileShowsShortcuts(app(TileSize.Large), enabled = true))
        assertFalse(tileShowsShortcuts(app(TileSize.Large), enabled = false))
        assertFalse(tileShowsShortcuts(app(TileSize.Medium), enabled = true))
        assertFalse(tileShowsShortcuts(app(TileSize.Wide), enabled = true))
        assertFalse(tileShowsShortcuts(Tile("w", TileKind.Weather, TileSize.Large), enabled = true))
    }

    /** All shortcuts show when there is room; otherwise as many as fit, never a cut-off button. */
    @Test
    fun `as many as fit`() {
        assertEquals(4, shortcutsThatFit(count = 4, width = 210f, button = 48f, gap = 6f))
        assertEquals(3, shortcutsThatFit(count = 6, width = 170f, button = 48f, gap = 6f))
        assertEquals(2, shortcutsThatFit(count = 2, width = 500f, button = 48f, gap = 6f))
        assertEquals(0, shortcutsThatFit(count = 3, width = 40f, button = 48f, gap = 6f))
        assertEquals(0, shortcutsThatFit(count = 0, width = 500f, button = 48f, gap = 6f))
    }

    /** Hidden shortcuts stay off the buttons; switching the tile's shortcuts off hides them all. */
    @Test
    fun `shown shortcuts follow the tile's choices`() {
        val all = listOf(AppShortcut("new", "New", null), AppShortcut("ann", "Ann", null), AppShortcut("bob", "Bob", null))
        val tile = app(TileSize.Large)
        assertEquals(all, shownShortcuts(all, tile))
        assertEquals(listOf("new", "bob"), shownShortcuts(all, tile.copy(hiddenShortcuts = setOf("ann", "gone"))).map { it.id })
        assertEquals(emptyList<AppShortcut>(), shownShortcuts(all, tile.copy(showShortcuts = false)))
    }

    /** The row runs along the bottom of the area the shape leaves for the face. */
    @Test
    fun `row sits at the bottom of the face area`() {
        val tile = Size(200f, 200f)
        assertEquals(Rect(12f, 140f, 188f, 188f), tileShortcutRow(tile, roundedSquare, padding = 12f, rowHeight = 48f))
        // A circle's safe area is the centered 70%: 30 to 170.
        assertEquals(Rect(30f, 122f, 170f, 170f), tileShortcutRow(tile, circle, padding = 12f, rowHeight = 48f))
    }

    /** Buttons start under the name on rounded squares and are centered on other shapes. */
    @Test
    fun `group is start aligned or centered`() {
        val row = Rect(10f, 0f, 210f, 48f)
        assertEquals(10f, shortcutGroupLeft(row, groupWidth = 100f, frame = roundedSquare))
        assertEquals(60f, shortcutGroupLeft(row, groupWidth = 100f, frame = circle))
    }

    /** The face keeps clear of the buttons by the reserved height. */
    @Test
    fun `face area leaves the reserve free`() {
        val tile = Size(200f, 200f)
        assertEquals(Rect(12f, 12f, 188f, 134f), faceContentBounds(tile, roundedSquare, padding = 12f, bottomReserve = 54f))
        assertEquals(Rect(12f, 12f, 188f, 12f), faceContentBounds(tile, roundedSquare, padding = 12f, bottomReserve = 500f))
    }
}
