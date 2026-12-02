// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import me.ax4w.tessera.colorthemes.PaletteColors
import me.ax4w.tessera.colorthemes.SchemeColors
import me.ax4w.tessera.colorthemes.deriveScheme

/** The Compose color scheme of this palette; every role is derived by [deriveScheme]. */
fun PaletteColors.toColorScheme(): ColorScheme = deriveScheme().toColorScheme()

/**
 * The Compose color scheme of these derived roles. Every role is given, so it does not matter that
 * this goes through `lightColorScheme` for dark palettes too: no default is left. The "fixed" roles,
 * which stay the same in light and dark, reuse the containers; Tessera draws nothing in them, but
 * components must never fall back to Material's baseline purple.
 */
fun SchemeColors.toColorScheme(): ColorScheme = lightColorScheme(
    primary = Color(primary.color),
    onPrimary = Color(primary.onColor),
    primaryContainer = Color(primary.container),
    onPrimaryContainer = Color(primary.onContainer),
    inversePrimary = Color(inversePrimary),
    secondary = Color(secondary.color),
    onSecondary = Color(secondary.onColor),
    secondaryContainer = Color(secondary.container),
    onSecondaryContainer = Color(secondary.onContainer),
    tertiary = Color(tertiary.color),
    onTertiary = Color(tertiary.onColor),
    tertiaryContainer = Color(tertiary.container),
    onTertiaryContainer = Color(tertiary.onContainer),
    background = Color(background),
    onBackground = Color(onBackground),
    surface = Color(background),
    onSurface = Color(onBackground),
    surfaceVariant = Color(surfaceContainerHighest),
    onSurfaceVariant = Color(onSurfaceVariant),
    surfaceTint = Color(primary.color),
    inverseSurface = Color(inverseSurface),
    inverseOnSurface = Color(inverseOnSurface),
    error = Color(error.color),
    onError = Color(error.onColor),
    errorContainer = Color(error.container),
    onErrorContainer = Color(error.onContainer),
    outline = Color(outline),
    outlineVariant = Color(outlineVariant),
    scrim = Color.Black,
    surfaceBright = Color(surfaceBright),
    surfaceContainer = Color(surfaceContainer),
    surfaceContainerHigh = Color(surfaceContainerHigh),
    surfaceContainerHighest = Color(surfaceContainerHighest),
    surfaceContainerLow = Color(surfaceContainerLow),
    surfaceContainerLowest = Color(surfaceContainerLowest),
    surfaceDim = Color(surfaceDim),
    primaryFixed = Color(primary.container),
    primaryFixedDim = Color(primary.container),
    onPrimaryFixed = Color(primary.onContainer),
    onPrimaryFixedVariant = Color(primary.onContainer),
    secondaryFixed = Color(secondary.container),
    secondaryFixedDim = Color(secondary.container),
    onSecondaryFixed = Color(secondary.onContainer),
    onSecondaryFixedVariant = Color(secondary.onContainer),
    tertiaryFixed = Color(tertiary.container),
    tertiaryFixedDim = Color(tertiary.container),
    onTertiaryFixed = Color(tertiary.onContainer),
    onTertiaryFixedVariant = Color(tertiary.onContainer),
)
