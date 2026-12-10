// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import me.ax4w.tessera.tiles.TileKind

/** How much larger than in its row the icon is while it is dragged. */
private const val DRAGGED_ICON_SCALE = 1.25f

/**
 * A row being dragged out of the app list onto the start grid beside it (an unfolded screen).
 *
 * Long-pressing a row opens its card as always and arms the row ([arm]); moving the finger on from
 * there starts the drag ([dragOutOfList]). The start grid takes the drag over and draws the tile once
 * it is over the grid; until then the list draws the row's icon under the finger ([DraggedRowIcon]).
 */
@Stable
internal class ListDragOut {

    /** The row long-pressed by the finger that is down now, which moving the finger drags out. */
    var armed: ListEntry? = null
        private set

    /** The row being dragged out, or null. */
    var entry: ListEntry? by mutableStateOf(null)
        private set

    /** Where the finger is, in the list's own pixels, while [entry] is dragged. */
    var finger: Offset by mutableStateOf(Offset.Zero)
        private set

    /** The list's top-left corner in root pixels, so the grid learns where the finger is. */
    var origin: Offset = Offset.Zero

    /** [entry] was long-pressed by the finger that is down now. */
    fun arm(entry: ListEntry) {
        armed = entry
    }

    /** The armed row is being dragged out, the finger now at [position] (list pixels). */
    fun begin(position: Offset) {
        entry = armed
        finger = position
    }

    /** The finger moved to [position] (list pixels). */
    fun moveTo(position: Offset) {
        finger = position
    }

    /** The finger lifted: nothing is armed or dragged anymore. */
    fun end() {
        armed = null
        entry = null
    }
}

/**
 * Lets a long-pressed row of this list be dragged out onto the start grid: once the row is armed
 * ([ListDragOut.arm]), a move of the finger beyond the touch slop calls [onDragOut] with the row's
 * tile kind and the finger's root position. If that starts the drag, [drag] follows the finger until
 * it lifts; the grid's side carries and drops the tile. Watches in the
 * [PointerEventPass.Initial] pass, before the rows and the scrolling list, and consumes only the
 * move that starts the drag, so the list does not scroll; a null [onDragOut] turns it off.
 */
internal fun Modifier.dragOutOfList(drag: ListDragOut, onDragOut: ((TileKind, Offset) -> Boolean)?): Modifier =
    if (onDragOut == null) {
        this
    } else {
        onGloballyPositioned { drag.origin = it.positionInRoot() }.pointerInput(drag, onDragOut) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                drag.end()
                var last = down.position
                // Where the finger was when the long press armed the row; moves are measured from there.
                var armedAt: Offset? = null
                while (true) {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
                    if (change == null || !change.pressed) break
                    val previous = last
                    last = change.position
                    val entry = drag.armed ?: continue
                    val start = armedAt ?: previous.also { armedAt = it }
                    if ((change.position - start).getDistance() < viewConfiguration.touchSlop) continue
                    if (!onDragOut(entry.tileKind, drag.origin + change.position)) break
                    change.consume()
                    drag.begin(change.position)
                    // The grid's side consumes the finger from now on; its position is still reported.
                    while (true) {
                        val moved = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
                        if (moved == null || !moved.pressed) break
                        drag.moveTo(moved.position)
                    }
                    break
                }
                drag.end()
            }
        }
    }

/**
 * The dragged row's icon under the finger, drawn over the list while the finger is over it; over
 * the grid the grid draws the tile instead. Meant to fill the list, on top of everything else.
 */
@Composable
internal fun DraggedRowIcon(drag: ListDragOut, modifier: Modifier = Modifier) {
    val entry = drag.entry ?: return
    Box(
        modifier
            .layout { measurable, constraints ->
                val icon = measurable.measure(Constraints())
                layout(constraints.maxWidth, constraints.maxHeight) {
                    val finger = drag.finger
                    if (finger.x in 0f..constraints.maxWidth.toFloat()) {
                        icon.place(IntOffset((finger.x - icon.width / 2f).roundToInt(), (finger.y - icon.height / 2f).roundToInt()))
                    }
                }
            }
            .graphicsLayer {
                scaleX = DRAGGED_ICON_SCALE
                scaleY = DRAGGED_ICON_SCALE
            },
    ) {
        EntryIcon(entry)
    }
}
