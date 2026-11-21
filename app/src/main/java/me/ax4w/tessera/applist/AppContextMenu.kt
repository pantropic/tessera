// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import me.ax4w.tessera.R

/**
 * The long-press menu of an app row: pin/unpin, app info and uninstall.
 *
 * Every choice dismisses the menu before running its action.
 *
 * @param expanded whether the menu is showing.
 * @param pinned whether the app already has a start tile, which flips the first entry.
 * @param onDismiss called when the menu should close.
 * @param onTogglePin pins or unpins the app.
 * @param onInfo opens the app info page.
 * @param onUninstall starts the uninstall flow.
 */
@Composable
fun AppContextMenu(
    expanded: Boolean,
    pinned: Boolean,
    onDismiss: () -> Unit,
    onTogglePin: () -> Unit,
    onInfo: () -> Unit,
    onUninstall: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        MenuEntry(
            label = if (pinned) R.string.applist_unpin_from_start else R.string.applist_pin_to_start,
            icon = if (pinned) R.drawable.ic_applist_pin_off else R.drawable.ic_applist_pin,
            onDismiss = onDismiss,
            onClick = onTogglePin,
        )
        MenuEntry(R.string.applist_app_info, R.drawable.ic_applist_info, onDismiss, onInfo)
        MenuEntry(R.string.applist_uninstall, R.drawable.ic_applist_delete, onDismiss, onUninstall)
    }
}

/** One labelled, icon-led item of [AppContextMenu]; closes the menu, then runs [onClick]. */
@Composable
private fun MenuEntry(@StringRes label: Int, @DrawableRes icon: Int, onDismiss: () -> Unit, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(stringResource(label)) },
        leadingIcon = { Icon(painterResource(icon), contentDescription = null) },
        onClick = {
            onDismiss()
            onClick()
        },
    )
}
