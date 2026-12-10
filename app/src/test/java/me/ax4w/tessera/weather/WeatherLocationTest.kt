// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Tests for [WeatherLocation] storage and [Coordinates]. */
class WeatherLocationTest {

    @Test
    fun automaticRoundTrips() {
        val text = WeatherLocation.encode(WeatherLocation.Automatic)
        assertEquals(WeatherLocation.Automatic, WeatherLocation.decode(text))
    }

    @Test
    fun cityRoundTripsWithAnyCharacters() {
        val city = WeatherLocation.City("Zürich \"Altstadt\"", 47.3769, 8.5417)
        assertEquals(city, WeatherLocation.decode(WeatherLocation.encode(city)))
    }

    @Test
    fun notSetIsNullBothWays() {
        assertNull(WeatherLocation.encode(null))
        assertNull(WeatherLocation.decode(null))
    }

    @Test
    fun unreadableOrUnknownValuesDecodeAsNotSet() {
        assertNull(WeatherLocation.decode(""))
        assertNull(WeatherLocation.decode("not json"))
        assertNull(WeatherLocation.decode("""{"type": "satellite"}"""))
        assertNull(WeatherLocation.decode("""{"type": "city", "name": "Berlin"}"""))
    }

    @Test
    fun unknownFieldsAreIgnored() {
        val text = """{"type": "city", "name": "Berlin", "latitude": 52.52, "longitude": 13.4, "since": 2027}"""
        assertEquals(WeatherLocation.City("Berlin", 52.52, 13.4), WeatherLocation.decode(text))
    }

    @Test
    fun coordinatesRoundToTwoDecimals() {
        assertEquals(Coordinates(52.52, 13.41), Coordinates(52.5237, 13.4053).rounded())
        assertEquals(Coordinates(-33.87, -70.67), Coordinates(-33.8688, -70.6693).rounded())
        assertEquals(Coordinates(0.0, 0.0), Coordinates(0.004, -0.004).rounded().let { Coordinates(it.latitude + 0.0, it.longitude + 0.0) })
    }

    @Test
    fun cityCoordinatesMatchItsFields() {
        assertEquals(Coordinates(1.0, 2.0), WeatherLocation.City("X", 1.0, 2.0).coordinates)
    }

    @Test
    fun placeNameIsTheCityOrTheDetectedTown() {
        assertEquals("Berlin", WeatherLocation.City("Berlin", 52.52, 13.41).placeName(detectedPlace = "Potsdam"))
        assertEquals("Potsdam", WeatherLocation.Automatic.placeName(detectedPlace = "Potsdam"))
        assertNull(WeatherLocation.Automatic.placeName(detectedPlace = null))
    }
}
