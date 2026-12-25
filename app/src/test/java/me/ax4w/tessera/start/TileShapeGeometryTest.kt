// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.graphics.shapes.Morph
import kotlin.math.abs
import me.ax4w.tessera.tiles.TileShape
import me.ax4w.tessera.tiles.TileSize
import me.ax4w.tessera.tiles.allowedShapes
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for [TileShapeGeometry] and [outlinePolygonAt] on square and wide tiles. */
class TileShapeGeometryTest {

    /** Left, top, right and bottom of the outline [points]. */
    private fun bounds(points: FloatArray): FloatArray {
        val xs = points.filterIndexed { i, _ -> i % 2 == 0 }
        val ys = points.filterIndexed { i, _ -> i % 2 == 1 }
        return floatArrayOf(xs.min(), ys.min(), xs.max(), ys.max())
    }

    @Test
    fun geometriesAreCached() {
        val first = TileShapeGeometry.of(TileShape.Flower, TileSize.Small)
        assertSame(first, TileShapeGeometry.of(TileShape.Flower, TileSize.Small))
    }

    @Test
    fun everyShapeLeavesRoomForContent() {
        for (size in TileSize.entries) {
            for (shape in allowedShapes(size)) {
                val safeScale = TileShapeGeometry.of(shape, size).faceFrame.safeScale
                assertTrue("$shape at $size: $safeScale", safeScale in 0.5f..1f)
            }
        }
    }

    @Test
    fun slantedFillsEverySizeWithRoundCornersAndAConstantLean() {
        for (size in TileSize.entries) {
            val polygon = TileShapeGeometry.of(TileShape.Slanted, size).polygon
            val points = outlinePoints(polygon.cubics, samplesPerCubic = 128, minDistance = 0f)
            assertArrayEquals(size.name, floatArrayOf(0f, 0f, 1f, 1f), bounds(points), 0.001f)

            // The leftmost point of the lower arc is one radius above the bottom.
            val left = points.indices.step(2).minBy { points[it] }
            val radius = when (size) {
                TileSize.Small -> 0.28f
                TileSize.Large -> 0.1f
                else -> 0.2f
            }
            assertEquals(size.name, radius, 1f - points[left + 1], 0.005f)

            val edge = polygon.cubics.first { abs(it.anchor1Y - it.anchor0Y) > 0.35f }
            val dx = (edge.anchor1X - edge.anchor0X) * size.aspectRatio
            assertEquals(size.name, -0.1f, dx / (edge.anchor1Y - edge.anchor0Y), 0.001f)
        }
    }

    @Test
    fun clamShellEndsStayCenteredAndKeepTheirDepthAcrossWideSizes() {
        for (size in listOf(TileSize.Wide, TileSize.FullWidth, TileSize.FullWidthTall)) {
            val polygon = TileShapeGeometry.of(TileShape.ClamShell, size).polygon
            val points = outlinePoints(polygon.cubics, samplesPerCubic = 128, minDistance = 0f)
            assertArrayEquals(size.name, floatArrayOf(0f, 0f, 1f, 1f), bounds(points), 0.001f)
            val indices = points.indices.step(2)
            val left = indices.minBy { points[it] }
            val right = indices.maxBy { points[it] }
            assertEquals(size.name, 0.5f, points[left + 1], 0.003f)
            assertEquals(size.name, 0.5f, points[right + 1], 0.003f)

            // Top and bottom straight sections start the same distance from each end in tile heights.
            for (y in listOf(0f, 1f)) {
                val edge = indices.filter { abs(points[it + 1] - y) < 0.00001f }
                assertEquals(size.name, 0.387f, edge.minOf { points[it] } * size.aspectRatio, 0.005f)
                assertEquals(size.name, 0.387f, (1f - edge.maxOf { points[it] }) * size.aspectRatio, 0.005f)
            }
        }
    }

    @Test
    fun bunKeepsBothNotchesAndRoundedEndsAtTheSameDepthRelativeToHeight() {
        for (size in TileSize.entries) {
            val polygon = TileShapeGeometry.of(TileShape.Bun, size).polygon
            val points = outlinePoints(polygon.cubics, samplesPerCubic = 64, minDistance = 0f)
            val middle = points.indices.step(2).filter { abs(points[it + 1] - 0.5f) < 0.0001f }
            val edges = bounds(points)
            assertEquals(size.name, 0f, edges[1], 0.001f)
            assertEquals(size.name, 1f, edges[3], 0.001f)
            assertEquals(size.name, 0.188f, (middle.minOf { points[it] } - edges[0]) * size.aspectRatio, 0.002f)
            assertEquals(size.name, 0.188f, (edges[2] - middle.maxOf { points[it] }) * size.aspectRatio, 0.002f)
        }
    }

    @Test
    fun onlyRoundedSquaresUseTheCornerLayout() {
        for (shape in allowedShapes(TileSize.Medium)) {
            val expected = if (shape == TileShape.Squircle) 0f else 1f
            assertEquals(shape.name, expected, TileShapeGeometry.of(shape, TileSize.Medium).faceFrame.centered)
        }
    }

    @Test
    fun polygonsFillTheUnitSquare() {
        for (shape in allowedShapes(TileSize.Medium)) {
            val polygon = TileShapeGeometry.of(shape, TileSize.Medium).polygon
            val bounds = polygon.calculateBounds(approximate = shape != TileShape.Slanted)
            assertEquals(shape.name, 1f, maxOf(bounds[2] - bounds[0], bounds[3] - bounds[1]), 1e-3f)
        }
    }

    @Test
    fun anInterruptedMorphContinuesFromWhatIsOnScreen() {
        val squircle = TileShapeGeometry.of(TileShape.Squircle, TileSize.Medium)
        val flower = TileShapeGeometry.of(TileShape.Flower, TileSize.Medium)
        val cookie = TileShapeGeometry.of(TileShape.Cookie12, TileSize.Medium)
        val interrupted = Morph(squircle.polygon, flower.polygon)
        val onScreen = interrupted.outlinePolygonAt(0.4f)
        val next = Morph(onScreen, cookie.polygon)

        val before = outlinePoints(interrupted.asCubics(0.4f))
        val after = outlinePoints(next.asCubics(0f))
        assertArrayEquals(bounds(before), bounds(after), 0.01f)
        assertEquals(centeredSafeScale(before), centeredSafeScale(after), 0.01f)
        assertEquals(cookie.faceFrame.safeScale, centeredSafeScale(next.asCubics(1f)), 0.005f)
    }
}
