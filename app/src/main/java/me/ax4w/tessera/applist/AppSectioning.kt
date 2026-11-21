// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

/** Section letter for labels that do not start with A–Z (digits, symbols, other scripts). */
const val OTHER_SECTION = '#'

/** All jump targets in display order: the catch-all section first, then A–Z. */
val SECTION_LETTERS: List<Char> = listOf(OTHER_SECTION) + ('A'..'Z')

/**
 * A group of items that share a section letter.
 *
 * @property letter [OTHER_SECTION] or an uppercase A–Z letter.
 * @property items the section's items in their original order.
 */
data class Section<T>(val letter: Char, val items: List<T>)

/**
 * Returns the section a [label] belongs to: its accent-folded, uppercased first letter if that
 * is A–Z, otherwise [OTHER_SECTION].
 */
fun sectionLetter(label: String): Char {
    val first = foldAccents(label.trim()).firstOrNull()?.uppercaseChar()
    return if (first != null && first in 'A'..'Z') first else OTHER_SECTION
}

/**
 * Groups [items] into sections by the first letter of their label.
 *
 * Items keep their input order inside a section; [OTHER_SECTION] comes first, the rest follow
 * alphabetically. Empty sections are omitted.
 *
 * @param label extracts the label an item is sorted under.
 */
fun <T> groupIntoSections(items: List<T>, label: (T) -> String): List<Section<T>> =
    items.groupBy { sectionLetter(label(it)) }
        .map { (letter, group) -> Section(letter, group) }
        .sortedBy { if (it.letter == OTHER_SECTION) Char.MIN_VALUE else it.letter }

/**
 * Index of [letter]'s header when [sections] are laid out as one flat list of
 * header, items..., header, items..., or null if there is no such section.
 */
fun <T> headerIndexOf(sections: List<Section<T>>, letter: Char): Int? {
    var index = 0
    for (section in sections) {
        if (section.letter == letter) return index
        index += 1 + section.items.size
    }
    return null
}
