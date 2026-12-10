// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.ui

import android.app.Activity
import android.view.Window
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.content.ContextCompat
import java.util.function.Consumer
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Whether the system lets a window blur what is behind it right now (cross-window blur, API 31).
 * The system turns it off in battery saver, on devices without blur support and when the user
 * disables window blurs, so this follows the changes instead of sampling once.
 */
@Composable
fun rememberCrossWindowBlurEnabled(): Boolean {
    val context = LocalContext.current
    val windowManager = remember(context) { context.getSystemService(WindowManager::class.java) }
    var enabled by remember(windowManager) { mutableStateOf(windowManager.isCrossWindowBlurEnabled) }
    DisposableEffect(windowManager) {
        val listener = Consumer<Boolean> { enabled = it }
        windowManager.addCrossWindowBlurEnabledListener(ContextCompat.getMainExecutor(context), listener)
        onDispose { windowManager.removeCrossWindowBlurEnabledListener(listener) }
    }
    return enabled
}

/**
 * Blurs whatever is behind the activity window (the wallpaper) with a radius of [radiusPx] pixels,
 * 0 for no blur. The system blur spans the whole screen, so the caller feeds it the pager
 * progress and the wallpaper blurs in as another page slides over it.
 *
 * `Window.setBackgroundBlurRadius` shows no blur on this launcher window (checked on the emulator);
 * the window's blur-behind attribute is the one that works here.
 *
 * @param radiusPx the radius to apply, read inside a snapshot flow so following a swipe costs no
 *   recomposition. The window is only touched when the whole-pixel radius changes: every update
 *   is a window manager call on the main thread.
 */
@Composable
fun WindowBlurBehindEffect(radiusPx: () -> Int) {
    val view = LocalView.current
    if (view.isInEditMode) return
    val window = remember(view) { (view.context as? Activity)?.window } ?: return
    // The latest lambda, read as state: the flow below keeps running across recompositions, so it
    // would otherwise keep using the first lambda and miss the setting being switched.
    val currentRadiusPx by rememberUpdatedState(radiusPx)
    LaunchedEffect(window) {
        snapshotFlow { currentRadiusPx().coerceAtLeast(0) }
            .distinctUntilChanged()
            .collectLatest { radius ->
                if (radius > 0) {
                    window.setBlurBehind(radius)
                } else if (window.isDimmingBehind) {
                    // Off in two steps (see setBlurBehind): the blur first, the dim layer a moment
                    // later. A swipe that brings the blur back within the wait cancels the second.
                    window.setBlurBehind(0)
                    delay(BLUR_LAYER_RELEASE_DELAY_MS)
                    window.releaseBlurLayer()
                }
            }
    }
    // Leaving the home screen entirely must not leave the wallpaper blurred behind a stale flag.
    // There is no next frame to wait for here, so the invisible dim layer goes with the window.
    DisposableEffect(window) {
        onDispose { if (window.isDimmingBehind) window.setBlurBehind(0) }
    }
}

/**
 * Sets the window's blur-behind radius; 0 turns the blur off but keeps the dim layer it is drawn on
 * (see [releaseBlurLayer]).
 *
 * The system draws the blur on the task's dim layer, and SurfaceFlinger skips a fully transparent
 * dim layer, blur included, once the window is on screen. So the blur comes with a dim of
 * [BLUR_DIM_AMOUNT], too faint to see but enough to keep the layer drawn. Flags, dim and radius go
 * out in one attributes update, so each change is a single window manager call.
 *
 * Why off keeps the layer: when a window stops dimming, the window manager fades the dim layer
 * out and only clears its blur once the fade has finished (AOSP `DimmerAnimationHelper`: the exit
 * animates alpha, and its blur value stays at the start until the very last frame; Android 14's
 * dimmer never animates the blur at all). A fade that ends without a later surface update leaves a
 * nearly transparent layer with the full blur on screen, which blurred the start screen after
 * visiting the blurred app list until Tessera was force stopped. Setting the radius to 0 while the
 * window still dims is applied to the layer at once, so whatever the fade does later has no blur.
 */
private fun Window.setBlurBehind(radius: Int) {
    attributes = attributes.apply {
        flags = flags or BLUR_FLAGS
        dimAmount = BLUR_DIM_AMOUNT
        blurBehindRadius = radius
    }
}

/**
 * Drops the dim layer [setBlurBehind] keeps for a radius of 0, once the window manager has applied
 * that radius to it. Does nothing if the blur came back meanwhile.
 */
private fun Window.releaseBlurLayer() {
    if (attributes.blurBehindRadius > 0) return
    attributes = attributes.apply {
        flags = flags and BLUR_FLAGS.inv()
        dimAmount = 0f
    }
}

/** Whether the window still asks for the dim layer the blur is drawn on. */
private val Window.isDimmingBehind: Boolean
    get() = attributes.flags and WindowManager.LayoutParams.FLAG_DIM_BEHIND != 0

/** The window flags that put a blurred dim layer behind the window. */
private const val BLUR_FLAGS = WindowManager.LayoutParams.FLAG_BLUR_BEHIND or WindowManager.LayoutParams.FLAG_DIM_BEHIND

/**
 * How long a radius of 0 stays on the dim layer before the layer is dropped. The radius reaches the
 * layer with the window's next relayout, a frame or two later; dropping the layer in the same
 * relayout would bring back the fade with the full blur. Long enough for a slow frame, short
 * enough that the invisible 1 % dim is gone right after the swipe.
 */
private const val BLUR_LAYER_RELEASE_DELAY_MS = 300L

/** The dim that keeps the blur layer drawn: 1 %, invisible next to the app list's own tint. */
private const val BLUR_DIM_AMOUNT = 0.01f
