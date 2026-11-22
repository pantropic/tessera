// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.apps

import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests for [GlyphFit], which gives every tile glyph the same visual size. */
class GlyphFitTest {

    /** A small centered glyph, as themed layers draw it, is enlarged to the target extent. */
    @Test
    fun `small glyph is enlarged to the target extent`() {
        val fit = GlyphFit.of(GlyphBounds(25, 25, 75, 75), SIZE)
        assertEquals(GlyphFit(GlyphFit.TARGET_EXTENT * SIZE / 50, 50f, 50f), fit)
    }

    /** The longer side decides the scale, so wide glyphs don't overflow. */
    @Test
    fun `longer side decides the scale`() {
        val fit = GlyphFit.of(GlyphBounds(10, 40, 90, 60), SIZE) // 80 × 20
        assertEquals(1f, fit.scale, DELTA)
    }

    /** Large art is shrunk to the target extent. */
    @Test
    fun `large glyph is shrunk`() {
        assertEquals(0.8f, GlyphFit.of(GlyphBounds(0, 0, 100, 100), SIZE).scale, DELTA)
    }

    /** Tiny art is enlarged at most [GlyphFit.MAX_SCALE]. */
    @Test
    fun `enlargement is capped`() {
        assertEquals(GlyphFit.MAX_SCALE, GlyphFit.of(GlyphBounds(45, 45, 55, 55), SIZE).scale, DELTA)
    }

    /** An off-center glyph is centered: its own center is the pivot. */
    @Test
    fun `off center glyph is centered`() {
        val fit = GlyphFit.of(GlyphBounds(60, 10, 90, 50), SIZE)
        assertEquals(75f, fit.centerX, DELTA)
        assertEquals(30f, fit.centerY, DELTA)
    }

    /** Bounds cover the half-opaque pixels and ignore faint ones. */
    @Test
    fun `bounds cover half opaque pixels`() {
        val pixels = IntArray(SIZE * SIZE)
        for (y in 30 until 50) for (x in 20 until 60) pixels[y * SIZE + x] = 0xFF shl 24
        pixels[5 * SIZE + 5] = 0x40 shl 24
        assertEquals(GlyphBounds(20, 30, 60, 50), GlyphBounds.of(pixels, SIZE))
    }

    /** An empty image has no bounds. */
    @Test
    fun `empty image has no bounds`() {
        assertEquals(null, GlyphBounds.of(IntArray(SIZE * SIZE), SIZE))
    }

    private companion object {
        const val SIZE = 100
        const val DELTA = 1e-4f
    }
}
