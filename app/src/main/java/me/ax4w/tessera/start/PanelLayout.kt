// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import me.ax4w.tessera.tiles.START_GRID_COLUMNS
import me.ax4w.tessera.tiles.TilePlacement
import me.ax4w.tessera.tiles.alignToBlockRow

/**
 * Where an open folder's panel goes and how far it pushes the tiles below it, in pixels.
 *
 * The panel opens right below its folder, between two rows: every tile that is not entirely above
 * [insertionRow] slides down by [shift], everything above stays. A taller tile beside the folder that
 * reaches across that row moves along (it can't be cut in two), so the tiles that move go down as one
 * piece by enough to clear the panel with that tile too: [lift] is how far above the row the highest
 * of them starts. This is a pass after packing, so packing itself never knows about panels.
 *
 * @property anchorTileId the folder tile the panel belongs to.
 * @property insertionRow the row the panel's top sits at, right below the folder.
 * @property height the panel's own height.
 * @property gap the gap between tiles; the tiles below keep it to the panel's bottom edge.
 * @property lift how far above [insertionRow] the highest moving tile starts (0 without a taller
 *   neighbour).
 */
internal data class PanelPlan(
    val anchorTileId: String,
    val insertionRow: Int,
    val height: Float,
    val gap: Float,
    val lift: Float = 0f,
) {
    /** How far the tiles that move go down: past the panel and the gap after it, plus [lift]. */
    val shift: Float get() = height + gap + lift

    /** How far [placement] moves down: [shift] unless it ends at or above [insertionRow]. */
    fun shiftOf(placement: TilePlacement): Float = if (placement.endRow > insertionRow) shift else 0f
}

/**
 * The row the panel of the folder tile [anchorTileId] opens at: the row after the folder tile, rounded
 * up to the block alignment (even distance from the end of the last full-width tile above, see
 * `alignToBlockRow`), so a small folder tile never lets the panel split its 2×2 block. Null if
 * [anchorTileId] is not placed.
 */
internal fun panelInsertionRow(placements: List<TilePlacement>, anchorTileId: String): Int? =
    placements.firstOrNull { it.tile.id == anchorTileId }?.endRow?.let { placements.alignToBlockRow(it) }

/**
 * The first row of the tiles that move for a panel at [insertionRow]: the row itself, or the top of a
 * taller tile that reaches across it from above (the highest one, if several do).
 */
internal fun panelMovingTop(placements: List<TilePlacement>, insertionRow: Int): Int =
    placements.filter { it.row < insertionRow && it.endRow > insertionRow }.minOfOrNull { it.row } ?: insertionRow

/**
 * The height of an open folder's panel: [chrome] (the name above the tiles and the padding around
 * them) plus [childRows] rows of children laid out with [metrics].
 */
internal fun panelHeight(metrics: GridMetrics, childRows: Int, chrome: Float): Float =
    chrome + metrics.gridHeight(childRows)

/**
 * Plans the panel of the folder tile [anchorTileId] in a grid of [placements], or null if the
 * folder is not placed. [chrome] is the part of the panel height that is not child rows (see
 * [panelHeight]).
 */
internal fun planPanel(
    placements: List<TilePlacement>,
    anchorTileId: String,
    metrics: GridMetrics,
    childRows: Int,
    chrome: Float,
): PanelPlan? {
    val row = panelInsertionRow(placements, anchorTileId) ?: return null
    val lift = metrics.cellOffset(row) - metrics.cellOffset(panelMovingTop(placements, row))
    return PanelPlan(anchorTileId, row, panelHeight(metrics, childRows, chrome), metrics.gap, lift)
}

/**
 * How far the content must scroll so the panel's bottom edge is visible, without hiding its top edge
 * under [safeTop]. Zero if the panel already fits.
 *
 * @param panelTop panel's top edge in scroll-content pixels.
 * @param panelBottom panel's bottom edge in scroll-content pixels.
 * @param scroll current scroll offset.
 * @param viewportBottom bottom of the visible area, in viewport pixels (above the navigation bar).
 * @param safeTop top of the visible area, in viewport pixels (below the status bar).
 * @param margin breathing room kept below the panel.
 */
internal fun scrollToRevealPanel(
    panelTop: Float,
    panelBottom: Float,
    scroll: Float,
    viewportBottom: Float,
    safeTop: Float,
    margin: Float,
): Float {
    val toShowBottom = panelBottom + margin - (scroll + viewportBottom)
    val toKeepTop = panelTop - margin - (scroll + safeTop)
    return toShowBottom.coerceAtMost(toKeepTop).coerceAtLeast(0f)
}

/**
 * Where the top-start corner of a [tileSize] tile may be while it is dragged inside an open panel
 * whose children fill [childRows] rows: anywhere that keeps the whole tile within the children's
 * grid area, in the coordinates of the panel's grid. Dragging out of a folder is impossible.
 */
internal fun panelDragBounds(metrics: GridMetrics, childRows: Int, tileSize: Size): Rect = Rect(
    left = 0f,
    top = 0f,
    right = metrics.spanExtent(START_GRID_COLUMNS) - tileSize.width,
    bottom = metrics.gridHeight(childRows) - tileSize.height,
)
