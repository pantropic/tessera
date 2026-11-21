// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.weather

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests for [TemperatureUnit] and [TemperatureScale]. */
class TemperatureUnitTest {

    @Test
    fun followSystemUsesFahrenheitOnlyWhereTheLocaleDoes() {
        for (country in listOf("US", "LR", "MM", "BS", "BZ", "KY", "PW")) {
            assertEquals(country, TemperatureScale.Fahrenheit, TemperatureUnit.System.resolve(Locale.Builder().setRegion(country).setLanguage("en").build()))
        }
        for (country in listOf("DE", "GB", "FR", "JP", "CA", "AU")) {
            assertEquals(country, TemperatureScale.Celsius, TemperatureUnit.System.resolve(Locale.Builder().setRegion(country).setLanguage("en").build()))
        }
    }

    @Test
    fun aLocaleWithoutACountryGetsCelsius() {
        assertEquals(TemperatureScale.Celsius, TemperatureUnit.System.resolve(Locale.ENGLISH))
    }

    @Test
    fun fixedChoicesIgnoreTheLocale() {
        assertEquals(TemperatureScale.Celsius, TemperatureUnit.Celsius.resolve(Locale.US))
        assertEquals(TemperatureScale.Fahrenheit, TemperatureUnit.Fahrenheit.resolve(Locale.GERMANY))
    }

    @Test
    fun storedNamesDecodeAndUnknownOnesFallBack() {
        assertEquals(TemperatureUnit.Fahrenheit, TemperatureUnit.fromName("Fahrenheit"))
        assertEquals(TemperatureUnit.Celsius, TemperatureUnit.fromName("Celsius"))
        assertEquals(TemperatureUnit.System, TemperatureUnit.fromName(null))
        assertEquals(TemperatureUnit.System, TemperatureUnit.fromName("Kelvin"))
        assertEquals(TemperatureUnit.Celsius, TemperatureUnit.fromName("Kelvin", default = TemperatureUnit.Celsius))
        assertEquals(TemperatureUnit.System, TemperatureUnit.fromName("celsius"))
    }

    @Test
    fun everyUnitRoundTripsThroughItsName() {
        for (unit in TemperatureUnit.entries) assertEquals(unit, TemperatureUnit.fromName(unit.name))
    }

    @Test
    fun convertsBetweenScales() {
        assertEquals(32.0, TemperatureScale.Celsius.convert(0.0, TemperatureScale.Fahrenheit), 1e-9)
        assertEquals(212.0, TemperatureScale.Celsius.convert(100.0, TemperatureScale.Fahrenheit), 1e-9)
        assertEquals(-40.0, TemperatureScale.Fahrenheit.convert(-40.0, TemperatureScale.Celsius), 1e-9)
        assertEquals(37.0, TemperatureScale.Fahrenheit.convert(98.6, TemperatureScale.Celsius), 1e-9)
        assertEquals(12.5, TemperatureScale.Celsius.convert(12.5, TemperatureScale.Celsius), 0.0)
    }
}
