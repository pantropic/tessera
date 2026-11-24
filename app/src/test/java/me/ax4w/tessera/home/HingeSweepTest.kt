// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for the hinge-driven blur in `HingeSweep.kt`. */
class HingeSweepTest {

    @Test
    fun theCoverBlursFromItsOuterEdgeUntilTheInnerScreenTakesOver() {
        assertNull(coverBlurFront(0f))
        val early = coverBlurFront(COVER_END_DEGREES / 3)!!
        assertEquals(1f, blurAmount(0f, early), 0.001f)
        assertEquals(0f, blurAmount(1f, early), 0f)
        val handover = coverBlurFront(COVER_END_DEGREES)!!
        assertEquals(1f, blurAmount(1f, handover), 0f)
        assertEquals(handover, coverBlurFront(90f))
    }

    @Test
    fun theExtraGridStartsBlurredAtItsOuterEdgeAndFocusesAsThePhoneOpens() {
        val start = innerBlurFront(COVER_END_DEGREES)!!
        assertEquals(1f, blurAmount(0f, start), 0f)
        assertEquals(0f, blurAmount(1f, start), 0f)
        val half = innerBlurFront((COVER_END_DEGREES + INNER_END_DEGREES) / 2)!!
        assertEquals(1f, blurAmount(0f, half), 0f)
        assertEquals(0f, blurAmount(0.5f, half), 0.001f)
        assertNull(innerBlurFront(INNER_END_DEGREES))
        assertNull(innerBlurFront(180f))
    }

    @Test
    fun theBlurFadesEvenlyBehindTheFront() {
        assertEquals(0.5f, blurAmount(0.75f, 1f), 0.001f)
        assertEquals(1f, blurAmount(0.2f, 1f), 0f)
        assertEquals(0f, blurAmount(1f, 1f), 0f)
    }

    @Test
    fun theStatusBarHidesOnlyWhileThePhoneIsPartWayOpen() {
        assertFalse(hidesStatusBar(0f))
        assertTrue(hidesStatusBar(1f))
        assertTrue(hidesStatusBar(COVER_END_DEGREES))
        assertTrue(hidesStatusBar(INNER_END_DEGREES - 1f))
        assertFalse(hidesStatusBar(INNER_END_DEGREES))
        assertFalse(hidesStatusBar(180f))
    }
}
