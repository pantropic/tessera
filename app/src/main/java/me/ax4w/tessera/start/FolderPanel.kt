// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.ax4w.tessera.motion.ExpressiveEffect
import me.ax4w.tessera.motion.MotionIntensity
import me.ax4w.tessera.motion.expressiveIntensity
import me.ax4w.tessera.motion.folderAppEnterDelayMillis
import me.ax4w.tessera.motion.folderAppEnterScale
import me.ax4w.tessera.motion.folderSpring

/**
 * The inline panel of an open folder: a rounded card holding the folder's name and its apps as tiles
 * in a mini grid that lines up with the start grid's columns.
 *
 * The apps are drawn by [TileGrid] itself (so they spring when resized or removed) through
 * [tileContent], which is the very composable the start grid uses for its tiles: live faces,
 * launching and edit mode keep working. Touches on the card that hit no tile are swallowed, so they
 * do not count as "outside" taps that would close the panel.
 *
 * Fills the slot [TileGrid] gives it: the full grid width, [PanelPlan.height] tall.
 *
 * Under expressive motion ([ExpressiveEffect.Folders]) the apps pop in one after the other as the
 * panel opens (see [popIn]).
 *
 * @param folder what to show.
 * @param metrics the start grid's metrics; the panel's children use the same cell size and gap.
 * @param selectedTileId the selected tile, drawn above its neighbors.
 * @param glass whether the panel card is see-through over the wallpaper, like the tiles.
 * @param floating whether the panel floats over tiles ([PanelPlan.overlay]): it then casts a shadow
 *   to lift it off them, and is never see-through, as the tiles below would show through.
 * @param tileContent draws one app of the folder.
 */
@Composable
internal fun FolderPanel(
    folder: OpenFolderUi,
    metrics: GridMetrics,
    dragState: TileDragState,
    selectedTileId: String?,
    modifier: Modifier = Modifier,
    glass: Boolean = false,
    floating: Boolean = false,
    tileContent: @Composable (StartTileUi, SlotModifiers) -> Unit,
) {
    val bounce = expressiveIntensity(ExpressiveEffect.Folders)
    val cardShape = RoundedCornerShape(StartDimens.PanelCornerRadius)
    Box(modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(horizontal = StartDimens.PanelCardInset)
                .then(
                    if (floating) {
                        // A rounded rectangle, so Compose's drop shadow is safe (see StartTile).
                        Modifier.dropShadow(cardShape) {
                            radius = FLOATING_SHADOW_RADIUS.toPx()
                            offset = Offset(0f, FLOATING_SHADOW_OFFSET.toPx())
                            alpha = FLOATING_SHADOW_ALPHA
                        }
                    } else {
                        Modifier
                    },
                )
                .background(
                    MaterialTheme.colorScheme.surfaceContainerHigh.let { if (glass && !floating) it.copy(alpha = StartDimens.GLASS_TILE_ALPHA) else it },
                    cardShape,
                )
                .pointerInput(Unit) { detectTapGestures { } },
        )
        Box(
            Modifier
                .height(StartDimens.PanelHeaderHeight)
                .padding(horizontal = StartDimens.OuterPadding + StartDimens.PanelNamePadding),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = folder.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
        }
        TileGrid(
            tiles = folder.children,
            rowCount = folder.rowCount,
            metrics = metrics,
            selectedTileId = selectedTileId,
            dragState = dragState,
            contentPadding = PaddingValues(
                start = StartDimens.OuterPadding,
                end = StartDimens.OuterPadding,
                top = StartDimens.PanelHeaderHeight,
                bottom = StartDimens.PanelBottomPadding,
            ),
            slotOverflow = StartDimens.ControlsOverflow,
            tileContent = if (bounce == null) {
                tileContent
            } else {
                { child, slot ->
                    val pop = Modifier.popIn(bounce, folderAppEnterDelayMillis(folder.children.indexOf(child)))
                    tileContent(child, SlotModifiers(body = slot.body.then(pop), overlay = slot.overlay.then(pop)))
                }
            },
        )
    }
}

/**
 * Pops what it is applied to in once, when first composed: after [delayMillis] it grows from
 * [folderAppEnterScale] to full size on the folder's spring ([folderSpring]) while it fades in. Called per app inside
 * the grid's key, so each app pops when the panel opens (or when it joins an open panel), never on a
 * reorder.
 */
@Composable
private fun Modifier.popIn(intensity: MotionIntensity, delayMillis: Long): Modifier {
    val start = folderAppEnterScale(intensity)
    val scale = remember { Animatable(start) }
    val alpha = remember { Animatable(0f) }
    val motion = MaterialTheme.motionScheme
    LaunchedEffect(Unit) {
        delay(delayMillis)
        launch { alpha.animateTo(1f, motion.fastEffectsSpec()) }
        scale.animateTo(1f, intensity.folderSpring())
    }
    return graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
        this.alpha = alpha.value
    }
}

/**
 * Scrolls the start screen just enough that a freshly opened folder's panel is fully visible (as far
 * as its top allows), as it would otherwise open below the fold, where the only way to see it is
 * the scrolling that closes it. Runs once per opened folder.
 *
 * @param plan the open panel's plan, or null while none is open.
 * @param gridTop distance from the top of the scrolling content to the first row, in pixels.
 * @param safeTop height covered by the status bar, in pixels.
 * @param safeBottom height covered by the navigation bar, in pixels.
 */
@Composable
internal fun RevealOpenPanelEffect(
    plan: PanelPlan?,
    metrics: GridMetrics,
    scrollState: ScrollState,
    gridTop: Float,
    safeTop: Float,
    safeBottom: Float,
) {
    val margin = with(LocalDensity.current) { StartDimens.PanelRevealMargin.toPx() }
    LaunchedEffect(plan?.anchorTileId) {
        val open = plan ?: return@LaunchedEffect
        // The grid grows as the panel opens; scrolling before that would stop at the old end.
        delay(REVEAL_DELAY_MILLIS)
        val top = gridTop + metrics.cellOffset(open.insertionRow)
        val by = scrollToRevealPanel(
            panelTop = top,
            panelBottom = top + open.height,
            scroll = scrollState.value.toFloat(),
            viewportBottom = scrollState.viewportSize - safeBottom,
            safeTop = safeTop,
            margin = margin,
        )
        if (by > 0f) scrollState.animateScrollTo((scrollState.value + by).roundToInt())
    }
}

/** Blur of a floating panel's shadow. */
private val FLOATING_SHADOW_RADIUS = 24.dp

/** How far a floating panel's shadow falls below it. */
private val FLOATING_SHADOW_OFFSET = 6.dp

/** Opacity of a floating panel's shadow. */
private const val FLOATING_SHADOW_ALPHA = 0.45f

/** How long to wait for the grid to grow before scrolling the opened panel into view. */
private const val REVEAL_DELAY_MILLIS = 80L
