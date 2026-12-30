// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.tiles

import me.ax4w.tessera.settings.TileColorSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TileColorChoiceTest {

    private val own = listOf(1, 2)

    @Test
    fun eachChoiceHasItsPaint() {
        assertEquals(TilePaint.Theme, TileColorChoice(TileColorSource.Theme).paint(own))
        assertEquals(TilePaint.Custom(2), TileColorChoice(TileColorSource.Custom, 1).paint(own))
        assertEquals(TilePaint.AppColor, TileColorChoice(TileColorSource.Apps).paint(own))
    }

    @Test
    fun noChoiceOrARemovedColorFollowsTheSettings() {
        assertNull(null.paint(own))
        assertNull(TileColorChoice(TileColorSource.Custom, 4).paint(own))
    }
}
