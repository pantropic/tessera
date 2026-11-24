// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** Tests for [PullToSearch]: when pulling the app list down past its top opens search. */
class PullToSearchTest {

    /** Feeds [steps] to [pull] and returns how many of them opened search. */
    private fun opens(pull: PullToSearch, vararg steps: Float): Int = steps.count { pull.onDrag(it) }

    @Test
    fun aPullPastTheThresholdOpensSearchOncePerGesture() {
        val pull = PullToSearch(thresholdPx = 100f)
        assertEquals(1, opens(pull, 40f, 40f, 40f, 40f, 40f))
        pull.onGestureEnd()
        assertEquals(1, opens(pull, 60f, 60f))
    }

    @Test
    fun aShortPullDoesNothing() {
        assertEquals(0, opens(PullToSearch(thresholdPx = 100f), 30f, 30f, 30f))
    }

    @Test
    fun scrollingTheListStartsTheCountOver() {
        val pull = PullToSearch(thresholdPx = 100f)
        // 60 px pulled, then the list scrolled (nothing left over), then 60 px again: never 100 at once.
        assertEquals(0, opens(pull, 60f, 0f, 60f))
        assertFalse(pull.onDrag(-20f))
    }

    @Test
    fun aNewGestureCountsFromZero() {
        val pull = PullToSearch(thresholdPx = 100f)
        opens(pull, 80f)
        pull.onGestureEnd()
        assertEquals(0, opens(pull, 80f))
    }
}
