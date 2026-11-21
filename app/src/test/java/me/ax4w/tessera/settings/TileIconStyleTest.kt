// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for the persisted representation and defaults of the tile icon settings. */
class TileIconStyleTest {

    @Test
    fun everyStyleRoundTripsThroughItsName() {
        for (style in TileIconStyle.entries) assertEquals(style, TileIconStyle.fromName(style.name))
    }

    @Test
    fun storedNamesAreStable() {
        assertEquals(listOf("Themed", "Colored"), TileIconStyle.entries.map { it.name })
    }

    @Test
    fun unknownOrMissingNamesFallBackToTheDefault() {
        assertEquals(TileIconStyle.Themed, TileIconStyle.fromName(null))
        assertEquals(TileIconStyle.Themed, TileIconStyle.fromName("Sepia"))
        assertEquals(TileIconStyle.Colored, TileIconStyle.fromName("Sepia", default = TileIconStyle.Colored))
    }

    @Test
    fun defaultsAreThemedWithGeneratedIcons() {
        val defaults = LauncherSettings()
        assertEquals(TileIconStyle.Themed, defaults.tileIconStyle)
        assertTrue(defaults.themeAllAppIcons)
    }
}
