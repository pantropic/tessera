// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import me.ax4w.tessera.R
import me.ax4w.tessera.ui.components.AppIcon
import me.ax4w.tessera.ui.launchAnchor
import me.ax4w.tessera.ui.rememberLaunchAnchor

/**
 * How the app drawer grid looks.
 *
 * @property columns icons per row.
 * @property iconSizeDp side of each icon.
 * @property labels whether names show under the icons.
 */
data class DrawerGrid(val columns: Int, val iconSizeDp: Int, val labels: Boolean)

/** The app list as an ordinary app drawer: a grid of icons, apps first. Holding one offers its actions. */
@Composable
internal fun AppGrid(
    state: AppListUiState,
    grid: DrawerGrid,
    actions: EntryRowActions,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    onSearchWeb: (() -> Unit)? = null,
) {
    val entries = remember(state.sections, state.results, state.isSearching) {
        if (state.isSearching) {
            state.results
        } else {
            state.sections.flatMap { it.items }.sortedBy { it is ListEntry.OwnTile }
        }
    }
    val gridState = rememberLazyGridState()
    LaunchedEffect(state.query) { gridState.scrollToItem(0) }
    BoxWithConstraints(modifier) {
        // Big icons shrink to what a column can hold.
        val fitted = grid.copy(iconSizeDp = minOf(grid.iconSizeDp, (maxWidth / grid.columns - 8.dp).value.toInt()))
        LazyVerticalGrid(
            columns = GridCells.Fixed(grid.columns),
            state = gridState,
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(entries, key = { it.key }) { entry ->
                GridEntry(entry, fitted, pinned = state.isPinned(entry), actions = actions)
            }
            if (state.isSearching && onSearchWeb != null) {
                item(span = { GridItemSpan(maxLineSpan) }) { WebSearchRow(state.query, onSearchWeb) }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GridEntry(entry: ListEntry, grid: DrawerGrid, pinned: Boolean, actions: EntryRowActions) {
    var menu by remember { mutableStateOf(false) }
    val view = LocalView.current
    val anchor = rememberLaunchAnchor()
    Box(Modifier.fillMaxWidth()) {
        Column(
            Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = {
                        if (entry is ListEntry.App) actions.onLaunch(entry.app, anchor.launchSource(view)) else menu = true
                    },
                    onLongClick = { menu = true },
                )
                .semantics { contentDescription = entry.label }
                .padding(horizontal = 4.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.launchAnchor(anchor).size(grid.iconSizeDp.dp), contentAlignment = Alignment.Center) {
                when (entry) {
                    is ListEntry.App ->
                        AppIcon(entry.app.key, tint = MaterialTheme.colorScheme.primary, size = grid.iconSizeDp.dp)
                    is ListEntry.OwnTile -> Box(
                        Modifier
                            .size(grid.iconSizeDp.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painterResource(entry.tile.icon),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }
            if (grid.labels) {
                Text(
                    entry.label,
                    Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            @Composable
            fun item(label: Int, action: () -> Unit) = DropdownMenuItem(
                text = { Text(stringResource(label)) },
                onClick = {
                    menu = false
                    action()
                },
            )
            item(if (pinned) R.string.grid_unpin else R.string.grid_pin) { actions.onTogglePin(entry) }
            if (entry is ListEntry.App) {
                item(R.string.grid_info) { actions.onInfo(entry.app, anchor.launchSource(view)) }
                item(R.string.applist_rename) { actions.onRename(entry.app) }
                item(R.string.grid_hide) { actions.onHide(entry.app) }
                item(R.string.grid_uninstall) { actions.onUninstall(entry.app) }
            }
        }
    }
}
