// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.graphics.shapes.Morph
import me.ax4w.tessera.tiles.TileShape
import me.ax4w.tessera.tiles.TileSize
import me.ax4w.tessera.tiles.allowedShapes
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests for [TileShapeGeometry] and [outlinePolygonAt] on the real shape polygons. Only square
 * sizes: wide shapes are squeezed with an Android matrix, which plain unit tests cannot run.
 */
class TileShapeGeometryTest {

    private val squareSizes = listOf(TileSize.Small, TileSize.Medium, TileSize.Large)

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
        for (size in squareSizes) {
            for (shape in allowedShapes(size)) {
                val safeScale = TileShapeGeometry.of(shape, size).faceFrame.safeScale
                assertTrue("$shape at $size: $safeScale", safeScale in 0.5f..1f)
            }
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
            val bounds = TileShapeGeometry.of(shape, TileSize.Medium).polygon.calculateBounds()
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
