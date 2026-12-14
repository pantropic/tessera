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

/**
 * Pixel-level state of a tile drag, updated on every pointer event.
 *
 * Kept in the UI rather than the view model because it changes every frame; the view model only
 * hears about the resulting grid cell or index inside a folder.
 */
@Stable
class TileDragState {

    /** Id of the dragged tile, or null when nothing is dragged. */
    var tileId: String? by mutableStateOf(null)
        private set

    /** The last drop, kept long enough for the grid to start its settle animation there. */
    internal var lastDrop by mutableStateOf<TileDrop?>(null)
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

    /** The original cell while a long press closes a panel without an intentional move. */
    private var pendingOrigin by mutableStateOf<Offset?>(null)

    /** Delay edge scrolling until the user moves away from the open panel's layout. */
    internal val waitingForGridMove: Boolean get() = pendingOrigin != null

    /** Drawn origin before the panel closes. */
    private var drawnOrigin = Offset.Zero

    /** Distance needed to start targeting the collapsed grid. */
    private var moveThreshold = 0f

    /** Shared by the preview and release so closing a folder alone never reorders the grid. */
    internal val dropPosition: Offset get() = pendingOrigin ?: position

    /** Vertical distance from the tile's top to the finger, for edge auto-scrolling. */
    var grabY: Float = 0f
        private set

    /**
     * Starts dragging [id], whose top-start corner is at [origin], held [grabY] below its top; the
     * corner stays inside [bounds] if given.
     */
    fun start(id: String, origin: Offset, grabY: Float, bounds: Rect? = null) {
        pendingOrigin = null
        tileId = id
        rawPosition = origin
        this.bounds = bounds
        this.grabY = grabY
    }

    /** Starts at the drawn position, keeping the original target until the tile moves half a cell. */
    internal fun startOnGrid(id: String, origin: Offset, grabY: Float, panelShift: Float, metrics: GridMetrics) {
        drawnOrigin = origin + Offset(0f, panelShift)
        start(id, drawnOrigin, grabY)
        if (panelShift != 0f) {
            pendingOrigin = origin
            moveThreshold = metrics.cellOffset(1) / 2f
        }
    }

    /** Moves the dragged tile by [delta] grid pixels. */
    fun moveBy(delta: Offset) {
        if (tileId == null) return
        rawPosition += delta
        if (waitingForGridMove && (rawPosition - drawnOrigin).getDistance() >= moveThreshold) pendingOrigin = null
    }

    /** Ends the drag and captures the final pointer position before moving the tile to its cell. */
    fun stop() {
        val id = tileId ?: return
        lastDrop = TileDrop(id, position)
        tileId = null
    }
}

/**
 * The handoff from pointer tracking to the settle animation. Each release has its own identity.
 *
 * @property tileId id of the tile released.
 * @property position the tile corner when the finger lifted, in grid pixels.
 */
internal class TileDrop(val tileId: String, val position: Offset)

/** [position] moved into [bounds] (each axis clamped on its own). */
internal fun clampToBounds(position: Offset, bounds: Rect): Offset = Offset(
    position.x.coerceIn(bounds.left, maxOf(bounds.left, bounds.right)),
    position.y.coerceIn(bounds.top, maxOf(bounds.top, bounds.bottom)),
)

/** Remembers a [TileDragState]. */
@Composable
fun rememberTileDragState(): TileDragState = remember { TileDragState() }
