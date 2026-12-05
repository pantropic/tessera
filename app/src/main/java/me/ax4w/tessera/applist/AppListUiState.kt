// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import me.ax4w.tessera.apps.AppEntry
import me.ax4w.tessera.apps.AppKey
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
 * @property selection while choosing apps for a folder, the chosen apps in the order they were
 *   tapped; null outside that mode.
 * @property folders the folders on the start screen, for "Add to folder".
 * @property appFolders for every app inside a folder, that folder.
 * @property message what to tell the user about the folder action that just finished, until shown.
 * @property hideMessage the app that was just hidden, for the "hidden" snackbar with Undo, until shown.
 * @property renaming the app whose name the rename dialog is asking for; null while it is closed.
 */
data class AppListUiState(
    val query: String = "",
    val sections: List<ListSection> = emptyList(),
    val results: List<ListEntry> = emptyList(),
    val availableSections: Set<SectionId> = emptySet(),
    val pinnedKinds: Set<TileKind> = emptySet(),
    val expanded: ExpandedEntry? = null,
    val selection: List<AppKey>? = null,
    val folders: List<FolderRef> = emptyList(),
    val appFolders: Map<AppKey, FolderRef> = emptyMap(),
    val message: FolderMessage? = null,
    val hideMessage: HiddenMessage? = null,
    val renaming: AppEntry? = null,
) {
    /** Whether the user is choosing apps for a folder. */
    val isSelecting: Boolean get() = selection != null

    /** Whether [entry] is an app that is currently chosen. */
    fun isSelected(entry: ListEntry): Boolean = entry.selectableApp()?.let { it in selection.orEmpty() } ?: false

    /** The folder [entry] is inside, or null (also for everything that is not an app). */
    fun folderOf(entry: ListEntry): FolderRef? = entry.selectableApp()?.let(appFolders::get)

    /** True while a non-blank query replaces the sectioned list with ranked results. */
    val isSearching: Boolean get() = query.isNotBlank()

    /** Whether [entry] already has a start tile; never true for entries that can be added repeatedly. */
    fun isPinned(entry: ListEntry): Boolean = !entry.repeatable && entry.tileKind in pinnedKinds
}

/**
 * An app the user just hid, which the list tells them about and offers to bring back.
 *
 * @property key the hidden app, for Undo.
 * @property label its name, for the message.
 */
data class HiddenMessage(val key: AppKey, val label: String)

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
