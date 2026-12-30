// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.round
import kotlin.math.roundToInt
import me.ax4w.tessera.R
import me.ax4w.tessera.tiles.TileKind

/**
 * The floating toolbar of edit mode, beside the selected [tile] where the thumb reaches it best
 * ([toolbarSpot]). Resize, Shape, Color and Unpin are buttons; the rest ([tileMenuItems]) is behind a "Tile
 * options" button. A widget slot has "Choose widget" and no color, and an app in an open folder "Remove from
 * folder" in the Shape button's place, as neither has a shape of its own. The buttons keep their size however
 * small the tile is.
 *
 * @param tile the selected tile, or null while none is; the toolbar then fades out.
 * @param visible whether the toolbar shows while a tile is selected; false while the tile is dragged.
 * @param canChooseShortcuts whether the tile offers "Choose shortcuts": a large app tile whose app has some.
 * @param ownColors the user's own colors, offered for the tile.
 * @param actions runs what is tapped.
 * @param bounds the tile's place in the scrolling content, in pixels; null while none is selected.
 * @param scroll how far the content is scrolled; read while placing, so scrolling doesn't recompose.
 * @param safeTop height covered at the top of the screen.
 * @param safeBottom height covered at the bottom.
 */
@Composable
internal fun TileToolbar(
    tile: StartTileUi?,
    visible: Boolean,
    canChooseShortcuts: Boolean,
    ownColors: List<Int>,
    actions: StartTileActions,
    bounds: Rect?,
    scroll: () -> Int,
    safeTop: Dp,
    safeBottom: Dp,
    modifier: Modifier = Modifier,
) {
    // The last selected tile and its place, for a toolbar that is on its way out.
    val last = remember { arrayOfNulls<Pair<StartTileUi, Rect>>(1) }
    if (tile != null && bounds != null) last[0] = tile to bounds
    val (shownTile, place) = last[0] ?: return
    val motion = MaterialTheme.motionScheme
    var upright by remember { mutableStateOf(false) }
    Layout(
        content = {
            AnimatedVisibility(
                visible = visible && tile != null,
                enter = fadeIn(motion.defaultEffectsSpec()) + scaleIn(motion.defaultEffectsSpec(), initialScale = 0.9f),
                exit = fadeOut(motion.fastEffectsSpec()),
            ) {
                ToolbarContent(shownTile, upright, canChooseShortcuts, ownColors, actions)
            }
        },
        modifier = modifier.fillMaxSize(),
    ) { measurables, constraints ->
        val margin = StartDimens.ToolbarMargin.toPx()
        val toolbars = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        layout(constraints.maxWidth, constraints.maxHeight) {
            for (toolbar in toolbars) {
                // Nothing to place while it is hidden, so scrolling the tiles costs nothing here.
                if (toolbar.width == 0) continue
                val spot = toolbarSpot(
                    tile = place.translate(0f, -scroll().toFloat()),
                    length = maxOf(toolbar.width, toolbar.height).toFloat(),
                    thickness = minOf(toolbar.width, toolbar.height).toFloat(),
                    gap = StartDimens.ToolbarGap.toPx(),
                    safe = Rect(
                        left = margin,
                        top = safeTop.toPx() + margin,
                        right = constraints.maxWidth - margin,
                        bottom = constraints.maxHeight - safeBottom.toPx() - margin,
                    ),
                )
                // Turning takes a recomposition; until then it would stick out, so it sits out that frame.
                if (spot.upright == upright) toolbar.placeRelative(spot.topStart.round()) else upright = spot.upright
            }
        }
    }
}

/** The toolbar's surface and buttons for [tile], in a column if [upright]. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ToolbarContent(
    tile: StartTileUi,
    upright: Boolean,
    canChooseShortcuts: Boolean,
    ownColors: List<Int>,
    actions: StartTileActions,
) {
    Surface(
        // A tap between the buttons must not reach the empty space behind, which would leave edit mode.
        modifier = Modifier.pointerInput(Unit) { detectTapGestures {} },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = StartDimens.SelectedElevation,
    ) {
        FlowRow(Modifier.padding(StartDimens.ToolbarPadding), maxItemsInEachRow = if (upright) 1 else Int.MAX_VALUE) {
            if (tile.canResize) ToolbarButton(R.drawable.ic_tile_resize, R.string.start_action_resize) { actions.onResize(tile) }
            when {
                tile.widgetSlot != null ->
                    ToolbarButton(R.drawable.ic_tile_widget, R.string.widget_action_choose) { actions.onChooseWidget(tile) }
                tile.parentFolderId != null ->
                    ToolbarButton(R.drawable.ic_tile_folder_remove, R.string.folder_action_remove) { actions.onRemoveFromFolder(tile) }
                else -> ToolbarButton(R.drawable.ic_tile_shape, R.string.start_action_change_shape) { actions.onChangeShape(tile) }
            }
            if (tile.widgetSlot != null) {
                ToolbarButton(R.drawable.ic_applist_close, R.string.widget_action_remove) { actions.onUnpin(tile) }
            } else {
                ToolbarButton(R.drawable.ic_applist_pin_off, R.string.start_action_unpin) { actions.onUnpin(tile) }
                TileColorButton(tile, ownColors, onChoose = { actions.onChooseColor(tile, it) })
            }
            val items = tileMenuItems(tile, canChooseShortcuts, actions)
            if (items.isNotEmpty()) TileMenuButton(tile, items)
        }
    }
}

/** A toolbar button showing [icon], which screen readers call [label]. */
@Composable
internal fun ToolbarButton(@DrawableRes icon: Int, @StringRes label: Int, onClick: () -> Unit) {
    IconButton(onClick = onClick) { Icon(painterResource(icon), contentDescription = stringResource(label)) }
}

/** The button that opens [tile]'s menu of further [items]. Every item closes the menu first. */
@Composable
private fun TileMenuButton(tile: StartTileUi, items: List<TileMenuItem>) {
    var open by remember(tile.tile.id) { mutableStateOf(false) }
    Box {
        ToolbarButton(
            icon = R.drawable.ic_tile_more,
            label = if (tile.folder != null) R.string.folder_action_more else R.string.start_action_tile_options,
            onClick = { open = true },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            for (item in items) {
                DropdownMenuItem(
                    text = { Text(item.label) },
                    onClick = {
                        open = false
                        item.onClick()
                    },
                )
            }
        }
    }
}

/** One entry of a tile's menu ([TileMenuButton]). */
private class TileMenuItem(val label: String, val onClick: () -> Unit)

/**
 * What the selected [tile]'s menu offers, or nothing if it has no menu: Rename and Ungroup for
 * a folder; for an app tile (also inside a folder) Rename, "Add to folder" on the grid, "Choose shortcuts" if it can, the
 * photo switch of a gallery app and the clock switch of a clock app; "Add to folder" for a pinned
 * shortcut on the grid.
 */
@Composable
private fun tileMenuItems(tile: StartTileUi, canChooseShortcuts: Boolean, actions: StartTileActions): List<TileMenuItem> {
    val addToFolder = TileMenuItem(stringResource(R.string.folder_action_add)) {
        actions.onAddToFolder(tile)
    }.takeIf { tile.canAddToFolder }
    return when {
        tile.folder != null -> listOf(
            TileMenuItem(stringResource(R.string.folder_action_rename)) { actions.onRename(tile) },
            TileMenuItem(stringResource(R.string.folder_action_ungroup)) { actions.onUngroup(tile) },
        )
        tile.tile.kind is TileKind.App -> listOfNotNull(
            TileMenuItem(stringResource(R.string.applist_rename)) { actions.onRename(tile) },
            addToFolder,
            TileMenuItem(stringResource(R.string.start_action_choose_shortcuts)) { actions.onChooseShortcuts(tile) }
                .takeIf { canChooseShortcuts },
            tile.slideshowChoice?.let { on ->
                TileMenuItem(stringResource(if (on) R.string.photos_action_turn_off else R.string.photos_action_turn_on)) {
                    actions.onTogglePhotos(tile)
                }
            },
            tile.clockChoice?.let { on ->
                TileMenuItem(stringResource(if (on) R.string.clock_action_turn_off else R.string.clock_action_turn_on)) {
                    actions.onToggleClock(tile)
                }
            },
        )
        else -> listOfNotNull(addToFolder)
    }
}

/**
 * Scrolls the selected tile fully into view, after it was selected, resized or dropped.
 * Never scrolls while it is dragged ([bounds] is null then).
 *
 * @param bounds top and bottom edge of the selected tile in the scrolling content, in pixels; null for none.
 * @param safeTop height covered by the status bar, in pixels.
 * @param coveredBottom height covered at the bottom of the screen, in pixels.
 */
@Composable
internal fun RevealSelectedTileEffect(
    bounds: ClosedFloatingPointRange<Float>?,
    scrollState: ScrollState,
    safeTop: Float,
    coveredBottom: Float,
) {
    LaunchedEffect(bounds, safeTop, coveredBottom) {
        if (bounds == null) return@LaunchedEffect
        // A resized tile's new rows are part of the content only after the next layout.
        repeat(2) { withFrameNanos {} }
        val by = scrollToReveal(
            top = bounds.start,
            bottom = bounds.endInclusive,
            scroll = scrollState.value.toFloat(),
            viewportBottom = scrollState.viewportSize - coveredBottom,
            safeTop = safeTop,
            margin = 0f,
        )
        if (by > 0f) scrollState.animateScrollTo((scrollState.value + by).roundToInt())
    }
}
