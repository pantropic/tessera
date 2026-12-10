// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.colorthemes

import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Color arithmetic on opaque ARGB `Int`s (`0xFFRRGGBB`), the form palettes are stored and derived in.
 * Free of Android and Compose types, so deriving a whole Material scheme from a palette
 * ([deriveScheme]) and the color picker's conversions are unit-tested; the theme turns the results
 * into Compose colors.
 */
object ColorMath {

    /** Opaque black. */
    const val BLACK: Int = 0xFF000000.toInt()

    /** Opaque white. */
    const val WHITE: Int = 0xFFFFFFFF.toInt()

    /** WCAG relative luminance below which a color counts as dark: about that of a mid grey (#777). */
    private const val DARK_LUMINANCE = 0.18

    /** How far [withContrast] moves a color per step, as a fraction of the way to its target. */
    private const val CONTRAST_STEP = 0.1f

    /** Degrees in one hue sector of the HSV model. */
    private const val HUE_SECTOR = 60f

    /** Degrees in the full hue circle. */
    private const val FULL_CIRCLE = 360f

    /** The red channel, 0 to 255. */
    fun red(color: Int): Int = color shr 16 and 0xFF

    /** The green channel, 0 to 255. */
    fun green(color: Int): Int = color shr 8 and 0xFF

    /** The blue channel, 0 to 255. */
    fun blue(color: Int): Int = color and 0xFF

    /** The opaque color with these channels, each 0 to 255. */
    fun rgb(red: Int, green: Int, blue: Int): Int =
        (0xFF shl 24) or (red.coerceIn(0, 0xFF) shl 16) or (green.coerceIn(0, 0xFF) shl 8) or blue.coerceIn(0, 0xFF)

    /** [color] made opaque; palettes never carry transparency. */
    fun opaque(color: Int): Int = color or BLACK

    /** [from] moved [fraction] of the way to [to], channel by channel: 0 keeps [from], 1 gives [to]. */
    fun blend(from: Int, to: Int, fraction: Float): Int {
        val t = fraction.coerceIn(0f, 1f)
        fun mix(a: Int, b: Int) = (a + (b - a) * t).roundToInt()
        return rgb(mix(red(from), red(to)), mix(green(from), green(to)), mix(blue(from), blue(to)))
    }

    /** WCAG relative luminance: 0 for black, 1 for white. */
    fun luminance(color: Int): Double {
        fun linear(channel: Int): Double {
            val c = channel / 255.0
            return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * linear(red(color)) + 0.7152 * linear(green(color)) + 0.0722 * linear(blue(color))
    }

    /** WCAG contrast ratio between two colors, from 1 (the same) to 21 (black on white). */
    fun contrast(a: Int, b: Int): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    /** Whether light text reads better on [color] than dark text, i.e. it is a dark background. */
    fun isDark(color: Int): Boolean = luminance(color) < DARK_LUMINANCE

    /**
     * [color] if it reaches [minContrast] against [background]; else moved toward [toward] step by
     * step until it does, and if even [toward] falls short, on toward black or white, whichever
     * stands out more on [background]. Keeps as much of [color]'s tint as legibility allows.
     */
    fun withContrast(color: Int, background: Int, minContrast: Double, toward: Int): Int {
        val extreme = if (contrast(BLACK, background) >= contrast(WHITE, background)) BLACK else WHITE
        for (target in listOf(toward, extreme)) {
            var step = 0f
            while (step <= 1f) {
                val candidate = blend(color, target, step)
                if (contrast(candidate, background) >= minContrast) return candidate
                step += CONTRAST_STEP
            }
        }
        return extreme
    }

    /** Of [candidates], the first that reaches [minContrast] on [background]; else the one that stands out most. */
    fun readableOn(background: Int, minContrast: Double, vararg candidates: Int): Int =
        candidates.firstOrNull { contrast(it, background) >= minContrast }
            ?: candidates.maxBy { contrast(it, background) }

    /** [color] as `#RRGGBB`, upper case. */
    fun toHex(color: Int): String = "#%06X".format(color and 0xFFFFFF)

    /**
     * The opaque color written as `#RRGGBB` or the short `#RGB`, with or without the `#`, in any
     * case and with surrounding spaces; null if [text] is anything else.
     */
    fun parseHex(text: String): Int? {
        val digits = text.trim().removePrefix("#")
        if (digits.any { Character.digit(it, 16) < 0 }) return null
        val full = when (digits.length) {
            6 -> digits
            3 -> digits.map { "$it$it" }.joinToString("")
            else -> return null
        }
        return opaque(full.toInt(16))
    }

    /** [color] in the HSV model: hue 0 to 360 degrees, saturation and value 0 to 1. */
    fun toHsv(color: Int): Hsv {
        val r = red(color) / 255f
        val g = green(color) / 255f
        val b = blue(color) / 255f
        val max = maxOf(r, g, b)
        val delta = max - minOf(r, g, b)
        val hue = when {
            delta == 0f -> 0f
            max == r -> HUE_SECTOR * (((g - b) / delta).mod(6f))
            max == g -> HUE_SECTOR * ((b - r) / delta + 2)
            else -> HUE_SECTOR * ((r - g) / delta + 4)
        }
        return Hsv(hue = hue, saturation = if (max == 0f) 0f else delta / max, value = max)
    }

    /** The opaque color of [hsv]; hue wraps around, saturation and value are clamped to 0..1. */
    fun fromHsv(hsv: Hsv): Int {
        val h = hsv.hue.mod(FULL_CIRCLE)
        val s = hsv.saturation.coerceIn(0f, 1f)
        val v = hsv.value.coerceIn(0f, 1f)
        val chroma = v * s
        val x = chroma * (1 - abs((h / HUE_SECTOR).mod(2f) - 1))
        val m = v - chroma
        val (r, g, b) = when ((h / HUE_SECTOR).toInt()) {
            0 -> Triple(chroma, x, 0f)
            1 -> Triple(x, chroma, 0f)
            2 -> Triple(0f, chroma, x)
            3 -> Triple(0f, x, chroma)
            4 -> Triple(x, 0f, chroma)
            else -> Triple(chroma, 0f, x)
        }
        fun channel(c: Float) = ((c + m) * 255).roundToInt()
        return rgb(channel(r), channel(g), channel(b))
    }
}

/**
 * A color in the HSV model, the one the color picker's sliders work in.
 *
 * @property hue 0 to 360 degrees.
 * @property saturation 0 (grey) to 1 (full color).
 * @property value 0 (black) to 1 (full brightness).
 */
data class Hsv(val hue: Float, val saturation: Float, val value: Float)
