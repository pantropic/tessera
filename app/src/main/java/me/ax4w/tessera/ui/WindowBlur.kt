// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.ui

import android.app.Activity
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
 * Blurs whatever is behind the activity window (the wallpaper) with a diameter of [radiusPx],
 * 0 for no blur. The system blur spans the whole screen, so the caller feeds it the pager
 * progress and the wallpaper blurs in as another page slides over it.
 *
 * `Window.setBackgroundBlurRadius` blurs the window's own content instead and does nothing for a
 * full-screen launcher window; the window's blur-behind attribute is the one that works here.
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
    LaunchedEffect(window) {
        snapshotFlow { radiusPx().coerceAtLeast(0) }
            .distinctUntilChanged()
            .collect { radius ->
                val params = window.attributes
                if (radius > 0) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    window.attributes = params.apply { blurBehindRadius = radius }
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    window.attributes = params.apply { blurBehindRadius = 0 }
                }
            }
    }
    // Leaving the home screen entirely must not leave the wallpaper blurred behind a stale flag.
    DisposableEffect(window) {
        onDispose {
            window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            window.attributes = window.attributes.apply { blurBehindRadius = 0 }
        }
    }
}
