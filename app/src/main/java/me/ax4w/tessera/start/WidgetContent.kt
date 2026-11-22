// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.viewinterop.AndroidView
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.ui.LocalPageSwipeRelay
import me.ax4w.tessera.ui.appContainer
import me.ax4w.tessera.widgets.GridDp
import me.ax4w.tessera.widgets.WidgetTouchListener

/**
 * The widget of a filled slot, drawn by the widget host's view and sized to the tile.
 *
 * The widget is told its real size in dp (from [grid] and the tile's size, so it changes when the
 * tile is resized and not on every animation frame) and lays out responsively.
 *
 * Touches: outside edit mode the widget gets them, so it stays usable, while its host view relays
 * long presses (which enter edit mode and pick the tile up, so the same finger can drag it),
 * vertical drags (which scroll the grid) to [actions] and horizontal swipes to the home pager
 * ([LocalPageSwipeRelay]); see [me.ax4w.tessera.widgets.TesseraWidgetHostView]. In edit mode ([editing]) a transparent overlay
 * above the view takes every touch, so the tile's gestures (tap to select or leave, drag to
 * reorder) work exactly as on other tiles and the widget's own clicks are ignored.
 *
 * @param widget the filled slot.
 * @param tile the tile the slot belongs to; passed to [actions].
 * @param editing whether the grid is in edit mode.
 */
@Composable
internal fun WidgetContent(
    widget: TileKind.Widget,
    tile: StartTileUi,
    grid: GridDp,
    editing: Boolean,
    actions: StartTileActions,
    modifier: Modifier = Modifier,
) {
    val appWidgetId = widget.appWidgetId ?: return
    val widgetHost = appContainer().widgetHost
    val currentTile by rememberUpdatedState(tile)
    val currentActions by rememberUpdatedState(actions)
    val currentPageSwipe by rememberUpdatedState(LocalPageSwipeRelay.current)
    val relay = remember {
        object : WidgetTouchListener {
            override val relaysPageSwipes: Boolean get() = currentPageSwipe != null

            // The view already gave haptic feedback for the long press, so the drag adds none.
            override fun onLongPress(grabX: Float, grabY: Float) =
                currentActions.onDragStart(currentTile, grabY, byLongPress = false)

            override fun onDrag(dx: Float, dy: Float) = currentActions.onDrag(Offset(dx, dy))

            override fun onDragEnd() = currentActions.onDragEnd()

            override fun onScrollBy(dy: Float) = currentActions.onScrollBy(dy)

            override fun onFling(velocityY: Float) = currentActions.onFling(velocityY)

            override fun onPageSwipeBy(dx: Float) {
                currentPageSwipe?.swipeBy(dx)
            }

            override fun onPageSwipeFling(velocityX: Float) {
                currentPageSwipe?.fling(velocityX)
            }
        }
    }
    val widthDp = grid.widthOf(tile.tile.size)
    val heightDp = grid.heightOf(tile.tile.size)
    Box(modifier.fillMaxSize()) {
        // A new id is a new widget: build a fresh view for it.
        key(appWidgetId) {
            AndroidView(
                factory = { context -> widgetHost.createView(context, appWidgetId) },
                modifier = Modifier.fillMaxSize().then(if (editing) Modifier.clearAndSetSemantics {} else Modifier),
                update = { view ->
                    view.touchListener = relay
                    view.setSizeDp(widthDp, heightDp)
                },
            )
        }
        if (editing) {
            // Sits above the view in z-order, so hit testing stops here; the touches still reach
            // the tile's own gesture detector on the parent.
            Box(Modifier.fillMaxSize().pointerInput(Unit) {})
        }
    }
}
