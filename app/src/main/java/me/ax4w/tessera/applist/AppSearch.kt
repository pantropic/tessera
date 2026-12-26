// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import java.util.Locale

private val NON_WORD = Regex("[^\\p{L}\\p{N}]+")

/** How well a label matches a query; declaration order is best to worst. */
private enum class MatchRank { Prefix, WordPrefix, Substring, Initials }

/** Lowercases and strips accents so matching ignores case and diacritics. */
internal fun normalizeForSearch(text: String): String = foldAccents(text).lowercase(Locale.ROOT)

/** The words of [text], normalized for searching ([normalizeForSearch]). */
internal fun searchWords(text: String): List<String> = normalizeForSearch(text).split(NON_WORD).filter { it.isNotEmpty() }

/**
 * Ranks how well [label] matches the already normalized [query], or null if it does not.
 *
 * Best to worst: label starts with the query, a word starts with it, label contains it, the
 * word initials start with it ("gm" matches "Google Maps").
 */
private fun matchRank(label: String, query: String): MatchRank? {
    val normalized = normalizeForSearch(label)
    val words = searchWords(label)
    val initials = words.map { it.first() }.joinToString("")
    return when {
        normalized.startsWith(query) -> MatchRank.Prefix
        words.any { it.startsWith(query) } -> MatchRank.WordPrefix
        normalized.contains(query) -> MatchRank.Substring
        initials.startsWith(query.filterNot(Char::isWhitespace)) -> MatchRank.Initials
        else -> null
    }
}

/**
 * Filters [items] by [query] and orders them by match quality, keeping input order within equal
 * ranks. Matching is case- and accent-insensitive.
 *
 * @param alias extracts a second name an item is found by (a renamed app's own name), or null; the
 *   better of the two matches counts.
 * @param label extracts the searchable label of an item.
 * @return matches, best first; empty when [query] is blank (callers show the normal list then).
 */
fun <T> searchRanked(items: List<T>, query: String, alias: (T) -> String? = { null }, label: (T) -> String): List<T> {
    val normalizedQuery = normalizeForSearch(query).trim()
    if (normalizedQuery.isEmpty()) return emptyList()
    return items
        .mapNotNull { item ->
            val rank = listOfNotNull(label(item), alias(item)).mapNotNull { matchRank(it, normalizedQuery) }.minOrNull()
            rank?.let { it to item }
        }
        .sortedBy { (rank, _) -> rank }
        .map { (_, item) -> item }
}
