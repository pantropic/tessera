// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced

/**
 * Remembers where the open options card is, so that touches elsewhere in the list can close it.
 * The card reports itself with [trackOpenCard]; the list watches with [closeCardOnOutsideTouch].
 */
@Stable
class OpenCardTracker {
    /** Where the open card was last placed. */
    internal var card: LayoutCoordinates? = null

    /** Where the watched list was last placed; touch positions are relative to it. */
    internal var container: LayoutCoordinates? = null

    /** The card's bounds in the container's coordinates, or null if either is not laid out. */
    internal fun cardBounds(): Rect? {
        val card = card?.takeIf { it.isAttached } ?: return null
        val container = container?.takeIf { it.isAttached } ?: return null
        return container.localBoundingBoxOf(card, clipBounds = false)
    }
}

/** Marks this element as the open card for [tracker]. Apply it only to the open card. */
fun Modifier.trackOpenCard(tracker: OpenCardTracker): Modifier = onPlaced { tracker.card = it }

/**
 * Calls [onClose] when a touch starts outside the open card while [isOpen] is true.
 *
 * Touches are observed before the content sees them and are not blocked, so a drag still scrolls
 * the list and a long press still opens another card. Only a plain tap that closed the card is
 * swallowed, so it doesn't also launch the app beneath it.
 */
fun Modifier.closeCardOnOutsideTouch(
    tracker: OpenCardTracker,
    isOpen: () -> Boolean,
    onClose: () -> Unit,
): Modifier = onPlaced { tracker.container = it }.pointerInput(tracker) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (!isOpen() || tracker.cardBounds()?.contains(down.position) == true) return@awaitEachGesture
        onClose()
        swallowTap(down)
    }
}

/**
 * Consumes the up event of the gesture started by [down] if it ends as a tap, so clickables below
 * don't fire. Gives up as soon as the pointer moves past the touch slop (a scroll).
 */
private suspend fun AwaitPointerEventScope.swallowTap(down: PointerInputChange) {
    while (true) {
        val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: return
        if (change.changedToUpIgnoreConsumed()) {
            change.consume()
            return
        }
        if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) return
    }
}
