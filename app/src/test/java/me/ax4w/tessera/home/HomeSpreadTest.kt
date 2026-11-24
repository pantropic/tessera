// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Tests for [spreadGap], which decides whether a foldable shows two pages side by side. */
class HomeSpreadTest {

    @Test
    fun aVerticalCreaseSpreadsTheWindowWithoutAGap() {
        assertEquals(0, spreadGap(2000, listOf(FoldLine(1000, 1000, vertical = true)), minPaneWidth = 800))
    }

    @Test
    fun aHingeBetweenTwoScreensBecomesTheGap() {
        assertEquals(80, spreadGap(2080, listOf(FoldLine(1000, 1080, vertical = true)), minPaneWidth = 800))
    }

    @Test
    fun aSidewaysCreaseSplitsTheWindowDownTheMiddle() {
        assertEquals(0, spreadGap(2000, listOf(FoldLine(0, 2000, vertical = false)), minPaneWidth = 800))
        assertNull(spreadGap(1400, listOf(FoldLine(0, 1400, vertical = false)), minPaneWidth = 800))
    }

    @Test
    fun noFoldASidewaysHingeOrTooNarrowHalvesKeepOnePage() {
        assertNull(spreadGap(2000, emptyList(), minPaneWidth = 800))
        assertNull(spreadGap(2000, listOf(FoldLine(0, 2000, vertical = false, occludes = true)), minPaneWidth = 800))
        assertNull(spreadGap(2000, listOf(FoldLine(600, 600, vertical = true)), minPaneWidth = 800))
    }
}
