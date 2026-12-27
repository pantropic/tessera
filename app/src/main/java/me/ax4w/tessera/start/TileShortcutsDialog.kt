// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import me.ax4w.tessera.R
import me.ax4w.tessera.apps.AppKey
import me.ax4w.tessera.apps.AppShortcut
import me.ax4w.tessera.apps.ShortcutKey
import me.ax4w.tessera.ui.components.FittedShortcutIcon

/** Height of one shortcut row in the dialog: a full touch target. */
private val ROW_HEIGHT = 48.dp

/** Side of a shortcut's icon in the dialog. */
private val ICON_SIZE = 24.dp

/** Opacity of the checklist while the tile's shortcuts are switched off, as for disabled content. */
private const val DISABLED_ALPHA = 0.38f

/**
 * Lets the user choose which of [app]'s [shortcuts] a large tile shows: a switch for the tile's buttons
 * as a whole (starting at [show]), and a checklist of all shortcuts, in the app's order, starting from the
 * tile's [hidden] ones unchecked. The checklist is dimmed while the switch is off, but keeps its choices.
 *
 * @param themed whether the icons follow the icon theme, as on the tile's buttons.
 * @param onConfirm called with the switch and the ids the user unchecked; the caller closes the dialog.
 * @param onDismiss called when the dialog is cancelled.
 */
@Composable
internal fun TileShortcutsDialog(
    app: AppKey,
    shortcuts: List<AppShortcut>,
    show: Boolean,
    hidden: Set<String>,
    themed: Boolean,
    onConfirm: (show: Boolean, hidden: Set<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    var enabled by rememberSaveable { mutableStateOf(show) }
    // Ids of shortcuts the app no longer has are dropped, so they don't pile up in the layout.
    var unchecked by rememberSaveable { mutableStateOf(hidden.filter { id -> shortcuts.any { it.id == id } }.toSet()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.start_shortcuts_dialog_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = ROW_HEIGHT)
                        .toggleable(value = enabled, role = Role.Switch) { enabled = it },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.start_shortcuts_dialog_switch),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(checked = enabled, onCheckedChange = null)
                }
                Text(
                    text = stringResource(
                        if (shortcuts.isEmpty()) R.string.start_shortcuts_dialog_none else R.string.start_shortcuts_dialog_text,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
                shortcuts.forEach { shortcut ->
                    val checked = shortcut.id !in unchecked
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = ROW_HEIGHT)
                            .alpha(if (enabled) 1f else DISABLED_ALPHA)
                            .toggleable(value = checked, enabled = enabled, role = Role.Checkbox) { on ->
                                unchecked = if (on) unchecked - shortcut.id else unchecked + shortcut.id
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
                        FittedShortcutIcon(
                            key = ShortcutKey(app.packageName, shortcut.id, app.userSerial),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(ICON_SIZE),
                            followTheme = themed,
                            markWork = false,
                        )
                        Text(shortcut.label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(enabled, unchecked) }) { Text(stringResource(R.string.start_shortcuts_dialog_done)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.start_shortcuts_dialog_cancel)) } },
    )
}
