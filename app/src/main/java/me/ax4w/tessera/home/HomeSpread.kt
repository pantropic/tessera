// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.home

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.pager.PageSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker

/**
 * A fold across the launcher's window, as far as the home screen cares.
 *
 * @property left the fold's left edge in window pixels.
 * @property right the fold's right edge; equal to [left] for a fold that hides nothing (a flexible
 *   screen), wider for a hinge between two screens.
 * @property vertical whether the fold runs from top to bottom, splitting the window into a left and
 *   a right half.
 * @property occludes whether the fold hides content (a hinge between two screens), rather than being
 *   a crease in one flexible screen.
 */
data class FoldLine(val left: Int, val right: Int, val vertical: Boolean, val occludes: Boolean = false)

/**
 * Whether a window [windowWidth] pixels wide is spread into two halves by one of [folds], or by its
 * width alone, and if so, how wide the gap between the halves is (zero for a flexible screen, the hinge
 * for two screens, [gutter] without a fold).
 *
 * A vertical fold splits the window at the fold, if that leaves at least [minPaneWidth] on both
 * sides. A foldable's inner screen held sideways has a horizontal crease instead; it is still split
 * into a left and a right half, down the middle with no gap (the crease runs under the tiles), if the
 * halves are wide enough. A horizontal hinge between two screens would hide tiles, so it keeps one page.
 * Without a fold (a tablet), a window at least [splitWidth] wide is split down the middle with a
 * [gutter] between the halves, so one grid doesn't stretch its tiles to twice a phone's size.
 *
 * @return the gap in pixels, or null for a single page.
 */
fun spreadGap(windowWidth: Int, folds: List<FoldLine>, minPaneWidth: Int, splitWidth: Int, gutter: Int): Int? {
    val fold = folds.firstOrNull() ?: return gutter.takeIf { windowWidth >= splitWidth }
    return when {
        fold.vertical -> (fold.right - fold.left).takeIf { fold.left >= minPaneWidth && windowWidth - fold.right >= minPaneWidth }
        fold.occludes -> null
        else -> 0.takeIf { windowWidth / 2 >= minPaneWidth }
    }
}

/**
 * Narrowest window that is split in two without a fold: Material's "expanded" width, tablets in
 * landscape and large ones upright. Narrower, two grids would be too narrow for their tiles.
 */
private val SPLIT_WIDTH = 840.dp

/** The gap between the two halves of a window split without a fold, so they read as two grids. */
private val SPLIT_GUTTER = 24.dp

/** Narrowest half that still gets a page of its own: about a small phone's width. */
private val MIN_PANE_WIDTH = 300.dp

/**
 * The gap between the two halves of an unfolded screen or a wide window, or null while the launcher
 * shows one page (folded, or a window narrower than [SPLIT_WIDTH] without a fold). Follows folding, unfolding and turning as it happens.
 */
@Composable
fun rememberSpreadGap(): Dp? {
    val activity = LocalActivity.current ?: return null
    val layoutInfo by remember(activity) {
        WindowInfoTracker.getOrCreate(activity).windowLayoutInfo(activity)
    }.collectAsStateWithLifecycle(initialValue = null)
    // Until the system reports its folds, a wide unfolded screen would pass for a tablet.
    val info = layoutInfo ?: return null
    val density = LocalDensity.current
    val folds = info.displayFeatures.filterIsInstance<FoldingFeature>().map {
        FoldLine(
            left = it.bounds.left,
            right = it.bounds.right,
            vertical = it.orientation == FoldingFeature.Orientation.VERTICAL,
            occludes = it.occlusionType == FoldingFeature.OcclusionType.FULL,
        )
    }
    val gap = spreadGap(
        windowWidth = LocalWindowInfo.current.containerSize.width,
        folds = folds,
        minPaneWidth = with(density) { MIN_PANE_WIDTH.roundToPx() },
        splitWidth = with(density) { SPLIT_WIDTH.roundToPx() },
        gutter = with(density) { SPLIT_GUTTER.roundToPx() },
    ) ?: return null
    return with(density) { gap.toDp() }
}

/** Pager pages that are half the pager wide (minus the gap), so two fill the screen side by side. */
internal object HalfPageSize : PageSize {
    override fun Density.calculateMainAxisPageSize(availableSpace: Int, pageSpacing: Int): Int =
        (availableSpace - pageSpacing) / 2
}

/**
 * How far right of the pager's left edge page [index] sits when the pager rests at its home position
 * (page 0 first in view), in pixels: what a grid's tiles will be offset by once the home reset has
 * landed. Pages run from the start edge, so in RTL page 0 is at the right.
 *
 * @param pageSize the width of one page.
 * @param pageSpacing the gap between pages (the crease on an unfolded screen).
 * @param viewportWidth the pager's width.
 */
fun pageLeftAtHome(index: Int, pageSize: Int, pageSpacing: Int, viewportWidth: Int, rtl: Boolean): Int {
    val fromStart = index * (pageSize + pageSpacing)
    return if (rtl) viewportWidth - fromStart - pageSize else fromStart
}
