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
