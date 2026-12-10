// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.weather

import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests for [SpeedUnit]. */
class SpeedUnitTest {

    @Test
    fun convertsBetweenUnits() {
        assertEquals(10.0, SpeedUnit.KilometersPerHour.convert(16.09344, SpeedUnit.MilesPerHour), 1e-9)
        assertEquals(16.09344, SpeedUnit.MilesPerHour.convert(10.0, SpeedUnit.KilometersPerHour), 1e-9)
        assertEquals(7.0, SpeedUnit.MilesPerHour.convert(7.0, SpeedUnit.MilesPerHour), 0.0)
    }
}
