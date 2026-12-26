// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import me.ax4w.tessera.applist.normalizeForSearch
import me.ax4w.tessera.applist.searchWords

/**
 * The text a setting is found by.
 *
 * @property title its name, which counts most.
 * @property keywords other words people may try for it, separated by spaces or commas; empty for none.
 * @property summary the explanation under it, which counts least; empty for none.
 */
internal data class SearchableText(val title: String, val keywords: String = "", val summary: String = "")

/** Added to the score of a match in the keywords, so the same match in a title comes first. */
private const val KEYWORD_PENALTY = 5

/** Added to the score of a match in the summary. */
private const val SUMMARY_PENALTY = 10

/** Score of a query word that starts a word. */
private const val PREFIX_SCORE = 1

/** Score of a query word inside a word. */
private const val INSIDE_SCORE = 2

/** Score of a query word with one typo; each further one adds 1. */
private const val TYPO_SCORE = 3

/** Score of a query word whose letters all come in order, with others in between. */
private const val SKIPPED_LETTERS_SCORE = 6

/** Fewest letters a query word needs before it may contain a typo, and before it may contain two. */
private const val ONE_TYPO_LENGTH = 4
private const val TWO_TYPOS_LENGTH = 7

/** Fewest letters a query word needs before letters may be left out of it. */
private const val SKIPPED_LETTERS_LENGTH = 3

/**
 * The [items] that match [query], best first; equal matches keep their order. Every word of the query has to
 * match a word of the item, in any order. Forgiving on purpose, as people rarely know what a setting is called:
 * case and accents don't matter, and words may be cut short, contain a typo ("walpaper", "bagde") or leave
 * letters out ("wllppr"). Better matches come first, so a loose one never hides an exact one.
 *
 * @param text what an item is found by.
 */
internal fun <T> searchSettings(items: List<T>, query: String, text: (T) -> SearchableText): List<T> {
    val queryWords = searchWords(query)
    if (queryWords.isEmpty()) return emptyList()
    return items
        .mapNotNull { item -> matchScore(queryWords, text(item))?.let { it to item } }
        .sortedBy { (score, _) -> score }
        .map { (_, item) -> item }
}

/** How well [text] matches all of [queryWords] (0 is best), or null if one of them doesn't match. */
private fun matchScore(queryWords: List<String>, text: SearchableText): Int? {
    // Also the title written as one word: "applist" finds "App list".
    val titleWords = searchWords(text.title)
    val title = titleWords + titleWords.joinToString("")
    val keywords = searchWords(text.keywords)
    val summary = searchWords(text.summary)
    return queryWords.sumOf { word ->
        listOfNotNull(
            bestScore(word, title, loose = true),
            bestScore(word, keywords, loose = true)?.plus(KEYWORD_PENALTY),
            // Summaries hold many words, so loose matches there would be noise.
            bestScore(word, summary, loose = false)?.plus(SUMMARY_PENALTY),
        ).minOrNull() ?: return null
    }
}

/** The best score of [query] against [words], or null if it matches none. */
private fun bestScore(query: String, words: List<String>, loose: Boolean): Int? =
    words.mapNotNull { wordScore(query, it, loose) }.minOrNull()

/** How well the query word [query] matches [word], or null; [loose] also allows typos and left out letters. */
private fun wordScore(query: String, word: String, loose: Boolean): Int? {
    val typos = if (loose) allowedTypos(query) else 0
    return when {
        word == query -> 0
        word.startsWith(query) -> PREFIX_SCORE
        // A single letter is inside almost every word.
        query.length > 1 && query in word -> INSIDE_SCORE
        // Longer than the word by more than the typos allowed: never close enough, and pasted text can be long.
        !loose || query.length > word.length + typos -> null
        else -> typosToPrefix(query, word).takeIf { it <= typos }?.let { TYPO_SCORE + it - 1 }
            ?: SKIPPED_LETTERS_SCORE.takeIf { query.length >= SKIPPED_LETTERS_LENGTH && skipsLettersOf(query, word) }
    }
}

/** How many typos a query word may have; short words would match nearly everything with one. */
private fun allowedTypos(query: String): Int = when {
    query.length >= TWO_TYPOS_LENGTH -> 2
    query.length >= ONE_TYPO_LENGTH -> 1
    else -> 0
}

/** Whether [query] is [word] with letters left out: the same first letter, and the rest in order. */
private fun skipsLettersOf(query: String, word: String): Boolean {
    if (query.first() != word.first()) return false
    val rest = word.iterator()
    return query.all { letter -> rest.asSequence().any { it == letter } }
}

/**
 * The fewest typos that turn [query] into the start of [word]: a wrong, missing or extra letter, or two swapped
 * ones. The rest of [word] is free, so a word can match while it is still being typed.
 */
private fun typosToPrefix(query: String, word: String): Int {
    // Row i holds the typos between the first i letters of the query and each start of the word.
    var beforeLast = IntArray(word.length + 1)
    var last = IntArray(word.length + 1) { it }
    for (i in 1..query.length) {
        val row = IntArray(word.length + 1)
        row[0] = i
        for (j in 1..word.length) {
            val wrong = last[j - 1] + if (query[i - 1] == word[j - 1]) 0 else 1
            row[j] = minOf(wrong, last[j] + 1, row[j - 1] + 1)
            val swapped = i > 1 && j > 1 && query[i - 1] == word[j - 2] && query[i - 2] == word[j - 1]
            if (swapped) row[j] = minOf(row[j], beforeLast[j - 2] + 1)
        }
        beforeLast = last
        last = row
    }
    return last.min()
}
