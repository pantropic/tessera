// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.weather

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Locale
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for [deriveWeatherState], [needsRefresh], [targetCoordinates] and the weather cache file. */
class WeatherStateTest {

    private val berlin = WeatherLocation.City("Berlin", 52.5237, 13.4053)
    private val berlinPoint = Coordinates(52.52, 13.41)
    private val celsius = TemperatureScale.Celsius

    private fun state(
        location: WeatherLocation?,
        cache: WeatherCache = WeatherCache(),
        permission: Boolean = true,
        scale: TemperatureScale = celsius,
    ) = deriveWeatherState(location, scale, permission, cache)

    @Test
    fun withoutALocationThereIsNothingToShow() {
        assertEquals(WeatherState.NoLocation, state(null))
        assertEquals(WeatherState.NoLocation, state(null, WeatherCache(weather = weather(berlinPoint))))
    }

    @Test
    fun currentLocationNeedsThePermission() {
        assertEquals(WeatherState.NeedsPermission, state(WeatherLocation.Automatic, permission = false))
        // A city never needs it.
        assertEquals(WeatherState.Loading, state(berlin, permission = false))
    }

    @Test
    fun currentLocationWaitsForItsPositionThenForTheWeather() {
        assertEquals(WeatherState.Loading, state(WeatherLocation.Automatic))
        val located = WeatherCache(deviceLocation = berlinPoint)
        assertEquals(WeatherState.Loading, state(WeatherLocation.Automatic, located))
        val loaded = located.copy(weather = weather(berlinPoint))
        assertEquals(WeatherState.Loaded(weather(berlinPoint), stale = false), state(WeatherLocation.Automatic, loaded))
    }

    @Test
    fun cachedWeatherForAnotherPlaceIsNotShown() {
        val cache = WeatherCache(weather = weather(Coordinates(48.14, 11.58)))
        assertEquals(WeatherState.Loading, state(berlin, cache))
    }

    @Test
    fun aFailedRefreshWithoutDataIsAnError() {
        assertEquals(WeatherState.Error, state(berlin, WeatherCache(refreshFailed = true)))
        assertEquals(WeatherState.Error, state(WeatherLocation.Automatic, WeatherCache(refreshFailed = true)))
    }

    @Test
    fun aFailedRefreshKeepsShowingTheOldDataAsStale() {
        val cache = WeatherCache(weather = weather(berlinPoint), refreshFailed = true)
        assertEquals(WeatherState.Loaded(weather(berlinPoint), stale = true), state(berlin, cache))
    }

    @Test
    fun cachedTemperaturesAreConvertedToTheChosenUnit() {
        val cache = WeatherCache(weather = weather(berlinPoint, TemperatureScale.Celsius))
        val loaded = state(berlin, cache, scale = TemperatureScale.Fahrenheit) as WeatherState.Loaded
        assertEquals(TemperatureScale.Fahrenheit, loaded.weather.scale)
        assertEquals(50.0, loaded.weather.temperature, 1e-9)
        assertEquals(53.6, loaded.weather.high, 1e-9)
        assertEquals(listOf(48.2, 46.4, 44.6, 42.8, 41.0, 39.2), loaded.weather.nextHours.map { it.temperature })
        assertEquals(listOf(53.6, 57.2), loaded.weather.days.map { it.high })
        assertEquals(listOf(39.2, 42.8), loaded.weather.days.map { it.low })
    }

    @Test
    fun targetIsTheRoundedCityOrTheSavedDevicePosition() {
        assertNull(targetCoordinates(null, WeatherCache(deviceLocation = berlinPoint)))
        assertNull(targetCoordinates(WeatherLocation.Automatic, WeatherCache()))
        assertEquals(berlinPoint, targetCoordinates(WeatherLocation.Automatic, WeatherCache(deviceLocation = berlinPoint)))
        assertEquals(berlinPoint, targetCoordinates(berlin, WeatherCache()))
    }

    @Test
    fun refreshesWhenMissingOldOrFailed() {
        val now = 10 * WEATHER_STALE_AFTER_MS
        val fresh = WeatherCache(weather = weather(berlinPoint, fetchedAt = now - 1000))
        assertFalse(needsRefresh(berlin, fresh, now))
        assertTrue(needsRefresh(berlin, WeatherCache(), now))
        assertTrue(needsRefresh(berlin, WeatherCache(weather = weather(Coordinates(1.0, 1.0), fetchedAt = now)), now))
        assertTrue(needsRefresh(berlin, WeatherCache(weather = weather(berlinPoint, fetchedAt = now - WEATHER_STALE_AFTER_MS - 1)), now))
        assertFalse(needsRefresh(berlin, WeatherCache(weather = weather(berlinPoint, fetchedAt = now - WEATHER_STALE_AFTER_MS)), now))
        assertTrue(needsRefresh(berlin, fresh.copy(refreshFailed = true), now))
    }

    @Test
    fun neverRefreshesWithoutAPlaceToFetchFor() {
        assertFalse(needsRefresh(null, WeatherCache(), 0))
        assertFalse(needsRefresh(WeatherLocation.Automatic, WeatherCache(), 0))
    }

    @Test
    fun cacheFileRoundTrips() = runTest {
        val cache = WeatherCache(
            weather(berlinPoint, fetchedAt = 99),
            deviceLocation = berlinPoint,
            deviceLocationAt = 5,
            refreshFailed = true,
        )
        val bytes = ByteArrayOutputStream().also { WeatherCacheSerializer.writeTo(cache, it) }.toByteArray()
        assertEquals(cache, WeatherCacheSerializer.readFrom(ByteArrayInputStream(bytes)))
    }

    @Test
    fun cacheFileIgnoresUnknownFieldsAndFillsMissingOnes() = runTest {
        val text = """{"deviceLocation": {"latitude": 1.0, "longitude": 2.0}, "added": "later"}"""
        val read = WeatherCacheSerializer.readFrom(ByteArrayInputStream(text.encodeToByteArray()))
        assertEquals(WeatherCache(deviceLocation = Coordinates(1.0, 2.0)), read)
    }

    @Test
    fun formatsTemperaturesAndHours() {
        assertEquals("12°", formatTemperature(12.4))
        assertEquals("13°", formatTemperature(12.5))
        assertEquals("-3°", formatTemperature(-2.6))
        assertEquals("0°", formatTemperature(-0.3))
        assertEquals("14", formatHour(14, is24Hour = true, Locale.US))
        assertEquals("02", formatHour(2, is24Hour = true, Locale.US))
        assertEquals("2 PM", formatHour(14, is24Hour = false, Locale.US))
        assertEquals("12 AM", formatHour(0, is24Hour = false, Locale.US))
    }

    /** Data from before an update lacks the new fields; it must not wait half an hour to get them. */
    @Test
    fun dataFetchedByAnOlderTesseraIsFetchedAgain() {
        val now = 10_000_000L
        val current = weather(Coordinates(52.52, 13.42), fetchedAt = now)
        assertFalse(needsRefresh(WeatherLocation.City("Berlin", 52.52, 13.42), WeatherCache(weather = current), now))
        val old = current.copy(dataVersion = WEATHER_DATA_VERSION - 1)
        assertTrue(needsRefresh(WeatherLocation.City("Berlin", 52.52, 13.42), WeatherCache(weather = old), now))
    }
}
