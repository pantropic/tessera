// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.musiccolors

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.LifecycleResumeEffect

/**
 * Asks whether a change of the music's look may fade in now ([mayFadeMusicLook]): only once the screen
 * this is called from has been resumed for a moment. Cheap to call; it reads no state.
 */
@Composable
fun rememberMusicLookFadeAllowed(): () -> Boolean {
    val resumed = remember { ResumedAt() }
    LifecycleResumeEffect(resumed) {
        resumed.millis = SystemClock.uptimeMillis()
        onPauseOrDispose { resumed.millis = null }
    }
    return remember(resumed) { { mayFadeMusicLook(resumed.millis, SystemClock.uptimeMillis()) } }
}

/** When the screen was last resumed, on the uptime clock; null while it isn't. Not state: nothing redraws for it. */
private class ResumedAt {
    var millis: Long? = null
}
