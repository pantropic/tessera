// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.apps

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** Tests for the silhouette decision logic in [IconSilhouette]. */
class IconSilhouetteTest {

    /** Alpha is cleared up to the floor, saturated from the ceiling and linear in between. */
    @Test
    fun `mask alpha ramps between floor and ceiling`() {
        val floor = IconSilhouette.ALPHA_FLOOR
        val ceil = IconSilhouette.ALPHA_CEIL
        assertEquals(0, IconSilhouette.maskAlpha(0))
        assertEquals(0, IconSilhouette.maskAlpha(floor))
        assertEquals(1, IconSilhouette.maskAlpha(floor + 1))
        assertEquals(127, IconSilhouette.maskAlpha((floor + ceil) / 2))
        assertEquals(253, IconSilhouette.maskAlpha(ceil - 1))
        assertEquals(255, IconSilhouette.maskAlpha(ceil))
        assertEquals(255, IconSilhouette.maskAlpha(255))
    }

    /** The mask keeps glyph pixels, drops faint shadows and knocks out the background color. */
    @Test
    fun `to mask drops shadows and background colored pixels`() {
        val white = argb(255, 255, 255, 255)
        val pixels = intArrayOf(
            argb(255, 30, 90, 200), // glyph
            argb(0x20, 0, 0, 0), // soft shadow
            argb(255, 250, 245, 255), // near-white cut-out on a white background
            argb(255, 200, 200, 200), // light grey, clearly not the background
        )
        IconSilhouette.toMask(pixels, knockout = white)
        assertArrayEquals(intArrayOf(OPAQUE, 0, 0, OPAQUE), pixels)
    }

    /** Without a known background color nothing is knocked out. */
    @Test
    fun `to mask without knockout keeps every opaque pixel`() {
        val pixels = intArrayOf(argb(255, 255, 255, 255), argb(255, 0, 0, 0))
        IconSilhouette.toMask(pixels, knockout = null)
        assertArrayEquals(intArrayOf(OPAQUE, OPAQUE), pixels)
    }

    /** A solid background layer yields its color; gradients and translucency yield none. */
    @Test
    fun `uniform color detects solid backgrounds only`() {
        val color = argb(255, 66, 133, 244)
        assertEquals(color, IconSilhouette.uniformColor(IntArray(16) { color }))
        assertEquals(color, IconSilhouette.uniformColor(intArrayOf(color, argb(255, 70, 140, 250))))
        assertNull(IconSilhouette.uniformColor(IntArray(16) { argb(255, it * 16, 0, 0) }))
        assertNull(IconSilhouette.uniformColor(IntArray(16) { argb(0x80, 66, 133, 244) }))
        assertNull(IconSilhouette.uniformColor(IntArray(0)))
    }

    /** Coverage is the opaque fraction, with partial alpha counted proportionally. */
    @Test
    fun `coverage counts partial alpha proportionally`() {
        assertEquals(0f, IconSilhouette.coverage(IntArray(4)), DELTA)
        assertEquals(1f, IconSilhouette.coverage(IntArray(4) { OPAQUE }), DELTA)
        assertEquals(0.5f, IconSilhouette.coverage(intArrayOf(OPAQUE, OPAQUE, 0, 0)), DELTA)
        assertEquals(0.25f, IconSilhouette.coverage(intArrayOf(alpha(0x80), alpha(0x80), 0, 0)), 0.01f)
    }

    /** Bounds enclose the glyph and ignore faint anti-aliasing fringes. */
    @Test
    fun `bounds enclose the glyph and ignore fringes`() {
        val mask = square(SIZE, left = 20, top = 30, right = 60, bottom = 50)
        mask[0] = alpha(0x40)
        assertEquals(GlyphBounds(20, 30, 60, 50), IconSilhouette.bounds(mask, SIZE))
        assertNull(IconSilhouette.bounds(IntArray(SIZE * SIZE), SIZE))
    }

    /** A mask above the blob threshold is rejected. */
    @Test
    fun `blob is rejected`() {
        assertNull(IconSilhouette.silhouetteScale(IntArray(SIZE * SIZE) { OPAQUE }, SIZE))
        assertNull(IconSilhouette.silhouetteScale(filled(SIZE, 6001), SIZE))
    }

    /** Exactly at the blob threshold the mask is still accepted. */
    @Test
    fun `coverage at the blob threshold is accepted`() {
        assertNotNull(IconSilhouette.silhouetteScale(filled(SIZE, 6000), SIZE))
    }

    /** Empty and near-empty masks are rejected; the lower threshold itself is accepted. */
    @Test
    fun `empty and near empty masks are rejected`() {
        assertNull(IconSilhouette.silhouetteScale(IntArray(SIZE * SIZE), SIZE))
        assertNull(IconSilhouette.silhouetteScale(filled(SIZE, 299), SIZE))
        assertNotNull(IconSilhouette.silhouetteScale(filled(SIZE, 300), SIZE))
    }

    /** A centered glyph of typical themed proportions is accepted unchanged. */
    @Test
    fun `typical glyph is accepted at its own scale`() {
        val mask = square(SIZE, left = 23, top = 30, right = 78, bottom = 70) // 55 × 40, ~22 %
        assertEquals(1f, IconSilhouette.silhouetteScale(mask, SIZE)!!, DELTA)
    }

    /** Large foreground art shrinks towards the target extent. */
    @Test
    fun `large glyph is shrunk to the target extent`() {
        val bounds = GlyphBounds(17, 17, 83, 83) // 66 % of the width
        assertEquals(0.55f / 0.66f, IconSilhouette.normalizingScale(bounds, SIZE), DELTA)
    }

    /** Scaling is clamped so normalization stays modest. */
    @Test
    fun `scale is clamped`() {
        val huge = GlyphBounds(2, 2, 98, 98)
        assertEquals(IconSilhouette.MIN_SCALE, IconSilhouette.normalizingScale(huge, SIZE), DELTA)
        val tiny = GlyphBounds(45, 45, 55, 55)
        assertEquals(IconSilhouette.MAX_SCALE, IconSilhouette.normalizingScale(tiny, SIZE), DELTA)
    }

    /** Enlarging an off-center glyph never pushes it past the image edge. */
    @Test
    fun `enlargement keeps off center glyph inside the image`() {
        val right = GlyphBounds(55, 45, 92, 55) // right edge 42 px from the center
        assertEquals(50f / 42f, IconSilhouette.normalizingScale(right, SIZE), DELTA)
        val corner = GlyphBounds(70, 70, 95, 95) // bottom-right edge 45 px from the center
        assertEquals(50f / 45f, IconSilhouette.normalizingScale(corner, SIZE), DELTA)
    }

    private companion object {
        const val SIZE = 100
        const val DELTA = 1e-4f
        const val OPAQUE = 0xFF shl 24

        /** An ARGB pixel. */
        fun argb(a: Int, r: Int, g: Int, b: Int): Int = (a shl 24) or (r shl 16) or (g shl 8) or b

        /** A mask pixel with the given alpha. */
        fun alpha(a: Int): Int = a shl 24

        /** A [size]² mask whose first [count] pixels (row-major) are opaque. */
        fun filled(size: Int, count: Int): IntArray = IntArray(size * size) { if (it < count) OPAQUE else 0 }

        /** A [size]² mask with an opaque rectangle; [right] and [bottom] are exclusive. */
        fun square(size: Int, left: Int, top: Int, right: Int, bottom: Int): IntArray =
            IntArray(size * size) { i ->
                val x = i % size
                val y = i / size
                if (x in left until right && y in top until bottom) OPAQUE else 0
            }
    }
}
