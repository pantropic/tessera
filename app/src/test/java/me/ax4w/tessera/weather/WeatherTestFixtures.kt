// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.weather

/** A weather for [coordinates] with plausible values, fetched at [fetchedAt], with [hours] hours and two days. */
fun weather(
    coordinates: Coordinates = Coordinates(52.52, 13.42),
    scale: TemperatureScale = TemperatureScale.Celsius,
    fetchedAt: Long = 0L,
    hours: Int = 6,
): Weather = Weather(
    coordinates = coordinates,
    scale = scale,
    temperature = 10.0,
    condition = WeatherCondition.PartlyCloudy,
    isDay = true,
    high = 12.0,
    low = 4.0,
    nextHours = (1..hours).map { HourForecast(12 + it, 10.0 - it, WeatherCondition.Cloudy, isDay = true) },
    fetchedAt = fetchedAt,
    dataVersion = WEATHER_DATA_VERSION,
    days = listOf(
        DayForecast(epochDay = 20_000, high = 12.0, low = 4.0, condition = WeatherCondition.Rain),
        DayForecast(epochDay = 20_001, high = 14.0, low = 6.0, condition = WeatherCondition.Clear),
    ),
)
