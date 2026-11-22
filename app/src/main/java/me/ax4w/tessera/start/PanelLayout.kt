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
 * The panel is inserted into the packed grid between two rows: every tile that starts at or below
 * [insertionRow] slides down by [shift], everything above stays. This is a pass after packing, so
 * packing itself never knows about panels.
 *
 * @property anchorTileId the folder tile the panel belongs to.
 * @property insertionRow the first row below the panel; the panel sits where this row would start.
 * @property height the panel's own height.
 * @property gap the gap between tiles; the tiles below keep it to the panel's bottom edge.
 */
internal data class PanelPlan(
    val anchorTileId: String,
    val insertionRow: Int,
    val height: Float,
    val gap: Float,
) {
    /** How far tiles below the panel move down: the panel and the gap that follows it. */
    val shift: Float get() = height + gap

    /** How far a tile whose top is in [row] moves down. */
    fun shiftOfRow(row: Int): Float = if (row >= insertionRow) shift else 0f

    /** How far [placement] moves down. */
    fun shiftOf(placement: TilePlacement): Float = shiftOfRow(placement.row)
}

/**
 * The row the panel of the folder tile [anchorTileId] follows, i.e. the first row of the tiles that
 * slide down: the row after the folder tile. If a taller tile beside the folder reaches across that
 * line (a large tile next to a medium folder), the panel waits until that tile ends, since a panel
 * must never cut a tile in two. The line is rounded up to the block alignment (even distance from the
 * end of the last full-width tile above, see `alignToBlockRow`), so a small folder tile never lets
 * the panel split its 2×2 block. Null if [anchorTileId] is not placed.
 */
internal fun panelInsertionRow(placements: List<TilePlacement>, anchorTileId: String): Int? {
    var line = placements.firstOrNull { it.tile.id == anchorTileId }
        ?.endRow?.let { placements.alignToBlockRow(it) } ?: return null
    while (true) {
        val straddler = placements.firstOrNull { it.row < line && it.endRow > line } ?: return line
        line = straddler.endRow
    }
}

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
    return PanelPlan(anchorTileId, row, panelHeight(metrics, childRows, chrome), metrics.gap)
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
