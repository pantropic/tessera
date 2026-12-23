// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import me.ax4w.tessera.apps.AppKey
import me.ax4w.tessera.tiles.FolderApp
import me.ax4w.tessera.tiles.Tile
import me.ax4w.tessera.tiles.TileKind

/*
 * Pure logic behind choosing apps for folders in the app list: what can be selected, how a tap
 * changes the selection, and which folder an app is in.
 */

/**
 * A folder as the app list sees it: enough to offer it in "Add to folder" and to name it on an
 * app's options card.
 *
 * @property tileId the folder tile's id, what repository edits refer to.
 * @property name the folder's name.
 * @property appCount how many apps it holds.
 * @property preview the first few children ([FOLDER_PREVIEW_COUNT]), for the mini icons of "Add to folder".
 */
data class FolderRef(
    val tileId: String,
    val name: String,
    val appCount: Int,
    val preview: List<FolderApp> = emptyList(),
)

/** How many apps a folder row of "Add to folder" previews: a 2x2 grid. */
const val FOLDER_PREVIEW_COUNT = 4

/** The folder tile [tile] as a [FolderRef]. */
private fun Tile.toFolderRef(folder: TileKind.Folder) =
    FolderRef(id, folder.name, folder.apps.size, folder.apps.take(FOLDER_PREVIEW_COUNT))

/** The folders among these tiles, in start screen order. */
fun List<Tile>.folderRefs(): List<FolderRef> = mapNotNull { tile ->
    (tile.kind as? TileKind.Folder)?.let(tile::toFolderRef)
}

/** For every app that is inside a folder, that folder. */
fun List<Tile>.foldersByApp(): Map<AppKey, FolderRef> = buildMap {
    for (tile in this@foldersByApp) {
        val folder = tile.kind as? TileKind.Folder ?: continue
        val ref = tile.toFolderRef(folder)
        folder.apps.forEach { child -> child.app?.let { put(it, ref) } }
    }
}

/**
 * The app a list entry stands for when choosing apps for a folder, or null if it cannot be chosen:
 * only installed apps go into folders, Tessera's own tiles (Weather, Widget) do not.
 */
fun ListEntry.selectableApp(): AppKey? = (this as? ListEntry.App)?.app?.key

/** This selection after a tap on [app]: removed if it was selected, else added at the end (taps keep their order). */
fun List<AppKey>.toggled(app: AppKey): List<AppKey> = if (app in this) this - app else this + app

/** What the app list tells the user after creating a folder or adding apps to one. */
sealed interface FolderMessage {

    /** A folder called [name] was created. */
    data class Created(val name: String) : FolderMessage

    /** [count] apps were added to the folder called [name]. */
    data class Added(val name: String, val count: Int) : FolderMessage
}
