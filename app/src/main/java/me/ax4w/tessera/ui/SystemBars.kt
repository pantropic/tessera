// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.ui

import android.app.Activity
import android.app.WallpaperColors
import android.app.WallpaperManager
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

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
 * A soft dark gradient behind the status bar that keeps light status bar icons readable on any
 * wallpaper, including ones that are light only at the top (which the wallpaper's overall
 * dark-text hint can't describe). Pixel's launcher draws the same kind of top scrim. It never
 * takes touches.
 *
 * @param alpha visibility from 0 to 1, read during drawing so it can follow a pager swipe
 *   without recomposing.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatusBarScrim(alpha: () -> Float, modifier: Modifier = Modifier) {
    // Measured as if the bar were showing, so the scrim stays put while it is hidden (StatusBarHiddenEffect).
    val statusBarHeight = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
    Box(
        modifier
            .fillMaxWidth()
            .height(statusBarHeight * SCRIM_HEIGHT_FACTOR)
            .graphicsLayer { this.alpha = alpha() }
            .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = SCRIM_TOP_ALPHA), Color.Transparent))),
    )
}

/** Scrim height as a multiple of the status bar height; long enough for a soft fade. */
private const val SCRIM_HEIGHT_FACTOR = 2

/** Darkness at the very top of the scrim. */
private const val SCRIM_TOP_ALPHA = 0.45f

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

/**
 * Hides the status bar while [hidden] is true and shows it again afterwards (also when this leaves
 * the composition). A swipe from the top edge still shows it for a moment. Layouts that should not
 * move meanwhile measure the bar with `statusBarsIgnoringVisibility`.
 */
@Composable
fun StatusBarHiddenEffect(hidden: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    DisposableEffect(view, hidden) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        if (hidden) {
            controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(WindowInsetsCompat.Type.statusBars())
        }
        onDispose { if (hidden) controller?.show(WindowInsetsCompat.Type.statusBars()) }
    }
}
