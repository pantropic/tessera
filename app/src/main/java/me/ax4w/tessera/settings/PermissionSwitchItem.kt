// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import me.ax4w.tessera.ui.PermissionOutcome
import me.ax4w.tessera.ui.openAppInfo
import me.ax4w.tessera.ui.rememberPermissionRequest

/**
 * A switch that needs [permission]: turning it on asks first, and it stays off if refused. If Android no
 * longer asks, the app's info screen opens, where it can be allowed. On without the permission (after a
 * restore, say), it shows as off.
 */
@Composable
internal fun PermissionSwitchItem(
    title: String,
    supportingText: String,
    permission: String,
    isGranted: () -> Boolean,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val currentIsGranted by rememberUpdatedState(isGranted)
    var granted by remember { mutableStateOf(currentIsGranted()) }
    LifecycleResumeEffect(permission) {
        granted = currentIsGranted()
        onPauseOrDispose {}
    }
    val request = rememberPermissionRequest(remember(permission) { arrayOf(permission) }) { outcome ->
        granted = currentIsGranted()
        when (outcome) {
            PermissionOutcome.Granted -> onCheckedChange(true)
            PermissionOutcome.Denied -> Unit
            PermissionOutcome.PermanentlyDenied -> context.openAppInfo()
        }
    }
    SwitchSettingItem(
        title = title,
        supportingText = supportingText,
        modifier = modifier,
        checked = checked && granted,
        onCheckedChange = { on -> if (on && !granted) request() else onCheckedChange(on) },
    )
}
