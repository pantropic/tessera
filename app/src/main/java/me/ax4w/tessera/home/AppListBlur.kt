// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.home

import kotlin.math.roundToInt

/**
 * Opacity of the surface tint laid over the blurred wallpaper behind the app list. Transparent
 * enough for the blur to read as wallpaper, dense enough to keep list text and icons legible.
 */
const val APP_LIST_BLUR_SURFACE_ALPHA = 0.6f

/**
 * Whether the app list may show the wallpaper blurred behind it: the user asked for it and the
 * system allows cross-window blur right now. The system says no in battery saver, on devices
 * without blur support or when the user turned window blurs off.
 */
fun appListBlurActive(enabled: Boolean, crossWindowBlurEnabled: Boolean): Boolean =
    enabled && crossWindowBlurEnabled

/**
 * How many blur levels a swipe between the start screen and the app list passes through.
 *
 * Every radius change is a window attribute update: a synchronous window manager call and a
 * relayout on the main thread. Following the finger pixel by pixel made a quarter of the swipe's
 * frames janky on the emulator; four levels keep the median frame at the no-blur 16 ms and still
 * read as the wallpaper blurring in.
 */
const val APP_LIST_BLUR_STEPS = 4

/**
 * The window's blur-behind radius for a pager [progress], in pixels.
 *
 * The blur covers the whole screen behind the window, so it grows with the swipe from the start
 * screen ([progress] 0, no blur) to the app list (1, [maxRadiusPx]); the wallpaper blurs in as the
 * list slides over it, in [steps] levels (see [APP_LIST_BLUR_STEPS]).
 *
 * @param progress how far the pager has moved towards the app list; kept within 0..1, so
 *   overshoot from a fling never asks for more than the maximum.
 * @param maxRadiusPx the radius with the app list fully shown. 0 (no blur support) keeps it at 0.
 * @param steps the number of levels above 0; the progress snaps to the nearest one.
 */
fun appListBlurRadius(progress: Float, maxRadiusPx: Int, steps: Int = APP_LIST_BLUR_STEPS): Int {
    if (maxRadiusPx <= 0 || steps <= 0) return 0
    val level = (progress.coerceIn(0f, 1f) * steps).roundToInt()
    return (maxRadiusPx * level.toFloat() / steps).roundToInt()
}
