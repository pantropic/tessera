// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.ui

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.os.Bundle
import android.util.Log
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAndroidRect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.roundToIntRect

private const val TAG = "LaunchAnchor"

/**
 * Where a launch starts on screen, for app-open animations.
 *
 * @property bounds the tapped element in window coordinates; passed as the launch's source bounds.
 * @property options activity options with a clip-reveal animation from [bounds].
 */
class LaunchSource(val bounds: Rect?, val options: Bundle?)

/**
 * Remembers the on-screen position of a tappable element (a tile, a list row) so that apps
 * launched from it can animate out of it. Attach with [launchAnchor].
 */
@Stable
class LaunchAnchor {

    /** Live coordinates of the anchored element; null until it is first placed. */
    internal var coordinates: LayoutCoordinates? = null

    /** The element's current bounds in window coordinates, or null if it is not laid out. */
    fun boundsInWindow(): Rect? =
        coordinates?.takeIf { it.isAttached }?.boundsInWindow()?.roundToIntRect()?.toAndroidRect()

    /** Builds a [LaunchSource] that reveals the launched activity from this element. */
    fun launchSource(view: View): LaunchSource {
        val bounds = boundsInWindow()
        return LaunchSource(bounds, bounds?.let(view::clipRevealOptions))
    }
}

/** Remembers a [LaunchAnchor] for the current composable. */
@Composable
fun rememberLaunchAnchor(): LaunchAnchor = remember { LaunchAnchor() }

/** Tracks this element's position in [anchor]. */
fun Modifier.launchAnchor(anchor: LaunchAnchor): Modifier = onPlaced { anchor.coordinates = it }

/**
 * Activity options that grow the launched activity out of [boundsInWindow], Android's
 * clip-reveal transition. The bounds are converted to this view's coordinates as the API expects.
 */
fun View.clipRevealOptions(boundsInWindow: Rect): Bundle {
    val location = IntArray(2).also(::getLocationInWindow)
    return ActivityOptions.makeClipRevealAnimation(
        this,
        boundsInWindow.left - location[0],
        boundsInWindow.top - location[1],
        boundsInWindow.width(),
        boundsInWindow.height(),
    ).toBundle()
}

/**
 * Starts [intent] in a new task, animating from [source]. Missing handlers and permission
 * failures are logged instead of crashing the launcher.
 *
 * @return true if the activity was started.
 */
fun Context.startActivitySafely(intent: Intent, source: LaunchSource? = null): Boolean {
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    intent.sourceBounds = source?.bounds
    return runCatching { startActivity(intent, source?.options) }
        .onFailure { Log.w(TAG, "Could not start $intent", it) }
        .isSuccess
}
