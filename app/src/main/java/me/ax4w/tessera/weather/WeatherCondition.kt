// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.weather

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import kotlinx.serialization.Serializable
import me.ax4w.tessera.R

/**
 * What the sky is doing, reduced from WMO weather codes to the handful of cases a tile can show.
 *
 * Stored by name inside the weather cache; the names are persisted, so never rename them.
 *
 * @property dayIcon Material Symbols glyph by day.
 * @property nightIcon glyph by night; differs from [dayIcon] only where the sun or moon shows.
 * @property label short name, e.g. "Partly cloudy".
 */
@Serializable
enum class WeatherCondition(
    @param:DrawableRes private val dayIcon: Int,
    @param:DrawableRes private val nightIcon: Int,
    @param:StringRes val label: Int,
) {
    Clear(R.drawable.ic_weather_clear_day, R.drawable.ic_weather_clear_night, R.string.weather_condition_clear),
    MostlyClear(
        R.drawable.ic_weather_clear_day,
        R.drawable.ic_weather_clear_night,
        R.string.weather_condition_mostly_clear,
    ),
    PartlyCloudy(
        R.drawable.ic_weather_partly_cloudy_day,
        R.drawable.ic_weather_partly_cloudy_night,
        R.string.weather_condition_partly_cloudy,
    ),
    Cloudy(R.drawable.ic_weather_cloudy, R.drawable.ic_weather_cloudy, R.string.weather_condition_cloudy),
    Fog(R.drawable.ic_weather_fog, R.drawable.ic_weather_fog, R.string.weather_condition_fog),
    Drizzle(R.drawable.ic_weather_drizzle, R.drawable.ic_weather_drizzle, R.string.weather_condition_drizzle),
    Rain(R.drawable.ic_weather_rain, R.drawable.ic_weather_rain, R.string.weather_condition_rain),
    FreezingRain(
        R.drawable.ic_weather_freezing_rain,
        R.drawable.ic_weather_freezing_rain,
        R.string.weather_condition_freezing_rain,
    ),
    Snow(R.drawable.ic_weather_snow, R.drawable.ic_weather_snow, R.string.weather_condition_snow),
    Showers(R.drawable.ic_weather_showers, R.drawable.ic_weather_showers, R.string.weather_condition_showers),
    Thunderstorm(
        R.drawable.ic_weather_thunderstorm,
        R.drawable.ic_weather_thunderstorm,
        R.string.weather_condition_thunderstorm,
    ),
    ;

    /** The glyph for this condition at day or night. */
    @DrawableRes
    fun icon(isDay: Boolean): Int = if (isDay) dayIcon else nightIcon

    companion object {

        /**
         * The condition for the WMO weather interpretation [code] used by Open-Meteo. Codes the API
         * does not define fall back to [Cloudy], the most neutral sky.
         */
        fun fromWmoCode(code: Int): WeatherCondition = when (code) {
            0 -> Clear
            1 -> MostlyClear
            2 -> PartlyCloudy
            3 -> Cloudy
            45, 48 -> Fog
            51, 53, 55 -> Drizzle
            56, 57, 66, 67 -> FreezingRain
            61, 63, 65 -> Rain
            71, 73, 75, 77, 85, 86 -> Snow
            80, 81, 82 -> Showers
            95, 96, 99 -> Thunderstorm
            else -> Cloudy
        }
    }
}
