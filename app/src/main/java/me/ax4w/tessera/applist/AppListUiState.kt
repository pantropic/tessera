// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import me.ax4w.tessera.apps.AppEntry
import me.ax4w.tessera.apps.AppKey
import me.ax4w.tessera.apps.AppShortcut

/** Sections of the app list as shown in the UI. */
typealias AppSection = Section<AppEntry>

/**
 * Everything the app list screen renders.
 *
 * @property query current search text; blank means the sectioned list is shown.
 * @property sections apps grouped by first letter, [OTHER_SECTION] first.
 * @property results ranked search matches; only meaningful while [query] is not blank.
 * @property availableLetters letters that have at least one app, used to enable jump targets.
 * @property pinnedApps apps that already have a start tile, for the pin/unpin action.
 * @property expanded the app whose row is open as an options card, if any.
 */
data class AppListUiState(
    val query: String = "",
    val sections: List<AppSection> = emptyList(),
    val results: List<AppEntry> = emptyList(),
    val availableLetters: Set<Char> = emptySet(),
    val pinnedApps: Set<AppKey> = emptySet(),
    val expanded: ExpandedApp? = null,
) {
    /** True while a non-blank query replaces the sectioned list with ranked results. */
    val isSearching: Boolean get() = query.isNotBlank()
}

/**
 * The app row that is open as an options card. Only one is open at a time.
 *
 * @property key the app.
 * @property shortcuts its launcher shortcuts; empty until loaded, or if it has none.
 */
data class ExpandedApp(
    val key: AppKey,
    val shortcuts: List<AppShortcut> = emptyList(),
)
