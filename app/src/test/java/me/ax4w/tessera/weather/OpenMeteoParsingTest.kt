// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.weather

import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for the Open-Meteo request builders and response parsers. */
class OpenMeteoParsingTest {

    /** A trimmed but realistic forecast response for Berlin, requested with `timezone=auto`. */
    private val forecastJson = """
        {
          "latitude": 52.52, "longitude": 13.419998, "generationtime_ms": 0.08,
          "utc_offset_seconds": 3600, "timezone": "Europe/Berlin", "timezone_abbreviation": "GMT+1",
          "elevation": 38.0,
          "current_units": {"time": "iso8601", "interval": "seconds", "temperature_2m": "°C", "weather_code": "wmo code", "is_day": ""},
          "current": {"time": "2026-11-21T14:15", "interval": 900, "temperature_2m": 5.4, "weather_code": 2, "is_day": 1,
                      "apparent_temperature": 1.8, "relative_humidity_2m": 81, "wind_speed_10m": 14.6, "wind_direction_10m": 247},
          "hourly_units": {"time": "iso8601", "temperature_2m": "°C", "weather_code": "wmo code", "is_day": ""},
          "hourly": {
            "time": ["2026-11-21T12:00", "2026-11-21T13:00", "2026-11-21T14:00", "2026-11-21T15:00",
                     "2026-11-21T16:00", "2026-11-21T17:00", "2026-11-21T18:00", "2026-11-21T19:00"],
            "temperature_2m": [4.9, 5.2, 5.4, 5.1, 4.4, 3.8, 3.5, null],
            "weather_code": [3, 2, 2, 3, 61, 61, 63, 63],
            "is_day": [1, 1, 1, 1, 0, 0, 0, 0],
            "precipitation_probability": [0, 3, 5, 12, 64, 80, null, 55]
          },
          "daily_units": {"time": "iso8601", "temperature_2m_max": "°C", "temperature_2m_min": "°C", "weather_code": "wmo code"},
          "daily": {
            "time": ["2026-11-21", "2026-11-22", "2026-11-23"],
            "temperature_2m_max": [5.6, 7.1, 6.0], "temperature_2m_min": [1.2, 2.9, 0.4],
            "weather_code": [61, 3, null],
            "precipitation_probability_max": [80, 15, 5], "uv_index_max": [0.65, 1.2, null],
            "sunrise": ["2026-11-21T07:41", "2026-11-22T07:43", "2026-11-23T07:44"],
            "sunset": ["2026-11-21T16:04", null, "2026-11-23T16:02"]
          }
        }
    """.trimIndent()

    private val berlin = Coordinates(52.52, 13.42)

    @Test
    fun parsesCurrentConditionsAndToday() {
        val weather = parseForecast(forecastJson, berlin, TemperatureScale.Celsius, fetchedAt = 1234L)
        assertEquals(5.4, weather.temperature, 1e-9)
        assertEquals(WeatherCondition.PartlyCloudy, weather.condition)
        assertTrue(weather.isDay)
        assertEquals(5.6, weather.high, 1e-9)
        assertEquals(1.2, weather.low, 1e-9)
        assertEquals(berlin, weather.coordinates)
        assertEquals(TemperatureScale.Celsius, weather.scale)
        assertEquals(1234L, weather.fetchedAt)
        assertEquals(WEATHER_DATA_VERSION, weather.dataVersion)
    }

    @Test
    fun nextHoursAreThoseAfterNowWithDataAndTheirConditionsFollow() {
        val hours = parseForecast(forecastJson, berlin, TemperatureScale.Celsius, 0L).nextHours
        assertEquals(listOf(15, 16, 17, 18), hours.map { it.hour })
        assertEquals(listOf(5.1, 4.4, 3.8, 3.5), hours.map { it.temperature })
        assertEquals(
            listOf(WeatherCondition.Cloudy, WeatherCondition.Rain, WeatherCondition.Rain, WeatherCondition.Rain),
            hours.map { it.condition },
        )
        assertEquals(listOf(true, false, false, false), hours.map { it.isDay })
    }

    @Test
    fun daysAreReadWithTheirConditionsAndADayWithAGapIsSkipped() {
        val days = parseForecast(forecastJson, berlin, TemperatureScale.Celsius, 0L).days
        assertEquals(listOf(LocalDate.of(2026, 11, 21), LocalDate.of(2026, 11, 22)), days.map { it.date })
        assertEquals(listOf(5.6, 7.1), days.map { it.high })
        assertEquals(listOf(1.2, 2.9), days.map { it.low })
        assertEquals(listOf(WeatherCondition.Rain, WeatherCondition.Cloudy), days.map { it.condition })
    }

    @Test
    fun readsWhatItFeelsLikeHumidityAndWind() {
        val weather = parseForecast(forecastJson, berlin, TemperatureScale.Celsius, 0L)
        assertEquals(1.8, weather.feelsLike!!, 1e-9)
        assertEquals(81, weather.humidity)
        assertEquals(14.6, weather.windSpeed!!, 1e-9)
        assertEquals(247, weather.windDirection)
    }

    @Test
    fun hoursCarryTheirChanceOfRainWhereItIsKnown() {
        val hours = parseForecast(forecastJson, berlin, TemperatureScale.Celsius, 0L).nextHours
        assertEquals(listOf(12, 64, 80, null), hours.map { it.precipitationChance })
    }

    @Test
    fun daysCarryRainUvAndTheSunAndAMissingOneLeavesTheRest() {
        val days = parseForecast(forecastJson, berlin, TemperatureScale.Celsius, 0L).days
        assertEquals(listOf(80, 15), days.map { it.precipitationChance })
        assertEquals(listOf(0.65, 1.2), days.map { it.uvIndexMax })
        assertEquals(listOf(7 * 60 + 41, 7 * 60 + 43), days.map { it.sunrise })
        assertEquals(listOf(16 * 60 + 4, null), days.map { it.sunset })
    }

    @Test
    fun aResponseWithoutTheDetailsStillParses() {
        val bare = forecastJson
            .replace(Regex(""",\s*"apparent_temperature"[^}]*"""), "")
            .replace(Regex(""",\s*"precipitation_probability": \[[^]]*]"""), "")
        val weather = parseForecast(bare, berlin, TemperatureScale.Celsius, 0L)
        assertNull(weather.feelsLike)
        assertNull(weather.windDirection)
        assertTrue(weather.nextHours.all { it.precipitationChance == null })
    }

    @Test
    fun aResponseWithoutDailyDatesStillGivesTodaysHighAndLow() {
        val oldStyle = forecastJson.replace(
            Regex(""""daily": \{[^}]*\}"""),
            """"daily": {"temperature_2m_max": [5.6], "temperature_2m_min": [1.2]}""",
        )
        val weather = parseForecast(oldStyle, berlin, TemperatureScale.Celsius, 0L)
        assertEquals(5.6, weather.high, 1e-9)
        assertTrue(weather.days.isEmpty())
    }

    @Test
    fun selectNextHoursSkipsTheCurrentHourAndHoursWithGaps() {
        val hourly = (10..14).map { TimedHour(LocalDateTime.of(2026, 11, 21, it, 0), it.toDouble(), WeatherCondition.Clear, true) }
        val now = LocalDateTime.of(2026, 11, 21, 12, 0)
        assertEquals(listOf(13, 14), selectNextHours(hourly, now, count = 4).map { it.hour })
        assertEquals(listOf(13), selectNextHours(hourly, now, count = 1).map { it.hour })
        assertTrue(selectNextHours(hourly, LocalDateTime.of(2026, 11, 22, 0, 0), count = 4).isEmpty())
    }

    @Test
    fun nextHoursRollOverMidnight() {
        val hourly = listOf(22, 23).map { TimedHour(LocalDateTime.of(2026, 11, 21, it, 0), 1.0, WeatherCondition.Fog, false) } +
            listOf(0, 1).map { TimedHour(LocalDateTime.of(2026, 11, 22, it, 0), 1.0, WeatherCondition.Fog, false) }
        val hours = selectNextHours(hourly, LocalDateTime.of(2026, 11, 21, 22, 30), count = 4)
        assertEquals(listOf(23, 0, 1), hours.map { it.hour })
    }

    @Test(expected = SerializationException::class)
    fun malformedForecastIsRejected() {
        parseForecast("""{"current": {}}""", berlin, TemperatureScale.Celsius, 0L)
    }

    @Test
    fun forecastUrlRoundsCoordinatesAndAsksForTheUnit() {
        val url = forecastUrl(Coordinates(52.520008, 13.404954), TemperatureScale.Fahrenheit)
        assertTrue(url.startsWith("https://api.open-meteo.com/v1/forecast?latitude=52.52&longitude=13.40&"))
        assertTrue(url.contains("current=temperature_2m,weather_code,is_day,apparent_temperature,relative_humidity_2m,"))
        assertTrue(url.contains("hourly=temperature_2m,weather_code,is_day,precipitation_probability&"))
        assertTrue(url.contains("daily=temperature_2m_max,temperature_2m_min,weather_code,precipitation_probability_max,"))
        assertTrue(url.contains("uv_index_max,sunrise,sunset&"))
        assertTrue(url.contains("forecast_days=7&timezone=auto"))
        assertTrue(url.endsWith("temperature_unit=fahrenheit&wind_speed_unit=mph"))
        assertTrue(forecastUrl(berlin, TemperatureScale.Celsius).endsWith("&wind_speed_unit=kmh"))
    }

    @Test
    fun forecastUrlKeepsNegativeCoordinates() {
        val url = forecastUrl(Coordinates(-33.8688, -70.6693), TemperatureScale.Celsius)
        assertTrue(url.contains("latitude=-33.87&longitude=-70.67&"))
    }

    @Test
    fun geocodingUrlEncodesTheQuery() {
        val url = geocodingUrl("  São Paulo ", "pt")
        assertEquals(
            "https://geocoding-api.open-meteo.com/v1/search?name=S%C3%A3o+Paulo&count=8&language=pt&format=json",
            url,
        )
    }

    @Test
    fun parsesGeocodingResults() {
        val json = """
            {"results": [
              {"id": 2950159, "name": "Berlin", "latitude": 52.52437, "longitude": 13.41053, "elevation": 74.0,
               "feature_code": "PPLC", "country_code": "DE", "admin1": "Land Berlin", "country": "Germany", "population": 3426354},
              {"id": 5083330, "name": "Berlin", "latitude": 44.46867, "longitude": -71.18508,
               "country_code": "US", "admin1": "New Hampshire", "country": "United States"},
              {"id": 1, "name": "Berlin Mitte", "latitude": 52.5, "longitude": 13.4}
            ], "generationtime_ms": 0.7}
        """.trimIndent()
        val cities = parseCities(json)
        assertEquals(3, cities.size)
        assertEquals("Berlin", cities[0].name)
        assertEquals("Land Berlin, Germany", cities[0].description)
        assertEquals("New Hampshire, United States", cities[1].description)
        assertEquals("", cities[2].description)
        assertEquals(WeatherLocation.City("Berlin", 52.52437, 13.41053), cities[0].toLocation())
    }

    @Test
    fun descriptionDropsARegionThatRepeatsTheName() {
        val city = GeocodedCity("Hamburg", "Hamburg", "Germany", 53.55, 10.0)
        assertEquals("Germany", city.description)
    }

    @Test
    fun noMatchesGiveAnEmptyList() {
        assertTrue(parseCities("""{"generationtime_ms": 0.4}""").isEmpty())
        assertFalse(parseCities("""{"results": [{"name": "A", "latitude": 1.0, "longitude": 2.0}]}""").isEmpty())
    }
}
