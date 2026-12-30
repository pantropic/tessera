// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import kotlin.math.roundToInt
import me.ax4w.tessera.R
import me.ax4w.tessera.tiles.TileKind

/**
 * The floating toolbar of edit mode, at the bottom of the start screen: what can be done with the selected
 * [tile]. Resize, Shape and Unpin are buttons; the rest ([tileMenuItems]) is behind a "Tile options" button.
 * A widget slot has "Choose widget" and an app in an open folder "Remove from folder" in the Shape button's
 * place, as neither has a shape of its own. One toolbar for all tiles, rather than buttons on the tile, so
 * the buttons have the same size and place however small the tile is, and stay put while it is resized.
 *
 * @param tile the selected tile, or null while none is; the toolbar then slides out.
 * @param visible whether the toolbar shows while a tile is selected; false while the tile is dragged.
 * @param canChooseShortcuts whether the tile offers "Choose shortcuts": a large app tile whose app has some.
 * @param actions runs what is tapped.
 */
@Composable
internal fun TileToolbar(
    tile: StartTileUi?,
    visible: Boolean,
    canChooseShortcuts: Boolean,
    actions: StartTileActions,
    modifier: Modifier = Modifier,
) {
    // The last selected tile, for the buttons of a toolbar that is on its way out.
    val lastTile = remember { arrayOfNulls<StartTileUi>(1) }
    if (tile != null) lastTile[0] = tile
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible = visible && tile != null,
        modifier = modifier,
        enter = slideInVertically(motion.defaultSpatialSpec()) { it } + fadeIn(motion.defaultEffectsSpec()),
        exit = slideOutVertically(motion.fastSpatialSpec()) { it } + fadeOut(motion.fastEffectsSpec()),
    ) {
        lastTile[0]?.let { ToolbarContent(it, canChooseShortcuts, actions) }
    }
}

/** The toolbar's surface and buttons for [tile]. */
@Composable
private fun ToolbarContent(tile: StartTileUi, canChooseShortcuts: Boolean, actions: StartTileActions) {
    Surface(
        // A tap between the buttons must not reach the empty space behind, which would leave edit mode.
        modifier = Modifier.padding(StartDimens.ToolbarMargin).pointerInput(Unit) { detectTapGestures {} },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = StartDimens.SelectedElevation,
    ) {
        Row(Modifier.padding(StartDimens.ToolbarPadding)) {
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
            }
            val items = tileMenuItems(tile, canChooseShortcuts, actions)
            if (items.isNotEmpty()) TileMenuButton(tile, items)
        }
    }
}

/** A toolbar button showing [icon], which screen readers call [label]. */
@Composable
private fun ToolbarButton(@DrawableRes icon: Int, @StringRes label: Int, onClick: () -> Unit) {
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
 * Scrolls the selected tile out from behind the [TileToolbar], after it was selected, resized or dropped.
 * Never scrolls while it is dragged ([bounds] is null then).
 *
 * @param bounds top and bottom edge of the selected tile in the scrolling content, in pixels; null for none.
 * @param safeTop height covered by the status bar, in pixels.
 * @param coveredBottom height covered by the navigation bar and the toolbar, in pixels.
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
        // The room for the toolbar and a resized tile's new rows are part of the content only after the next layout.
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
