// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import me.ax4w.tessera.apps.AppShortcut
import me.ax4w.tessera.tiles.TileKind

/** Sections of the app list as shown in the UI. */
typealias ListSection = Section<ListEntry>

/**
 * Everything the app list screen renders.
 *
 * @property query current search text; blank means the sectioned list is shown.
 * @property sections Tessera's own tiles, then apps grouped by first letter, [OTHER_SECTION] first.
 * @property results ranked search matches, own tiles and apps mixed; only meaningful while
 *   [query] is not blank.
 * @property availableSections sections that have at least one entry, used to enable jump targets.
 * @property pinnedKinds tile kinds that already have a start tile, for the pin/unpin action.
 * @property expanded the entry whose row is open as an options card, if any.
 */
data class AppListUiState(
    val query: String = "",
    val sections: List<ListSection> = emptyList(),
    val results: List<ListEntry> = emptyList(),
    val availableSections: Set<SectionId> = emptySet(),
    val pinnedKinds: Set<TileKind> = emptySet(),
    val expanded: ExpandedEntry? = null,
) {
    /** True while a non-blank query replaces the sectioned list with ranked results. */
    val isSearching: Boolean get() = query.isNotBlank()

    /** Whether [entry] already has a start tile; never true for entries that can be added repeatedly. */
    fun isPinned(entry: ListEntry): Boolean = !entry.repeatable && entry.tileKind in pinnedKinds
}

/**
 * The row that is open as an options card. Only one is open at a time.
 *
 * @property key the entry's [ListEntry.key].
 * @property shortcuts an app's launcher shortcuts; empty until loaded, if it has none, or for
 *   Tessera's own tiles.
 */
data class ExpandedEntry(
    val key: String,
    val shortcuts: List<AppShortcut> = emptyList(),
)
