// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

/** Section letter for labels that do not start with A–Z (digits, symbols, other scripts). */
const val OTHER_SECTION = '#'

/** Identifies a section of the list; also its sticky header and jump target. */
sealed interface SectionId {

    /** Tessera's own tiles, listed above all apps. */
    data object Tiles : SectionId

    /**
     * Apps grouped by the first letter of their label.
     *
     * @property letter [OTHER_SECTION] or an uppercase A–Z letter.
     */
    data class Letter(val letter: Char) : SectionId
}

/** All jump targets in display order: Tessera's tiles, the catch-all section, then A–Z. */
val SECTION_IDS: List<SectionId> =
    listOf(SectionId.Tiles) + (listOf(OTHER_SECTION) + ('A'..'Z')).map(SectionId::Letter)

/**
 * A group of items under one header.
 *
 * @property id which section this is.
 * @property items the section's items in their original order.
 */
data class Section<T>(val id: SectionId, val items: List<T>)

/**
 * Returns the section a [label] belongs to: its accent-folded, uppercased first letter if that
 * is A–Z, otherwise [OTHER_SECTION].
 */
fun sectionLetter(label: String): Char {
    val first = foldAccents(label.trim()).firstOrNull()?.uppercaseChar()
    return if (first != null && first in 'A'..'Z') first else OTHER_SECTION
}

/**
 * Groups [items] into letter sections by the first letter of their label.
 *
 * Items keep their input order inside a section; [OTHER_SECTION] comes first, the rest follow
 * alphabetically. Empty sections are omitted.
 *
 * @param label extracts the label an item is sorted under.
 */
fun <T> groupIntoSections(items: List<T>, label: (T) -> String): List<Section<T>> =
    items.groupBy { sectionLetter(label(it)) }
        .toList()
        .sortedBy { (letter, _) -> if (letter == OTHER_SECTION) Char.MIN_VALUE else letter }
        .map { (letter, group) -> Section(SectionId.Letter(letter), group) }

/**
 * The whole sectioned list: a [SectionId.Tiles] section with [tiles] in their given order (omitted
 * if there are none), followed by [apps] grouped as by [groupIntoSections].
 */
fun <T> sectionsWithTiles(tiles: List<T>, apps: List<T>, label: (T) -> String): List<Section<T>> {
    val tileSection = Section(SectionId.Tiles, tiles).takeIf { tiles.isNotEmpty() }
    return listOfNotNull(tileSection) + groupIntoSections(apps, label)
}

/**
 * Index of the header of section [id] when [sections] are laid out as one flat list of
 * header, items..., header, items..., or null if there is no such section.
 */
fun <T> headerIndexOf(sections: List<Section<T>>, id: SectionId): Int? {
    var index = 0
    for (section in sections) {
        if (section.id == id) return index
        index += 1 + section.items.size
    }
    return null
}

/** The sections the letter slider offers: those with entries ([available]), in list order. */
fun sliderSections(available: Set<SectionId>): List<SectionId> = SECTION_IDS.filter { it in available }

/**
 * Which of [count] equal slots down a slider [height] pixels tall a finger at [y] is on, clamped to the
 * ends so a finger that slides past the top or bottom keeps the first or last; null if there are no slots.
 */
fun sliderSlotAt(y: Float, height: Float, count: Int): Int? {
    if (count <= 0) return null
    if (height <= 0f) return 0
    return (y / height * count).toInt().coerceIn(0, count - 1)
}

/**
 * The section of the item at [index] when [sections] are laid out as one flat list (as for
 * [headerIndexOf]): the section whose header or items it is; the last section past the end, null if empty.
 */
fun <T> sectionAtIndex(sections: List<Section<T>>, index: Int): SectionId? {
    var start = 0
    for (section in sections) {
        start += 1 + section.items.size
        if (index < start) return section.id
    }
    return sections.lastOrNull()?.id
}
