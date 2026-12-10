// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Tests for [spreadGap], which decides whether a foldable shows two pages side by side. */
class HomeSpreadTest {

    /** [spreadGap] with halves of at least 800 px. */
    private fun gap(windowWidth: Int, folds: List<FoldLine>, gutter: Int = 0) =
        spreadGap(windowWidth, folds, minPaneWidth = 800, gutter = gutter)

    @Test
    fun aVerticalCreaseSpreadsTheWindowWithoutAGap() {
        assertEquals(0, gap(2000, listOf(FoldLine(1000, 1000, vertical = true))))
    }

    @Test
    fun aHingeBetweenTwoScreensBecomesTheGap() {
        assertEquals(80, gap(2080, listOf(FoldLine(1000, 1080, vertical = true))))
    }

    @Test
    fun aSidewaysCreaseSplitsTheWindowDownTheMiddle() {
        assertEquals(0, gap(2000, listOf(FoldLine(0, 2000, vertical = false))))
        assertNull(gap(1400, listOf(FoldLine(0, 1400, vertical = false))))
    }

    @Test
    fun noFoldASidewaysHingeOrTooNarrowHalvesKeepOnePage() {
        assertNull(gap(1599, emptyList()))
        assertNull(gap(2000, listOf(FoldLine(0, 2000, vertical = false, occludes = true))))
        assertNull(gap(2000, listOf(FoldLine(600, 600, vertical = true))))
    }

    /** Without a fold, a window wide enough for two halves beside the gutter is split, in either orientation. */
    @Test
    fun aWideWindowWithoutAFoldIsSplitWithAGutter() {
        assertEquals(48, gap(2560, emptyList(), gutter = 48))
        assertEquals(48, gap(1648, emptyList(), gutter = 48))
        assertNull(gap(1647, emptyList(), gutter = 48))
    }

    /** A fold decides on its own, however wide the window is. */
    @Test
    fun aFoldWinsOverTheWidth() {
        assertNull(gap(2560, listOf(FoldLine(0, 2560, vertical = false, occludes = true)), gutter = 48))
    }

    /** Folded, the start page is the whole pager and rests at its left edge either way. */
    @Test
    fun aSinglePageRestsAtTheLeftEdge() {
        assertEquals(0, pageLeftAtHome(index = 0, pageSize = 1080, pageSpacing = 0, viewportWidth = 1080, rtl = false))
        assertEquals(0, pageLeftAtHome(index = 0, pageSize = 1080, pageSpacing = 0, viewportWidth = 1080, rtl = true))
    }

    /** Unfolded, the main grid (page 1) rests right of the crease, or left of it in RTL. */
    @Test
    fun theMainGridRestsBesideTheCrease() {
        assertEquals(0, pageLeftAtHome(index = 0, pageSize = 1000, pageSpacing = 80, viewportWidth = 2080, rtl = false))
        assertEquals(1080, pageLeftAtHome(index = 1, pageSize = 1000, pageSpacing = 80, viewportWidth = 2080, rtl = false))
        assertEquals(1080, pageLeftAtHome(index = 0, pageSize = 1000, pageSpacing = 80, viewportWidth = 2080, rtl = true))
        assertEquals(0, pageLeftAtHome(index = 1, pageSize = 1000, pageSpacing = 80, viewportWidth = 2080, rtl = true))
    }
}
