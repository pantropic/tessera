// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.ui.geometry.Offset
import kotlin.math.min
import kotlin.math.sqrt
import me.ax4w.tessera.settings.BadgeCorner

/** Where the badge's ray starts: the center of the unit square. */
private const val CENTER = 0.5f

/** Four physical anchors on the same outline. Asymmetric shapes need a separate ray for each corner. */
internal class BadgeAnchors(points: FloatArray) {
    private val topLeft = badgeOutlinePoint(points, -1f, -1f)
    private val topRight = badgeOutlinePoint(points, 1f, -1f)
    private val bottomLeft = badgeOutlinePoint(points, -1f, 1f)
    private val bottomRight = badgeOutlinePoint(points, 1f, 1f)

    /** Resolve the reading direction before choosing a point on the unmirrored tile. */
    fun anchor(corner: BadgeCorner, rtl: Boolean): Offset = when {
        corner.bottom -> if (corner.isRight(rtl)) bottomRight else bottomLeft
        else -> if (corner.isRight(rtl)) topRight else topLeft
    }
}

/**
 * Outermost intersection of the unit outline [points] with a diagonal from the center.
 * The signs [dx] and [dy] select the corner. Scaling to tile bounds preserves the diagonal.
 * A degenerate outline falls back to the bounding box.
 */
private fun badgeOutlinePoint(points: FloatArray, dx: Float, dy: Float): Offset {
    var farthest = -1f
    val count = points.size / 2
    for (i in 0 until count) {
        val j = (i + 1) % count
        val px = points[2 * i]
        val py = points[2 * i + 1]
        val ex = points[2 * j] - px
        val ey = points[2 * j + 1] - py
        val denominator = dx * ey - dy * ex
        if (denominator == 0f) continue // parallel
        val rx = px - CENTER
        val ry = py - CENTER
        val t = (rx * ey - ry * ex) / denominator
        val s = (rx * dy - ry * dx) / denominator
        if (t > 0f && s >= -EDGE_EPSILON && s <= 1f + EDGE_EPSILON && t > farthest) farthest = t
    }
    val distance = if (farthest < 0f) CENTER else farthest
    return Offset(CENTER + dx * distance, CENTER + dy * distance)
}

/** Slack when testing whether a crossing lies on an edge, so a ray through a vertex is not missed. */
private const val EDGE_EPSILON = 1e-4f

/** Scale the physical [anchor] to [width] by [height] and move [inset] pixels towards the center. */
internal fun badgeCenter(anchor: Offset, width: Float, height: Float, inset: Float): Offset {
    val x = anchor.x * width
    val y = anchor.y * height
    val dx = width / 2f - x
    val dy = height / 2f - y
    val length = sqrt(dx * dx + dy * dy)
    val scale = if (length > 0f) inset.coerceAtMost(length) / length else 0f
    return Offset(x + dx * scale, y + dy * scale)
}

/**
 * How far the badge reaches into the tile from its nearest edge. Only [overflow] can hang outside
 * the tile, so a wide count can move farther in than its outline anchor suggests.
 */
internal fun badgeReach(center: Offset, tileWidth: Float, badgeWidth: Float, overflow: Float): Float {
    val width = min(badgeWidth, tileWidth + 2 * overflow)
    val anchored = min(center.x, tileWidth - center.x) + width / 2f
    return maxOf(anchored, width - overflow).coerceAtMost(tileWidth)
}
