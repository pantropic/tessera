// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.ax4w.tessera.R
import me.ax4w.tessera.applist.DrawerFolder
import me.ax4w.tessera.applist.DrawerFolderEditor
import me.ax4w.tessera.ui.appContainer

@StringRes
internal fun TileColorSource.labelRes(): Int = when (this) {
    TileColorSource.Theme -> R.string.settings_color_source_theme
    TileColorSource.Custom -> R.string.settings_color_source_custom
    TileColorSource.Apps -> R.string.settings_color_source_apps
}

/** The user's own tile colors as swatches: tap one to change it, add up to five. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CustomTileColorsItem(colors: List<Int>, onChange: (List<Int>) -> Unit, modifier: Modifier = Modifier) {
    var editing by remember { mutableStateOf<Int?>(null) }
    val title = stringResource(R.string.settings_custom_colors)
    SettingsItem(
        title = title,
        modifier = modifier,
        belowContent = {
            Column {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    colors.forEachIndexed { index, color ->
                        val name = stringResource(R.string.settings_custom_color_number, index + 1)
                        Box(
                            Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color(color))
                                .clickable { editing = index }
                                .semantics { contentDescription = name },
                        )
                    }
                }
                FlowRow {
                    if (colors.size < MAX_CUSTOM_TILE_COLORS) {
                        TextButton(onClick = { editing = colors.size }) { Text(stringResource(R.string.settings_custom_color_add)) }
                    }
                    if (colors.size > 1) {
                        TextButton(onClick = {
                            onChange(colors.dropLast(1))
                        }) { Text(stringResource(R.string.settings_custom_color_remove)) }
                    }
                }
            }
        },
    )
    editing?.let { index ->
        ColorPickerDialog(
            title = stringResource(R.string.settings_custom_color_number, index + 1),
            initial = colors.getOrElse(index) { colors.last() },
            onDismiss = { editing = null },
            onPick = { picked ->
                onChange(if (index < colors.size) colors.toMutableList().also { it[index] = picked } else colors + picked)
                editing = null
            },
        )
    }
}

/** The app list's folders, to make and change them from the settings. */
@Composable
internal fun DrawerFolderSettings(folders: List<DrawerFolder>, onChange: (List<DrawerFolder>) -> Unit) {
    var editing by remember { mutableStateOf<Int?>(null) }
    val apps by appContainer().appRepository.apps.collectAsStateWithLifecycle(emptyList())
    folders.forEachIndexed { index, folder ->
        NavigationSettingItem(
            title = folder.name,
            supportingText = stringResource(R.string.drawer_folders_title),
            onClick = { editing = index },
        )
    }
    NavigationSettingItem(
        title = stringResource(R.string.drawer_folder_new),
        supportingText = stringResource(R.string.drawer_folders_summary),
        onClick = { editing = folders.size },
    )
    editing?.let { DrawerFolderEditor(folders, it, apps, onChange, onDismiss = { editing = null }) }
}
