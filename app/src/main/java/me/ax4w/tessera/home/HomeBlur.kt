// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.home

import kotlin.math.roundToInt
import me.ax4w.tessera.settings.BackgroundMode

/**
 * Opacity of the surface tint laid over the blurred wallpaper behind the app list. Transparent
 * enough for the blur to read as wallpaper, dense enough to keep list text and icons legible.
 */
const val APP_LIST_BLUR_SURFACE_ALPHA = 0.6f

/**
 * How many blur levels a swipe from the start screen to the app list passes through when only the
 * app list is blurred.
 *
 * Every radius change is a window attribute update: a synchronous window manager call and a
 * relayout on the main thread. Following the finger pixel by pixel made about a fifth of the
 * swipe's frames janky on the emulator; four levels cut that down and still read as the
 * wallpaper blurring in.
 */
const val APP_LIST_BLUR_STEPS = 4

/**
 * Opacity of a glass tile's color over the blurred wallpaper (see [HomeBlur.glassTiles]): enough
 * of the tile's tone to keep its role color and its text readable, while the blur shines through.
 */
const val GLASS_TILE_ALPHA = 0.6f

/**
 * Which home pages show the wallpaper blurred, once the settings, the start screen background and
 * the system have had their say.
 *
 * @property start the start screen shows the wallpaper blurred.
 * @property appList the app list is see-through over the blurred wallpaper (otherwise it is opaque).
 * @property glassTiles start tiles (and an open folder's panel) are see-through over the blurred
 *   wallpaper, like frosted glass. Only together with [start]: over a sharp wallpaper see-through
 *   tiles would turn busy and hard to read.
 */
data class HomeBlur(val start: Boolean, val appList: Boolean, val glassTiles: Boolean = false) {
    /** Whether anything is blurred at all. */
    val any: Boolean get() = start || appList
}

/**
 * Decides [HomeBlur] from the user's switches.
 *
 * The start screen blur only means something over the wallpaper: a solid background hides it, and
 * blurring there would only cost GPU time. Neither page blurs while the system disallows
 * cross-window blur (battery saver, devices without blur support, blurs switched off), so the
 * app list falls back to its opaque surface.
 *
 * @param startBlur the "blur wallpaper" switch of the start screen.
 * @param appListBlur the "blur wallpaper" switch of the app list.
 * @param glassTiles the "glass tiles" switch of the start screen; needs the start screen blur.
 * @param backgroundMode what is behind the start screen's tiles.
 * @param crossWindowBlurEnabled whether the system currently allows windows to blur what is behind them.
 */
fun homeBlur(
    startBlur: Boolean,
    appListBlur: Boolean,
    backgroundMode: BackgroundMode,
    crossWindowBlurEnabled: Boolean,
    glassTiles: Boolean = false,
): HomeBlur {
    val start = crossWindowBlurEnabled && startBlur && backgroundMode == BackgroundMode.Wallpaper
    return HomeBlur(start = start, appList = crossWindowBlurEnabled && appListBlur, glassTiles = start && glassTiles)
}

/**
 * The window's blur-behind radius for a pager [progress], in pixels.
 *
 * The system blurs the whole screen behind the window, whichever page is showing. A blurred start
 * screen therefore keeps the full radius on both pages: the app list is either see-through over
 * the same blur or opaque and hides it, and a constant radius never touches the window while
 * swiping. With only the app list blurred, the radius grows with the swipe from the start screen
 * ([progress] 0, no blur) to the app list (1, [maxRadiusPx]) in [steps] levels (see
 * [APP_LIST_BLUR_STEPS]).
 *
 * @param blur which pages are blurred.
 * @param progress how far the pager has moved towards the app list; kept within 0..1, so
 *   overshoot from a fling never asks for more than the maximum.
 * @param maxRadiusPx the full radius. 0 (no blur) keeps it at 0.
 * @param steps the number of levels above 0 on the way to the app list; the progress snaps to the
 *   nearest one.
 */
fun homeBlurRadius(blur: HomeBlur, progress: Float, maxRadiusPx: Int, steps: Int = APP_LIST_BLUR_STEPS): Int {
    if (maxRadiusPx <= 0) return 0
    return when {
        blur.start -> maxRadiusPx
        blur.appList && steps > 0 -> {
            val level = (progress.coerceIn(0f, 1f) * steps).roundToInt()
            (maxRadiusPx * level.toFloat() / steps).roundToInt()
        }
        else -> 0
    }
}
