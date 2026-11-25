// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.ui.LocalPageSwipeRelay
import me.ax4w.tessera.ui.appContainer
import me.ax4w.tessera.widgets.GridDp
import me.ax4w.tessera.widgets.WidgetTouchListener

/**
 * How long a new screen configuration must hold before widget views are rebuilt for it
 * (see [WidgetContent]). Folding switches the display in steps; a view built mid-way can pick up
 * the other screen's resources.
 */
private const val CONFIG_SETTLE_MS = 300L

/**
 * The parts of a [Configuration] that a widget's layout resources can depend on: a different
 * screen (fold, rotation), density, or dark theme.
 */
private data class WidgetConfigKey(
    val screenWidthDp: Int,
    val screenHeightDp: Int,
    val smallestScreenWidthDp: Int,
    val densityDpi: Int,
    val nightMode: Int,
)

/** The [WidgetConfigKey] of this configuration. */
private fun Configuration.widgetKey() = WidgetConfigKey(
    screenWidthDp = screenWidthDp,
    screenHeightDp = screenHeightDp,
    smallestScreenWidthDp = smallestScreenWidthDp,
    densityDpi = densityDpi,
    nightMode = uiMode and Configuration.UI_MODE_NIGHT_MASK,
)

/**
 * The widget of a filled slot, drawn by the widget host's view and sized to the tile.
 *
 * The widget is told its real size in dp (from [grid] and the tile's size, so it changes when the
 * tile is resized and not on every animation frame) and lays out responsively.
 *
 * Touches: outside edit mode the widget gets them, so it stays usable, while its host view relays
 * vertical drags (which scroll the grid) to [actions] and horizontal swipes to the home pager
 * ([LocalPageSwipeRelay]); see [me.ax4w.tessera.widgets.TesseraWidgetHostView]. Long presses (which
 * pick the tile up so the same finger can drag it) are detected by [widgetLongPressDrag] on the
 * tile, not here.
 *
 * Configuration changes: the activity handles them itself (it is not recreated on a fold), and a
 * widget view never inflates its layout again on its own, so it would keep the dimensions it
 * resolved for the screen it was built on (the Clock stopwatch came out cut off on the cover
 * screen after starting unfolded). Once a new configuration has held for [CONFIG_SETTLE_MS], the
 * view is replaced by a fresh one built for it, as Launcher3 rebinds its widgets.
 *
 * In edit mode ([editing]) a transparent overlay
 * above the view takes every touch, so the tile's gestures (tap to select or leave, drag to
 * reorder) work exactly as on other tiles and the widget's own clicks are ignored.
 *
 * @param widget the filled slot.
 * @param tile the tile the slot belongs to; passed to [actions].
 * @param editing whether the grid is in edit mode.
 * @param dragging whether this tile is being dragged; the host view then leaves the finger alone.
 */
@Composable
internal fun WidgetContent(
    widget: TileKind.Widget,
    tile: StartTileUi,
    grid: GridDp,
    editing: Boolean,
    dragging: Boolean,
    actions: StartTileActions,
    modifier: Modifier = Modifier,
) {
    val appWidgetId = widget.appWidgetId ?: return
    val widgetHost = appContainer().widgetHost
    val currentTile by rememberUpdatedState(tile)
    val currentActions by rememberUpdatedState(actions)
    val currentDragging by rememberUpdatedState(dragging)
    val currentPageSwipe by rememberUpdatedState(LocalPageSwipeRelay.current)
    val relay = remember {
        object : WidgetTouchListener {
            override val relaysPageSwipes: Boolean get() = currentPageSwipe != null

            override val isTileDragging: Boolean get() = currentDragging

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
    val config = LocalConfiguration.current.widgetKey()
    var builtFor by remember { mutableStateOf(config) }
    LaunchedEffect(config) {
        if (config != builtFor) {
            delay(CONFIG_SETTLE_MS)
            builtFor = config
        }
    }
    Box(modifier.fillMaxSize()) {
        // A new id is a new widget, a settled new configuration needs new layouts: build a fresh view.
        key(appWidgetId, builtFor) {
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
