// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.ax4w.tessera.R
import me.ax4w.tessera.apps.AppKey
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.hasPinned
import me.ax4w.tessera.ui.components.AppIcon

/**
 * A checklist of the apps that aren't on the home screen yet, to add several at once.
 *
 * @param onAdd called with the chosen apps.
 * @param onDismiss closes the dialog.
 */
@Composable
internal fun AddAppsDialog(onAdd: (List<AppKey>) -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val container = appContainer()
    val apps by container.appRepository.apps.collectAsStateWithLifecycle(emptyList())
    val tiles by container.tileRepository.tiles.collectAsStateWithLifecycle(emptyList())
    var query by remember { mutableStateOf("") }
    var chosen by remember { mutableStateOf(emptySet<AppKey>()) }
    val offered = remember(apps, tiles, query) {
        apps.filter { !tiles.hasPinned(TileKind.App(it.key)) && it.label.contains(query.trim(), ignoreCase = true) }
    }
    AlertDialog(
        modifier = modifier,
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_apps_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.applist_search_hint)) },
                )
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(offered, key = { it.key.toString() }) { app ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .toggleable(value = app.key in chosen) { chosen = if (it) chosen + app.key else chosen - app.key }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Checkbox(checked = app.key in chosen, onCheckedChange = null)
                            AppIcon(app.key, tint = MaterialTheme.colorScheme.primary, size = 32.dp)
                            Text(app.label)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = chosen.isNotEmpty(),
                onClick = {
                    onAdd(apps.map { it.key }.filter { it in chosen })
                    onDismiss()
                },
            ) { Text(stringResource(R.string.add_apps_confirm, chosen.size)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}
