// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.weather

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import me.ax4w.tessera.R
import me.ax4w.tessera.ui.PermissionOutcome
import me.ax4w.tessera.ui.PermissionSettingsDialog
import me.ax4w.tessera.ui.rememberPermissionRequest

/** The permission behind "current location". */
private const val COARSE_LOCATION = Manifest.permission.ACCESS_COARSE_LOCATION

/** Whether the approximate location permission is granted. */
fun Context.hasCoarseLocationPermission(): Boolean =
    checkSelfPermission(COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

/**
 * Remembers a function that makes sure the approximate location permission is there: it calls
 * [onGranted] right away if it is, asks for it otherwise, and, when the system will no longer
 * show the prompt, shows a dialog that leads to Tessera's system settings. The dialog is part of
 * the composition this is called from.
 *
 * @param blockedText what the dialog says; differs where a city can be chosen instead.
 * @param onGranted called once the permission is held.
 */
@Composable
fun rememberLocationAccessRequest(
    @StringRes blockedText: Int = R.string.weather_permission_denied_text,
    onGranted: () -> Unit,
): () -> Unit {
    val context = LocalContext.current
    var blocked by rememberSaveable { mutableStateOf(false) }
    val currentOnGranted by rememberUpdatedState(onGranted)
    val ask = rememberPermissionRequest(arrayOf(COARSE_LOCATION)) { outcome ->
        when (outcome) {
            PermissionOutcome.Granted -> currentOnGranted()
            PermissionOutcome.PermanentlyDenied -> blocked = true
            PermissionOutcome.Denied -> Unit
        }
    }
    if (blocked) {
        PermissionSettingsDialog(R.string.weather_permission_denied_title, blockedText, onDismiss = { blocked = false })
    }
    return remember(context, ask) { { if (context.hasCoarseLocationPermission()) currentOnGranted() else ask() } }
}
