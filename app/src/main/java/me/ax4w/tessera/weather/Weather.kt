// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.weather

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

/**
 * The forecast for one hour.
 *
 * @property hour local hour of day at the forecast's place, 0 to 23.
 * @property temperature air temperature in the weather's [Weather.scale].
 * @property condition the sky at that hour.
 * @property isDay whether the sun is up at that hour.
 */
@Serializable
data class HourForecast(
    val hour: Int,
    val temperature: Double,
    val condition: WeatherCondition,
    val isDay: Boolean,
)

/**
 * The forecast for one day.
 *
 * @property epochDay the day at the forecast's place, as [LocalDate.toEpochDay].
 * @property high the day's highest temperature in the weather's [Weather.scale].
 * @property low the day's lowest temperature.
 * @property condition the day's most significant sky (Open-Meteo's daily weather code).
 */
@Serializable
data class DayForecast(
    val epochDay: Long,
    val high: Double,
    val low: Double,
    val condition: WeatherCondition,
) {
    /** The day as a date. */
    val date: LocalDate get() = LocalDate.ofEpochDay(epochDay)
}

/**
 * Current conditions and a short forecast for one place, free of any UI or network types so it can
 * be cached as JSON and tested on the JVM.
 *
 * @property coordinates the (rounded) position the data was requested for.
 * @property scale the unit of every temperature below.
 * @property temperature current air temperature.
 * @property condition current sky.
 * @property isDay whether the sun is up now.
 * @property high today's highest temperature.
 * @property low today's lowest temperature.
 * @property nextHours the hours after now, soonest first; see [selectNextHours].
 * @property days today and the days after it, earliest first; empty in caches written before
 *   the weather screen existed.
 * @property fetchedAt when the data was fetched, in epoch milliseconds.
 */
@Serializable
data class Weather(
    val coordinates: Coordinates,
    val scale: TemperatureScale,
    val temperature: Double,
    val condition: WeatherCondition,
    val isDay: Boolean,
    val high: Double,
    val low: Double,
    val nextHours: List<HourForecast>,
    val fetchedAt: Long,
    val days: List<DayForecast> = emptyList(),
) {

    /** This weather with every temperature converted to [target]; unchanged if it already is in it. */
    fun convertedTo(target: TemperatureScale): Weather {
        if (target == scale) return this
        fun Double.convert() = scale.convert(this, target)
        return copy(
            scale = target,
            temperature = temperature.convert(),
            high = high.convert(),
            low = low.convert(),
            nextHours = nextHours.map { it.copy(temperature = it.temperature.convert()) },
            days = days.map { it.copy(high = it.high.convert(), low = it.low.convert()) },
        )
    }

    /** Whether the data was fetched more than [maxAgeMillis] before [now] (epoch milliseconds). */
    fun isOlderThan(maxAgeMillis: Long, now: Long): Boolean = now - fetchedAt > maxAgeMillis
}

/** A temperature as shown on a tile: rounded to whole degrees with a degree sign, e.g. "12°". */
fun formatTemperature(degrees: Double): String = "${degrees.roundToInt()}°"

/**
 * The label above an hour of the forecast: "14" on a 24-hour clock, "2 PM" on a 12-hour one
 * (localized by [locale]).
 */
fun formatHour(hour: Int, is24Hour: Boolean, locale: Locale = Locale.getDefault()): String =
    LocalTime.of(hour, 0).format(DateTimeFormatter.ofPattern(if (is24Hour) "HH" else "h a", locale))

/**
 * The name of [date] in a daily forecast whose first day is [today]: null for today itself (the
 * caller shows its own "Today"), otherwise the short weekday, e.g. "Tue" (localized by [locale]).
 */
fun formatDay(date: LocalDate, today: LocalDate, locale: Locale = Locale.getDefault()): String? =
    if (date == today) null else date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)

/**
 * The days of [days] from [today] on. A forecast fetched yesterday still starts with yesterday,
 * which the weather screen must not list as today.
 */
fun upcomingDays(days: List<DayForecast>, today: LocalDate): List<DayForecast> =
    days.filter { !it.date.isBefore(today) }
