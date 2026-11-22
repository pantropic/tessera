// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import me.ax4w.tessera.R

/*
 * The parts of the app list that exist for choosing apps for a folder: the round button that starts
 * it, the top bar and checkbox rows while it runs, the bar with its two actions and the sheet of
 * existing folders.
 */

/** Room the list keeps free at the bottom for the create button or the action bar, so no row ends up under it. */
internal val SELECTION_BOTTOM_CLEARANCE = 88.dp

private val ACTION_BAR_CORNER = 28.dp
private val ACTION_BAR_PADDING = 16.dp

/**
 * The round button at the list's bottom-end corner that starts choosing apps for a folder. The
 * caller places it above the navigation bar.
 */
@Composable
fun CreateFolderButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    FloatingActionButton(onClick = onClick, modifier = modifier, shape = CircleShape) {
        Icon(
            painter = painterResource(R.drawable.ic_applist_create_folder),
            contentDescription = stringResource(R.string.folder_create_button),
        )
    }
}

/**
 * The top bar while choosing apps: a close button and how many apps are chosen. The count is a
 * live region, so a screen reader announces each tap's effect.
 */
@Composable
fun SelectionTopBar(count: Int, onClose: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onClose) {
            Icon(
                painter = painterResource(R.drawable.ic_applist_close),
                contentDescription = stringResource(R.string.folder_selection_cancel),
            )
        }
        Text(
            text = pluralStringResource(R.plurals.folder_selected_count, count, count),
            modifier = Modifier.padding(start = 4.dp).semantics {
                heading()
                liveRegion = LiveRegionMode.Polite
            },
            style = MaterialTheme.typography.titleLarge,
        )
    }
}

/**
 * One row while choosing apps: icon, name and a checkbox at the end; the whole row toggles. Tessera's
 * own tiles are dimmed, have no checkbox and announce that they cannot be added to a folder.
 *
 * @param selected whether the app is chosen.
 * @param onToggle toggles the app.
 */
@Composable
fun SelectableEntryRow(entry: ListEntry, selected: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val selectable = entry.selectableApp() != null
    val unavailable = stringResource(R.string.folder_not_selectable)
    val rowModifier = if (selectable) {
        modifier.toggleable(value = selected, role = Role.Checkbox, onValueChange = { onToggle() })
    } else {
        modifier.alpha(UNAVAILABLE_ALPHA).semantics(mergeDescendants = true) {
            disabled()
            stateDescription = unavailable
        }
    }
    Row(
        rowModifier.fillMaxWidth().heightIn(min = ROW_HEIGHT).padding(horizontal = ROW_PADDING),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EntryIcon(entry)
        Spacer(Modifier.width(ICON_LABEL_GAP))
        Text(
            text = entry.label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        // The row itself is the toggle, so the checkbox only shows the state.
        if (selectable) Checkbox(checked = selected, onCheckedChange = null)
    }
}

/** Opacity of the rows that cannot be chosen. */
private const val UNAVAILABLE_ALPHA = 0.38f

/**
 * The bar at the bottom while choosing apps, with "New folder" and "Add to folder".
 *
 * @param count how many apps are chosen; both actions need at least one.
 * @param hasFolders whether any folder exists to add to.
 */
@Composable
fun SelectionActionBar(
    count: Int,
    hasFolders: Boolean,
    onNewFolder: () -> Unit,
    onAddToFolder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(topStart = ACTION_BAR_CORNER, topEnd = ACTION_BAR_CORNER),
        tonalElevation = 3.dp,
    ) {
        Row(
            Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                .padding(ACTION_BAR_PADDING),
            horizontalArrangement = Arrangement.spacedBy(ACTION_BAR_PADDING),
        ) {
            Button(onClick = onNewFolder, enabled = count > 0, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.folder_action_new), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            FilledTonalButton(onClick = onAddToFolder, enabled = count > 0 && hasFolders, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.folder_action_add), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/**
 * A modal bottom sheet listing the existing [folders]; picking one calls [onPick] and slides the
 * sheet away, then [onDismiss].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToFolderSheet(folders: List<FolderRef>, onPick: (FolderRef) -> Unit, onDismiss: () -> Unit) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Text(
            text = stringResource(R.string.folder_add_sheet_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = ACTION_BAR_PADDING).semantics { heading() },
        )
        LazyColumn {
            items(folders, key = { it.tileId }) { folder ->
                ListItem(
                    headlineContent = { Text(folder.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    supportingContent = {
                        Text(pluralStringResource(R.plurals.folder_app_count, folder.appCount, folder.appCount))
                    },
                    leadingContent = { Icon(painterResource(R.drawable.ic_tile_folder), contentDescription = null) },
                    modifier = Modifier.clickable(role = Role.Button) {
                        onPick(folder)
                        scope.launch { sheetState.hide() }.invokeOnCompletion {
                            if (!sheetState.isVisible) onDismiss()
                        }
                    },
                )
            }
        }
    }
}
