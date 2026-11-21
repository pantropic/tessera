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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.ax4w.tessera.R
import me.ax4w.tessera.apps.AppEntry
import me.ax4w.tessera.apps.AppKey

/** Stable lazy-list key for an app; [AppKey] itself is not Bundle-saveable. */
private fun AppKey.listKey(): String = "$packageName/$className/$userSerial"

/**
 * The scrolling list: sectioned with sticky headers normally, or a flat ranked list while
 * searching. At most one row is open as an options card ([AppListUiState.expanded]); a touch
 * anywhere else in the list closes it.
 *
 * @param state current UI state.
 * @param listState scroll state, owned by the caller so it can scroll programmatically.
 * @param actions row callbacks.
 * @param onHeaderClick opens the jump grid.
 * @param contentPadding insets to keep the last row clear of the system bars and keyboard.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppListContent(
    state: AppListUiState,
    listState: LazyListState,
    actions: AppRowActions,
    onHeaderClick: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val cardTracker = remember { OpenCardTracker() }
    val isCardOpen by rememberUpdatedState(state.expanded != null)
    val onCollapse by rememberUpdatedState(actions.onCollapse)
    val revealPadding = contentPadding.calculateBottomPadding()

    fun LazyListScope.appRows(apps: List<AppEntry>) = items(apps, key = { it.key.listKey() }) { entry ->
        val expanded = state.expanded?.takeIf { it.key == entry.key }
        AppRow(
            entry = entry,
            expanded = expanded != null,
            shortcuts = expanded?.shortcuts,
            pinned = entry.key in state.pinnedApps,
            actions = actions,
            modifier = if (expanded != null) Modifier.trackOpenCard(cardTracker) else Modifier,
            revealPadding = revealPadding,
        )
    }

    if (state.isSearching && state.results.isEmpty()) {
        Box(modifier.fillMaxSize().padding(contentPadding), contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(R.string.applist_no_results),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(32.dp),
            )
        }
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
            appRows(state.results)
        } else {
            state.sections.forEach { section ->
                stickyHeader(key = "header-${section.letter}") { SectionHeader(section.letter, onHeaderClick) }
                appRows(section.items)
            }
        }
    }
}
