// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.ui.theme

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.lerp
import me.ax4w.tessera.musiccolors.MUSIC_LOOK_FADE_MS

/**
 * [target], faded in from the scheme shown before whenever [fadeKey] changes and [mayFade] allows it; any
 * other change of [target] (light or dark, a new color theme or wallpaper) shows at once, as it always did.
 * Used for the colors from music, so a new song's colors flow in instead of jumping.
 *
 * @param fadeKey what the fade follows: a new value starts one.
 * @param mayFade whether a change may fade now; asked once per change.
 */
@Composable
internal fun fadingColorScheme(target: ColorScheme, fadeKey: Any?, mayFade: () -> Boolean): ColorScheme {
    val fade = remember { SchemeFade(shown = target, key = fadeKey) }
    if (fadeKey != fade.key) {
        // Written before anything below reads it, so this composition already starts the fade.
        fade.key = fadeKey
        fade.from = fade.shown
        fade.progress = if (mayFade()) 0f else 1f
        fade.generation++
    }
    LaunchedEffect(fade.generation) {
        if (fade.progress < 1f) {
            animate(fade.progress, 1f, animationSpec = tween(MUSIC_LOOK_FADE_MS)) { value, _ -> fade.progress = value }
        }
    }
    val shown = if (fade.progress < 1f) lerpColorScheme(fade.from, target, fade.progress) else target
    fade.shown = shown
    return shown
}

/**
 * Where a [fadingColorScheme] stands.
 *
 * @property shown the scheme shown last.
 * @property key the fade key it was shown for.
 */
private class SchemeFade(var shown: ColorScheme, var key: Any?) {
    /** The scheme the running fade started from. */
    var from: ColorScheme = shown

    /** How far the running fade is, from 0 (all [from]) to 1 (done). */
    var progress by mutableFloatStateOf(1f)

    /** Counts the fades, so each one restarts the animation. */
    var generation = 0
}

/**
 * The scheme a [fraction] of the way from [from] to [to], role by role. Every role is given, like in
 * [toColorScheme], so nothing falls back to Material's baseline colors halfway.
 */
internal fun lerpColorScheme(from: ColorScheme, to: ColorScheme, fraction: Float): ColorScheme = lightColorScheme(
    primary = lerp(from.primary, to.primary, fraction),
    onPrimary = lerp(from.onPrimary, to.onPrimary, fraction),
    primaryContainer = lerp(from.primaryContainer, to.primaryContainer, fraction),
    onPrimaryContainer = lerp(from.onPrimaryContainer, to.onPrimaryContainer, fraction),
    inversePrimary = lerp(from.inversePrimary, to.inversePrimary, fraction),
    secondary = lerp(from.secondary, to.secondary, fraction),
    onSecondary = lerp(from.onSecondary, to.onSecondary, fraction),
    secondaryContainer = lerp(from.secondaryContainer, to.secondaryContainer, fraction),
    onSecondaryContainer = lerp(from.onSecondaryContainer, to.onSecondaryContainer, fraction),
    tertiary = lerp(from.tertiary, to.tertiary, fraction),
    onTertiary = lerp(from.onTertiary, to.onTertiary, fraction),
    tertiaryContainer = lerp(from.tertiaryContainer, to.tertiaryContainer, fraction),
    onTertiaryContainer = lerp(from.onTertiaryContainer, to.onTertiaryContainer, fraction),
    background = lerp(from.background, to.background, fraction),
    onBackground = lerp(from.onBackground, to.onBackground, fraction),
    surface = lerp(from.surface, to.surface, fraction),
    onSurface = lerp(from.onSurface, to.onSurface, fraction),
    surfaceVariant = lerp(from.surfaceVariant, to.surfaceVariant, fraction),
    onSurfaceVariant = lerp(from.onSurfaceVariant, to.onSurfaceVariant, fraction),
    surfaceTint = lerp(from.surfaceTint, to.surfaceTint, fraction),
    inverseSurface = lerp(from.inverseSurface, to.inverseSurface, fraction),
    inverseOnSurface = lerp(from.inverseOnSurface, to.inverseOnSurface, fraction),
    error = lerp(from.error, to.error, fraction),
    onError = lerp(from.onError, to.onError, fraction),
    errorContainer = lerp(from.errorContainer, to.errorContainer, fraction),
    onErrorContainer = lerp(from.onErrorContainer, to.onErrorContainer, fraction),
    outline = lerp(from.outline, to.outline, fraction),
    outlineVariant = lerp(from.outlineVariant, to.outlineVariant, fraction),
    scrim = lerp(from.scrim, to.scrim, fraction),
    surfaceBright = lerp(from.surfaceBright, to.surfaceBright, fraction),
    surfaceContainer = lerp(from.surfaceContainer, to.surfaceContainer, fraction),
    surfaceContainerHigh = lerp(from.surfaceContainerHigh, to.surfaceContainerHigh, fraction),
    surfaceContainerHighest = lerp(from.surfaceContainerHighest, to.surfaceContainerHighest, fraction),
    surfaceContainerLow = lerp(from.surfaceContainerLow, to.surfaceContainerLow, fraction),
    surfaceContainerLowest = lerp(from.surfaceContainerLowest, to.surfaceContainerLowest, fraction),
    surfaceDim = lerp(from.surfaceDim, to.surfaceDim, fraction),
    primaryFixed = lerp(from.primaryFixed, to.primaryFixed, fraction),
    primaryFixedDim = lerp(from.primaryFixedDim, to.primaryFixedDim, fraction),
    onPrimaryFixed = lerp(from.onPrimaryFixed, to.onPrimaryFixed, fraction),
    onPrimaryFixedVariant = lerp(from.onPrimaryFixedVariant, to.onPrimaryFixedVariant, fraction),
    secondaryFixed = lerp(from.secondaryFixed, to.secondaryFixed, fraction),
    secondaryFixedDim = lerp(from.secondaryFixedDim, to.secondaryFixedDim, fraction),
    onSecondaryFixed = lerp(from.onSecondaryFixed, to.onSecondaryFixed, fraction),
    onSecondaryFixedVariant = lerp(from.onSecondaryFixedVariant, to.onSecondaryFixedVariant, fraction),
    tertiaryFixed = lerp(from.tertiaryFixed, to.tertiaryFixed, fraction),
    tertiaryFixedDim = lerp(from.tertiaryFixedDim, to.tertiaryFixedDim, fraction),
    onTertiaryFixed = lerp(from.onTertiaryFixed, to.onTertiaryFixed, fraction),
    onTertiaryFixedVariant = lerp(from.onTertiaryFixedVariant, to.onTertiaryFixedVariant, fraction),
)
