// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for the grain of frosted tiles. */
class FrostGrainTest {

    /** The same grain on every tile and every start, so tiles never shimmer when redrawn. */
    @Test
    fun theGrainIsTheSameEveryTime() {
        assertArrayEquals(frostGrainPixels(), frostGrainPixels())
    }

    @Test
    fun theGrainFillsTheSquare() {
        assertEquals(GRAIN_SIDE * GRAIN_SIDE, frostGrainPixels().size)
        assertEquals(16, frostGrainPixels(side = 4).size)
    }

    /** White everywhere, so the drawing can tint it; only the alpha varies. */
    @Test
    fun theGrainIsWhiteWithVaryingAlpha() {
        val pixels = frostGrainPixels()
        assertTrue(pixels.all { it and 0xFFFFFF == 0xFFFFFF })
        val alphas = pixels.map { it ushr 24 }.toSet()
        assertTrue("expected many alpha levels, got ${alphas.size}", alphas.size > 200)
    }
}
