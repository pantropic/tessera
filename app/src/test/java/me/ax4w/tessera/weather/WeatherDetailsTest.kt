// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.weather

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Tests for the facts below the weather screen's forecast: wind direction, UV bands, times, rain. */
class WeatherDetailsTest {

    @Test
    fun windDirectionsRoundToTheNearestOfEightPoints() {
        assertEquals(CompassPoint.North, CompassPoint.of(0))
        assertEquals(CompassPoint.North, CompassPoint.of(22))
        assertEquals(CompassPoint.NorthEast, CompassPoint.of(23))
        assertEquals(CompassPoint.East, CompassPoint.of(90))
        assertEquals(CompassPoint.SouthWest, CompassPoint.of(225))
        assertEquals(CompassPoint.SouthWest, CompassPoint.of(247))
        assertEquals(CompassPoint.West, CompassPoint.of(248))
        assertEquals(CompassPoint.NorthWest, CompassPoint.of(315))
        assertEquals(CompassPoint.North, CompassPoint.of(350))
        assertEquals(CompassPoint.North, CompassPoint.of(360))
        assertEquals(CompassPoint.NorthWest, CompassPoint.of(-45))
    }

    @Test
    fun aCalmOrAnUnknownDirectionNamesNoWind() {
        assertEquals(CompassPoint.East, CompassPoint.ofWind(speed = 12, degrees = 90))
        assertNull(CompassPoint.ofWind(speed = 0, degrees = 90))
        assertNull(CompassPoint.ofWind(speed = 12, degrees = null))
    }

    @Test
    fun uvIndexFallsIntoTheWhoBandsAfterRounding() {
        assertEquals(UvLevel.Low, UvLevel.of(0.0))
        assertEquals(UvLevel.Low, UvLevel.of(2.4))
        assertEquals(UvLevel.Moderate, UvLevel.of(2.5))
        assertEquals(UvLevel.Moderate, UvLevel.of(5.0))
        assertEquals(UvLevel.High, UvLevel.of(7.0))
        assertEquals(UvLevel.VeryHigh, UvLevel.of(8.0))
        assertEquals(UvLevel.VeryHigh, UvLevel.of(10.4))
        assertEquals(UvLevel.Extreme, UvLevel.of(11.0))
    }

    @Test
    fun clockTimesFollowTheDevicesClock() {
        assertEquals("07:41", formatClockTime(7 * 60 + 41, is24Hour = true, Locale.US))
        assertEquals("16:04", formatClockTime(16 * 60 + 4, is24Hour = true, Locale.US))
        assertEquals("4:04 PM", formatClockTime(16 * 60 + 4, is24Hour = false, Locale.US))
        assertEquals("00:00", formatClockTime(0, is24Hour = true, Locale.US))
    }

    @Test
    fun smallOrUnknownChancesOfRainAreNotShown() {
        assertNull(shownPrecipitationChance(null))
        assertNull(shownPrecipitationChance(0))
        assertNull(shownPrecipitationChance(MIN_SHOWN_PRECIPITATION_CHANCE - 1))
        assertEquals(MIN_SHOWN_PRECIPITATION_CHANCE, shownPrecipitationChance(MIN_SHOWN_PRECIPITATION_CHANCE))
        assertEquals(80, shownPrecipitationChance(80))
    }
}
