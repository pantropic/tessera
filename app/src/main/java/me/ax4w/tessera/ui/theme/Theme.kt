// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.ax4w.tessera.colorthemes.resolveColorTheme
import me.ax4w.tessera.ui.appContainer

/**
 * Root theme for every Tessera screen.
 *
 * Colors come from the wallpaper (Material You dynamic color, always available since minSdk is 31)
 * unless the user turned "Use wallpaper colors" off and picked a color theme; then that theme's light
 * or dark variant is drawn ([resolveColorTheme]). A color theme recolors Tessera only: the system,
 * other apps and their widgets keep the wallpaper colors.
 *
 * Nothing is drawn until the settings are read (a moment at app start), so a chosen theme never
 * flashes the wallpaper colors first; the window behind stays as it is until then.
 *
 * @param darkTheme whether to use the dark variant; follows the system setting by default.
 * @param content the UI to theme.
 */
@Composable
fun TesseraTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val settingsRepository = appContainer().settingsRepository
    val settings by settingsRepository.settings.collectAsStateWithLifecycle(initialValue = null)
    val loaded = settings ?: return
    val theme = resolveColorTheme(loaded.useWallpaperColors, loaded.colorTheme, loaded.customColorThemes)
    val context = LocalContext.current
    val palette = theme?.variant(darkTheme)
    // The dynamic scheme is read afresh like before, so it follows a wallpaper change.
    val colorScheme = when {
        palette != null -> remember(palette) { palette.toColorScheme() }
        darkTheme -> dynamicDarkColorScheme(context)
        else -> dynamicLightColorScheme(context)
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = TesseraTypography,
        content = content,
    )
}
