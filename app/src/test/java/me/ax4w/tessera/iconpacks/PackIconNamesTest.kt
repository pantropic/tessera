// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.iconpacks

import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests listing and searching a pack's icons by their drawable names. */
class PackIconNamesTest {

    private val names = listOf("google_maps", "maps_me", "googleplay", "camera")

    /** The pack's own list comes first, then what only its app mapping uses; nothing twice or blank. */
    @Test
    fun `all icons are listed once`() {
        assertEquals(
            listOf("camera", "maps", "clock"),
            PackIconNames.all(listOf("camera", null, " maps ", "", "camera"), listOf("maps", "clock", "clock")),
        )
    }

    /** Every word has to match, in any order and case. */
    @Test
    fun `search matches every word`() {
        assertEquals(listOf("google_maps"), PackIconNames.search(names, "Maps google"))
        assertEquals(listOf("google_maps"), PackIconNames.search(names, "google_maps"))
        assertEquals(listOf("google_maps", "googleplay"), PackIconNames.search(names, " GOOGLE "))
        assertEquals(emptyList<String>(), PackIconNames.search(names, "clock"))
    }

    /** Nothing typed shows everything. */
    @Test
    fun `blank search finds all`() {
        assertEquals(names, PackIconNames.search(names, "  "))
    }

    /** Screen readers hear words, not underscores. */
    @Test
    fun `names are spoken as words`() {
        assertEquals("google maps", PackIconNames.spoken("google_maps"))
    }
}
