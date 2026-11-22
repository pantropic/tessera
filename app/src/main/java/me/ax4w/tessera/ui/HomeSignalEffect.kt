// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import me.ax4w.tessera.home.HomeSignal

/**
 * Runs [onHome] every time [homeSignal] changes, but not for the value it had when this effect
 * entered the composition. Screens use it to reset themselves when the user goes home. This is the
 * single place that decides "animate or snap": [onHome] receives `animate` and must jump instantly
 * when it is false (returning from another task: the window is already animating, the content has
 * to be in its home state), and may animate when it is true.
 *
 * For the animated case the effect first waits one frame, so the reset does not start in the same
 * frame as the system's own home-gesture feedback for a launcher that is already showing.
 *
 * A new signal while [onHome] is still running (e.g. mid scroll animation) restarts it.
 */
@Composable
fun HomeSignalEffect(homeSignal: HomeSignal, onHome: suspend (animate: Boolean) -> Unit) {
    val currentOnHome by rememberUpdatedState(onHome)
    var handled by remember { mutableIntStateOf(homeSignal.count) }
    LaunchedEffect(homeSignal.count) {
        if (homeSignal.count != handled) {
            handled = homeSignal.count
            if (homeSignal.animate) withFrameNanos { }
            currentOnHome(homeSignal.animate)
        }
    }
}
