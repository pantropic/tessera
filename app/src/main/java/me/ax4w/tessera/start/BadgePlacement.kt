// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.ui.geometry.Offset
import kotlin.math.sqrt

/** Where the badge's ray starts: the center of the unit square. */
private const val CENTER = 0.5f

/**
 * The point where the notification badge anchors on a tile's outline, in unit-square coordinates:
 * the outermost crossing of the outline given by [points] (from [outlinePoints]) with the ray from
 * the center towards the top-end corner, i.e. the way the tile's diagonal points.
 *
 * Tiles with a non-square ratio are squeezed into the unit square, and scaling the axes keeps the
 * diagonal pointing at the corner, so the ray is the same in unit coordinates for every size. This
 * gives a circle's badge its 45 degree spot on the circle and a squircle's one near its corner,
 * instead of the bounding box's empty corner. The corner is on the right (the "end" in LTR); see
 * [badgeCenter] for mirroring.
 *
 * Falls back to the bounding box's top-end corner (1, 0) if the outline has no crossing (a
 * degenerate outline).
 */
internal fun topEndOutlinePoint(points: FloatArray): Offset {
    // Ray: center + t * (1, -1) with t >= 0; each outline edge: p + s * e with s in [0, 1].
    var farthest = -1f
    val count = points.size / 2
    for (i in 0 until count) {
        val j = (i + 1) % count
        val px = points[2 * i]
        val py = points[2 * i + 1]
        val ex = points[2 * j] - px
        val ey = points[2 * j + 1] - py
        // cross(d, e) with d = (1, -1)
        val denominator = ey + ex
        if (denominator == 0f) continue // parallel
        val rx = px - CENTER
        val ry = py - CENTER
        val t = (rx * ey - ry * ex) / denominator
        val s = (rx * -1f - ry * 1f) / denominator
        if (t > 0f && s >= -EDGE_EPSILON && s <= 1f + EDGE_EPSILON && t > farthest) farthest = t
    }
    return if (farthest < 0f) Offset(1f, 0f) else Offset(CENTER + farthest, CENTER - farthest)
}

/** Slack when testing whether a crossing lies on an edge, so a ray through a vertex is not missed. */
private const val EDGE_EPSILON = 1e-4f

/**
 * Center of the badge in a tile of [width] x [height] pixels, with the tile's top-start corner as
 * the origin: the [anchor] (from [topEndOutlinePoint], unit coordinates) moved [inset] pixels along
 * the diagonal towards the tile's center, so a part of the badge sits on the tile and the rest
 * pokes out. Mirrored horizontally when [rtl], which puts it on the top-end corner there too.
 */
internal fun badgeCenter(anchor: Offset, width: Float, height: Float, inset: Float, rtl: Boolean): Offset {
    val x = anchor.x * width
    val y = anchor.y * height
    val dx = width / 2f - x
    val dy = height / 2f - y
    val length = sqrt(dx * dx + dy * dy)
    val scale = if (length > 0f) inset.coerceAtMost(length) / length else 0f
    val insetX = x + dx * scale
    return Offset(if (rtl) width - insetX else insetX, y + dy * scale)
}
