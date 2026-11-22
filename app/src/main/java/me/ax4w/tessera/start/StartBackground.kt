// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import me.ax4w.tessera.settings.BackgroundMode
import me.ax4w.tessera.settings.wallpaperDimAlpha

/**
 * Draws what the user chose to have behind the start screen: nothing (the window shows the
 * wallpaper), a black scrim of [dimPercent] over the wallpaper, or the theme's surface color,
 * which hides the wallpaper.
 */
@Composable
internal fun Modifier.startBackground(mode: BackgroundMode, dimPercent: Int): Modifier = when (mode) {
    BackgroundMode.SolidColor -> background(MaterialTheme.colorScheme.surface)
    BackgroundMode.Wallpaper ->
        if (dimPercent > 0) background(Color.Black.copy(alpha = wallpaperDimAlpha(dimPercent))) else this
}
