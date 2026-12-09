// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.colorthemes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests storing custom color themes, choosing a theme, and the built-in list. */
class CustomColorThemesTest {

    private val mine = CustomColorThemes.create(id = "custom-1", name = "My Gruvbox", base = BuiltInColorTheme.Gruvbox)
        .let { it.copy(dark = it.dark.with(PaletteSlot.Primary, 0xFF123456.toInt())) }

    /** Themes survive encoding and decoding unchanged, in order. */
    @Test
    fun `themes round trip`() {
        val other = CustomColorThemes.create(id = "custom-2", name = "Other", base = BuiltInColorTheme.Nord)
        val decoded = CustomColorThemes.decode(CustomColorThemes.encode(listOf(mine, other)))
        assertEquals(listOf(mine, other), decoded)
    }

    /** Nothing stored, or something that isn't a list of themes, gives no themes rather than an error. */
    @Test
    fun `unreadable documents decode to no themes`() {
        assertTrue(CustomColorThemes.decode(null).isEmpty())
        assertTrue(CustomColorThemes.decode("").isEmpty())
        assertTrue(CustomColorThemes.decode("not json").isEmpty())
        assertTrue(CustomColorThemes.decode("""{"id":"custom-1"}""").isEmpty())
    }

    /** One bad entry or color never costs the others: no id drops the entry, a bad color falls back to the default theme's. */
    @Test
    fun `decoding is tolerant per theme and per color`() {
        val stored = """
            [
              {"name": "No id"},
              "garbage",
              {"id": "custom-1", "name": "Mine", "light": {"background": "#FFFFFF", "primary": "nope"}, "dark": {}, "future": 1},
              {"id": "custom-1", "name": "Duplicate"}
            ]
        """.trimIndent()
        val decoded = CustomColorThemes.decode(stored)
        assertEquals(1, decoded.size)
        val theme = decoded.single()
        assertEquals("Mine", theme.name)
        assertEquals(ColorMath.WHITE, theme.light.background)
        assertEquals(BuiltInColorTheme.Default.light.primary, theme.light.primary)
        assertEquals(BuiltInColorTheme.Default.dark, theme.dark)
    }

    /** Saving replaces a theme with the same id in place and appends a new one. */
    @Test
    fun `upsert replaces or appends`() {
        val other = CustomColorThemes.create(id = "custom-2", name = "Other", base = BuiltInColorTheme.Nord)
        val renamed = mine.copy(name = "Renamed")
        assertEquals(listOf(renamed, other), CustomColorThemes.upsert(listOf(mine, other), renamed))
        assertEquals(listOf(mine, other), CustomColorThemes.upsert(listOf(mine), other))
    }

    /** New themes get a name that is not taken yet, ignoring case. */
    @Test
    fun `unique names count up`() {
        assertEquals("My Nord", CustomColorThemes.uniqueName("My Nord", listOf("My Gruvbox")))
        assertEquals("My Nord 2", CustomColorThemes.uniqueName("My Nord", listOf("my nord")))
        assertEquals("My Nord 3", CustomColorThemes.uniqueName("My Nord", listOf("My Nord", "My Nord 2")))
    }

    /** Wallpaper colors win; otherwise the chosen theme is drawn, and a missing one falls back to the default. */
    @Test
    fun `resolving the drawn theme`() {
        assertNull(resolveColorTheme(useWallpaperColors = true, selectedId = mine.id, customThemes = listOf(mine)))
        assertSame(mine, resolveColorTheme(useWallpaperColors = false, selectedId = mine.id, customThemes = listOf(mine)))
        assertSame(BuiltInColorTheme.Nord, resolveColorTheme(useWallpaperColors = false, selectedId = "nord", customThemes = listOf(mine)))
        assertSame(
            BuiltInColorTheme.Default,
            resolveColorTheme(useWallpaperColors = false, selectedId = "custom-deleted", customThemes = emptyList()),
        )
        assertSame(BuiltInColorTheme.Default, chosenColorTheme(selectedId = null, customThemes = emptyList()))
    }

    /** Built-in ids are unique and never collide with custom ones. */
    @Test
    fun `built-in ids are unique and not custom`() {
        val ids = BuiltInColorTheme.entries.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(ids.none { it.startsWith(CustomColorThemes.ID_PREFIX) })
        for (theme in BuiltInColorTheme.entries) assertSame(theme, BuiltInColorTheme.byId(theme.id))
    }

    /** Every slot can be read and replaced, and replacing one leaves the others alone. */
    @Test
    fun `palette slots read and write`() {
        val palette = BuiltInColorTheme.Gruvbox.dark
        for (slot in PaletteSlot.entries) {
            val changed = palette.with(slot, 0x00ABCDEF)
            assertEquals(0xFFABCDEF.toInt(), changed[slot])
            for (other in PaletteSlot.entries - slot) assertEquals(palette[other], changed[other])
        }
    }
}
