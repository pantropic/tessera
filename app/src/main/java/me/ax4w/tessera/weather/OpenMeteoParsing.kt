// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.weather

import java.net.URLEncoder
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Base of the Open-Meteo forecast endpoint. */
private const val FORECAST_ENDPOINT = "https://api.open-meteo.com/v1/forecast"

/** Base of the Open-Meteo geocoding (city search) endpoint. */
private const val GEOCODING_ENDPOINT = "https://geocoding-api.open-meteo.com/v1/search"

/** How many hours after now a [Weather] lists: a day's worth for the weather screen. */
const val NEXT_HOURS_COUNT = 24

/** How many days the forecast covers, today included. */
const val FORECAST_DAYS = 7

/** How many cities a search returns at most. */
private const val CITY_RESULT_COUNT = 8

private val json = Json { ignoreUnknownKeys = true }

/** The forecast request for [coordinates] (rounded to two decimals first) in [scale]. */
fun forecastUrl(coordinates: Coordinates, scale: TemperatureScale): String {
    val point = coordinates.rounded()
    return "$FORECAST_ENDPOINT?latitude=${point.latitude.asQueryNumber()}&longitude=${point.longitude.asQueryNumber()}" +
        "&current=temperature_2m,weather_code,is_day,apparent_temperature,relative_humidity_2m,wind_speed_10m,wind_direction_10m" +
        "&hourly=temperature_2m,weather_code,is_day,precipitation_probability" +
        "&daily=temperature_2m_max,temperature_2m_min,weather_code,precipitation_probability_max,uv_index_max,sunrise,sunset" +
        "&forecast_days=$FORECAST_DAYS&timezone=auto&temperature_unit=${scale.apiName}&wind_speed_unit=${scale.speedUnit.apiName}"
}

/** The city search request for [query], with result names in [language] (an ISO 639-1 code). */
fun geocodingUrl(query: String, language: String): String =
    "$GEOCODING_ENDPOINT?name=${query.trim().urlEncoded()}&count=$CITY_RESULT_COUNT" +
        "&language=${language.urlEncoded()}&format=json"

/** This number with a dot as the decimal separator whatever the device's locale is. */
private fun Double.asQueryNumber(): String = String.format(Locale.ROOT, "%.2f", this)

/** This text escaped for use in a query string. */
private fun String.urlEncoded(): String = URLEncoder.encode(this, "UTF-8")

/**
 * Reads an Open-Meteo forecast response into a [Weather].
 *
 * @param body the response's JSON text.
 * @param coordinates the position the request was made for (already rounded).
 * @param scale the unit the request asked for.
 * @param fetchedAt when the response arrived, in epoch milliseconds.
 * @throws kotlinx.serialization.SerializationException if the response is malformed.
 * @throws NoSuchElementException if the response has no daily values.
 */
fun parseForecast(body: String, coordinates: Coordinates, scale: TemperatureScale, fetchedAt: Long): Weather {
    val response = json.decodeFromString<ForecastResponse>(body)
    val now = LocalDateTime.parse(response.current.time)
    val hourly = response.hourly.entries()
    return Weather(
        coordinates = coordinates,
        scale = scale,
        temperature = response.current.temperature,
        condition = WeatherCondition.fromWmoCode(response.current.weatherCode),
        isDay = response.current.isDay == 1,
        high = response.daily.highs.first(),
        low = response.daily.lows.first(),
        nextHours = selectNextHours(hourly, now, NEXT_HOURS_COUNT),
        fetchedAt = fetchedAt,
        days = response.daily.entries(),
        feelsLike = response.current.feelsLike,
        humidity = response.current.humidity?.roundToInt(),
        windSpeed = response.current.windSpeed,
        windDirection = response.current.windDirection?.roundToInt(),
        dataVersion = WEATHER_DATA_VERSION,
    )
}

/**
 * The first [count] entries of [hourly] that lie after [now], soonest first, as [HourForecast]s.
 * Times are local to the forecast's place, as is [now].
 */
fun selectNextHours(hourly: List<TimedHour>, now: LocalDateTime, count: Int): List<HourForecast> =
    hourly.filter { it.time.isAfter(now) }
        .sortedBy { it.time }
        .take(count)
        .map { HourForecast(it.time.hour, it.temperature, it.condition, it.isDay, it.precipitationChance) }

/**
 * One hourly entry with its full local time, before [selectNextHours] trims it.
 *
 * @property time local date and time at the forecast's place.
 */
data class TimedHour(
    val time: LocalDateTime,
    val temperature: Double,
    val condition: WeatherCondition,
    val isDay: Boolean,
    val precipitationChance: Int? = null,
)

/** Reads an Open-Meteo geocoding response into cities; no matches give an empty list. */
fun parseCities(body: String): List<GeocodedCity> =
    json.decodeFromString<GeocodingResponse>(body).results.map {
        GeocodedCity(it.name, it.admin1, it.country, it.latitude, it.longitude)
    }

/**
 * A city found by the search.
 *
 * @property name the city's name in the search language.
 * @property region state or province, if known.
 * @property country country name, if known.
 */
data class GeocodedCity(
    val name: String,
    val region: String?,
    val country: String?,
    val latitude: Double,
    val longitude: Double,
) {
    /** Region and country, to tell apart cities of the same name, e.g. "Ohio, United States". */
    val description: String
        get() = listOfNotNull(region?.takeIf { it != name }, country).joinToString(", ")

    /** This city as the user's weather location. */
    fun toLocation(): WeatherLocation.City = WeatherLocation.City(name, latitude, longitude)
}

/** The parts of a forecast response that Tessera reads. */
@Serializable
private data class ForecastResponse(val current: Current, val hourly: Hourly, val daily: Daily) {

    @Serializable
    data class Current(
        val time: String,
        @SerialName("temperature_2m") val temperature: Double,
        @SerialName("weather_code") val weatherCode: Int,
        @SerialName("is_day") val isDay: Int,
        @SerialName("apparent_temperature") val feelsLike: Double? = null,
        @SerialName("relative_humidity_2m") val humidity: Double? = null,
        @SerialName("wind_speed_10m") val windSpeed: Double? = null,
        @SerialName("wind_direction_10m") val windDirection: Double? = null,
    )

    @Serializable
    data class Hourly(
        val time: List<String>,
        @SerialName("temperature_2m") val temperatures: List<Double?>,
        @SerialName("weather_code") val weatherCodes: List<Int?>,
        @SerialName("is_day") val isDay: List<Int?> = emptyList(),
        @SerialName("precipitation_probability") val precipitationChances: List<Double?> = emptyList(),
    ) {
        /** The hours that have all their values; entries with a gap are skipped. */
        fun entries(): List<TimedHour> = time.indices.mapNotNull { i ->
            val temperature = temperatures.getOrNull(i) ?: return@mapNotNull null
            val code = weatherCodes.getOrNull(i) ?: return@mapNotNull null
            TimedHour(
                time = LocalDateTime.parse(time[i]),
                temperature = temperature,
                condition = WeatherCondition.fromWmoCode(code),
                isDay = isDay.getOrNull(i) != 0,
                precipitationChance = precipitationChances.getOrNull(i)?.roundToInt(),
            )
        }
    }

    @Serializable
    data class Daily(
        @SerialName("temperature_2m_max") val highs: List<Double>,
        @SerialName("temperature_2m_min") val lows: List<Double>,
        val time: List<String> = emptyList(),
        @SerialName("weather_code") val weatherCodes: List<Int?> = emptyList(),
        @SerialName("precipitation_probability_max") val precipitationChances: List<Double?> = emptyList(),
        @SerialName("uv_index_max") val uvIndexMax: List<Double?> = emptyList(),
        val sunrise: List<String?> = emptyList(),
        val sunset: List<String?> = emptyList(),
    ) {
        /**
         * The days that have a temperature range and a sky; a day with a gap there is skipped. The other
         * values may be missing on their own.
         */
        fun entries(): List<DayForecast> = time.indices.mapNotNull { i ->
            val high = highs.getOrNull(i) ?: return@mapNotNull null
            val low = lows.getOrNull(i) ?: return@mapNotNull null
            val code = weatherCodes.getOrNull(i) ?: return@mapNotNull null
            DayForecast(
                epochDay = LocalDate.parse(time[i]).toEpochDay(),
                high = high,
                low = low,
                condition = WeatherCondition.fromWmoCode(code),
                precipitationChance = precipitationChances.getOrNull(i)?.roundToInt(),
                uvIndexMax = uvIndexMax.getOrNull(i),
                sunrise = sunrise.getOrNull(i)?.let(::minuteOfDay),
                sunset = sunset.getOrNull(i)?.let(::minuteOfDay),
            )
        }
    }
}

/**
 * The time of day in an Open-Meteo local date-time ("2026-12-10T07:58") as minutes after midnight, or
 * null if it isn't one: a sunrise or sunset is a detail, never a reason to drop the forecast.
 */
private fun minuteOfDay(dateTime: String): Int? = try {
    ChronoUnit.MINUTES.between(LocalTime.MIDNIGHT, LocalDateTime.parse(dateTime).toLocalTime()).toInt()
} catch (_: DateTimeParseException) {
    null
}

/** The parts of a geocoding response that Tessera reads; "results" is absent when nothing matched. */
@Serializable
private data class GeocodingResponse(val results: List<Result> = emptyList()) {

    @Serializable
    data class Result(
        val name: String,
        val latitude: Double,
        val longitude: Double,
        val admin1: String? = null,
        val country: String? = null,
    )
}
