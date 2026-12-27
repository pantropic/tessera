// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import me.ax4w.tessera.tiles.FolderApp
import me.ax4w.tessera.tiles.TileSize
import me.ax4w.tessera.ui.components.FolderAppIcon

/**
 * How many icons a folder tile of [size] shows per row and column: two on medium and wide tiles,
 * three on large ones. Small tiles show a single icon (see [FolderGlyph]).
 */
internal fun folderGridSide(size: TileSize): Int = when (size) {
    TileSize.Small -> 1
    TileSize.Large -> 3
    else -> 2
}

/**
 * The apps a folder tile of [size] draws, in order: as many as its mini grid has cells.
 */
internal fun List<FolderApp>.shownOnFace(size: TileSize): List<FolderApp> =
    take(folderGridSide(size).let { it * it })

/**
 * The folder tile's glyph: a square mini grid of its apps' icons, drawn by the same icon composables
 * as the app tiles (so themed, duotone, pack and colored icons follow the user's settings). A small
 * tile shows its first app's icon with the number of apps in the corner instead, without a work app's
 * briefcase: it would be under the number, and the folder may hold personal apps too.
 *
 * Placed like any tile glyph by the tile's face layout, which hands it a square [modifier].
 *
 * @param apps all children of the folder.
 * @param size the folder tile's size.
 */
@Composable
internal fun FolderGlyph(apps: List<FolderApp>, size: TileSize, modifier: Modifier = Modifier) {
    val tint = LocalContentColor.current
    if (size == TileSize.Small) {
        Box(modifier) {
            apps.firstOrNull()?.let { FolderAppIcon(it, tint, Modifier.fillMaxSize(), markWork = false) }
            Text(
                text = apps.size.toString(),
                modifier = Modifier.align(Alignment.BottomEnd),
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
            )
        }
        return
    }
    val side = folderGridSide(size)
    val shown = apps.shownOnFace(size)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(FOLDER_ICON_GAP)) {
        repeat(side) { row ->
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(FOLDER_ICON_GAP)) {
                repeat(side) { column ->
                    Box(Modifier.weight(1f).aspectRatio(1f)) {
                        shown.getOrNull(row * side + column)?.let { FolderAppIcon(it, tint, Modifier.fillMaxSize()) }
                    }
                }
            }
        }
    }
}

/** Space between the icons of a folder's mini grid. */
private val FOLDER_ICON_GAP = 3.dp
