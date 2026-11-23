// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.apps

import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** Tests the color matrix that draws icon masks on glass tiles as if the tile were solid. */
class SolidTintTest {

    private val tint = 0xFFEEDDCC.toInt()
    private val backdrop = 0xFF223344.toInt()
    private val matrix = SolidTint.matrix(tint, backdrop)

    /** Applies [m] the way Android's ColorMatrix does to a mask pixel (no color, alpha [a]), clamped to 0..255. */
    private fun apply(m: FloatArray, a: Int): IntArray = IntArray(4) { row ->
        (m[row * 5 + 3] * a + m[row * 5 + 4]).roundToInt().coerceIn(0, 255)
    }

    /** An opaque glyph pixel is the plain tint, fully opaque. */
    @Test
    fun opaquePixelIsTheTint() {
        assertEquals(listOf(0xEE, 0xDD, 0xCC, 255), apply(matrix, 255).toList())
    }

    /** An empty pixel stays empty, so the glass shows around the glyph. */
    @Test
    fun emptyPixelStaysEmpty() {
        assertEquals(0, apply(matrix, 0)[3])
    }

    /** A half-tone pixel is the solid mix of tint and tile, as a plain tint shows it on a solid tile. */
    @Test
    fun halfTonePixelIsTheSolidMix() {
        val half = apply(matrix, 128)
        assertEquals(0x22 + ((0xEE - 0x22) * 128 / 255f).roundToInt(), half[0])
        assertEquals(0x33 + ((0xDD - 0x33) * 128 / 255f).roundToInt(), half[1])
        assertEquals(0x44 + ((0xCC - 0x44) * 128 / 255f).roundToInt(), half[2])
        assertEquals(255, half[3])
    }

    /** Pixels become opaque from a quarter alpha on; fainter ones fade into the glass. */
    @Test
    fun faintPixelsFadeIn() {
        assertEquals(255, apply(matrix, 64)[3])
        assertEquals(128, apply(matrix, 32)[3])
        assertEquals(128, apply(SolidTint.matrix(tint, backdrop, opaqueFrom = 0.5f), 64)[3])
    }

    /** The colors' own alpha plays no part: the backdrop counts as opaque. */
    @Test
    fun colorAlphaIsIgnored() {
        val translucent = SolidTint.matrix(tint and 0x80FFFFFF.toInt(), backdrop and 0x10FFFFFF)
        assertEquals(matrix.toList(), translucent.toList())
    }

    /** A threshold of 0 would divide by zero. */
    @Test
    fun thresholdMustBePositive() {
        assertThrows(IllegalArgumentException::class.java) { SolidTint.matrix(tint, backdrop, opaqueFrom = 0f) }
    }
}
