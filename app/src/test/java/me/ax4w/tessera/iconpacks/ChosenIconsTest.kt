// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.iconpacks

import me.ax4w.tessera.apps.AppKey
import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests how the icons picked for single apps are stored. */
class ChosenIconsTest {

    private val notes = AppKey("com.notes", "Main", 0)
    private val icon = PackIcon("com.pack", "note_pad")

    /** Icons survive being stored and read back, each profile's copy with its own. */
    @Test
    fun `icons round trip`() {
        val icons = mapOf(notes to icon, notes.copy(userSerial = 10) to PackIcon("com.other", "work"))
        assertEquals(icons, ChosenIcons.decode(ChosenIcons.encode(icons)))
    }

    /** Nothing stored, or garbage, means no choices; never an error. */
    @Test
    fun `missing or unreadable storage is empty`() {
        for (stored in listOf(null, "", "not json", """{"app":1}""")) {
            assertEquals(emptyMap<AppKey, PackIcon>(), ChosenIcons.decode(stored))
        }
    }

    /** One bad entry costs only itself; an entry without an icon is dropped. */
    @Test
    fun `decoding is tolerant per entry`() {
        val app = """{"packageName":"com.maps","className":"Main","userSerial":0}"""
        val good = ChosenIcons.encode(mapOf(notes to icon)).removeSurrounding("[", "]")
        val stored = """[{"app":"oops","pack":"p","drawable":"d"}, $good, {"app":$app,"pack":"p"},
            {"app":$app,"pack":"p","drawable":" "}]"""
        assertEquals(mapOf(notes to icon), ChosenIcons.decode(stored))
    }
}
