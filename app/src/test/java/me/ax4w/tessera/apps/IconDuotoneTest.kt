// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.apps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for the duotone mask logic in [IconDuotone]. */
class IconDuotoneTest {

    /** A flat single-colour foreground has no tonal range: it becomes a solid silhouette. */
    @Test
    fun `flat artwork becomes a solid silhouette`() {
        val pixels = IntArray(100) { gray(0x30) }
        pixels.maskAsLogo()
        assertTrue(pixels.all { alphaOf(it) == 255 })
    }

    /** A flat light colour is solid too: there is nothing to invert against. */
    @Test
    fun `flat light artwork is solid`() {
        val pixels = IntArray(100) { gray(0xF0) }
        pixels.maskAsLogo()
        assertTrue(pixels.all { alphaOf(it) == 255 })
    }

    /** Two tones on transparency give two alpha levels: dark opaque, light see-through. */
    @Test
    fun `two tone artwork gives two levels and keeps transparency`() {
        val pixels = IntArray(110) { i ->
            when {
                i < 10 -> 0
                i < 70 -> gray(0x00)
                else -> gray(0xFF)
            }
        }
        pixels.maskAsLogo()
        assertTrue((0 until 10).all { alphaOf(pixels[it]) == 0 })
        assertTrue((10 until 70).all { alphaOf(pixels[it]) == 255 })
        assertTrue((70 until 110).all { alphaOf(pixels[it]) == 0 })
    }

    /** Light artwork with dark detail is inverted, so the light glyph is the visible part. */
    @Test
    fun `light on dark artwork is inverted`() {
        val pixels = IntArray(100) { if (it < 70) gray(0xFF) else gray(0x00) }
        pixels.maskAsLogo()
        assertEquals(255, alphaOf(pixels[0]))
        assertEquals(0, alphaOf(pixels[99]))
    }

    /** The tone range is stretched: two close greys still end up fully opaque and fully clear. */
    @Test
    fun `narrow tonal range is stretched`() {
        val pixels = IntArray(100) { if (it < 70) gray(0x60) else gray(0xA0) }
        pixels.maskAsLogo()
        assertEquals(255, alphaOf(pixels[0]))
        assertEquals(0, alphaOf(pixels[99]))
    }

    /** Mid-tones are lifted by the gamma, staying more opaque than a linear mapping. */
    @Test
    fun `gamma lifts mid tones`() {
        val pixels = IntArray(100) { i ->
            when {
                i < 60 -> gray(0x00)
                i < 70 -> gray(0x80)
                else -> gray(0xFF)
            }
        }
        pixels.maskAsLogo()
        val mid = alphaOf(pixels[65])
        assertTrue("mid-tone alpha $mid", mid in 128..254)
    }

    /** The source alpha scales the result: half-transparent pixels stay half as strong. */
    @Test
    fun `source alpha carries over and faint pixels are dropped`() {
        val pixels = IntArray(100) {
            when {
                it < 50 -> gray(0x00)
                it < 75 -> 0xC0 shl 24
                else -> 0x30 shl 24
            }
        }
        pixels.maskAsLogo()
        assertEquals(255, alphaOf(pixels[0]))
        assertTrue(alphaOf(pixels[60]) in 1 until 0xC0)
        assertEquals(0, alphaOf(pixels[99]))
    }

    /** Fully transparent artwork stays empty. */
    @Test
    fun `empty artwork stays empty`() {
        val pixels = IntArray(16)
        pixels.maskAsLogo()
        assertTrue(pixels.all { it == 0 })
    }

    /** Colour channels of the result are zero, so it can be tinted. */
    @Test
    fun `result has no colour`() {
        val pixels = IntArray(100) { if (it < 50) gray(0x00) else gray(0xFF) }
        pixels.maskAsLogo()
        assertTrue(pixels.all { it and 0xFFFFFF == 0 })
    }

    /** Luminance follows the Rec. 709 weights. */
    @Test
    fun `luminance weighs green most`() {
        assertEquals(0, IconDuotone.luminance(gray(0x00)))
        assertEquals(255, IconDuotone.luminance(gray(0xFF)))
        assertTrue(IconDuotone.luminance(0xFF00FF00.toInt()) > IconDuotone.luminance(0xFFFF0000.toInt()))
        assertTrue(IconDuotone.luminance(0xFFFF0000.toInt()) > IconDuotone.luminance(0xFF0000FF.toInt()))
    }

    /**
     * A square mid-tone plate with a dark and a light mark loses the plate: only the marks show,
     * both fully, because their tone is their distance from the plate's.
     */
    @Test
    fun `a square plate becomes background and marks on it show`() {
        val pixels = IntArray(100) { gray(128) }
        pixels[44] = gray(0)
        pixels[55] = gray(255)
        IconDuotone.toMask(pixels, 10)
        assertEquals(0, alphaOf(pixels[0]))
        assertEquals(0xFF, alphaOf(pixels[44]))
        assertEquals(0xFF, alphaOf(pixels[55]))
    }

    /** A round shape doesn't fill its bounding box, so it is never mistaken for a plate. */
    @Test
    fun `a round logo is not a plate`() {
        val size = 20
        val pixels = IntArray(size * size) { i ->
            val x = i % size - 9.5
            val y = i / size - 9.5
            if (x * x + y * y <= 100) gray(128) else 0
        }
        pixels[10 * size + 10] = gray(0)
        IconDuotone.toMask(pixels, size)
        assertTrue(alphaOf(pixels[5 * size + 10]) > 0)
    }

    /** A plain light rounded square filling most of the canvas has no marks: solid, not a vanished plate. */
    @Test
    fun `a plain light square filling the canvas stays visible`() {
        val size = 50
        val pixels = roundedSquare(size, extent = 0.8f)
        IconDuotone.toMask(pixels, size)
        assertTrue(pixels.count { alphaOf(it) == 0xFF } > size * size / 2)
    }

    /** Analysed small and applied to an enlarged drawing, the same artwork keeps its silhouette. */
    @Test
    fun `style from the small rendering keeps the enlarged artwork visible`() {
        val size = 50
        val small = roundedSquare(size, extent = 0.4f)
        val style = IconDuotone.analyze(small, size)
        val large = roundedSquare(size, extent = 0.8f)
        IconDuotone.apply(large, style)
        assertTrue(large.count { alphaOf(it) == 0xFF } > size * size / 2)
    }

    /** A light rounded square of the given share of the canvas, antialiased-free, on transparency. */
    private fun roundedSquare(size: Int, extent: Float): IntArray {
        val half = size * extent / 2
        val center = (size - 1) / 2f
        val radius = half * 0.3f
        return IntArray(size * size) { i ->
            val dx = kotlin.math.abs(i % size - center) - (half - radius)
            val dy = kotlin.math.abs(i / size - center) - (half - radius)
            val inside = if (dx > 0 && dy > 0) dx * dx + dy * dy <= radius * radius else dx <= radius && dy <= radius
            if (inside) gray(245) else 0
        }
    }

    /**
     * Masks these pixels as a logo on a transparent canvas: rows of ten, followed by enough
     * transparent rows that the artwork covers less than half the image, so it is never a plate.
     */
    private fun IntArray.maskAsLogo() {
        val canvas = copyOf(size * 2 + 10)
        IconDuotone.toMask(canvas, 10)
        canvas.copyInto(this, endIndex = size)
    }

    private fun gray(level: Int): Int = (0xFF shl 24) or (level shl 16) or (level shl 8) or level

    private fun alphaOf(pixel: Int): Int = pixel ushr 24
}
