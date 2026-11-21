// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset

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

    /** Top-start corner of the dragged tile in grid pixels (x grows towards the end edge). */
    var position: Offset by mutableStateOf(Offset.Zero)
        private set

    /** Vertical distance from the tile's top to the finger, for edge auto-scrolling. */
    var grabY: Float = 0f
        private set

    /** Starts dragging [id], whose top-start corner is at [origin], held [grabY] below its top. */
    fun start(id: String, origin: Offset, grabY: Float) {
        tileId = id
        position = origin
        this.grabY = grabY
    }

    /** Moves the dragged tile by [delta] grid pixels. */
    fun moveBy(delta: Offset) {
        if (tileId != null) position += delta
    }

    /** Ends the drag. */
    fun stop() {
        tileId = null
    }
}

/** Remembers a [TileDragState]. */
@Composable
fun rememberTileDragState(): TileDragState = remember { TileDragState() }
