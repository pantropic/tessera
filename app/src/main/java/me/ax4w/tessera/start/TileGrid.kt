// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import me.ax4w.tessera.tiles.START_GRID_COLUMNS

/**
 * The animated on-screen bounds of one tile, in grid pixels.
 *
 * Positions and sizes are animated here rather than in the tiles themselves so the grid layout
 * can read them during layout, which moves tiles every frame without recomposing them.
 */
@Stable
internal class TileMotion(bounds: Rect) {

    /** Top-start corner of the tile. */
    val position = Animatable(bounds.topLeft, Offset.VectorConverter)

    /** Width and height of the tile. */
    val size = Animatable(bounds.size, Size.VectorConverter)
}

/**
 * Remembers a [TileMotion] that springs to [target] whenever it changes. While [dragPosition] is
 * non-null the tile follows it exactly instead; when it becomes null again the tile springs from
 * wherever it was dropped into [target].
 */
@Composable
private fun rememberTileMotion(target: Rect, dragPosition: (() -> Offset)?): TileMotion {
    val motion = remember { TileMotion(target) }
    val positionSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Offset>()
    val sizeSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Size>()
    val currentDragPosition by rememberUpdatedState(dragPosition)
    val isDragged = dragPosition != null

    LaunchedEffect(target.size) { motion.size.animateTo(target.size, sizeSpec) }
    LaunchedEffect(target.topLeft, isDragged) {
        if (isDragged) {
            snapshotFlow { currentDragPosition?.invoke() }.collect { it?.let { motion.position.snapTo(it) } }
        } else {
            motion.position.animateTo(target.topLeft, positionSpec)
        }
    }
    return motion
}

/**
 * The start screen's tile grid: a custom layout that places every tile at its packed position.
 *
 * Tiles animate to new positions and sizes with Material springs whenever the packing changes
 * (resize, reorder, pin, unpin); the dragged tile follows [dragState] instead. The layout reports
 * the full grid height, so it is meant to sit inside a vertical scroll container.
 *
 * Every tile is measured with [slotOverflow] extra room on each side, for content that overhangs
 * the tile (its edit buttons); [contentPadding] must leave at least that much room around the grid.
 *
 * @param tiles the packed tiles, in display order.
 * @param rowCount rows used by [tiles].
 * @param metrics converts grid units to pixels; must match the width left after [contentPadding].
 * @param selectedTileId tile drawn above its neighbors (the dragged tile is always on top).
 * @param tileContent draws one tile; it fills its slot, including the overflow.
 */
@Composable
internal fun TileGrid(
    tiles: List<StartTileUi>,
    rowCount: Int,
    metrics: GridMetrics,
    selectedTileId: String?,
    dragState: TileDragState,
    contentPadding: PaddingValues,
    slotOverflow: Dp,
    modifier: Modifier = Modifier,
    tileContent: @Composable (StartTileUi) -> Unit,
) {
    Layout(
        modifier = modifier,
        content = {
            for (tile in tiles) {
                key(tile.tile.id) {
                    val dragged = dragState.tileId == tile.tile.id
                    val motion = rememberTileMotion(
                        target = metrics.boundsOf(tile.placement),
                        dragPosition = if (dragged) ({ dragState.position }) else null,
                    )
                    val elevation = when {
                        dragged -> 2f
                        tile.tile.id == selectedTileId -> 1f
                        else -> 0f
                    }
                    // The layout id carries the motion to the measure and placement code below.
                    Box(Modifier.layoutId(motion).zIndex(elevation)) { tileContent(tile) }
                }
            }
        },
    ) { measurables, constraints ->
        val overflow = slotOverflow.roundToPx()
        val start = contentPadding.calculateStartPadding(layoutDirection).roundToPx()
        val top = contentPadding.calculateTopPadding().roundToPx()
        val width = start + metrics.spanExtent(START_GRID_COLUMNS).roundToInt() +
            contentPadding.calculateEndPadding(layoutDirection).roundToPx()
        val height = top + metrics.gridHeight(rowCount).roundToInt() +
            contentPadding.calculateBottomPadding().roundToPx()
        val placeables = measurables.map { measurable ->
            val motion = measurable.layoutId as TileMotion
            val size = motion.size.value
            motion to measurable.measure(
                Constraints.fixed(
                    width = size.width.roundToInt().coerceAtLeast(0) + 2 * overflow,
                    height = size.height.roundToInt().coerceAtLeast(0) + 2 * overflow,
                ),
            )
        }
        layout(constraints.constrainWidth(width), constraints.constrainHeight(height)) {
            for ((motion, placeable) in placeables) {
                val position = motion.position.value
                // placeRelative mirrors the x coordinate in RTL, so the grid starts at the start edge.
                placeable.placeRelative(
                    x = start + position.x.roundToInt() - overflow,
                    y = top + position.y.roundToInt() - overflow,
                )
            }
        }
    }
}
