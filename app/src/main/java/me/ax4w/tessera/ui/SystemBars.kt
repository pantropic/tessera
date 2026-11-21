// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.ui

import android.app.Activity
import android.app.WallpaperColors
import android.app.WallpaperManager
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * Whether the home screen wallpaper is light enough for dark text and icons on top of it, as the
 * wallpaper itself reports (`WallpaperColors.HINT_SUPPORTS_DARK_TEXT`). Updates when the wallpaper
 * changes.
 */
@Composable
fun rememberWallpaperSupportsDarkText(): Boolean {
    val wallpaperManager = WallpaperManager.getInstance(LocalContext.current)
    var supportsDarkText by remember {
        mutableStateOf(wallpaperManager.getWallpaperColors(WallpaperManager.FLAG_SYSTEM).supportsDarkText())
    }
    DisposableEffect(wallpaperManager) {
        val listener = WallpaperManager.OnColorsChangedListener { colors, which ->
            if (which and WallpaperManager.FLAG_SYSTEM != 0) supportsDarkText = colors.supportsDarkText()
        }
        wallpaperManager.addOnColorsChangedListener(listener, Handler(Looper.getMainLooper()))
        onDispose { wallpaperManager.removeOnColorsChangedListener(listener) }
    }
    return supportsDarkText
}

/** Whether these wallpaper colors ask for dark text; false when the colors are unknown. */
private fun WallpaperColors?.supportsDarkText(): Boolean =
    this != null && colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT != 0

/**
 * Draws the status and navigation bar icons dark ([darkIcons] true, for light backgrounds) or
 * light, overriding the theme-based default of `enableEdgeToEdge`. Applied on every recomposition
 * where the value changes.
 */
@Composable
fun SystemBarIconsEffect(darkIcons: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = darkIcons
            isAppearanceLightNavigationBars = darkIcons
        }
    }
}
