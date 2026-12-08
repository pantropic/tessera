// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Tests for [sectionLetter], [groupIntoSections], [sectionsWithTiles] and [headerIndexOf]. */
class AppSectioningTest {

    private fun group(vararg labels: String) = groupIntoSections(labels.toList()) { it }

    private fun letter(char: Char) = SectionId.Letter(char)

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
        assertEquals(listOf(letter('#'), letter('A'), letter('B'), letter('Z')), sections.map { it.id })
        assertEquals(listOf("Alpha", "Äpfel", "Apple"), sections[1].items)
    }

    /** No input yields no sections. */
    @Test
    fun emptyInputYieldsNoSections() {
        assertEquals(emptyList<Section<String>>(), group())
    }

    /** The tiles section comes before every letter section and keeps the tiles' own order. */
    @Test
    fun tilesSectionFirst() {
        val sections = sectionsWithTiles(listOf("Weather", "Clock"), listOf("Beta", "9gag")) { it }
        assertEquals(listOf(SectionId.Tiles, letter('#'), letter('B')), sections.map { it.id })
        assertEquals(listOf("Weather", "Clock"), sections[0].items)
    }

    /** Without own tiles there is no tiles section. */
    @Test
    fun noTilesNoTilesSection() {
        val sections = sectionsWithTiles(emptyList(), listOf("Alpha")) { it }
        assertEquals(listOf(letter('A')), sections.map { it.id })
    }

    /** The jump grid offers the tiles section first, then #, then A–Z. */
    @Test
    fun jumpTargetsStartWithTiles() {
        assertEquals(SectionId.Tiles, SECTION_IDS.first())
        assertEquals(letter(OTHER_SECTION), SECTION_IDS[1])
        assertEquals(letter('Z'), SECTION_IDS.last())
        assertEquals(28, SECTION_IDS.size)
    }

    /** Header indices account for the items of all earlier sections, tiles included. */
    @Test
    fun headerIndexCountsPrecedingItems() {
        val sections = sectionsWithTiles(listOf("Weather"), listOf("Alpha", "Apple", "Beta")) { it }
        assertEquals(0, headerIndexOf(sections, SectionId.Tiles))
        assertEquals(2, headerIndexOf(sections, letter('A')))
        assertEquals(5, headerIndexOf(sections, letter('B')))
        assertNull(headerIndexOf(sections, letter('C')))
    }

    /** The slider offers only sections with entries, in the list's order. */
    @Test
    fun sliderOffersSectionsWithEntriesInOrder() {
        val available = setOf(SectionId.Letter('Z'), SectionId.Tiles, SectionId.Letter(OTHER_SECTION), SectionId.Letter('B'))
        assertEquals(
            listOf(SectionId.Tiles, SectionId.Letter(OTHER_SECTION), SectionId.Letter('B'), SectionId.Letter('Z')),
            sliderSections(available),
        )
        assertEquals(emptyList<SectionId>(), sliderSections(emptySet()))
    }

    /** A finger picks the slot it is on; past either end it keeps the first or last. */
    @Test
    fun sliderSlotFollowsTheFingerAndClamps() {
        assertEquals(0, sliderSlotAt(y = 0f, height = 100f, count = 4))
        assertEquals(1, sliderSlotAt(y = 25f, height = 100f, count = 4))
        assertEquals(3, sliderSlotAt(y = 99f, height = 100f, count = 4))
        assertEquals(0, sliderSlotAt(y = -40f, height = 100f, count = 4))
        assertEquals(3, sliderSlotAt(y = 400f, height = 100f, count = 4))
        assertEquals(null, sliderSlotAt(y = 10f, height = 100f, count = 0))
    }

    /** The section of a flat list index: its header and its items belong to it. */
    @Test
    fun sectionAtIndexFindsHeaderAndItems() {
        val sections = listOf(
            Section(SectionId.Letter('A'), listOf("Alpha", "Atlas")),
            Section(SectionId.Letter('C'), listOf("Camera")),
        )
        assertEquals(SectionId.Letter('A'), sectionAtIndex(sections, 0))
        assertEquals(SectionId.Letter('A'), sectionAtIndex(sections, 2))
        assertEquals(SectionId.Letter('C'), sectionAtIndex(sections, 3))
        assertEquals(SectionId.Letter('C'), sectionAtIndex(sections, 4))
        assertEquals(SectionId.Letter('C'), sectionAtIndex(sections, 99))
        assertEquals(null, sectionAtIndex(emptyList<Section<String>>(), 0))
    }
}
