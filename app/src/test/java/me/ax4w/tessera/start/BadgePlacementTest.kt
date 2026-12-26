// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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

    @Test
    fun reachIsMeasuredFromTheSideTheBadgeHangsOver() {
        assertEquals(22f, badgeReach(Offset(10f, 90f), tileWidth = 200f, badgeWidth = 24f, overflow = 16f), tolerance)
        assertEquals(22f, badgeReach(Offset(190f, 90f), tileWidth = 200f, badgeWidth = 24f, overflow = 16f), tolerance)
    }

    @Test
    fun wideCountsLeaveRoomForThePartPushedInsideEitherEdge() {
        val metrics = TileFaceMetrics(iconFraction = 0.4f, padding = 12f, gap = 4f)
        val tile = Size(160f, 160f)
        for (corner in listOf(BadgeCorner.BottomStart, BadgeCorner.BottomEnd)) {
            for (x in listOf(0.02f, 0.98f)) {
                val room = BadgeRoom(corner, Offset(x, 0.98f), badgeWidth = 72f, scale = 1.5f) { 1f }
                val result = room.applyTo(metrics, tile, inset = 3f, gap = 4f, overflow = 16f)
                assertEquals(if (corner.end) 0f else 60f, result.badgeStart, tolerance)
                assertEquals(if (corner.end) 60f else 0f, result.badgeEnd, tolerance)
            }
        }
        assertEquals(80f, badgeReach(Offset.Zero, tileWidth = 80f, badgeWidth = 200f, overflow = 16f), tolerance)
    }

    @Test
    fun scaledBadgeReservesTheSameInsetThatItDraws() {
        val metrics = TileFaceMetrics(iconFraction = 0.4f, padding = 12f, gap = 4f)
        val tile = Size(200f, 200f)
        val anchor = Offset(0.95f, 0.95f)
        val room = BadgeRoom(BadgeCorner.BottomEnd, anchor, badgeWidth = 36f, scale = 1.5f) { 1f }
        val center = badgeCenter(anchor, tile.width, tile.height, inset = 4.5f)
        val expected = badgeReach(center, tile.width, badgeWidth = 36f, overflow = 16f) + 4f
        assertEquals(expected, room.applyTo(metrics, tile, inset = 3f, gap = 4f, overflow = 16f).badgeEnd, tolerance)
    }

    @Test
    fun theNameClearsOnlyABadgeThatIsAtTheBottomAndShown() {
        val metrics = TileFaceMetrics(iconFraction = 0.4f, padding = 12f, gap = 4f)
        val tile = Size(200f, 200f)
        fun room(corner: BadgeCorner, shown: Float) =
            BadgeRoom(corner, Offset(if (corner.end) 0.95f else 0.05f, 0.95f), badgeWidth = 24f, shown = { shown })
                .applyTo(metrics, tile, inset = 0f, gap = 4f, overflow = 16f)
        assertEquals(26f, room(BadgeCorner.BottomStart, shown = 1f).badgeStart, tolerance)
        assertEquals(0f, room(BadgeCorner.BottomStart, shown = 1f).badgeEnd, tolerance)
        assertEquals(26f, room(BadgeCorner.BottomEnd, shown = 1f).badgeEnd, tolerance)
        assertEquals(metrics, room(BadgeCorner.BottomStart, shown = 0f))
        assertEquals(metrics, room(BadgeCorner.TopStart, shown = 1f))
    }
}
