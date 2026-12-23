// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import me.ax4w.tessera.R
import me.ax4w.tessera.tiles.FolderApp
import me.ax4w.tessera.ui.components.FolderAppIcon

/*
 * The "Add to folder" sheet of the app list's selection mode and of a shortcut tile's options: a Material 3 modal bottom sheet with
 * a title, generous rows (one per folder, with a mini preview) and a final "New folder…" row.
 */

private val SHEET_HORIZONTAL_PADDING = 24.dp
private val ROW_MIN_HEIGHT = 72.dp
private val ROW_VERTICAL_PADDING = 12.dp
private val ROW_CONTENT_GAP = 16.dp
private val PREVIEW_SIZE = 48.dp
private val PREVIEW_CORNER = 14.dp
private val PREVIEW_INSET = 6.dp
private val PREVIEW_ICON_GAP = 2.dp
private val TITLE_BOTTOM_PADDING = 8.dp
private val LIST_BOTTOM_PADDING = 16.dp

/**
 * A modal bottom sheet listing the existing [folders] to put what [supporting] describes into.
 * Picking one calls [onPick] and slides the sheet away, then [onDismiss]; the last row, "New
 * folder…", calls [onNewFolder] instead and closes the sheet the same way.
 *
 * The rows keep at least [ROW_MIN_HEIGHT] and grow with the font scale, so no text is clipped; the
 * list ends above the navigation bar.
 *
 * @param supporting what is about to be added, shown under the title: how many apps, or a shortcut's name.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToFolderSheet(
    folders: List<FolderRef>,
    supporting: String,
    onPick: (FolderRef) -> Unit,
    onNewFolder: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val scope = rememberCoroutineScope()
    // Picking clears the selection while the sheet still slides away; keep the text it opened with.
    val openedWith = remember { supporting }

    /** Runs [action], then slides the sheet away and reports the dismissal. */
    fun chooseAndClose(action: () -> Unit) {
        action()
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            if (!sheetState.isVisible) onDismiss()
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(Modifier.padding(horizontal = SHEET_HORIZONTAL_PADDING).padding(bottom = TITLE_BOTTOM_PADDING)) {
            Text(
                text = stringResource(R.string.folder_add_sheet_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = openedWith,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LazyColumn(contentPadding = PaddingValues(bottom = LIST_BOTTOM_PADDING)) {
            items(folders, key = { it.tileId }) { folder ->
                SheetRow(
                    headline = folder.name,
                    supporting = pluralStringResource(R.plurals.folder_app_count, folder.appCount, folder.appCount),
                    onClick = { chooseAndClose { onPick(folder) } },
                    leading = { FolderPreview(folder.preview) },
                )
            }
            item(key = "new-folder") {
                SheetRow(
                    headline = stringResource(R.string.folder_add_sheet_new),
                    supporting = null,
                    onClick = { chooseAndClose(onNewFolder) },
                    leading = {
                        PreviewBox {
                            Icon(
                                painter = painterResource(R.drawable.ic_applist_create_folder),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.align(Alignment.Center),
                            )
                        }
                    },
                )
            }
            // Keeps the last row clear of the navigation bar.
            item(key = "insets") { Spacer(Modifier.windowInsetsPadding(WindowInsets.navigationBars)) }
        }
    }
}

/**
 * One tappable row of the sheet: [leading] preview, [headline] and optional [supporting] text. The
 * whole row (full width, so the ripple covers it) is the button.
 */
@Composable
private fun SheetRow(
    headline: String,
    supporting: String?,
    onClick: () -> Unit,
    leading: @Composable () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = ROW_MIN_HEIGHT)
            .padding(horizontal = SHEET_HORIZONTAL_PADDING, vertical = ROW_VERTICAL_PADDING),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ROW_CONTENT_GAP),
    ) {
        leading()
        Column(Modifier.weight(1f)) {
            Text(
                text = headline,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (supporting != null) {
                Text(
                    text = supporting,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** The rounded square behind a row's leading preview; [content] is laid out inside it. */
@Composable
private fun PreviewBox(content: @Composable BoxScope.() -> Unit) {
    Box(
        Modifier
            .size(PREVIEW_SIZE)
            .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(PREVIEW_CORNER)),
        content = content,
    )
}

/** A 2x2 grid of the folder's first apps' icons, or the folder icon while it shows none. */
@Composable
private fun FolderPreview(apps: List<FolderApp>) {
    val tint = MaterialTheme.colorScheme.onSecondaryContainer
    PreviewBox {
        if (apps.isEmpty()) {
            Icon(
                painter = painterResource(R.drawable.ic_tile_folder),
                contentDescription = null,
                tint = tint,
                modifier = Modifier.align(Alignment.Center),
            )
        } else {
            Column(
                Modifier.fillMaxSize().padding(PREVIEW_INSET),
                verticalArrangement = Arrangement.spacedBy(PREVIEW_ICON_GAP),
            ) {
                repeat(2) { row ->
                    Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(PREVIEW_ICON_GAP)) {
                        repeat(2) { column ->
                            Box(Modifier.weight(1f).aspectRatio(1f)) {
                                apps.getOrNull(row * 2 + column)?.let { FolderAppIcon(it, tint, Modifier.fillMaxSize()) }
                            }
                        }
                    }
                }
            }
        }
    }
}
