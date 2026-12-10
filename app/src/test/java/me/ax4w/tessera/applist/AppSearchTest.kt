// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for [searchRanked]. */
class AppSearchTest {

    private fun search(query: String, vararg labels: String) = searchRanked(labels.toList(), query) { it }

    /** A blank query yields no results (normal list mode). */
    @Test
    fun blankQueryReturnsNothing() {
        assertTrue(search("", "Maps").isEmpty())
        assertTrue(search("   ", "Maps").isEmpty())
    }

    /** Matching ignores case and accents in both query and label. */
    @Test
    fun caseAndAccentInsensitive() {
        assertEquals(listOf("Éclair"), search("ECLA", "Éclair", "Maps"))
        assertEquals(listOf("Camera"), search("câm", "Camera"))
    }

    /** Prefix beats word prefix beats substring beats initials. */
    @Test
    fun ranksByMatchQuality() {
        val result = search(
            "ma",
            "Gamma",
            "Google Maps",
            "Maps",
            "Mail Aggregator",
        )
        assertEquals(listOf("Maps", "Mail Aggregator", "Google Maps", "Gamma"), result)
    }

    /** Initials match multi-word labels. */
    @Test
    fun initialsMatch() {
        assertEquals(listOf("Google Maps"), search("gm", "Google Maps", "Messages"))
    }

    /** Equal ranks keep input order. */
    @Test
    fun stableWithinRank() {
        assertEquals(listOf("Clock", "Calendar", "Camera"), search("c", "Clock", "Calendar", "Camera"))
    }

    /** Non-matching labels are dropped. */
    @Test
    fun nonMatchesDropped() {
        assertTrue(search("zzz", "Maps", "Mail").isEmpty())
    }

    /** A renamed app is found by its new name and by its own name, ranked by the better match. */
    @Test
    fun aliasMatchesToo() {
        val apps = listOf("Notas" to "Material Notes", "Maps" to null, "Gamma" to null)
        val found = { query: String -> searchRanked(apps, query, alias = { it.second }) { it.first }.map { it.first } }
        assertEquals(listOf("Notas"), found("notas"))
        assertEquals(listOf("Notas"), found("material"))
        // "ma": "Material Notes" is a prefix match, so it ranks with "Maps", ahead of the substring in "Gamma".
        assertEquals(listOf("Notas", "Maps", "Gamma"), found("ma"))
    }
}
