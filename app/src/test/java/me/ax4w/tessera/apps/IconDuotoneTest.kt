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
        IconDuotone.toMask(pixels)
        assertTrue(pixels.all { alphaOf(it) == 255 })
    }

    /** A flat light colour is solid too: there is nothing to invert against. */
    @Test
    fun `flat light artwork is solid`() {
        val pixels = IntArray(100) { gray(0xF0) }
        IconDuotone.toMask(pixels)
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
        IconDuotone.toMask(pixels)
        assertTrue((0 until 10).all { alphaOf(pixels[it]) == 0 })
        assertTrue((10 until 70).all { alphaOf(pixels[it]) == 255 })
        assertTrue((70 until 110).all { alphaOf(pixels[it]) == 0 })
    }

    /** Light artwork with dark detail is inverted, so the light glyph is the visible part. */
    @Test
    fun `light on dark artwork is inverted`() {
        val pixels = IntArray(100) { if (it < 70) gray(0xFF) else gray(0x00) }
        IconDuotone.toMask(pixels)
        assertEquals(255, alphaOf(pixels[0]))
        assertEquals(0, alphaOf(pixels[99]))
    }

    /** The tone range is stretched: two close greys still end up fully opaque and fully clear. */
    @Test
    fun `narrow tonal range is stretched`() {
        val pixels = IntArray(100) { if (it < 70) gray(0x60) else gray(0xA0) }
        IconDuotone.toMask(pixels)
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
        IconDuotone.toMask(pixels)
        val mid = alphaOf(pixels[65])
        assertTrue("mid-tone alpha $mid", mid in 128..254)
    }

    /** The source alpha scales the result: half-transparent pixels stay half as strong. */
    @Test
    fun `source alpha is preserved`() {
        val half = 0x80 shl 24
        val pixels = IntArray(100) { if (it < 50) gray(0x00) else half }
        IconDuotone.toMask(pixels)
        assertEquals(255, alphaOf(pixels[0]))
        assertEquals(0x80, alphaOf(pixels[99]))
    }

    /** Fully transparent artwork stays empty. */
    @Test
    fun `empty artwork stays empty`() {
        val pixels = IntArray(16)
        IconDuotone.toMask(pixels)
        assertTrue(pixels.all { it == 0 })
    }

    /** Colour channels of the result are zero, so it can be tinted. */
    @Test
    fun `result has no colour`() {
        val pixels = IntArray(100) { if (it < 50) gray(0x00) else gray(0xFF) }
        IconDuotone.toMask(pixels)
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

    private fun gray(level: Int): Int = (0xFF shl 24) or (level shl 16) or (level shl 8) or level

    private fun alphaOf(pixel: Int): Int = pixel ushr 24
}
