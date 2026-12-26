// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.ui.geometry.Offset
import androidx.graphics.shapes.Cubic
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import me.ax4w.tessera.settings.BadgeCorner
import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests for [BadgeAnchors] and [badgeCenter]. */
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
        assertOffset(1f, 0f, BadgeAnchors(square).anchor(BadgeCorner.TopEnd, rtl = false))
    }

    @Test
    fun circleAnchorsAt45Degrees() {
        val count = 360
        val circle = FloatArray(count * 2) { i ->
            val angle = 2 * PI * (i / 2) / count
            (0.5 + 0.5 * if (i % 2 == 0) cos(angle) else sin(angle)).toFloat()
        }
        val edge = 0.5f / sqrt(2f)
        assertOffset(0.5f + edge, 0.5f - edge, BadgeAnchors(circle).anchor(BadgeCorner.TopEnd, rtl = false))
    }

    @Test
    fun concaveStarAnchorsAtItsNotchNotTheBoundingBox() {
        // A four-pointed star: tips on the axes, notches on the diagonals (the ray passes through
        // the top-end notch vertex, so this also covers a crossing exactly at a vertex).
        val star = floatArrayOf(
            0.5f, 0f, 0.6f, 0.4f, 1f, 0.5f, 0.6f, 0.6f,
            0.5f, 1f, 0.4f, 0.6f, 0f, 0.5f, 0.4f, 0.4f,
        )
        assertOffset(0.6f, 0.4f, BadgeAnchors(star).anchor(BadgeCorner.TopEnd, rtl = false))
    }

    @Test
    fun centerIsInsetAlongTheDiagonal() {
        val center = badgeCenter(Offset(1f, 0f), 100f, 100f, inset = 10f)
        val d = 10f / sqrt(2f)
        assertOffset(100f - d, d, center)
    }

    @Test
    fun asymmetricOutlineUsesEachCornersOwnIntersectionInBothDirections() {
        val anchors = BadgeAnchors(floatArrayOf(0.2f, 0.2f, 0.9f, 0.1f, 0.8f, 0.8f, 0.1f, 0.9f))
        assertOffset(0.2f, 0.2f, anchors.anchor(BadgeCorner.TopStart, rtl = false))
        assertOffset(0.9f, 0.1f, anchors.anchor(BadgeCorner.TopEnd, rtl = false))
        assertOffset(0.1f, 0.9f, anchors.anchor(BadgeCorner.BottomStart, rtl = false))
        assertOffset(0.8f, 0.8f, anchors.anchor(BadgeCorner.BottomEnd, rtl = false))
        assertOffset(0.9f, 0.1f, anchors.anchor(BadgeCorner.TopStart, rtl = true))
        assertOffset(0.2f, 0.2f, anchors.anchor(BadgeCorner.TopEnd, rtl = true))
        assertOffset(0.8f, 0.8f, anchors.anchor(BadgeCorner.BottomStart, rtl = true))
        assertOffset(0.1f, 0.9f, anchors.anchor(BadgeCorner.BottomEnd, rtl = true))
    }

    @Test
    fun bottomLeftInsetOnWideTilesMovesTowardsTheCenter() {
        val d = 10f / sqrt(5f)
        assertOffset(2f * d, 100f - d, badgeCenter(Offset(0f, 1f), 200f, 100f, inset = 10f))
    }

    @Test
    fun insetNeverPassesTheCenter() {
        assertOffset(50f, 50f, badgeCenter(Offset(0.5f, 0.5f), 100f, 100f, inset = 10f))
        assertOffset(50f, 50f, badgeCenter(Offset(0.55f, 0.45f), 100f, 100f, inset = 999f))
    }
}
