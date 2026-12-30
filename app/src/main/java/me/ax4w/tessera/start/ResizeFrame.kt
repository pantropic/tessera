// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import me.ax4w.tessera.R
import me.ax4w.tessera.tiles.MAX_SPAN_ROWS
import me.ax4w.tessera.tiles.TileSpan

/** Side of a handle's touch area; small enough that the middle of a one-cell tile stays free for dragging. */
private val HANDLE_TOUCH = 32.dp

/** Side of the round arrow drawn in it. */
private val HANDLE_DOT = 22.dp

/** One edge of the frame: where its handle sits and which way dragging it grows the tile. */
private enum class Edge(val alignment: Alignment, val growX: Int, val growY: Int, val arrowTurn: Float) {
    Start(Alignment.CenterStart, -1, 0, 180f),
    End(Alignment.CenterEnd, 1, 0, 0f),
    Top(Alignment.TopCenter, 0, -1, 270f),
    Bottom(Alignment.BottomCenter, 0, 1, 90f),
}

/**
 * The outline around the selected tile with an arrow handle on each edge. Dragging a handle away from the
 * tile makes it bigger, one grid cell at a time. The outline is the space the launcher gives the tile, so a
 * widget that looks cut off inside it needs a bigger size.
 *
 * @param span the tile's current footprint.
 * @param gridColumns the widest the tile can get.
 * @param cellStep distance from one cell to the next, in pixels.
 * @param overflow the room around the tile inside its slot.
 * @param onResize called with each new footprint while a handle is dragged.
 * @param onActiveChange true while a handle is held.
 */
@Composable
internal fun ResizeFrame(
    span: TileSpan,
    gridColumns: Int,
    cellStep: Float,
    overflow: androidx.compose.ui.unit.Dp,
    onResize: (TileSpan) -> Unit,
    onActiveChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val current by rememberUpdatedState(span)
    val resize by rememberUpdatedState(onResize)
    val active by rememberUpdatedState(onActiveChange)
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    val haptics = LocalHapticFeedback.current
    Box(modifier.fillMaxSize().padding(overflow)) {
        Box(Modifier.fillMaxSize().border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp)))
        for (edge in Edge.entries) {
            Handle(
                edge,
                Modifier.pointerInput(edge, cellStep, gridColumns, direction) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        val start = current
                        var last = start
                        var total = Offset.Zero
                        active(true)
                        try {
                            while (true) {
                                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                total += change.positionChange()
                                change.consume()
                                val columns = start.columns + (total.x * direction * edge.growX / cellStep).roundToInt()
                                val rows = start.rows + (total.y * edge.growY / cellStep).roundToInt()
                                val next = TileSpan(columns.coerceIn(1, gridColumns), rows.coerceIn(1, MAX_SPAN_ROWS))
                                if (next != last) {
                                    last = next
                                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                    resize(next)
                                }
                            }
                        } finally {
                            active(false)
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun BoxScope.Handle(edge: Edge, modifier: Modifier = Modifier) {
    val half = HANDLE_TOUCH / 2
    Box(
        Modifier
            .align(edge.alignment)
            .offset(x = half * edge.growX, y = half * edge.growY)
            .size(HANDLE_TOUCH)
            .then(modifier),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(HANDLE_DOT).background(MaterialTheme.colorScheme.primary, CircleShape), contentAlignment = Alignment.Center) {
            val mirrored = LocalLayoutDirection.current == LayoutDirection.Rtl && edge.growX != 0
            Icon(
                painterResource(R.drawable.ic_tile_arrow_forward),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(16.dp).rotate(if (mirrored) 180f - edge.arrowTurn else edge.arrowTurn),
            )
        }
    }
}
