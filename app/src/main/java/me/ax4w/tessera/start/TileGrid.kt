// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import me.ax4w.tessera.motion.ExpressiveEffect
import me.ax4w.tessera.motion.expressiveIntensity
import me.ax4w.tessera.motion.folderSpring
import me.ax4w.tessera.motion.springOr
import me.ax4w.tessera.tiles.START_GRID_COLUMNS

/** Height a closed panel has shrunk to, as a fraction of its open height. */
private const val PANEL_MIN_SCALE = 0.85f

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
 * Remembers a [TileMotion] that springs to [target] whenever it changes, moving with [positionSpec]
 * and resizing with [sizeSpec]. While [dragPosition] is non-null the tile follows it exactly instead;
 * when it becomes null again the tile springs from wherever it was dropped into [target]. A tile that
 * joins the grid while dragged (carried over from the other grid of an unfolded screen) starts under
 * the finger.
 *
 * Only edits spring. New [metrics] (folding, turning, another tile spacing) start the motion over at
 * the new target: every tile would move at once, and a widget would be laid out for the sizes it
 * passes through and could keep a layout for one of them.
 */
@Composable
private fun rememberTileMotion(
    target: Rect,
    dragPosition: (() -> Offset)?,
    metrics: GridMetrics,
    positionSpec: FiniteAnimationSpec<Offset>,
    sizeSpec: FiniteAnimationSpec<Size>,
): TileMotion {
    val motion = remember(metrics) { TileMotion(dragPosition?.let { Rect(it(), target.size) } ?: target) }
    val currentDragPosition by rememberUpdatedState(dragPosition)
    val isDragged = dragPosition != null

    LaunchedEffect(motion, target.size) { motion.size.animateTo(target.size, sizeSpec) }
    LaunchedEffect(motion, target.topLeft, isDragged) {
        if (isDragged) {
            snapshotFlow { currentDragPosition?.invoke() }.collect { it?.let { motion.position.snapTo(it) } }
        } else {
            motion.position.animateTo(target.topLeft, positionSpec)
        }
    }
    return motion
}

/**
 * An open folder's panel as the grid lays it out.
 *
 * @property plan where the panel goes and how far it pushes the tiles below it.
 * @property content draws the panel; it fills the full grid width and [PanelPlan.height].
 */
internal class PanelSlot(val plan: PanelPlan, val content: @Composable () -> Unit)

/** Layout id of the panel among the tiles. */
private object PanelPart

/**
 * Layout id of one of a tile's two slot parts: the tile itself, or its [overlay] (the notification
 * badge), which hangs over the tile's edge and so must be drawn above every tile. Both follow the
 * tile's [motion].
 */
private class SlotPart(val motion: TileMotion, val overlay: Boolean)

/**
 * The modifiers [TileGrid] hands each tile so its two parts take part in the grid's layout and
 * stacking: [body] for the tile, [overlay] for what hangs over it. Both parts must fill the slot.
 */
internal class SlotModifiers(val body: Modifier, val overlay: Modifier)

/** Stacking order of the tiles' overlays: above plain and selected tiles, below the dragged one. */
private const val OVERLAY_Z = 1.5f

/**
 * Keeps the last panel while it animates away: the grid learns that a panel closed in the same
 * frame, but the panel should still be drawn (and shrink) until the spring settles.
 */
@Stable
private class PanelRetainer {
    /** The panel most recently given to the grid. */
    var slot: PanelSlot? = null

    /** Whether the panel is still on screen, open or animating. */
    var alive by mutableStateOf(false)
}

/**
 * The start screen's tile grid: a custom layout that places every tile at its packed position.
 *
 * Tiles animate to new positions and sizes with Material springs whenever the packing changes
 * (resize, reorder, pin, unpin); the dragged tile follows [dragState] instead. The layout reports
 * the full grid height, so it is meant to sit inside a vertical scroll container.
 *
 * An open folder's [panel] is inserted below the folder's row: tiles not entirely above
 * [PanelPlan.insertionRow] spring down by [PanelPlan.shift], and the panel itself grows in (and out again after it
 * closes) with the same kind of spring.
 *
 * Under expressive motion the springs bounce: moves and resizes with [ExpressiveEffect.Tiles], an
 * opening panel and the tiles it pushes down with [ExpressiveEffect.Folders].
 *
 * Every tile is measured with [slotOverflow] extra room on each side, for content that overhangs
 * the tile (its edit buttons); [contentPadding] must leave at least that much room around the grid.
 *
 * @param tiles the packed tiles, in display order.
 * @param rowCount rows used by [tiles].
 * @param metrics converts grid units to pixels; must match the width left after [contentPadding].
 * @param selectedTileId tile drawn above its neighbors (the dragged tile is always on top).
 * @param panel the open folder's panel, or null.
 * @param tileContent draws one tile into the grid with the given [SlotModifiers]: it emits the tile
 *   (with `body`) and, if it has one, an overlay (with `overlay`), each filling the slot,
 *   including the overflow.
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
    panel: PanelSlot? = null,
    tileContent: @Composable (StartTileUi, SlotModifiers) -> Unit,
) {
    val progress = remember { Animatable(if (panel != null) 1f else 0f) }
    val retainer = remember { PanelRetainer() }
    if (panel != null) retainer.slot = panel
    val scheme = MaterialTheme.motionScheme
    val panelSpec = scheme.defaultSpatialSpec<Float>()
    // Expressive motion: a panel springs open past its height and settles back in one quick bounce,
    // and the tiles it pushes down move with it; closing stays calm. Other moves bounce with the
    // Tiles effect.
    val folderBounce = expressiveIntensity(ExpressiveEffect.Folders)
    val tileBounce = expressiveIntensity(ExpressiveEffect.Tiles)
    val panelKey = panel?.plan?.anchorTileId
    val lastPanelKey = remember { arrayOfNulls<String>(1) }
    val opening = panelKey != null && panelKey != lastPanelKey[0]
    SideEffect { lastPanelKey[0] = panelKey }
    val tileMoveSpec = tileBounce.springOr(scheme.defaultSpatialSpec<Offset>())
    val moveSpec = folderBounce?.takeIf { opening }?.folderSpring() ?: tileMoveSpec
    val sizeSpec = tileBounce.springOr(scheme.defaultSpatialSpec<Size>())
    LaunchedEffect(panel != null) {
        if (panel != null) {
            retainer.alive = true
            progress.animateTo(1f, folderBounce?.folderSpring() ?: panelSpec)
        } else {
            progress.animateTo(0f, panelSpec)
            retainer.alive = false
            retainer.slot = null
        }
    }
    val shownPanel = panel ?: retainer.slot.takeIf { retainer.alive }
    Layout(
        modifier = modifier,
        content = {
            for (tile in tiles) {
                key(tile.tile.id) {
                    val dragged = dragState.tileId == tile.tile.id
                    val motion = rememberTileMotion(
                        target = metrics.boundsOf(tile.placement).translate(0f, panel?.plan?.shiftOf(tile.placement) ?: 0f),
                        dragPosition = if (dragged) ({ dragState.position }) else null,
                        metrics = metrics,
                        positionSpec = moveSpec,
                        sizeSpec = sizeSpec,
                    )
                    val elevation = when {
                        dragged -> 2f
                        tile.tile.id == selectedTileId -> 1f
                        else -> 0f
                    }
                    // The layout ids carry the motion to the measure and placement code below.
                    tileContent(
                        tile,
                        SlotModifiers(
                            body = Modifier.layoutId(SlotPart(motion, overlay = false)).zIndex(elevation),
                            overlay = Modifier.layoutId(SlotPart(motion, overlay = true)).zIndex(OVERLAY_Z),
                        ),
                    )
                }
            }
            if (shownPanel != null) {
                Box(
                    Modifier
                        .layoutId(PanelPart)
                        .graphicsLayer {
                            alpha = progress.value.coerceIn(0f, 1f)
                            // Past 1 while a bouncy opening overshoots: the card stretches a little taller.
                            scaleY = PANEL_MIN_SCALE + (1f - PANEL_MIN_SCALE) * progress.value
                            transformOrigin = TransformOrigin(0.5f, 0f)
                        },
                ) { shownPanel.content() }
            }
        },
    ) { measurables, constraints ->
        val overflow = slotOverflow.roundToPx()
        val start = contentPadding.calculateStartPadding(layoutDirection).roundToPx()
        val top = contentPadding.calculateTopPadding().roundToPx()
        val width = start + metrics.spanExtent(START_GRID_COLUMNS).roundToInt() +
            contentPadding.calculateEndPadding(layoutDirection).roundToPx()
        val panelPlan = shownPanel?.plan
        val panelShift = (panelPlan?.shift ?: 0f) * progress.value
        val height = top + (metrics.gridHeight(rowCount) + panelShift).roundToInt() +
            contentPadding.calculateBottomPadding().roundToPx()
        // The panel part exists only while a panel is shown, so it always comes with its plan.
        val panelMeasurable = measurables.firstOrNull { it.layoutId === PanelPart }
        val panelPlaceable = panelPlan?.let { plan ->
            panelMeasurable?.measure(Constraints.fixed(width, plan.height.roundToInt().coerceAtLeast(0)))
        }
        val placeables = measurables.filter { it !== panelMeasurable }.map { measurable ->
            val motion = (measurable.layoutId as SlotPart).motion
            val size = motion.size.value
            motion to measurable.measure(
                Constraints.fixed(
                    width = size.width.roundToInt().coerceAtLeast(0) + 2 * overflow,
                    height = size.height.roundToInt().coerceAtLeast(0) + 2 * overflow,
                ),
            )
        }
        layout(constraints.constrainWidth(width), constraints.constrainHeight(height)) {
            // The panel sits where the row after the folder's would start; placeRelative mirrors it in RTL.
            if (panelPlan != null) panelPlaceable?.placeRelative(0, top + metrics.cellOffset(panelPlan.insertionRow).roundToInt())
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
