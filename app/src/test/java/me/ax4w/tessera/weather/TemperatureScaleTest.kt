// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.weather

import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests for [TemperatureScale]. */
class TemperatureScaleTest {

    @Test
    fun storedNamesDecodeAndUnknownOnesFallBackToCelsius() {
        assertEquals(TemperatureScale.Fahrenheit, TemperatureScale.fromName("Fahrenheit"))
        assertEquals(TemperatureScale.Celsius, TemperatureScale.fromName("Celsius"))
        assertEquals(TemperatureScale.Celsius, TemperatureScale.fromName(null))
        assertEquals(TemperatureScale.Celsius, TemperatureScale.fromName("System"))
        assertEquals(TemperatureScale.Celsius, TemperatureScale.fromName("Kelvin"))
    }

    @Test
    fun everyScaleRoundTripsThroughItsName() {
        for (scale in TemperatureScale.entries) assertEquals(scale, TemperatureScale.fromName(scale.name))
    }

    @Test
    fun convertsBetweenScales() {
        assertEquals(32.0, TemperatureScale.Celsius.convert(0.0, TemperatureScale.Fahrenheit), 1e-9)
        assertEquals(212.0, TemperatureScale.Celsius.convert(100.0, TemperatureScale.Fahrenheit), 1e-9)
        assertEquals(-40.0, TemperatureScale.Fahrenheit.convert(-40.0, TemperatureScale.Celsius), 1e-9)
        assertEquals(37.0, TemperatureScale.Fahrenheit.convert(98.6, TemperatureScale.Celsius), 1e-9)
        assertEquals(12.5, TemperatureScale.Celsius.convert(12.5, TemperatureScale.Celsius), 0.0)
    }

    @Test
    fun windSpeedsFollowTheScaleAndConvert() {
        assertEquals(SpeedUnit.KilometersPerHour, TemperatureScale.Celsius.speedUnit)
        assertEquals(SpeedUnit.MilesPerHour, TemperatureScale.Fahrenheit.speedUnit)
        assertEquals(10.0, SpeedUnit.KilometersPerHour.convert(16.09344, SpeedUnit.MilesPerHour), 1e-9)
        assertEquals(16.09344, SpeedUnit.MilesPerHour.convert(10.0, SpeedUnit.KilometersPerHour), 1e-9)
        assertEquals(7.0, SpeedUnit.MilesPerHour.convert(7.0, SpeedUnit.MilesPerHour), 0.0)
    }
}
