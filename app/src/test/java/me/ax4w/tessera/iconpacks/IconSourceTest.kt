// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.iconpacks

import me.ax4w.tessera.iconpacks.IconSource.Colored
import me.ax4w.tessera.iconpacks.IconSource.Duotone
import me.ax4w.tessera.iconpacks.IconSource.OwnGlyph
import me.ax4w.tessera.iconpacks.IconSource.PackColored
import me.ax4w.tessera.iconpacks.IconSource.PackGlyph
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Tests for the icon resolution order and the pack selection helpers. */
class IconSourceTest {

    /** Pack icon first, then the app's own glyph, then the duotone mask, all with the theme on. */
    @Test
    fun `themed order is pack then own glyph then duotone`() {
        assertEquals(PackGlyph, IconSource.resolve(hasPackIcon = true, hasMonochrome = true, themed = true))
        assertEquals(PackGlyph, IconSource.resolve(hasPackIcon = true, hasMonochrome = false, themed = true))
        assertEquals(OwnGlyph, IconSource.resolve(hasPackIcon = false, hasMonochrome = true, themed = true))
        assertEquals(Duotone, IconSource.resolve(hasPackIcon = false, hasMonochrome = false, themed = true))
    }

    /** With the theme off icons keep their colors: the pack's, else the app's own, never a glyph. */
    @Test
    fun `unthemed icons stay colored`() {
        assertEquals(PackColored, IconSource.resolve(hasPackIcon = true, hasMonochrome = true, themed = false))
        assertEquals(Colored, IconSource.resolve(hasPackIcon = false, hasMonochrome = true, themed = false))
        assertEquals(Colored, IconSource.resolve(hasPackIcon = false, hasMonochrome = false, themed = false))
    }

    /** The stored pack is a package name; blank means none. */
    @Test
    fun `selection decoding`() {
        assertNull(IconPackInfo.decodeSelection(null))
        assertNull(IconPackInfo.decodeSelection("  "))
        assertEquals("a.b", IconPackInfo.decodeSelection(" a.b "))
    }

    /** A selected pack that is no longer installed falls back to none. */
    @Test
    fun `missing pack falls back to none`() {
        assertEquals("a.b", IconPackInfo.effective("a.b", listOf("a.b", "c.d")))
        assertNull(IconPackInfo.effective("a.b", listOf("c.d")))
        assertNull(IconPackInfo.effective(null, listOf("c.d")))
    }

    /** A pack found through several actions is listed once, sorted by name. */
    @Test
    fun `packs are deduplicated and sorted`() {
        val packs = IconPackInfo.distinctSorted(
            listOf(IconPackInfo("z.z", "Zed"), IconPackInfo("a.a", "Alpha"), IconPackInfo("z.z", "Zed")),
        )
        assertEquals(listOf("a.a", "z.z"), packs.map { it.packageName })
    }
}
