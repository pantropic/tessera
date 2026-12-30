// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import me.ax4w.tessera.R
import me.ax4w.tessera.apps.AppEntry
import me.ax4w.tessera.apps.AppKey
import me.ax4w.tessera.ui.LaunchSource
import me.ax4w.tessera.ui.components.AppIcon
import me.ax4w.tessera.ui.launchAnchor
import me.ax4w.tessera.ui.rememberLaunchAnchor

/** A folder of the app list, separate from the folder tiles of the start screen. */
@Serializable
data class DrawerFolder(val name: String, val apps: List<AppKey> = emptyList())

private val folderJson = Json { ignoreUnknownKeys = true }

/** The stored form of [folders]. */
fun encodeDrawerFolders(folders: List<DrawerFolder>): String = folderJson.encodeToString(ListSerializer(DrawerFolder.serializer()), folders)

/** The folders in [stored]; none if it is missing or unreadable. */
fun decodeDrawerFolders(stored: String?): List<DrawerFolder> =
    stored?.let { runCatching { folderJson.decodeFromString(ListSerializer(DrawerFolder.serializer()), it) }.getOrNull() }.orEmpty()

/** These folders with [folder] at [index] (added if the index is new); its apps leave every other folder. */
fun List<DrawerFolder>.withFolder(index: Int, folder: DrawerFolder): List<DrawerFolder> {
    val others = mapIndexed { i, it -> if (i == index) folder else it.copy(apps = it.apps - folder.apps.toSet()) }
    return if (index in indices) others else others + folder
}

/** The chips above the app list: one per folder, then one that makes a new folder. */
@Composable
internal fun DrawerFolderBar(
    folders: List<DrawerFolder>,
    apps: List<AppEntry>,
    onChange: (List<DrawerFolder>) -> Unit,
    onLaunch: (AppEntry, LaunchSource) -> Unit,
    modifier: Modifier = Modifier,
) {
    var openIndex by remember { mutableStateOf<Int?>(null) }
    var editIndex by remember { mutableStateOf<Int?>(null) }
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        folders.forEachIndexed { index, folder ->
            AssistChip(
                onClick = { openIndex = index },
                label = { Text(folder.name) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_tile_folder), contentDescription = null, Modifier.size(18.dp)) },
            )
        }
        AssistChip(
            onClick = { editIndex = folders.size },
            label = { Text(stringResource(R.string.drawer_folder_new)) },
            leadingIcon = { Icon(painterResource(R.drawable.ic_settings_add), contentDescription = null, Modifier.size(18.dp)) },
        )
    }
    openIndex?.let { index ->
        folders.getOrNull(index)?.let { folder ->
            OpenDrawerFolder(
                folder = folder,
                apps = apps.filter { it.key in folder.apps },
                onLaunch = { app, source ->
                    openIndex = null
                    onLaunch(app, source)
                },
                onEdit = {
                    openIndex = null
                    editIndex = index
                },
                onDismiss = { openIndex = null },
            )
        }
    }
    editIndex?.let { index ->
        DrawerFolderEditor(folders, index, apps, onChange, onDismiss = { editIndex = null })
    }
}

@Composable
private fun OpenDrawerFolder(
    folder: DrawerFolder,
    apps: List<AppEntry>,
    onLaunch: (AppEntry, LaunchSource) -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
) {
    val view = LocalView.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(folder.name) },
        text = {
            LazyVerticalGrid(columns = GridCells.Adaptive(72.dp), modifier = Modifier.heightIn(max = 360.dp)) {
                items(apps, key = { it.key.toString() }) { app ->
                    val anchor = rememberLaunchAnchor()
                    Column(
                        Modifier.clickable { onLaunch(app, anchor.launchSource(view)) }.padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        AppIcon(app.key, tint = MaterialTheme.colorScheme.primary, size = 48.dp, modifier = Modifier.launchAnchor(anchor))
                        Text(
                            app.label,
                            style = MaterialTheme.typography.labelMedium,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.drawer_folder_close)) } },
        dismissButton = { TextButton(onClick = onEdit) { Text(stringResource(R.string.drawer_folder_edit)) } },
    )
}

/** Names a folder and picks its apps; [index] past the end makes a new one. */
@Composable
internal fun DrawerFolderEditor(
    folders: List<DrawerFolder>,
    index: Int,
    apps: List<AppEntry>,
    onChange: (List<DrawerFolder>) -> Unit,
    onDismiss: () -> Unit,
) {
    val existing = folders.getOrNull(index)
    val defaultName = stringResource(R.string.folder_default_name)
    var name by remember(index) { mutableStateOf(existing?.name ?: defaultName) }
    var chosen by remember(index) { mutableStateOf(existing?.apps.orEmpty().toSet()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (existing == null) R.string.drawer_folder_new else R.string.drawer_folder_edit)) },
        text = {
            Column {
                OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true)
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(apps, key = { it.key.toString() }) { app ->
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
                    onChange(folders.withFolder(index, DrawerFolder(name.trim().ifEmpty { defaultName }, chosen.toList())))
                    onDismiss()
                },
            ) { Text(stringResource(R.string.folder_dialog_save)) }
        },
        dismissButton = {
            if (existing != null) {
                TextButton(
                    onClick = {
                        onChange(folders.filterIndexed { i, _ -> i != index })
                        onDismiss()
                    },
                ) { Text(stringResource(R.string.drawer_folder_delete)) }
            } else {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.drawer_folder_close)) }
            }
        },
    )
}
