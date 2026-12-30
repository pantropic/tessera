// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect

/**
 * Where the edit toolbar goes.
 *
 * @property topStart its corner on the screen, in pixels.
 * @property upright whether its buttons are in a column, for a place beside the tile.
 */
internal data class ToolbarSpot(val topStart: Offset, val upright: Boolean)

/** How much of the screen, from the top, is hard to reach with the thumb on a tall phone. */
private const val HARD_TO_REACH = 0.25f

/**
 * The spot for a toolbar [length] by [thickness] pixels beside [tile] within the [safe] area, all in screen
 * pixels. Best is below the tile, but not in the top [HARD_TO_REACH] of the screen; then upright beside it,
 * its end level with the tile's, on the side with more room; then above. A tile that leaves no room at all
 * gets it over its lower end.
 */
internal fun toolbarSpot(tile: Rect, length: Float, thickness: Float, gap: Float, safe: Rect): ToolbarSpot {
    val centered = (tile.center.x - length / 2).coerceIn(safe.left, (safe.right - length).coerceAtLeast(safe.left))
    val lowest = (safe.bottom - thickness).coerceAtLeast(safe.top)
    val below = (tile.bottom + gap).coerceAtLeast(safe.top + safe.height * HARD_TO_REACH)
    val after = safe.right - (tile.right + gap)
    val before = tile.left - gap - safe.left
    val above = tile.top - gap - thickness
    return when {
        below <= lowest -> ToolbarSpot(Offset(centered, below), upright = false)
        maxOf(after, before) >= thickness && length <= safe.height -> ToolbarSpot(
            Offset(
                x = if (after >= before) tile.right + gap else tile.left - gap - thickness,
                y = (tile.bottom - length).coerceIn(safe.top, safe.bottom - length),
            ),
            upright = true,
        )
        above >= safe.top -> ToolbarSpot(Offset(centered, above.coerceAtMost(lowest)), upright = false)
        else -> ToolbarSpot(Offset(centered, lowest), upright = false)
    }
}
