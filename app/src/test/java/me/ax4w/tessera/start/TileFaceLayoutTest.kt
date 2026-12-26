// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for [placeTileFace] and [tileLabelMaxWidth]. */
class TileFaceLayoutTest {

    private val tile = Size(200f, 200f)
    private val metrics = TileFaceMetrics(iconFraction = 0.4f, padding = 12f, gap = 4f)
    private val label = Size(60f, 20f)
    private val roundedSquare = TileFaceFrame(centered = 0f, safeScale = 0.9f)
    private val circle = TileFaceFrame(centered = 1f, safeScale = 0.7f)

    /** The centered safe area of [frame] on [tile]. */
    private fun safeArea(frame: TileFaceFrame) =
        Rect(Offset(tile.width / 2, tile.height / 2), tile.width * frame.safeScale / 2)

    /** Whether [inner] lies within this rectangle, allowing for float rounding. */
    private fun Rect.encloses(inner: Rect) =
        inner.left >= left - 1e-3f && inner.top >= top - 1e-3f &&
            inner.right <= right + 1e-3f && inner.bottom <= bottom + 1e-3f

    @Test
    fun roundedSquaresKeepTheClassicCornerLayout() {
        val placement = placeTileFace(tile, roundedSquare, metrics, label)
        assertEquals(Rect(60f, 60f, 140f, 140f), placement.icon)
        assertEquals(Offset(12f, 200f - 12f - 20f), placement.label)
        assertEquals(176f, tileLabelMaxWidth(tile, roundedSquare, metrics), 1e-3f)
    }

    @Test
    fun aBadgeInABottomCornerMovesOrShortensTheLabelOfRoundedSquares() {
        val badgeAtStart = metrics.copy(badgeStart = 30f)
        assertEquals(Offset(30f, 168f), placeTileFace(tile, roundedSquare, badgeAtStart, label).label)
        assertEquals(158f, tileLabelMaxWidth(tile, roundedSquare, badgeAtStart), 1e-3f)
        val badgeAtEnd = metrics.copy(badgeEnd = 30f)
        assertEquals(Offset(12f, 168f), placeTileFace(tile, roundedSquare, badgeAtEnd, label).label)
        assertEquals(158f, tileLabelMaxWidth(tile, roundedSquare, badgeAtEnd), 1e-3f)
    }

    @Test
    fun aBadgeOnAShapedTileMovesOnlyLabelsThatWouldReachIt() {
        val badgeAtStart = metrics.copy(badgeStart = 50f)
        val badgeAtEnd = metrics.copy(badgeEnd = 50f)
        // The safe area starts at 30, the badge ends at 50.
        assertEquals(120f, tileLabelMaxWidth(tile, circle, badgeAtStart), 1e-3f)
        assertEquals(120f, tileLabelMaxWidth(tile, circle, badgeAtEnd), 1e-3f)
        val long = Size(120f, 20f)
        assertEquals(50f, placeTileFace(tile, circle, badgeAtStart, long).label.x, 1e-3f)
        assertEquals(30f, placeTileFace(tile, circle, badgeAtEnd, long).label.x, 1e-3f)
        assertEquals(placeTileFace(tile, circle, metrics, label), placeTileFace(tile, circle, badgeAtStart, label))
    }

    @Test
    fun aTallLabelOnARoundedSquarePushesTheIconUpAndShrinksIt() {
        // Two lines reach to y = 128; the icon must end 4 above it.
        val twoLines = Size(150f, 60f)
        val moved = placeTileFace(tile, roundedSquare, metrics, twoLines)
        assertEquals(124f, moved.icon.bottom, 1e-3f)
        assertEquals(80f, moved.icon.width, 1e-3f)
        // Taller still, the icon also shrinks to stay below the top padding.
        val crowded = placeTileFace(tile, roundedSquare, metrics, Size(150f, 120f))
        assertEquals(12f, crowded.icon.top, 1e-3f)
        assertEquals(64f, crowded.icon.bottom, 1e-3f)
    }

    @Test
    fun shapedTilesCenterIconAndLabelInsideTheSafeArea() {
        val placement = placeTileFace(tile, circle, metrics, label)
        val safe = safeArea(circle)
        val labelRect = Rect(placement.label, label)
        assertTrue(safe.encloses(placement.icon))
        assertTrue(safe.encloses(labelRect))
        assertEquals(tile.width / 2, placement.icon.center.x, 1e-3f)
        assertEquals(tile.width / 2, labelRect.center.x, 1e-3f)
        assertEquals(placement.icon.bottom + metrics.gap, labelRect.top, 1e-3f)
        assertEquals(tile.height / 2, (placement.icon.top + labelRect.bottom) / 2, 1e-3f)
    }

    @Test
    fun tightShapesShrinkTheIcon() {
        val tight = TileFaceFrame(centered = 1f, safeScale = 0.4f)
        val placement = placeTileFace(tile, tight, metrics, label)
        assertEquals(80f - 20f - 4f, placement.icon.width, 1e-3f)
        assertTrue(safeArea(tight).encloses(Rect(placement.label, label)))
    }

    @Test
    fun withoutLabelTheIconIsCenteredInEveryLayout() {
        for (frame in listOf(roundedSquare, circle)) {
            val placement = placeTileFace(tile, frame, metrics, label = null)
            assertEquals(Offset(100f, 100f), placement.icon.center)
            assertEquals(80f, placement.icon.width, 1e-3f)
        }
    }

    @Test
    fun labelsOnShapedTilesAreNoWiderThanTheSafeArea() {
        assertEquals(140f, tileLabelMaxWidth(tile, circle, metrics), 1e-3f)
    }

    @Test
    fun halfwayThroughAMorphTheFaceIsHalfwayBetweenLayouts() {
        val from = placeTileFace(tile, roundedSquare, metrics, label)
        val to = placeTileFace(tile, circle.copy(safeScale = roundedSquare.safeScale), metrics, label)
        val halfway = placeTileFace(tile, TileFaceFrame(0.5f, roundedSquare.safeScale), metrics, label)
        assertEquals((from.label.x + to.label.x) / 2, halfway.label.x, 1e-3f)
        assertEquals((from.icon.top + to.icon.top) / 2, halfway.icon.top, 1e-3f)
    }

    @Test
    fun wideTilesUseTheirShorterSideForTheIcon() {
        val wide = Size(400f, 200f)
        val placement = placeTileFace(wide, roundedSquare, metrics, label = null)
        assertEquals(80f, placement.icon.width, 1e-3f)
        assertEquals(Offset(200f, 100f), placement.icon.center)
    }

    @Test
    fun faceBoundsOfRoundedSquaresAreInsetByThePadding() {
        assertEquals(Rect(6f, 6f, 194f, 194f), faceContentBounds(tile, roundedSquare, padding = 6f))
        assertEquals(Rect(6f, 6f, 394f, 194f), faceContentBounds(Size(400f, 200f), roundedSquare, padding = 6f))
    }

    @Test
    fun faceBoundsOfShapedTilesAreTheCenteredSafeArea() {
        val bounds = faceContentBounds(tile, circle, padding = 6f)
        assertEquals(Rect(Offset(100f, 100f), 70f), bounds)
    }

    @Test
    fun faceBoundsMorphBetweenTheTwoLayouts() {
        val halfway = faceContentBounds(tile, TileFaceFrame(centered = 0.5f, safeScale = 0.7f), padding = 6f)
        val from = faceContentBounds(tile, roundedSquare, padding = 6f)
        val to = faceContentBounds(tile, circle, padding = 6f)
        assertEquals((from.left + to.left) / 2, halfway.left, 1e-3f)
        assertEquals((from.bottom + to.bottom) / 2, halfway.bottom, 1e-3f)
    }

    /** Four tiles per row at font scale 2.0: the icon stays and the name goes, instead of only "…" being left. */
    @Test
    fun aNameThatWouldSqueezeOutTheIconIsLeftOut() {
        val small = Size(66f, 66f)
        val bigText = Size(20f, 40f)
        assertFalse(labelFits(small, roundedSquare, metrics, bigText, mayCrowdIcon = false))
        assertFalse(labelFits(small, circle, metrics, bigText, mayCrowdIcon = false))
        assertTrue(labelFits(tile, roundedSquare, metrics, label, mayCrowdIcon = false))
        assertTrue(labelFits(tile, circle, metrics, label, mayCrowdIcon = false))
        // A prompt may push the icon aside, but never leaves the tile itself.
        assertTrue(labelFits(small, roundedSquare, metrics, bigText, mayCrowdIcon = true))
        assertFalse(labelFits(small, roundedSquare, metrics, Size(40f, 80f), mayCrowdIcon = true))
    }
}
