// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.colorthemes

import me.ax4w.tessera.colorthemes.ColorMath.blend
import me.ax4w.tessera.colorthemes.ColorMath.readableOn
import me.ax4w.tessera.colorthemes.ColorMath.withContrast

/**
 * One accent's four Material roles.
 *
 * @property color the accent itself (e.g. `primary`).
 * @property onColor text and icons on [color].
 * @property container a toned-down fill (e.g. `primaryContainer`); tiles are drawn in these.
 * @property onContainer text and icons on [container].
 */
data class AccentRoles(val color: Int, val onColor: Int, val container: Int, val onContainer: Int)

/**
 * Every Material color role Tessera draws with, derived from a [PaletteColors] by [deriveScheme].
 * Opaque ARGB ints; `ui/theme` turns them into a Compose `ColorScheme`.
 *
 * @property isDark whether the palette's background is dark.
 * @property background screen background, also Material's `surface`.
 * @property onBackground main text; also `onSurface`.
 * @property onSurfaceVariant secondary text and icons.
 * @property surfaceContainerLowest … [surfaceContainerHighest] cards and sheets, from the least to the
 *   most raised, each a little further from [background].
 * @property surfaceDim the darkest surface; [surfaceBright] the lightest.
 */
data class SchemeColors(
    val isDark: Boolean,
    val primary: AccentRoles,
    val secondary: AccentRoles,
    val tertiary: AccentRoles,
    val error: AccentRoles,
    val background: Int,
    val onBackground: Int,
    val onSurfaceVariant: Int,
    val surfaceContainerLowest: Int,
    val surfaceContainerLow: Int,
    val surfaceContainer: Int,
    val surfaceContainerHigh: Int,
    val surfaceContainerHighest: Int,
    val surfaceDim: Int,
    val surfaceBright: Int,
    val outline: Int,
    val outlineVariant: Int,
    val inverseSurface: Int,
    val inverseOnSurface: Int,
    val inversePrimary: Int,
)

/** WCAG AA contrast for text. */
private const val TEXT_CONTRAST = 4.5

/** WCAG contrast for large text and graphics such as outlines. */
private const val GRAPHIC_CONTRAST = 3.0

/** Share of an accent mixed into the background for its container on a dark palette. */
private const val DARK_CONTAINER_ACCENT = 0.38f

/** Share of an accent mixed into the background for its container on a light palette. */
private const val LIGHT_CONTAINER_ACCENT = 0.3f

/** Share of the accent tinting the text on its container, so it reads as part of the accent. */
private const val ON_CONTAINER_ACCENT = 0.35f

/** How far each surface container steps from the background toward the text, least to most raised. */
private val CONTAINER_STEPS = floatArrayOf(0.03f, 0.06f, 0.1f, 0.14f)

/** How far the outline variant (dividers) steps from the background toward the text. */
private const val OUTLINE_VARIANT_STEP = 0.22f

/** How far the inverse primary (an accent on the inverse surface) steps toward the background. */
private const val INVERSE_PRIMARY_STEP = 0.4f

/**
 * Derives every Material role from this palette, the way Material derives them from a seed: accents
 * get toned-down containers mixed into the background, surfaces step from the background toward the
 * text, and every "on" color is checked for contrast and nudged until it is readable. So any palette,
 * also a user's odd one, gives legible text, and the palette's own background and accents stay
 * exactly as its authors chose them.
 */
fun PaletteColors.deriveScheme(): SchemeColors {
    val dark = ColorMath.isDark(background)
    fun step(fraction: Float) = blend(background, text, fraction)
    val containerHigh = step(CONTAINER_STEPS[2])
    return SchemeColors(
        isDark = dark,
        primary = accent(primary, dark),
        secondary = accent(secondary, dark),
        tertiary = accent(tertiary, dark),
        error = accent(error, dark),
        background = background,
        onBackground = withContrast(text, background, TEXT_CONTRAST, toward = text),
        // Secondary text is read on raised cards too, so it is checked against the highest one it sits on.
        onSurfaceVariant = withContrast(mutedText, containerHigh, TEXT_CONTRAST, toward = text),
        surfaceContainerLowest = if (dark) blend(background, ColorMath.BLACK, 0.35f) else blend(background, ColorMath.WHITE, 0.7f),
        surfaceContainerLow = step(CONTAINER_STEPS[0]),
        surfaceContainer = step(CONTAINER_STEPS[1]),
        surfaceContainerHigh = containerHigh,
        surfaceContainerHighest = step(CONTAINER_STEPS[3]),
        surfaceDim = if (dark) background else step(0.13f),
        surfaceBright = if (dark) step(0.18f) else blend(background, ColorMath.WHITE, 0.3f),
        outline = withContrast(mutedText, background, GRAPHIC_CONTRAST, toward = text),
        outlineVariant = step(OUTLINE_VARIANT_STEP),
        inverseSurface = text,
        inverseOnSurface = background,
        inversePrimary = withContrast(blend(primary, background, INVERSE_PRIMARY_STEP), text, GRAPHIC_CONTRAST, toward = background),
    )
}

/** The roles of one accent [color] on this palette's background. */
private fun PaletteColors.accent(color: Int, dark: Boolean): AccentRoles {
    val container = blend(background, color, if (dark) DARK_CONTAINER_ACCENT else LIGHT_CONTAINER_ACCENT)
    return AccentRoles(
        color = color,
        onColor = readableOn(color, TEXT_CONTRAST, background, text, ColorMath.BLACK, ColorMath.WHITE),
        container = container,
        onContainer = withContrast(blend(text, color, ON_CONTAINER_ACCENT), container, TEXT_CONTRAST, toward = text),
    )
}
