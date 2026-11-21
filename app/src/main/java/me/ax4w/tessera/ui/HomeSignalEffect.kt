// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue

/**
 * Runs [onHome] every time [homeSignal] changes, but not for the value it had when this effect
 * entered the composition. Screens use it to reset themselves when the user presses home.
 *
 * A new signal while [onHome] is still running (e.g. mid scroll animation) restarts it.
 */
@Composable
fun HomeSignalEffect(homeSignal: Int, onHome: suspend () -> Unit) {
    val currentOnHome by rememberUpdatedState(onHome)
    var handled by remember { mutableIntStateOf(homeSignal) }
    LaunchedEffect(homeSignal) {
        if (homeSignal != handled) {
            handled = homeSignal
            currentOnHome()
        }
    }
}
