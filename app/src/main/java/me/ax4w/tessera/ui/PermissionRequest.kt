// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.ui

import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.core.app.ActivityCompat

/** How the user answered a runtime permission request. */
enum class PermissionOutcome {
    /** At least one of the requested permissions was granted (for photos, "selected photos" counts). */
    Granted,

    /** Refused, but the system will still show the prompt next time. */
    Denied,

    /** Refused and the system will not show the prompt again; only the app's settings can grant it now. */
    PermanentlyDenied,
}

/**
 * Classifies the answer to a permission request.
 *
 * The system gives no direct signal for "never ask again". The usual tell is that after a
 * refusal [shouldShowRationale] is false: it is true after a first refusal (the prompt may come
 * again) and false once the system stopped showing it.
 *
 * @param results the answer per requested permission.
 * @param shouldShowRationale the framework's `shouldShowRequestPermissionRationale`, asked after the answer.
 */
fun permissionOutcome(results: Map<String, Boolean>, shouldShowRationale: (String) -> Boolean): PermissionOutcome = when {
    results.values.any { it } -> PermissionOutcome.Granted
    // An interrupted request returns nothing; that is no refusal at all.
    results.isEmpty() -> PermissionOutcome.Denied
    results.keys.none(shouldShowRationale) -> PermissionOutcome.PermanentlyDenied
    else -> PermissionOutcome.Denied
}

/**
 * Remembers a function that asks for [permissions] and reports the answer as a [PermissionOutcome].
 *
 * @param permissions the permissions to request together.
 * @param onOutcome called with the answer; may change between recompositions.
 * @return the function that shows the system prompt.
 */
@Composable
fun rememberPermissionRequest(permissions: Array<String>, onOutcome: (PermissionOutcome) -> Unit): () -> Unit {
    val activity = LocalActivity.current
    val currentOnOutcome by rememberUpdatedState(onOutcome)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
        currentOnOutcome(
            permissionOutcome(results) { permission ->
                activity != null && ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)
            },
        )
    }
    return remember(launcher, permissions) { { launcher.launch(permissions) } }
}
