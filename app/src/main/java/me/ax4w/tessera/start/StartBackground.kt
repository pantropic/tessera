// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import me.ax4w.tessera.home.APP_LIST_BLUR_SURFACE_ALPHA
import me.ax4w.tessera.settings.BackgroundMode
import me.ax4w.tessera.settings.wallpaperDimAlpha

/**
 * Draws what the user chose to have behind the start screen: nothing (the window shows the
 * wallpaper), a black scrim of [dimPercent] over the wallpaper, or the theme's surface color,
 * which hides the wallpaper. A [blurred] wallpaper gets the app list's surface tint, so both pages look
 * alike: light in the light theme, dark in the dark one, where the dim still applies on top.
 */
@Composable
internal fun Modifier.startBackground(mode: BackgroundMode, dimPercent: Int, blurred: Boolean = false): Modifier = when (mode) {
    BackgroundMode.SolidColor -> background(MaterialTheme.colorScheme.surface)
    BackgroundMode.Wallpaper -> {
        val tinted = if (blurred) {
            background(MaterialTheme.colorScheme.surface.copy(alpha = APP_LIST_BLUR_SURFACE_ALPHA))
        } else {
            this
        }
        if (dimPercent > 0 && (!blurred || isSystemInDarkTheme())) {
            tinted.background(Color.Black.copy(alpha = wallpaperDimAlpha(dimPercent)))
        } else {
            tinted
        }
    }
}
