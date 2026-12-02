// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.colorthemes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for the color arithmetic behind derived schemes and the color picker. */
class ColorMathTest {

    /** Hex codes are written as upper-case `#RRGGBB` and read in every common spelling. */
    @Test
    fun `hex codes round trip and accept common spellings`() {
        assertEquals("#FABD2F", ColorMath.toHex(0xFFFABD2F.toInt()))
        assertEquals(0xFFFABD2F.toInt(), ColorMath.parseHex("#FABD2F"))
        assertEquals(0xFFFABD2F.toInt(), ColorMath.parseHex(" fabd2f "))
        assertEquals(0xFFFFAA00.toInt(), ColorMath.parseHex("#fa0"))
        assertNull(ColorMath.parseHex(""))
        assertNull(ColorMath.parseHex("#FABD2"))
        assertNull(ColorMath.parseHex("#GGGGGG"))
        assertNull(ColorMath.parseHex("#80FABD2F"))
    }

    /** Black on white is the WCAG maximum of 21:1; a color against itself is 1:1. */
    @Test
    fun `contrast spans one to twenty one`() {
        assertEquals(21.0, ColorMath.contrast(ColorMath.BLACK, ColorMath.WHITE), 0.01)
        assertEquals(1.0, ColorMath.contrast(0xFF282828.toInt(), 0xFF282828.toInt()), 0.0001)
        assertTrue(ColorMath.isDark(0xFF282828.toInt()))
        assertFalse(ColorMath.isDark(0xFFFBF1C7.toInt()))
    }

    /** Blending at 0 and 1 gives the ends; half way lands in the middle of each channel. */
    @Test
    fun `blend moves between two colors`() {
        val a = 0xFF000000.toInt()
        val b = 0xFFFF8040.toInt()
        assertEquals(a, ColorMath.blend(a, b, 0f))
        assertEquals(b, ColorMath.blend(a, b, 1f))
        assertEquals(0xFF804020.toInt(), ColorMath.blend(a, b, 0.5f))
    }

    /** A color that is already readable is kept; one that isn't is moved until it is. */
    @Test
    fun `withContrast keeps readable colors and fixes the rest`() {
        val background = 0xFF282828.toInt()
        val readable = 0xFFEBDBB2.toInt()
        assertEquals(readable, ColorMath.withContrast(readable, background, 4.5, toward = readable))
        val dim = 0xFF3C3836.toInt()
        val fixed = ColorMath.withContrast(dim, background, 4.5, toward = readable)
        assertTrue(ColorMath.contrast(fixed, background) >= 4.5)
    }

    /** Known HSV values convert to their colors. */
    @Test
    fun `hsv converts the primaries`() {
        assertEquals(0xFFFF0000.toInt(), ColorMath.fromHsv(Hsv(0f, 1f, 1f)))
        assertEquals(0xFF00FF00.toInt(), ColorMath.fromHsv(Hsv(120f, 1f, 1f)))
        assertEquals(0xFF0000FF.toInt(), ColorMath.fromHsv(Hsv(240f, 1f, 1f)))
        assertEquals(0xFFFF0000.toInt(), ColorMath.fromHsv(Hsv(360f, 1f, 1f)))
        assertEquals(ColorMath.BLACK, ColorMath.fromHsv(Hsv(200f, 0.5f, 0f)))
        assertEquals(Hsv(0f, 0f, 1f), ColorMath.toHsv(ColorMath.WHITE))
    }

    /** Every color of every built-in theme survives the trip through HSV, so opening the picker changes nothing. */
    @Test
    fun `hsv round trips every built-in color`() {
        for (theme in BuiltInColorTheme.entries) {
            for (palette in listOf(theme.light, theme.dark)) {
                for (slot in PaletteSlot.entries) {
                    val color = palette[slot]
                    assertEquals("$theme $slot", ColorMath.toHex(color), ColorMath.toHex(ColorMath.fromHsv(ColorMath.toHsv(color))))
                }
            }
        }
    }
}
