// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.launch
import me.ax4w.tessera.R
import me.ax4w.tessera.tiles.TileColors
import me.ax4w.tessera.tiles.TileShape
import me.ax4w.tessera.tiles.allowedShapes
import me.ax4w.tessera.tiles.colors
import me.ax4w.tessera.tiles.isSquare

/**
 * A modal bottom sheet with a grid of the shapes [tile] may use at its current size, each drawn in
 * the tile's colors and at its aspect ratio, the current one marked as selected.
 *
 * Picking a shape calls [onPick] right away, so the tile starts morphing while the sheet slides
 * away, then [onDismiss] once the sheet is hidden.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TileShapePicker(tile: StartTileUi, onPick: (TileShape) -> Unit, onDismiss: () -> Unit) {
    // Hidden and expanded only: the grid is short, a half-open state would just hide shapes.
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val scope = rememberCoroutineScope()
    val size = tile.tile.size
    val colors = tile.colorRole.colors()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Text(
            text = stringResource(R.string.start_shape_picker_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier
                .padding(horizontal = StartDimens.ShapePreviewSpacing)
                .semantics { heading() },
        )
        LazyVerticalGrid(
            columns = GridCells.Adaptive(
                if (tile.tile.isSquare) StartDimens.ShapePreviewMinSize else StartDimens.WideShapePreviewMinSize,
            ),
            modifier = Modifier.selectableGroup(),
            contentPadding = PaddingValues(StartDimens.ShapePreviewSpacing),
            horizontalArrangement = Arrangement.spacedBy(StartDimens.ShapePreviewSpacing),
            verticalArrangement = Arrangement.spacedBy(StartDimens.ShapePreviewSpacing),
        ) {
            items(allowedShapes(tile.tile)) { shape ->
                ShapeOption(
                    geometry = TileShapeGeometry.of(shape, size, tile.tile.aspectRatio),
                    label = stringResource(shape.labelRes),
                    aspectRatio = tile.tile.aspectRatio,
                    colors = colors,
                    selected = shape == tile.shape,
                    onClick = {
                        onPick(shape)
                        scope.launch { sheetState.hide() }.invokeOnCompletion {
                            if (!sheetState.isVisible) onDismiss()
                        }
                    },
                )
            }
        }
    }
}

/**
 * One choice in the shape picker: the shape filled with the tile's container color, with a ring
 * and a check mark when [selected]. Announced by [label] as a radio button.
 *
 * Tile container colors are light tonal colors that nearly vanish on the sheet's surface, so each
 * preview sits on a `surfaceContainerHighest` cell (one step darker than the sheet in light and
 * dark theme) and carries a thin `outlineVariant` outline. Both are theme roles, so contrast holds
 * in either theme; the selection ring stays `primary`.
 */
@Composable
private fun ShapeOption(
    geometry: TileShapeGeometry,
    label: String,
    aspectRatio: Float,
    colors: TileColors,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val ring = if (selected) {
        Modifier.border(StartDimens.ShapeSelectionRing, MaterialTheme.colorScheme.primary, geometry.shape)
    } else {
        Modifier
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(StartDimens.ShapeCellRadius))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = label }
            .padding(StartDimens.ShapeCellPadding),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(aspectRatio)
                .then(ring)
                .padding(StartDimens.ShapeSelectionRing + StartDimens.ShapeSelectionGap)
                .clip(geometry.shape)
                .background(colors.container)
                .border(StartDimens.ShapeOutline, MaterialTheme.colorScheme.outlineVariant, geometry.shape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(
                    painter = painterResource(R.drawable.ic_tile_check),
                    contentDescription = null,
                    tint = colors.content,
                    modifier = Modifier.size(StartDimens.ShapeCheckSize),
                )
            }
        }
    }
}
