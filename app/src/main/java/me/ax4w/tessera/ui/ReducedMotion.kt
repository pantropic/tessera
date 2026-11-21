// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.ui

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * Whether the user turned animations off (the system's "animator duration scale" is 0, which
 * "Remove animations" in the accessibility settings does). Read once per composition; the system
 * restarts nothing when it changes, so a new value shows up with the next screen.
 */
@Composable
fun rememberReducedMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember(resolver) {
        Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}
