// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.weather

import java.time.LocalDate
import java.util.Locale
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for the weather model: old caches and the names of forecast days. */
class WeatherTest {

    /** A cache written before the daily forecast existed still loads, without days. */
    @Test
    fun aCacheWithoutDaysLoads() {
        val old = """
            {"weather": {"coordinates": {"latitude": 52.52, "longitude": 13.42}, "scale": "Celsius",
              "temperature": 5.4, "condition": "PartlyCloudy", "isDay": true, "high": 5.6, "low": 1.2,
              "nextHours": [{"hour": 15, "temperature": 5.1, "condition": "Cloudy", "isDay": true}],
              "fetchedAt": 1234},
             "refreshFailed": false}
        """.trimIndent()
        val cache = Json { ignoreUnknownKeys = true }.decodeFromString(WeatherCache.serializer(), old)
        val weather = cache.weather!!
        assertEquals(5.6, weather.high, 1e-9)
        assertEquals(1, weather.nextHours.size)
        assertTrue(weather.days.isEmpty())
        assertNull(weather.feelsLike)
        assertNull(weather.windSpeed)
        assertNull(weather.nextHours.single().precipitationChance)
        assertEquals(0, weather.dataVersion)
    }

    @Test
    fun todaysForecastIsTheDayWithTodaysDate() {
        val days = weather().days
        assertEquals(days[1], todaysForecast(days, days[1].date))
        assertNull(todaysForecast(days, days[1].date.plusDays(1)))
        assertNull(todaysForecast(emptyList(), days[0].date))
    }

    @Test
    fun convertingTheScaleConvertsWhatItFeelsLikeAndTheWind() {
        val celsius = weather().copy(feelsLike = 0.0, humidity = 70, windSpeed = 16.09344, windDirection = 90)
        val fahrenheit = celsius.convertedTo(TemperatureScale.Fahrenheit)
        assertEquals(32.0, fahrenheit.feelsLike!!, 1e-9)
        assertEquals(10.0, fahrenheit.windSpeed!!, 1e-9)
        assertEquals(70, fahrenheit.humidity)
        assertEquals(90, fahrenheit.windDirection)
        assertNull(weather().convertedTo(TemperatureScale.Fahrenheit).windSpeed)
    }

    @Test
    fun todayHasNoWeekdayAndOtherDaysHaveTheirShortName() {
        val today = LocalDate.of(2026, 12, 10) // A Thursday.
        assertNull(formatDay(today, today, Locale.US))
        assertEquals("Fri", formatDay(today.plusDays(1), today, Locale.US))
        assertEquals("Mi.", formatDay(today.plusDays(6), today, Locale.GERMANY))
    }

    @Test
    fun upcomingDaysDropThePast() {
        val today = LocalDate.of(2026, 12, 10)
        val days = (-1L..2L).map { DayForecast(today.plusDays(it).toEpochDay(), 5.0, 1.0, WeatherCondition.Fog) }
        assertEquals((0L..2L).map { today.plusDays(it) }, upcomingDays(days, today).map { it.date })
    }
}
