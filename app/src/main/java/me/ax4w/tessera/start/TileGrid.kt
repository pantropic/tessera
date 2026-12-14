// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.structuralEqualityPolicy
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
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.collectLatest
import me.ax4w.tessera.motion.ExpressiveEffect
import me.ax4w.tessera.motion.expressiveIntensity
import me.ax4w.tessera.motion.folderSpring
import me.ax4w.tessera.motion.springOr
import me.ax4w.tessera.tiles.START_GRID_COLUMNS
import me.ax4w.tessera.tiles.TileShape
import me.ax4w.tessera.tiles.clampDropCell
import me.ax4w.tessera.tiles.lastDropRow

/** Height a closed panel has shrunk to, as a fraction of its open height. */
private const val PANEL_MIN_SCALE = 0.85f

/** A contrasting inner edge keeps the outline visible over both light and dark wallpaper. */
private val DROP_OUTLINE_BACKING_WIDTH = 3.dp

/** Width of the outer stroke on the same tile shape. */
private val DROP_OUTLINE_WIDTH = 2.dp

/**
 * The animated on-screen bounds of one tile, in grid pixels.
 *
 * Positions and sizes are animated here rather than in the tiles themselves so the grid layout
 * can read them during layout, which moves tiles every frame without recomposing them.
 */
@Stable
private class TileMotion(bounds: Rect) {

    /** Top-start corner of the tile. */
    val position = Animatable(bounds.topLeft, Offset.VectorConverter)

    /** Width and height of the tile. */
    val size = Animatable(bounds.size, Size.VectorConverter)

    /** Last release already handed off to the position spring. */
    var animatedDrop by mutableStateOf<TileDrop?>(null)
}

/**
 * Remembers a [TileMotion] that springs to [target] whenever it changes, moving with [positionSpec]
 * and resizing with [sizeSpec]. The grid uses a layer for pointer motion while [isDragged]. On
 * release, the spring starts at the pointer position saved in [drop].
 */
@Composable
private fun rememberTileMotion(
    target: Rect,
    isDragged: Boolean,
    drop: TileDrop?,
    positionSpec: FiniteAnimationSpec<Offset>,
    sizeSpec: FiniteAnimationSpec<Size>,
): TileMotion {
    val motion = remember { TileMotion(target) }
    LaunchedEffect(target.size) { motion.size.animateTo(target.size, sizeSpec) }
    LaunchedEffect(target.topLeft, isDragged, drop) {
        if (isDragged) return@LaunchedEffect
        if (drop != null && motion.animatedDrop !== drop) {
            motion.position.snapTo(drop.position)
            motion.animatedDrop = drop
        }
        motion.position.animateTo(target.topLeft, positionSpec)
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

/** Layout id of the controls below the Start grid. */
private object GridFooterPart

/**
 * Layout id of one of a tile's two slot parts: the tile itself, or its [overlay] (the notification
 * badge), which hangs over the tile's edge and so must be drawn above every tile. Both follow the
 * tile's [motion]. [dragged] puts the slot on the pointer layer, and [drop] bridges the frame
 * before the spring picks up that layer's final position.
 */
private class SlotPart(val motion: TileMotion, val dragged: Boolean, val drop: TileDrop?)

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
 * The Start grid uses saved cells where available. Folder panels use automatic packing.
 *
 * Tiles animate to new positions and sizes with Material springs when the layout changes
 * (resize, reorder, pin, unpin); the dragged tile follows [dragState] instead. The layout reports
 * the full grid height including an optional [footer], so it sits inside a vertical scroll container.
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
 * @param tiles the tiles with their grid positions.
 * @param rowCount rows used by [tiles].
 * @param metrics converts grid units to pixels; must match the width left after [contentPadding].
 * @param selectedTileId tile drawn above its neighbors (the dragged tile is always on top).
 * @param panel the open folder's panel, or null.
 * @param showDropTarget whether to outline a drop cell on the Start grid.
 * @param footer the end-aligned controls below the grid, which follow height changes with a spring.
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
    showDropTarget: Boolean = false,
    footer: (@Composable () -> Unit)? = null,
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
    val draggedId = dragState.tileId
    val lastDrop = dragState.lastDrop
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
    val draggedTile = if (showDropTarget && draggedId != null) {
        tiles.firstOrNull { it.tile.id == draggedId }?.placement
    } else {
        null
    }
    val lastRow = if (draggedTile != null) tiles.map { it.placement }.lastDropRow(draggedTile.tile.id) else 0
    val dropCell = draggedTile?.let { placement ->
        remember(placement, lastRow, metrics, dragState) {
            derivedStateOf(structuralEqualityPolicy()) {
                placement.clampDropCell(metrics.nearestCell(dragState.dropPosition), lastRow)
            }
        }
    }
    // Reserve room once at the start of the drag so targeting the last row never resizes the grid.
    val layoutRows = draggedTile?.let { maxOf(rowCount, lastRow + it.rowSpan) } ?: rowCount
    val gridHeight = metrics.gridHeight(layoutRows)
    val animatedGridHeight = if (footer != null) {
        val footerMotion = remember { Animatable(metrics.gridHeight(rowCount)) }
        val footerSpec = scheme.fastSpatialSpec<Float>()
        val draggedRows = draggedTile?.rowSpan ?: 0
        LaunchedEffect(metrics, rowCount, draggedRows, dropCell, footerSpec) {
            snapshotFlow {
                // A vacant row is reserved for scrolling, but the buttons only move when the
                // current outline actually extends beyond the committed tiles.
                val dropEnd = dropCell?.let { it.value.row + draggedRows } ?: 0
                metrics.gridHeight(maxOf(rowCount, dropEnd))
            }.collectLatest { footerMotion.animateTo(it, footerSpec) }
        }
        footerMotion
    } else {
        null
    }
    val outlines = if (showDropTarget) rememberGridDropOutlines(draggedTile?.tile?.size) { dropCell?.value } else emptyList()
    val colors = MaterialTheme.colorScheme
    Layout(
        modifier = modifier,
        content = {
            for (tile in tiles) {
                key(tile.tile.id) {
                    val dragged = draggedId == tile.tile.id
                    val drop = lastDrop?.takeIf { it.tileId == tile.tile.id }
                    val motion = rememberTileMotion(
                        target = metrics.boundsOf(tile.placement).translate(0f, panel?.plan?.shiftOf(tile.placement) ?: 0f),
                        isDragged = dragged,
                        drop = drop,
                        positionSpec = moveSpec,
                        sizeSpec = sizeSpec,
                    )
                    val elevation = when {
                        dragged -> 2f
                        tile.tile.id == selectedTileId -> 1f
                        else -> 0f
                    }
                    // The layout ids carry the motion to the measure and placement code below.
                    val slot = remember(motion, dragged, drop, elevation) {
                        val part = SlotPart(motion, dragged, drop)
                        SlotModifiers(
                            body = Modifier.layoutId(part).zIndex(elevation),
                            overlay = Modifier.layoutId(part).zIndex(OVERLAY_Z),
                        )
                    }
                    tileContent(tile, slot)
                }
            }
            for (outline in outlines) {
                val size = outline.size ?: continue
                val shape = TileShapeGeometry.of(TileShape.Squircle, size).shape
                Box(
                    Modifier
                        .layoutId(outline)
                        .zIndex(1f)
                        .border(DROP_OUTLINE_WIDTH, colors.onSurface, shape)
                        .border(DROP_OUTLINE_BACKING_WIDTH, colors.surface, shape),
                )
            }
            if (footer != null) {
                Box(Modifier.layoutId(GridFooterPart)) { footer() }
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
        val height = top + (gridHeight + panelShift).roundToInt() +
            contentPadding.calculateBottomPadding().roundToPx()
        // The panel part exists only while a panel is shown, so it always comes with its plan.
        val panelMeasurable = measurables.firstOrNull { it.layoutId === PanelPart }
        val panelPlaceable = panelPlan?.let { plan ->
            panelMeasurable?.measure(Constraints.fixed(width, plan.height.roundToInt().coerceAtLeast(0)))
        }
        val outlinePlaceables = measurables.mapNotNull { measurable ->
            val outline = measurable.layoutId as? GridDropOutline ?: return@mapNotNull null
            val size = outline.size ?: return@mapNotNull null
            outline to measurable.measure(
                Constraints.fixed(
                    metrics.spanExtent(size.columns).roundToInt(),
                    metrics.spanExtent(size.rows).roundToInt(),
                ),
            )
        }
        val placeables = measurables.filter { it.layoutId is SlotPart }.map { measurable ->
            val part = measurable.layoutId as SlotPart
            val size = part.motion.size.value
            part to measurable.measure(
                Constraints.fixed(
                    width = size.width.roundToInt().coerceAtLeast(0) + 2 * overflow,
                    height = size.height.roundToInt().coerceAtLeast(0) + 2 * overflow,
                ),
            )
        }
        val layoutWidth = constraints.constrainWidth(width)
        val footerPlaceable = measurables.firstOrNull { it.layoutId === GridFooterPart }
            ?.measure(Constraints(maxWidth = layoutWidth))
        val contentHeight = height + (footerPlaceable?.height ?: 0)
        layout(layoutWidth, constraints.constrainHeight(contentHeight)) {
            // The panel sits where the row after the folder's would start; placeRelative mirrors it in RTL.
            if (panelPlan != null) panelPlaceable?.placeRelative(0, top + metrics.cellOffset(panelPlan.insertionRow).roundToInt())
            if (footerPlaceable != null && animatedGridHeight != null) {
                // Scroll bounds change immediately. Only the controls' layer eases into place.
                // Folder motion already animates panelShift in the layout.
                footerPlaceable.placeRelativeWithLayer(layoutWidth - footerPlaceable.width, height) {
                    translationY = animatedGridHeight.value - gridHeight
                }
            }
            val xDirection = if (layoutDirection == LayoutDirection.Rtl) -1 else 1
            for ((outline, placeable) in outlinePlaceables) {
                placeable.placeRelativeWithLayer(start, top) {
                    val cell = outline.cell
                    translationX = metrics.cellOffset(cell.column) * xDirection
                    translationY = metrics.cellOffset(cell.row)
                    alpha = outline.alpha.value
                }
            }
            for ((part, placeable) in placeables) {
                if (part.dragged) {
                    // A pointer update changes only this layer, at subpixel precision.
                    placeable.placeRelativeWithLayer(start - overflow, top - overflow) {
                        val position = dragState.position
                        translationX = position.x * xDirection
                        translationY = position.y
                    }
                } else {
                    val motion = part.motion
                    val pendingDrop = part.drop?.takeUnless { it === motion.animatedDrop }
                    val position = pendingDrop?.position ?: motion.position.value
                    placeable.placeRelative(
                        x = start + position.x.roundToInt() - overflow,
                        y = top + position.y.roundToInt() - overflow,
                    )
                }
            }
        }
    }
}
