// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import kotlin.math.max
import kotlin.math.min

/**
 * How a tile's shape constrains the face drawn on it. Both values animate along with the shape
 * morph, so icon and label glide to their new places instead of jumping.
 *
 * @property centered 0 for the corner layout of rounded squares (icon centered, label at the
 *   bottom-start corner), 1 for the centered layout of every other shape (icon and label centered
 *   as a group inside the safe area); in between while morphing.
 * @property safeScale side of the centered area the shape never cuts, as a fraction of the tile
 *   (see [centeredSafeScale]).
 */
data class TileFaceFrame(val centered: Float, val safeScale: Float)

/**
 * Fixed proportions of a tile face, in pixels.
 *
 * @property iconFraction icon side as a fraction of the tile's shorter side, before the safe area
 *   shrinks it.
 * @property padding distance of the label from the tile's edges in the corner layout.
 * @property gap space between icon and label in the centered layout.
 * @property badgeStart how far from the tile's start edge the label has to stay clear of a notification
 *   badge in the bottom-start corner; 0 without one.
 * @property badgeEnd the same for the end edge and a badge in the bottom-end corner.
 */
data class TileFaceMetrics(
    val iconFraction: Float,
    val padding: Float,
    val gap: Float,
    val badgeStart: Float = 0f,
    val badgeEnd: Float = 0f,
) {
    /** Distance of the label from the tile's start edge in the corner layout. */
    val cornerStart: Float get() = max(padding, badgeStart)

    /** Least distance of the label from the tile's end edge in the corner layout. */
    val cornerEnd: Float get() = max(padding, badgeEnd)
}

/**
 * Where a tile face's parts go, in pixels from the tile's top-start corner.
 *
 * @property icon the square the icon fills.
 * @property label top-start corner of the label (meaningless when there is no label).
 */
data class TileFacePlacement(val icon: Rect, val label: Offset)

/** Widest a label may be on a tile of size [tile] with [frame], so it never leaves the shape or runs under a badge. */
fun tileLabelMaxWidth(tile: Size, frame: TileFaceFrame, metrics: TileFaceMetrics): Float {
    val corner = tile.width - metrics.cornerStart - metrics.cornerEnd
    val safeInset = tile.width * (1f - frame.clampedSafeScale) / 2
    val centered = tile.width - max(safeInset, metrics.badgeStart) - max(safeInset, metrics.badgeEnd)
    return (corner + (centered - corner) * frame.centered).coerceAtLeast(0f)
}

/**
 * Places the icon and the optional label (measured at [label] size, at most [tileLabelMaxWidth]
 * wide) on a tile of size [tile]. Without a label the icon is centered in the tile.
 */
fun placeTileFace(tile: Size, frame: TileFaceFrame, metrics: TileFaceMetrics, label: Size?): TileFacePlacement {
    val corner = cornerFace(tile, metrics, label)
    val centered = centeredFace(tile, frame.clampedSafeScale, metrics, label)
    return TileFacePlacement(
        icon = lerp(corner.icon, centered.icon, frame.centered),
        label = lerp(corner.label, centered.label, frame.centered),
    )
}

/** Smallest share of its usual size the icon may shrink to for a name. */
private const val MIN_ICON_SHARE = 0.5f

/**
 * Whether a label of size [label] still fits on the face: whole, and without squeezing the icon to less than
 * [MIN_ICON_SHARE] of its usual size. On small tiles with a big font size the icon says more than the first
 * letter of a name, so the face then shows the icon alone.
 *
 * @param mayCrowdIcon whether the label matters more than the icon (a prompt), so only its own height counts.
 */
internal fun labelFits(tile: Size, frame: TileFaceFrame, metrics: TileFaceMetrics, label: Size, mayCrowdIcon: Boolean): Boolean {
    val usual = placeTileFace(tile, frame, metrics, label = null).icon.width
    val crowded = placeTileFace(tile, frame, metrics, label).icon.width
    return label.height <= tile.height - 2 * metrics.padding && (mayCrowdIcon || crowded >= usual * MIN_ICON_SHARE)
}

/**
 * The area live faces may fill on a tile of size [tile]: the tile inset by [padding] on rounded
 * squares, the centered safe area on every other shape, and in between while the shape morphs.
 * Unlike [placeTileFace] this leaves the arrangement to the face.
 *
 * @param bottomReserve height kept free at the bottom of that area, for the tile's shortcut buttons
 *   ([tileShortcutRow]).
 */
fun faceContentBounds(tile: Size, frame: TileFaceFrame, padding: Float, bottomReserve: Float = 0f): Rect {
    val corner = Rect(padding, padding, tile.width - padding, tile.height - padding)
    val centered = Rect(Offset.Zero, tile * frame.clampedSafeScale).let {
        it.translate((tile.width - it.width) / 2, (tile.height - it.height) / 2)
    }
    val bounds = lerp(corner, centered, frame.centered)
    return bounds.copy(bottom = (bounds.bottom - bottomReserve).coerceAtLeast(bounds.top))
}

/** [TileFaceFrame.safeScale] limited to the tile; springs may briefly overshoot. */
private val TileFaceFrame.clampedSafeScale: Float get() = safeScale.coerceIn(0f, 1f)

/**
 * The rounded-square face: icon centered in the tile, label in the bottom-start corner. A label
 * tall enough to reach the icon (a prompt on two lines) moves the icon up, and shrinks it if
 * there is still not enough room, so the two never overlap.
 */
private fun cornerFace(tile: Size, metrics: TileFaceMetrics, label: Size?): TileFacePlacement {
    val preferred = metrics.iconFraction * tile.minDimension
    val labelTop = tile.height - metrics.padding - (label?.height ?: 0f)
    if (label == null) {
        return TileFacePlacement(centeredSquare(tile, preferred, centerY = tile.height / 2), Offset(metrics.cornerStart, labelTop))
    }
    val iconBottom = labelTop - metrics.gap
    val side = min(preferred, iconBottom - metrics.padding).coerceAtLeast(0f)
    return TileFacePlacement(
        icon = centeredSquare(tile, side, centerY = min(tile.height / 2, iconBottom - side / 2)),
        label = Offset(metrics.cornerStart, labelTop),
    )
}

/**
 * The face for shaped tiles: icon and label stacked and centered as a group, both inside the
 * centered safe area of [safeScale]; the icon shrinks if the area is too small for its usual size. A
 * label that would reach a badge moves aside just enough to clear it.
 */
private fun centeredFace(tile: Size, safeScale: Float, metrics: TileFaceMetrics, label: Size?): TileFacePlacement {
    val safeWidth = tile.width * safeScale
    val safeHeight = tile.height * safeScale
    val preferred = metrics.iconFraction * tile.minDimension
    if (label == null) {
        val side = min(preferred, min(safeWidth, safeHeight))
        return TileFacePlacement(centeredSquare(tile, side, centerY = tile.height / 2), Offset.Zero)
    }
    val side = min(preferred, min(safeWidth, safeHeight - label.height - metrics.gap)).coerceAtLeast(0f)
    val top = (tile.height - (side + metrics.gap + label.height)) / 2
    val labelLeft = ((tile.width - label.width) / 2)
        .coerceAtMost(tile.width - metrics.badgeEnd - label.width)
        .coerceAtLeast(metrics.badgeStart)
    return TileFacePlacement(
        icon = centeredSquare(tile, side, centerY = top + side / 2),
        label = Offset(labelLeft, top + side + metrics.gap),
    )
}

/** A square of [side] centered horizontally in [tile] with its center at [centerY]. */
private fun centeredSquare(tile: Size, side: Float, centerY: Float): Rect =
    Rect(Offset(tile.width / 2, centerY), side / 2)
