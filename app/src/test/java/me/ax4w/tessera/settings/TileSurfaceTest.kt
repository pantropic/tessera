// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests for reading the "Tile look" setting, including the "Glass tiles" switch it replaced. */
class TileSurfaceTest {

    @Test
    fun aStoredChoiceIsReadByName() {
        TileSurface.entries.forEach { assertEquals(it, TileSurface.decode(it.name, legacyGlass = null)) }
    }

    /** Users who had "Glass tiles" on keep glass tiles; everybody else keeps solid ones. */
    @Test
    fun theOldGlassSwitchDecidesWhileNoChoiceIsStored() {
        assertEquals(TileSurface.Glass, TileSurface.decode(null, legacyGlass = true))
        assertEquals(TileSurface.Solid, TileSurface.decode(null, legacyGlass = false))
        assertEquals(TileSurface.Solid, TileSurface.decode(null, legacyGlass = null))
    }

    @Test
    fun aStoredChoiceWinsOverTheOldSwitch() {
        assertEquals(TileSurface.Frosted, TileSurface.decode("Frosted", legacyGlass = false))
        assertEquals(TileSurface.Solid, TileSurface.decode("Solid", legacyGlass = true))
    }

    @Test
    fun anUnknownNameFallsBackToTheOldSwitch() {
        assertEquals(TileSurface.Glass, TileSurface.decode("Liquid", legacyGlass = true))
        assertEquals(TileSurface.Solid, TileSurface.decode("Liquid", legacyGlass = null))
    }
}
