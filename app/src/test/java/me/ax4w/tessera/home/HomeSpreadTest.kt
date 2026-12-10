// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Tests for [spreadGap], which decides whether a foldable shows two pages side by side. */
class HomeSpreadTest {

    /** [spreadGap] with halves of at least 800 px, splitting fold-less windows only from [splitWidth]. */
    private fun gap(windowWidth: Int, folds: List<FoldLine>, splitWidth: Int = 3000, gutter: Int = 0) =
        spreadGap(windowWidth, folds, minPaneWidth = 800, splitWidth = splitWidth, gutter = gutter)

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
        assertNull(gap(2000, emptyList()))
        assertNull(gap(2000, listOf(FoldLine(0, 2000, vertical = false, occludes = true))))
        assertNull(gap(2000, listOf(FoldLine(600, 600, vertical = true))))
    }

    /** Without a fold, only a window as wide as a tablet's is split, with the gutter between its halves. */
    @Test
    fun aWideWindowWithoutAFoldIsSplitWithAGutter() {
        assertEquals(48, gap(2560, emptyList(), splitWidth = 1680, gutter = 48))
        assertEquals(48, gap(1680, emptyList(), splitWidth = 1680, gutter = 48))
        assertNull(gap(1600, emptyList(), splitWidth = 1680, gutter = 48))
    }

    /** A fold decides on its own, however wide the window is. */
    @Test
    fun aFoldWinsOverTheWidth() {
        assertNull(gap(2560, listOf(FoldLine(0, 2560, vertical = false, occludes = true)), splitWidth = 1680, gutter = 48))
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
