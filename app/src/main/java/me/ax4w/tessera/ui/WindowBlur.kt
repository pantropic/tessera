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
            .collect { radius -> window.setBlurBehind(radius) }
    }
    // Leaving the home screen entirely must not leave the wallpaper blurred behind a stale flag.
    DisposableEffect(window) {
        onDispose { window.setBlurBehind(0) }
    }
}

/**
 * Sets the window's blur-behind radius; 0 turns the blur off.
 *
 * The system draws the blur on the task's dim layer, and SurfaceFlinger skips a fully transparent
 * dim layer, blur included, once the window is on screen. So the blur comes with a dim of
 * [BLUR_DIM_AMOUNT], too faint to see but enough to keep the layer drawn. Flags, dim and radius go
 * out in one attributes update, so each change is a single window manager call.
 */
private fun Window.setBlurBehind(radius: Int) {
    attributes = attributes.apply {
        val blurFlags = WindowManager.LayoutParams.FLAG_BLUR_BEHIND or WindowManager.LayoutParams.FLAG_DIM_BEHIND
        flags = if (radius > 0) flags or blurFlags else flags and blurFlags.inv()
        dimAmount = if (radius > 0) BLUR_DIM_AMOUNT else 0f
        blurBehindRadius = radius
    }
}

/** The dim that keeps the blur layer drawn: 1 %, invisible next to the app list's own tint. */
private const val BLUR_DIM_AMOUNT = 0.01f
