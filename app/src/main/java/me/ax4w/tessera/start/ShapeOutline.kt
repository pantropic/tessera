// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.ui.geometry.Offset
import androidx.graphics.shapes.Cubic
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import kotlin.math.abs
import kotlin.math.max

/** Points sampled along each cubic when an outline is turned into a polygon. */
private const val POLYGON_SAMPLES_PER_CUBIC = 3

/** Points sampled along each cubic when measuring the safe area or badge anchor; dense, as it runs once per shape. */
private const val SAFE_AREA_SAMPLES_PER_CUBIC = 16

/** Points closer than this (in unit-square coordinates) to the previous one are dropped. */
private const val MIN_POINT_DISTANCE = 1e-3f

/**
 * Samples the closed outline made of [cubics] into points, in order, as `x0, y0, x1, y1, …`.
 *
 * Each cubic contributes [samplesPerCubic] points starting at its first anchor (its end anchor is
 * the next cubic's start). Points within [minDistance] of the previously kept point, or of the
 * first point at the end of the loop, are dropped, so the result has no zero-length edges and can
 * be turned into a polygon.
 */
internal fun outlinePoints(
    cubics: List<Cubic>,
    samplesPerCubic: Int = POLYGON_SAMPLES_PER_CUBIC,
    minDistance: Float = MIN_POINT_DISTANCE,
): FloatArray {
    val points = ArrayList<Float>(cubics.size * samplesPerCubic * 2)
    for (cubic in cubics) {
        for (i in 0 until samplesPerCubic) {
            val t = i.toFloat() / samplesPerCubic
            val x = cubicPoint(t, cubic.anchor0X, cubic.control0X, cubic.control1X, cubic.anchor1X)
            val y = cubicPoint(t, cubic.anchor0Y, cubic.control0Y, cubic.control1Y, cubic.anchor1Y)
            val last = points.size - 2
            if (last < 0 || !isNear(x, y, points[last], points[last + 1], minDistance)) {
                points += x
                points += y
            }
        }
    }
    // The loop closes on the first point; drop a last point that would duplicate it.
    while (points.size > 2) {
        val last = points.size - 2
        if (!isNear(points[last], points[last + 1], points[0], points[1], minDistance)) break
        points.subList(last, points.size).clear()
    }
    return points.toFloatArray()
}

/**
 * How large a rectangle similar to the unit square, centered on (0.5, 0.5), can grow before it
 * touches the outline given by [points] (from [outlinePoints], in unit-square coordinates).
 *
 * Returns a scale in (0, 1]: 1 means the full square is free (a square outline), about 0.71 for a
 * circle. Exact for outlines that every ray from the center crosses once, which holds for all tile
 * shapes; content inside the scaled rectangle is never cut off by the shape.
 */
internal fun centeredSafeScale(points: FloatArray): Float {
    var scale = 1f
    for (i in points.indices step 2) {
        val reach = 2f * max(abs(points[i] - 0.5f), abs(points[i + 1] - 0.5f))
        if (reach < scale) scale = reach
    }
    return scale.coerceAtLeast(0f)
}

/** The [topEndOutlinePoint] of the outline made of [cubics], measured on densely sampled points. */
internal fun topEndOutlinePoint(cubics: List<Cubic>): Offset =
    topEndOutlinePoint(outlinePoints(cubics, SAFE_AREA_SAMPLES_PER_CUBIC))

/** The [centeredSafeScale] of the outline made of [cubics], measured on densely sampled points. */
internal fun centeredSafeScale(cubics: List<Cubic>): Float =
    centeredSafeScale(outlinePoints(cubics, SAFE_AREA_SAMPLES_PER_CUBIC))

/**
 * The outline this morph shows at [progress], as a polygon through densely sampled points. Lets a
 * new morph start from an interrupted one's current look; the polygon's straight edges are too
 * short to see.
 */
internal fun Morph.outlinePolygonAt(progress: Float): RoundedPolygon =
    RoundedPolygon(outlinePoints(asCubics(progress)))

/** One coordinate of a cubic Bézier curve at [t], given that coordinate of its four points. */
private fun cubicPoint(t: Float, anchor0: Float, control0: Float, control1: Float, anchor1: Float): Float {
    val u = 1f - t
    return u * u * u * anchor0 + 3f * u * u * t * control0 + 3f * u * t * t * control1 + t * t * t * anchor1
}

/** Whether (x1, y1) and (x2, y2) are within [distance] of each other on both axes. */
private fun isNear(x1: Float, y1: Float, x2: Float, y2: Float, distance: Float): Boolean =
    abs(x1 - x2) < distance && abs(y1 - y2) < distance
