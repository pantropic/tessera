// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Tests for [sectionLetter], [groupIntoSections] and [headerIndexOf]. */
class AppSectioningTest {

    private fun group(vararg labels: String) = groupIntoSections(labels.toList()) { it }

    /** Plain letters map to their uppercase form. */
    @Test
    fun letterIsUppercasedFirstChar() {
        assertEquals('C', sectionLetter("calendar"))
    }

    /** Accents are folded: É goes to E. */
    @Test
    fun accentsAreFolded() {
        assertEquals('E', sectionLetter("Éclair"))
        assertEquals('A', sectionLetter("  åpp"))
    }

    /** Digits, symbols, other scripts and blank labels fall into the # section. */
    @Test
    fun nonLatinGoesToOther() {
        assertEquals(OTHER_SECTION, sectionLetter("1Password"))
        assertEquals(OTHER_SECTION, sectionLetter("日本"))
        assertEquals(OTHER_SECTION, sectionLetter("!?"))
        assertEquals(OTHER_SECTION, sectionLetter(""))
    }

    /** The # section is listed first and order inside sections is preserved. */
    @Test
    fun otherSectionFirstAndInputOrderKept() {
        val sections = group("Zed", "Beta", "9gag", "Alpha", "Äpfel", "Apple")
        assertEquals(listOf('#', 'A', 'B', 'Z'), sections.map { it.letter })
        assertEquals(listOf("Alpha", "Äpfel", "Apple"), sections[1].items)
    }

    /** No input yields no sections. */
    @Test
    fun emptyInputYieldsNoSections() {
        assertEquals(emptyList<Section<String>>(), group())
    }

    /** Header indices account for the items of all earlier sections. */
    @Test
    fun headerIndexCountsPrecedingItems() {
        val sections = group("Alpha", "Apple", "Beta")
        assertEquals(0, headerIndexOf(sections, 'A'))
        assertEquals(3, headerIndexOf(sections, 'B'))
        assertNull(headerIndexOf(sections, 'C'))
    }
}
