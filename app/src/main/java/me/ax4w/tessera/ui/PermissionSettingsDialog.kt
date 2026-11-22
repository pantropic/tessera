// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.ui

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import me.ax4w.tessera.R

/** Opens Tessera's page in the system settings ("App info"), where permissions can be changed. */
fun Context.openAppInfo(): Boolean =
    startActivitySafely(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri()))

/**
 * Explains that a permission was refused for good and offers Tessera's system settings, the only
 * place left to grant it. Shared by everything that asks for a permission.
 *
 * @param title headline naming the permission that is off.
 * @param text what to enable there and what it is for.
 * @param onDismiss called when the dialog closes, whichever button or gesture closed it.
 */
@Composable
fun PermissionSettingsDialog(@StringRes title: Int, @StringRes text: Int, onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = { Text(stringResource(text)) },
        confirmButton = {
            TextButton(
                onClick = {
                    onDismiss()
                    context.openAppInfo()
                },
            ) { Text(stringResource(R.string.permission_open_settings)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.permission_cancel)) } },
    )
}
