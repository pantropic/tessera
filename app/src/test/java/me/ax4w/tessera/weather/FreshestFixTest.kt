// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Tests for [freshestWithin], which picks the cached position the location lookup may use. */
class FreshestFixTest {

    private val age: (Pair<String, Long>) -> Long = { it.second }

    /** The freshest fix young enough wins; older ones and impossible (negative) ages are skipped. */
    @Test
    fun picksTheFreshestYoungEnough() {
        val fixes = listOf("gps" to 50_000L, "network" to 10_000L, "passive" to 90_000L, "clock skew" to -5L)
        assertEquals("network" to 10_000L, freshestWithin(fixes, age, maxAgeMillis = 60_000L))
        assertEquals("network" to 10_000L, freshestWithin(fixes, age, maxAgeMillis = Long.MAX_VALUE))
    }

    /** Nothing young enough, or nothing at all, means a new fix is needed. */
    @Test
    fun nothingYoungEnoughGivesNull() {
        assertNull(freshestWithin(listOf("old" to 120_000L), age, maxAgeMillis = 60_000L))
        assertNull(freshestWithin(emptyList(), age, maxAgeMillis = 60_000L))
    }
}
