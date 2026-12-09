// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.photos

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import me.ax4w.tessera.R
import me.ax4w.tessera.ui.PermissionOutcome
import me.ax4w.tessera.ui.PermissionSettingsDialog
import me.ax4w.tessera.ui.appContainer
import me.ax4w.tessera.ui.rememberPermissionRequest

/**
 * Remembers a function that asks for photo access. It records the answer in the
 * [PhotoRepository]; when the system will not show the prompt any more (now, or as the repository
 * remembers from an earlier answer in this session) it shows a dialog that leads to Tessera's
 * system settings instead. The dialog is part of the composition this is called from.
 *
 * @param onResult called after every answer, so the caller can react to a grant or a refusal.
 */
@Composable
fun rememberPhotoAccessRequest(onResult: () -> Unit = {}): () -> Unit {
    val photos = appContainer().photoRepository
    var blocked by rememberSaveable { mutableStateOf(false) }
    val currentOnResult by rememberUpdatedState(onResult)
    val ask = rememberPermissionRequest(photoPermissions(Build.VERSION.SDK_INT)) { outcome ->
        photos.onPermissionResult(permanentlyDenied = outcome == PermissionOutcome.PermanentlyDenied)
        if (outcome == PermissionOutcome.PermanentlyDenied) blocked = true
        currentOnResult()
    }
    if (blocked) {
        PermissionSettingsDialog(
            R.string.photos_permission_denied_title,
            R.string.photos_permission_denied_text,
            onDismiss = { blocked = false },
        )
    }
    return remember(photos, ask) { { if (photos.permanentlyDenied.value) blocked = true else ask() } }
}
