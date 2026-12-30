// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.stats

import org.junit.Assert.assertEquals
import org.junit.Test

class AppUsageTest {

    private fun event(app: String, screen: String, resumed: Boolean, minute: Long) = UsageEvent(app, screen, resumed, minute * 60_000)

    private fun minutes(vararg events: UsageEvent) = minutesInFront(events.toList(), from = 0, now = 100 * 60_000)

    @Test
    fun visitsAddUp() {
        val used = minutes(
            event("a", "x", true, 10),
            event("a", "x", false, 15),
            event("a", "y", true, 20),
            event("a", "y", false, 27),
        )
        assertEquals(mapOf("a" to 12L), used)
    }

    @Test
    fun aVisitOverMidnightCountsFromMidnight() {
        assertEquals(mapOf("a" to 5L), minutes(event("a", "x", false, 5)))
    }

    @Test
    fun anAppStillInFrontCountsUntilNow() {
        assertEquals(mapOf("a" to 10L), minutes(event("a", "x", true, 90)))
    }

    @Test
    fun aSecondLeaveCountsNothing() {
        val used = minutes(event("a", "x", true, 10), event("a", "x", false, 12), event("a", "x", false, 50))
        assertEquals(mapOf("a" to 2L), used)
    }
}
