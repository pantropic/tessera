// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import me.ax4w.tessera.motion.GridArea
import me.ax4w.tessera.tiles.START_GRID_COLUMNS
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.TilePane

/**
 * What the two grids of an unfolded screen share: one drag (a tile can be dragged across the
 * crease) and where each grid is, so a drag can tell which grid it is over.
 *
 * A tile dragged across the crease moves to the other grid's list while the finger is still down.
 * Its old composable leaves the first grid and with it the gesture detector that held the finger,
 * so from then on [startSpreadDrag] on the common parent carries the drag ([TileDragState.handedOff]).
 *
 * The app list, which opens beside the start grid, can drag a tile in the same way ([dragIn]): the
 * drag starts carried, as no grid gesture holds the finger.
 */
@Stable
class StartSpread internal constructor() {

    /** The drag both grids follow. */
    internal val dragState = TileDragState()

    /**
     * Each grid's cell area in root pixels: left and right of its outer columns, top of its first
     * row (which moves as the grid scrolls). Registered by the grids while they are shown.
     */
    internal val grids = mutableStateMapOf<TilePane, Rect>()

    /** The part of the screen each grid's page covers, in root pixels (clipped to the screen). */
    internal val viewports = mutableStateMapOf<TilePane, Rect>()

    /** Each grid's motion and its top visible row, registered while the grid is shown. */
    internal val motions = mutableMapOf<TilePane, GridMotion>()

    /**
     * Hands what the motion of the grid on [from] does around [area] (an app opening from it or closing
     * into it) to the other grid's motion, as [action], with the area as seen from there ([acrossCrease]).
     */
    internal fun echo(from: TilePane, area: GridArea, action: HomeMotion.(GridArea) -> Unit) {
        val source = motions[from] ?: return
        val target = motions[from.other] ?: return
        target.motion.action(area.acrossCrease(from, source.topRow(), target.topRow()))
    }

    /** Drops a drag that [startSpreadDrag] carries; set by the main grid, which owns the view model. */
    internal var endHandedOffDrag: () -> Unit = {}

    /** What [dragIn] does; set by the main grid, which owns the view model. */
    internal var dragInHandler: (TileKind, Offset) -> Boolean = { _, _ -> false }

    /**
     * Starts dragging a tile for [kind] in from the app list, centered under the [finger] (root
     * pixels); [startSpreadDrag] carries it from then on.
     *
     * @return whether the drag started.
     */
    fun dragIn(kind: TileKind, finger: Offset): Boolean = dragInHandler(kind, finger)
}

/**
 * A grid's [HomeMotion] as the other grid of an unfolded screen sees it.
 *
 * @property topRow the grid row at the top of the screen now (the grid scrolls).
 */
internal class GridMotion(val motion: HomeMotion, val topRow: () -> Int)

/** The other grid of an unfolded screen. */
private val TilePane.other: TilePane get() = if (this == TilePane.Main) TilePane.Extra else TilePane.Main

/**
 * This area of the grid on [from], as the other grid of an unfolded screen sees it: the grids sit side by
 * side with the extra one on the start side, so the main grid sees the extra grid's columns before its own
 * (negative) and the extra grid sees the main grid's after its own. Rows are matched on screen: [fromTopRow]
 * and [toTopRow] are the rows at the top of each grid now. Rings around it ([GridArea.ringsTo]) then run on
 * across the crease, without ever being 0 (it is no tile of the other grid).
 */
internal fun GridArea.acrossCrease(from: TilePane, fromTopRow: Int, toTopRow: Int): GridArea = copy(
    row = row - fromTopRow + toTopRow,
    column = if (from == TilePane.Extra) column - START_GRID_COLUMNS else column + START_GRID_COLUMNS,
)

/** Remembers the [StartSpread] of an unfolded screen. */
@Composable
fun rememberStartSpread(): StartSpread = remember { StartSpread() }

/**
 * Carries a drag that was handed off to the other grid (see [StartSpread]): every movement of the
 * finger moves the tile and lifting it drops the tile. Watches in the [PointerEventPass.Initial]
 * pass on the parent of both grids, which stays in the finger's path when the tile's own detector
 * is gone, and consumes what it uses so nothing below scrolls meanwhile. Does nothing otherwise.
 *
 * @param rtl whether the layout is right-to-left; moves are mirrored so they follow grid x.
 */
fun Modifier.startSpreadDrag(spread: StartSpread, rtl: Boolean): Modifier =
    pointerInput(spread, rtl) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val drag = spread.dragState
                if (drag.tileId == null || !drag.handedOff) continue
                val change = event.changes.firstOrNull { it.pressed || it.changedToUp() } ?: continue
                if (change.changedToUp()) {
                    change.consume()
                    spread.endHandedOffDrag()
                } else {
                    val delta = change.positionChange()
                    drag.moveBy(if (rtl) delta.copy(x = -delta.x) else delta)
                    change.consume()
                }
            }
        }
    }

/**
 * The root position of [point], given in the coordinates of the grid whose cell area is [grid]
 * (x grows towards the end edge, so it is measured from the right edge when [rtl]).
 */
internal fun gridToRoot(point: Offset, grid: Rect, rtl: Boolean): Offset =
    Offset(if (rtl) grid.right - point.x else grid.left + point.x, grid.top + point.y)

/** The inverse of [gridToRoot]: [point] in root pixels, in the coordinates of [grid]. */
internal fun rootToGrid(point: Offset, grid: Rect, rtl: Boolean): Offset =
    Offset(if (rtl) grid.right - point.x else point.x - grid.left, point.y - grid.top)

/** The pane whose viewport contains [point], or null if it is over neither (the crease, the app list). */
internal fun paneAt(point: Offset, viewports: Map<TilePane, Rect>): TilePane? =
    viewports.entries.firstOrNull { (_, bounds) -> bounds.contains(point) }?.key
