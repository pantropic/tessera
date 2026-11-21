// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.graphics.shapes.Cubic
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests for [outlinePoints] and [centeredSafeScale]. */
class ShapeOutlineTest {

    /** The unit square as four straight cubics, clockwise from the top-left corner. */
    private val unitSquare = listOf(
        Cubic.straightLine(0f, 0f, 1f, 0f),
        Cubic.straightLine(1f, 0f, 1f, 1f),
        Cubic.straightLine(1f, 1f, 0f, 1f),
        Cubic.straightLine(0f, 1f, 0f, 0f),
    )

    /** [count] points on the circle inscribed in the unit square. */
    private fun circlePoints(count: Int) = FloatArray(count * 2) { i ->
        val angle = 2 * PI * (i / 2) / count
        (0.5 + 0.5 * if (i % 2 == 0) cos(angle) else sin(angle)).toFloat()
    }

    @Test
    fun straightEdgesAreSampledEvenlyFromEachStart() {
        val points = outlinePoints(unitSquare, samplesPerCubic = 2)
        assertArrayEquals(
            floatArrayOf(0f, 0f, 0.5f, 0f, 1f, 0f, 1f, 0.5f, 1f, 1f, 0.5f, 1f, 0f, 1f, 0f, 0.5f),
            points,
            1e-6f,
        )
    }

    @Test
    fun zeroLengthCubicsAddNoPoints() {
        val withDegenerate = unitSquare.take(2) + Cubic.straightLine(1f, 1f, 1f, 1f) + unitSquare.drop(2)
        assertArrayEquals(outlinePoints(unitSquare), outlinePoints(withDegenerate), 1e-6f)
    }

    @Test
    fun aPointRepeatingTheStartIsDropped() {
        val closing = unitSquare + Cubic.straightLine(0f, 0f, 0f, 0f)
        assertArrayEquals(outlinePoints(unitSquare), outlinePoints(closing), 1e-6f)
    }

    @Test
    fun aSquareLeavesTheWholeTileFree() {
        assertEquals(1f, centeredSafeScale(outlinePoints(unitSquare)), 1e-6f)
    }

    @Test
    fun aCircleLeavesItsInscribedSquareFree() {
        assertEquals((1 / sqrt(2.0)).toFloat(), centeredSafeScale(circlePoints(360)), 1e-4f)
    }

    @Test
    fun anOutlineNearTheCenterLeavesLittleRoom() {
        val dent = floatArrayOf(0f, 0f, 1f, 0f, 0.6f, 0.5f, 1f, 1f, 0f, 1f)
        assertEquals(0.2f, centeredSafeScale(dent), 1e-6f)
    }
}
