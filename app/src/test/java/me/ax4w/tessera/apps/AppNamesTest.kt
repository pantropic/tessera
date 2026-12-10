// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.apps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Tests the pure rules for app names: storage form, tolerant decoding, and naming and un-naming. */
class AppNamesTest {

    private val notes = AppKey("com.notes", "Main", 0)
    private val workNotes = notes.copy(userSerial = 10)
    private val maps = AppKey("com.maps", "Main", 0)

    /** Names survive being stored and read back, profile included. */
    @Test
    fun `names round trip`() {
        val names = mapOf(notes to "Notas", workNotes to "Work notes", maps to "Mapas")
        assertEquals(names, AppNames.decode(AppNames.encode(names)))
    }

    /** Nothing stored, or garbage, means no names; never an error. */
    @Test
    fun `missing or unreadable storage is empty`() {
        assertEquals(emptyMap<AppKey, String>(), AppNames.decode(null))
        assertEquals(emptyMap<AppKey, String>(), AppNames.decode(""))
        assertEquals(emptyMap<AppKey, String>(), AppNames.decode("not json"))
        assertEquals(emptyMap<AppKey, String>(), AppNames.decode("""{"app":1}"""))
    }

    /** One bad entry costs only itself; blank names are dropped. */
    @Test
    fun `decoding is tolerant per entry`() {
        val good = AppNames.encode(mapOf(notes to "Notas")).removeSurrounding("[", "]")
        val stored = """[{"app":"oops","name":"x"}, $good, {"name":"no app"},
            {"app":{"packageName":"com.maps","className":"Main","userSerial":0},"name":"   "}]"""
        assertEquals(mapOf(notes to "Notas"), AppNames.decode(stored))
    }

    /** Input is trimmed and cut to the maximum length; blank input is no name. */
    @Test
    fun `sanitize trims and limits`() {
        assertEquals("Notas", AppNames.sanitize("  Notas "))
        assertEquals(APP_NAME_MAX_LENGTH, AppNames.sanitize("x".repeat(100))?.length)
        assertNull(AppNames.sanitize("   "))
    }

    /** Naming adds or replaces; blank or the app's own name goes back to the own name. */
    @Test
    fun `with name sets and clears`() {
        val named = AppNames.withName(emptyMap(), notes, " Notas ", original = "Material Notes")
        assertEquals(mapOf(notes to "Notas"), named)
        assertEquals(mapOf(notes to "Notizen"), AppNames.withName(named, notes, "Notizen", "Material Notes"))
        assertEquals(emptyMap<AppKey, String>(), AppNames.withName(named, notes, "", "Material Notes"))
        assertEquals(emptyMap<AppKey, String>(), AppNames.withName(named, notes, "Material Notes", "Material Notes"))
        // The work copy keeps its own name.
        val both = AppNames.withName(named, workNotes, "Work", "Material Notes")
        assertEquals(mapOf(workNotes to "Work"), AppNames.withName(both, notes, "", "Material Notes"))
    }

    /** An app without a name of the user's keeps its own. */
    @Test
    fun `label falls back to the own name`() {
        val names = mapOf(notes to "Notas")
        assertEquals("Notas", AppNames.labelOf(notes, "Material Notes", names))
        assertEquals("Material Notes", AppNames.labelOf(workNotes, "Material Notes", names))
    }
}
