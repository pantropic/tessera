// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.ax4w.tessera.R

/**
 * The scrolling list: sectioned with sticky headers normally (Tessera's own tiles first, then
 * apps by letter), or a flat ranked list while searching. At most one row is open as an options card ([AppListUiState.expanded]); a touch
 * anywhere else in the list closes it. While apps are being chosen for a folder
 * ([AppListUiState.isSelecting]) every row is a checkbox row instead.
 *
 * @param state current UI state.
 * @param listState scroll state, owned by the caller so it can scroll programmatically.
 * @param actions row callbacks.
 * @param onHeaderClick opens the jump grid.
 * @param contentPadding insets to keep the last row clear of the system bars and keyboard.
 * @param headerBand the band behind the sticky section headers; see [SectionHeader].
 * @param onSearchWeb searches the web for the query; null while web search is off. When set, a
 *   [WebSearchRow] ends the search results (and stands in for "no apps found").
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppListContent(
    state: AppListUiState,
    listState: LazyListState,
    actions: EntryRowActions,
    onHeaderClick: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    headerBand: Color = MaterialTheme.colorScheme.surface,
    onSearchWeb: (() -> Unit)? = null,
) {
    val cardTracker = remember { OpenCardTracker() }
    val isCardOpen by rememberUpdatedState(state.expanded != null)
    val onCollapse by rememberUpdatedState(actions.onCollapse)
    val revealPadding = contentPadding.calculateBottomPadding()

    fun LazyListScope.entryRows(entries: List<ListEntry>) = items(entries, key = { it.key }) { entry ->
        if (state.isSelecting) {
            SelectableEntryRow(entry, selected = state.isSelected(entry), onToggle = { actions.onToggleSelected(entry) })
            return@items
        }
        val expanded = state.expanded?.takeIf { it.key == entry.key }
        EntryRow(
            entry = entry,
            expanded = expanded != null,
            shortcuts = expanded?.shortcuts,
            pinned = state.isPinned(entry),
            actions = actions,
            modifier = if (expanded != null) Modifier.trackOpenCard(cardTracker) else Modifier,
            folder = state.folderOf(entry),
            revealPadding = revealPadding,
        )
    }

    val webSearchRow = onSearchWeb.takeIf { state.isSearching && !state.isSelecting }
    if (state.isSearching && state.results.isEmpty() && webSearchRow == null) {
        NoResults(contentPadding, modifier)
        return
    }
    LazyColumn(
        modifier
            .fillMaxSize()
            .closeCardOnOutsideTouch(cardTracker, isOpen = { isCardOpen }, onClose = { onCollapse() }),
        state = listState,
        contentPadding = contentPadding,
    ) {
        if (state.isSearching) {
            entryRows(state.results)
            webSearchRow?.let { onClick -> item(key = "web-search") { WebSearchRow(state.query, onClick) } }
        } else {
            state.sections.forEach { section ->
                stickyHeader(key = "header-${section.id}") { SectionHeader(section.id, onHeaderClick, band = headerBand) }
                entryRows(section.items)
            }
        }
    }
}

/** What the app list shows for a search that finds nothing. */
@Composable
internal fun NoResults(contentPadding: PaddingValues, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().padding(contentPadding), contentAlignment = Alignment.Center) {
        Text(
            text = stringResource(R.string.applist_no_results),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(32.dp),
        )
    }
}
