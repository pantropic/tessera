// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.home

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.pager.PageSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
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
 */
data class FoldLine(val left: Int, val right: Int, val vertical: Boolean)

/**
 * Whether a window [windowWidth] pixels wide is spread into two halves by one of [folds], and if
 * so, how wide the gap between the halves is (zero for a flexible screen, the hinge for two screens).
 * Only a vertical fold that leaves at least [minPaneWidth] on both sides spreads the window; a
 * foldable held sideways (horizontal fold) or a fold at the very edge keeps one page.
 *
 * @return the gap in pixels, or null for a single page.
 */
fun spreadGap(windowWidth: Int, folds: List<FoldLine>, minPaneWidth: Int): Int? =
    folds.firstOrNull { it.vertical && it.left >= minPaneWidth && windowWidth - it.right >= minPaneWidth }
        ?.let { it.right - it.left }

/** Narrowest half that still gets a page of its own: about a small phone's width. */
private val MIN_PANE_WIDTH = 300.dp

/**
 * The gap between the two halves of an unfolded screen, or null while the launcher shows one page
 * (folded, not a foldable, or held sideways). Follows folding and unfolding as it happens.
 */
@Composable
fun rememberSpreadGap(): Dp? {
    val activity = LocalActivity.current ?: return null
    val layoutInfo by remember(activity) {
        WindowInfoTracker.getOrCreate(activity).windowLayoutInfo(activity)
    }.collectAsStateWithLifecycle(initialValue = null)
    val density = LocalDensity.current
    val folds = layoutInfo?.displayFeatures.orEmpty().filterIsInstance<FoldingFeature>().map {
        FoldLine(it.bounds.left, it.bounds.right, vertical = it.orientation == FoldingFeature.Orientation.VERTICAL)
    }
    val gap = spreadGap(
        windowWidth = LocalWindowInfo.current.containerSize.width,
        folds = folds,
        minPaneWidth = with(density) { MIN_PANE_WIDTH.roundToPx() },
    ) ?: return null
    return with(density) { gap.toDp() }
}

/** Pager pages that are half the pager wide (minus the gap), so two fill the screen side by side. */
internal object HalfPageSize : PageSize {
    override fun Density.calculateMainAxisPageSize(availableSpace: Int, pageSpacing: Int): Int =
        (availableSpace - pageSpacing) / 2
}

/** How far the extra grid starts towards the crease when it opens, as a fraction of its width. */
private const val EXTRA_OPEN_SHIFT = 0.25f

/** How small the extra grid starts when it opens. */
private const val EXTRA_OPEN_SCALE = 0.9f

/**
 * The unfold motion of a home page while [progress] runs from 0 (just unfolded) to 1: the main grid
 * slides over from where it filled the screen into its half, and the extra grid opens out from the
 * crease behind it, growing and fading in. Other pages do not move.
 *
 * @param rtl whether the layout is right-to-left, where the extra grid is on the right.
 */
internal fun Modifier.unfoldMotion(page: HomePage, progress: () -> Float, rtl: Boolean): Modifier =
    if (page == HomePage.AppList) this else graphicsLayer {
        val p = progress().coerceIn(0f, 1f)
        if (p == 1f) return@graphicsLayer
        // Towards the main grid, i.e. towards the crease as seen from the extra grid.
        val towardsMain = if (rtl) -1f else 1f
        if (page == HomePage.ExtraStart) {
            alpha = p
            translationX = towardsMain * (1f - p) * size.width * EXTRA_OPEN_SHIFT
            val scale = EXTRA_OPEN_SCALE + (1f - EXTRA_OPEN_SCALE) * p
            scaleX = scale
            scaleY = scale
            transformOrigin = TransformOrigin(if (rtl) 0f else 1f, 0.5f)
        } else {
            translationX = -towardsMain * (1f - p) * size.width
        }
    }
