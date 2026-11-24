// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import me.ax4w.tessera.tiles.TilePane

/**
 * Pixel-level state of a tile drag, updated on every pointer event.
 *
 * Kept in the UI rather than the view model because it changes every frame; the view model only
 * hears about the resulting target index.
 */
@Stable
class TileDragState {

    /** Id of the dragged tile, or null when nothing is dragged. */
    var tileId: String? by mutableStateOf(null)
        private set

    /** Where the finger would put the tile's corner, before [bounds] are applied. */
    private var rawPosition: Offset by mutableStateOf(Offset.Zero)

    /**
     * Region the tile's top-start corner is confined to, or null for none. An app dragged inside an
     * open folder's panel can never leave the panel.
     */
    private var bounds: Rect? = null

    /**
     * Top-start corner of the dragged tile in grid pixels (x grows towards the end edge), kept
     * inside [bounds]. The finger's excess is not lost, so the tile follows again as soon as the
     * finger comes back inside.
     */
    val position: Offset
        get() = bounds?.let { clampToBounds(rawPosition, it) } ?: rawPosition

    /** Vertical distance from the tile's top to the finger, for edge auto-scrolling. */
    var grabY: Float = 0f
        private set

    /** The grid whose coordinates [position] is in: the one the tile is over (see [StartSpread]). */
    var pane: TilePane by mutableStateOf(TilePane.Main)
        private set

    /**
     * Whether the tile moved to the other grid during this drag. Its own gesture detector is gone
     * then, and the parent of both grids carries the drag ([startSpreadDrag]).
     */
    var handedOff: Boolean = false
        private set

    /**
     * Starts dragging [id] on the [pane] grid, its top-start corner at [origin], held [grabY] below
     * its top; the corner stays inside [bounds] if given.
     */
    fun start(id: String, origin: Offset, grabY: Float, bounds: Rect? = null, pane: TilePane = TilePane.Main) {
        tileId = id
        rawPosition = origin
        this.bounds = bounds
        this.grabY = grabY
        this.pane = pane
        handedOff = false
    }

    /** The dragged tile moved over the [pane] grid, where its top-start corner is at [position]. */
    fun handOff(pane: TilePane, position: Offset) {
        if (tileId == null) return
        this.pane = pane
        rawPosition = position
        bounds = null
        handedOff = true
    }

    /** Moves the dragged tile by [delta] grid pixels. */
    fun moveBy(delta: Offset) {
        if (tileId != null) rawPosition += delta
    }

    /** Ends the drag. */
    fun stop() {
        tileId = null
        handedOff = false
    }
}

/** [position] moved into [bounds] (each axis clamped on its own). */
internal fun clampToBounds(position: Offset, bounds: Rect): Offset = Offset(
    position.x.coerceIn(bounds.left, maxOf(bounds.left, bounds.right)),
    position.y.coerceIn(bounds.top, maxOf(bounds.top, bounds.bottom)),
)

/** Remembers a [TileDragState]. */
@Composable
fun rememberTileDragState(): TileDragState = remember { TileDragState() }
