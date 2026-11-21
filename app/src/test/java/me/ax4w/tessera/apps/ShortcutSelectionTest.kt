// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.apps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for [selectShortcuts] and [ShortcutCandidate.label]. */
class ShortcutSelectionTest {

    private fun candidate(
        id: String,
        isManifest: Boolean = true,
        rank: Int = 0,
        isEnabled: Boolean = true,
        shortLabel: String? = id,
        longLabel: String? = null,
    ) = ShortcutCandidate(id, shortLabel, longLabel, isManifest, rank, isEnabled)

    private fun ids(candidates: List<ShortcutCandidate>) = candidates.map { it.id }

    /** No candidates, no shortcuts. */
    @Test
    fun emptyInputGivesEmptyResult() {
        assertTrue(selectShortcuts(emptyList()).isEmpty())
    }

    /** Manifest shortcuts come first, then dynamic ones, each ordered by rank. */
    @Test
    fun manifestFirstThenByRank() {
        val result = selectShortcuts(
            listOf(
                candidate("dynamic1", isManifest = false, rank = 1),
                candidate("manifest1", rank = 1),
                candidate("dynamic0", isManifest = false, rank = 0),
                candidate("manifest0", rank = 0),
            ),
        )
        assertEquals(listOf("manifest0", "manifest1", "dynamic0", "dynamic1"), ids(result))
    }

    /** Equal ranks keep the order the platform returned. */
    @Test
    fun equalRanksKeepInputOrder() {
        val result = selectShortcuts(listOf(candidate("b"), candidate("a"), candidate("c")))
        assertEquals(listOf("b", "a", "c"), ids(result))
    }

    /** At most [MAX_SHORTCUTS] are shown, keeping the best ranked ones. */
    @Test
    fun capsAtLimit() {
        val result = selectShortcuts((5 downTo 0).map { candidate("s$it", rank = it) })
        assertEquals(MAX_SHORTCUTS, result.size)
        assertEquals(listOf("s0", "s1", "s2", "s3"), ids(result))
    }

    /** A custom limit is honoured. */
    @Test
    fun customLimit() {
        assertEquals(listOf("a"), ids(selectShortcuts(listOf(candidate("a"), candidate("b")), limit = 1)))
    }

    /** Disabled shortcuts and ones without any label are dropped before capping. */
    @Test
    fun dropsDisabledAndUnlabelled() {
        val result = selectShortcuts(
            listOf(
                candidate("off", isEnabled = false),
                candidate("blank", shortLabel = " ", longLabel = ""),
                candidate("none", shortLabel = null),
                candidate("ok"),
            ),
        )
        assertEquals(listOf("ok"), ids(result))
    }

    /** The short label wins; blank or missing short labels fall back to the long one, trimmed. */
    @Test
    fun labelFallsBackToLongLabel() {
        assertEquals("Compose", candidate("a", shortLabel = "Compose", longLabel = "Compose email").label)
        assertEquals("Compose email", candidate("a", shortLabel = "  ", longLabel = " Compose email ").label)
        assertEquals("Compose email", candidate("a", shortLabel = null, longLabel = "Compose email").label)
        assertNull(candidate("a", shortLabel = null, longLabel = null).label)
    }
}
