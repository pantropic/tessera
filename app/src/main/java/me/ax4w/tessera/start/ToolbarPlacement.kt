// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

/** Where the edit toolbar's top edge can be on the screen, in pixels: [below] its tile or [above] it. */
internal data class ToolbarSpots(val below: Float, val above: Float, val useBelow: Boolean)

/**
 * Where a toolbar [height] pixels high goes beside a tile from [tileTop] to [tileBottom], within
 * [safeTop] and [safeBottom], all in screen pixels. Below the tile, nearer to the thumb, if it fits; else
 * above; over the tile's lower end if the tile leaves no room at all. It never leaves the safe area.
 */
internal fun toolbarSpots(
    tileTop: Float,
    tileBottom: Float,
    height: Float,
    gap: Float,
    safeTop: Float,
    safeBottom: Float,
): ToolbarSpots {
    val lowest = (safeBottom - height).coerceAtLeast(safeTop)
    val below = tileBottom + gap
    val above = tileTop - gap - height
    return ToolbarSpots(
        below = below.coerceIn(safeTop, lowest),
        above = above.coerceIn(safeTop, lowest),
        useBelow = below <= lowest || above < safeTop,
    )
}

/** The left edge of a toolbar [width] wide, centered on [tileCenter] but at least [margin] from the sides of [screenWidth]. */
internal fun toolbarStart(tileCenter: Float, width: Float, screenWidth: Float, margin: Float): Float =
    (tileCenter - width / 2).coerceIn(margin, (screenWidth - margin - width).coerceAtLeast(margin))
