// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.weather

import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests for [fitColumns]: the hours row shows only whole hours, edge to edge. */
class ColumnFitTest {

    @Test
    fun asManyColumnsAsFitWidenToFillTheRow() {
        val fit = fitColumns(available = 320f, minWidth = 48f, gap = 12f)
        assertEquals(5, fit.count)
        assertEquals(320f, fit.count * fit.width + (fit.count - 1) * 12f, 1e-3f)
        assertEquals(54.4f, fit.width, 1e-3f)
    }

    @Test
    fun columnsThatFitExactlyKeepTheirWidth() {
        assertEquals(ColumnFit(4, 50f), fitColumns(available = 236f, minWidth = 50f, gap = 12f))
    }

    @Test
    fun aRowTooNarrowForOneColumnStillGetsOneOfItsWidth() {
        assertEquals(ColumnFit(1, 30f), fitColumns(available = 30f, minWidth = 48f, gap = 12f))
    }
}
