// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.home

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Tells the UI when the system has finished animating the launcher's window onto the screen
 * (`Activity.onEnterAnimationComplete`): after unlocking, and after an app closes by back, home or a swipe.
 * Until then the closing app (or the keyguard) still covers most of the screen; on Android 17 that takes
 * a third to half a second after the launcher starts, long enough to hide an animation started on start.
 */
class EnterAnimationSignal {
    private val completions = MutableStateFlow(0)

    /** How many enter animations have finished so far; read it before waiting for the next one. */
    val count: Int get() = completions.value

    /** Called by the activity when an enter animation finished. */
    fun complete() {
        completions.value++
    }

    /**
     * Waits until an enter animation after the [seen]-th one has finished, but no longer than [timeoutMillis]:
     * a system that skips the animation (or the callback) must not keep the UI waiting.
     */
    suspend fun awaitAfter(seen: Int, timeoutMillis: Long) {
        withTimeoutOrNull(timeoutMillis) { completions.first { it > seen } }
    }
}
