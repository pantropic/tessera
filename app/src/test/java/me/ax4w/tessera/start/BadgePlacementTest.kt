// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.ui.geometry.Offset
import androidx.graphics.shapes.Cubic
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests for [topEndOutlinePoint] and [badgeCenter]. */
class BadgePlacementTest {

    private val tolerance = 1e-3f

    private fun assertOffset(x: Float, y: Float, actual: Offset) {
        assertEquals(x, actual.x, tolerance)
        assertEquals(y, actual.y, tolerance)
    }

    @Test
    fun squareAnchorsAtTheCorner() {
        val square = outlinePoints(
            listOf(
                Cubic.straightLine(0f, 0f, 1f, 0f),
                Cubic.straightLine(1f, 0f, 1f, 1f),
                Cubic.straightLine(1f, 1f, 0f, 1f),
                Cubic.straightLine(0f, 1f, 0f, 0f),
            ),
        )
        assertOffset(1f, 0f, topEndOutlinePoint(square))
    }

    @Test
    fun circleAnchorsAt45Degrees() {
        val count = 360
        val circle = FloatArray(count * 2) { i ->
            val angle = 2 * PI * (i / 2) / count
            (0.5 + 0.5 * if (i % 2 == 0) cos(angle) else sin(angle)).toFloat()
        }
        val edge = 0.5f / sqrt(2f)
        assertOffset(0.5f + edge, 0.5f - edge, topEndOutlinePoint(circle))
    }

    @Test
    fun concaveStarAnchorsAtItsNotchNotTheBoundingBox() {
        // A four-pointed star: tips on the axes, notches on the diagonals (the ray passes through
        // the top-end notch vertex, so this also covers a crossing exactly at a vertex).
        val star = floatArrayOf(
            0.5f, 0f, 0.6f, 0.4f, 1f, 0.5f, 0.6f, 0.6f,
            0.5f, 1f, 0.4f, 0.6f, 0f, 0.5f, 0.4f, 0.4f,
        )
        assertOffset(0.6f, 0.4f, topEndOutlinePoint(star))
    }

    @Test
    fun centerIsInsetAlongTheDiagonal() {
        val center = badgeCenter(Offset(1f, 0f), 100f, 100f, inset = 10f, rtl = false)
        val d = 10f / sqrt(2f)
        assertOffset(100f - d, d, center)
    }

    @Test
    fun rtlMirrorsHorizontally() {
        val ltr = badgeCenter(Offset(0.9f, 0.1f), 200f, 100f, inset = 6f, rtl = false)
        val rtl = badgeCenter(Offset(0.9f, 0.1f), 200f, 100f, inset = 6f, rtl = true)
        assertEquals(200f - ltr.x, rtl.x, tolerance)
        assertEquals(ltr.y, rtl.y, tolerance)
    }

    @Test
    fun insetNeverPassesTheCenter() {
        assertOffset(50f, 50f, badgeCenter(Offset(0.5f, 0.5f), 100f, 100f, inset = 10f, rtl = false))
        assertOffset(50f, 50f, badgeCenter(Offset(0.55f, 0.45f), 100f, 100f, inset = 999f, rtl = false))
    }
}
