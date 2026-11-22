// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.iconpacks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/** Tests for component parsing and `appfilter.xml` item handling. */
class AppFilterTest {

    private val chrome = PackComponent("com.android.chrome", "com.google.android.apps.chrome.Main")

    /** The standard wrapped form parses. */
    @Test
    fun `parses ComponentInfo form`() {
        assertEquals(chrome, PackComponent.parse("ComponentInfo{com.android.chrome/com.google.android.apps.chrome.Main}"))
    }

    /** Whitespace and missing braces are tolerated. */
    @Test
    fun `tolerates whitespace and missing braces`() {
        val expected = chrome
        assertEquals(expected, PackComponent.parse("  ComponentInfo{ com.android.chrome / com.google.android.apps.chrome.Main } "))
        assertEquals(expected, PackComponent.parse("ComponentInfo{com.android.chrome/com.google.android.apps.chrome.Main"))
        assertEquals(expected, PackComponent.parse("com.android.chrome/com.google.android.apps.chrome.Main}"))
        assertEquals(expected, PackComponent.parse("com.android.chrome/com.google.android.apps.chrome.Main"))
    }

    /** A class starting with a dot is relative to the package. */
    @Test
    fun `resolves relative class names`() {
        assertEquals(PackComponent("a.b", "a.b.Main"), PackComponent.parse("ComponentInfo{a.b/.Main}"))
    }

    /** Entries without package or class are rejected. */
    @Test
    fun `rejects malformed components`() {
        for (raw in listOf(null, "", "   ", "ComponentInfo{}", "ComponentInfo{a.b}", "a.b/", "/Main", "a.b/.", "ComponentInfo{/}")) {
            assertNull(raw, PackComponent.parse(raw))
        }
    }

    /** Duplicates keep the first entry; malformed and blank items are skipped. */
    @Test
    fun `builds the map from items`() {
        val filter = AppFilter.of(
            listOf(
                AppFilterItem("ComponentInfo{a.b/a.b.Main}", "first"),
                AppFilterItem("ComponentInfo{a.b/a.b.Main}", "second"),
                AppFilterItem("ComponentInfo{c.d/.Main}", " spaced "),
                AppFilterItem("garbage", "x"),
                AppFilterItem(null, "x"),
                AppFilterItem("ComponentInfo{e.f/e.f.Main}", ""),
                AppFilterItem("ComponentInfo{g.h/g.h.Main}", null),
            ),
        )
        assertEquals(2, filter.size)
        assertEquals("first", filter.drawableFor(PackComponent("a.b", "a.b.Main")))
        assertEquals("spaced", filter.drawableFor(PackComponent("c.d", "c.d.Main")))
        assertNull(filter.drawableFor(PackComponent("e.f", "e.f.Main")))
    }

    /** No usable items give the shared empty filter. */
    @Test
    fun `empty input gives the empty filter`() {
        assertSame(AppFilter.Empty, AppFilter.of(emptyList()))
        assertEquals(0, AppFilter.Empty.size)
    }
}
