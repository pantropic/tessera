// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateValueAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.roundToInt
import me.ax4w.tessera.live.FaceStack
import me.ax4w.tessera.live.TileFace
import me.ax4w.tessera.notifications.formatBadgeCount
import me.ax4w.tessera.settings.BadgeCorner
import me.ax4w.tessera.tiles.TileSize

/**
 * The notification count of a tile, hanging over the tile's chosen [corner]. It is the
 * tile's overlay (see [SlotModifiers]): a sibling of the tile rather than part of its clipped
 * surface, so neither the shape nor a neighbor can cut it off, and [TileGrid] stacks it above all
 * tiles.
 *
 * The badge is centered on the shape's outline in the selected diagonal direction, moved
 * [StartDimens.BadgeInset] towards the tile's center (see [badgeCenter]): a circle gets it at 45
 * degrees on the circle, a squircle near its corner. It is kept inside the slot, which the grid
 * keeps on screen. The count comes from [faces] via [FaceStack]: none while a media cover plays,
 * and the sum of the apps for a folder. While the tile is selected for editing the corner belongs
 * to its buttons, so the badge hides. It scales and fades with the tile's emphasis so it stays
 * attached to a dimmed or lifted tile.
 *
 * While [hidden] (a closing app is landing on the tile, which a picture of it stands in for, drawn above
 * the whole window and without the badge) the badge goes at once instead of showing through or being
 * covered, and pops back in with the tile.
 *
 * The count is part of the tile's content description, so the badge is invisible to screen readers.
 * Fills the slot.
 */
@Composable
internal fun TileBadge(
    tile: StartTileUi,
    emphasis: TileEmphasis,
    faces: List<TileFace>,
    corner: BadgeCorner,
    modifier: Modifier = Modifier,
    hidden: Boolean = false,
) {
    val motion = MaterialTheme.motionScheme
    val count = remember(faces) { FaceStack.of(faces).badgeCount }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val anchor = animateValueAsState(
        targetValue = TileShapeGeometry.of(tile.shape, tile.tile.size).badgeAnchors.anchor(corner, rtl),
        typeConverter = Offset.VectorConverter,
        animationSpec = motion.defaultSpatialSpec(),
        label = "badgeAnchor",
    )
    val scale = animateFloatAsState(emphasis.scale, motion.fastSpatialSpec(), label = "badgeScale")
    val alpha = animateFloatAsState(emphasis.alpha, motion.defaultEffectsSpec(), label = "badgeAlpha")
    // Keeps showing the last count while the badge fades out.
    val shownCount = remember { intArrayOf(0) }
    if (count > 0) shownCount[0] = count
    Layout(
        content = {
            AnimatedVisibility(
                visible = count > 0 && !emphasis.isSelected && !hidden,
                enter = scaleIn(motion.fastSpatialSpec()) + fadeIn(motion.fastEffectsSpec()),
                exit = if (hidden) ExitTransition.None else scaleOut(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
            ) {
                CompositionLocalProvider(LocalDensity provides badgeDensity(tile.badgeScale)) {
                    CountBadge(shownCount[0], tile.tile.size)
                }
            }
        },
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                this.alpha = alpha.value
            }
            .clearAndSetSemantics {},
    ) { measurables, constraints ->
        val badge = measurables.firstOrNull()?.measure(Constraints(maxWidth = constraints.maxWidth))
        layout(constraints.maxWidth, constraints.maxHeight) {
            if (badge == null) return@layout
            val overflow = StartDimens.ControlsOverflow.roundToPx()
            val center = badgeCenter(
                anchor = anchor.value,
                width = (constraints.maxWidth - 2 * overflow).toFloat(),
                height = (constraints.maxHeight - 2 * overflow).toFloat(),
                inset = StartDimens.BadgeInset.toPx() * tile.badgeScale,
            )
            // place, not placeRelative: the anchor already accounts for RTL.
            val left = (overflow + center.x - badge.width / 2f).roundToInt()
            val top = (overflow + center.y - badge.height / 2f).roundToInt()
            badge.place(
                x = left.coerceIn(0, (constraints.maxWidth - badge.width).coerceAtLeast(0)),
                y = top.coerceIn(0, (constraints.maxHeight - badge.height).coerceAtLeast(0)),
            )
        }
    }
}

/**
 * The room a tile's name leaves for a notification badge in one of the bottom corners, where the badge
 * would otherwise cover the start or end of the name.
 *
 * @property corner which corner holds the badge.
 * @property anchor the badge's place on the outline, from [BadgeAnchors].
 * @property badgeWidth the badge's width in pixels.
 * @property scale how much the badge inset grows with the count.
 * @property shown how much of the room is taken: 0 without a badge, 1 with one, in between while it
 *   appears. Read during layout, so the name glides aside without recomposing.
 */
internal class BadgeRoom(
    private val corner: BadgeCorner,
    private val anchor: Offset,
    private val badgeWidth: Float,
    private val scale: Float = 1f,
    private val shown: () -> Float,
) {
    /** [metrics] with the label kept clear of the badge on a tile of size [tile], plus [gap]. */
    fun applyTo(metrics: TileFaceMetrics, tile: Size, inset: Float, gap: Float, overflow: Float): TileFaceMetrics {
        val center = badgeCenter(anchor, tile.width, tile.height, inset * scale)
        val distance = (badgeReach(center, tile.width, badgeWidth, overflow) + gap) * shown()
        return when {
            !corner.bottom -> metrics
            corner.end -> metrics.copy(badgeEnd = distance)
            else -> metrics.copy(badgeStart = distance)
        }
    }
}

/** Use the same density to draw the count and measure the space beside the label. */
@Composable
private fun badgeDensity(scale: Float): Density {
    val density = LocalDensity.current
    return remember(density, scale) {
        if (scale == 1f) density else Density(density.density * scale, density.fontScale)
    }
}

/** The [BadgeRoom] for [count] notifications on [tile], with the badge in [corner]. */
@Composable
internal fun rememberBadgeRoom(tile: StartTileUi, corner: BadgeCorner, count: Int): BadgeRoom {
    val size = tile.tile.size
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val shown = animateFloatAsState(
        targetValue = if (count > 0 && corner.bottom) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "badgeRoom",
    )
    // Keeps the last count's width while the badge leaves.
    val shownCount = remember { intArrayOf(0) }
    if (count > 0) shownCount[0] = count
    val text = formatBadgeCount(shownCount[0])
    val style = badgeTextStyle(size)
    val density = badgeDensity(tile.badgeScale)
    val measurer = rememberTextMeasurer()
    return remember(tile.shape, size, corner, rtl, text, style, density, measurer) {
        val width = with(density) {
            val textWidth = measurer.measure(text, style, density = density).size.width
            maxOf(badgeHeight(size).roundToPx(), textWidth + 2 * StartDimens.BadgePadding.roundToPx()).toFloat()
        }
        BadgeRoom(corner, TileShapeGeometry.of(tile.shape, size).badgeAnchors.anchor(corner, rtl), width, tile.badgeScale) { shown.value }
    }
}

/** Height and minimum width of the badge on a tile of [size]. */
private fun badgeHeight(size: TileSize): Dp = if (size == TileSize.Small) StartDimens.SmallBadgeHeight else StartDimens.BadgeHeight

/** Text style of the badge's count on a tile of [size]. */
@Composable
@ReadOnlyComposable
private fun badgeTextStyle(size: TileSize): TextStyle =
    if (size == TileSize.Small) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelLarge

/**
 * The count itself: a pill in the error colors that is a circle for one digit, larger than
 * Material's 16dp badge, which is lost on a tile (smaller on small tiles).
 */
@Composable
private fun CountBadge(count: Int, size: TileSize) {
    val height = badgeHeight(size)
    Box(
        modifier = Modifier
            .heightIn(min = height)
            .widthIn(min = height)
            .background(MaterialTheme.colorScheme.error, CircleShape)
            .padding(horizontal = StartDimens.BadgePadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = formatBadgeCount(count),
            color = MaterialTheme.colorScheme.onError,
            style = badgeTextStyle(size),
            maxLines = 1,
        )
    }
}
