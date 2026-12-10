// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.weather

import androidx.annotation.StringRes
import me.ax4w.tessera.R

/**
 * The unit of a wind speed; picked by the [TemperatureScale], not stored on its own.
 *
 * @property apiName the value of Open-Meteo's `wind_speed_unit` parameter.
 * @property kilometersPerHour one of this unit in km/h.
 * @property format a whole speed in this unit, e.g. "12 km/h".
 */
enum class SpeedUnit(val apiName: String, private val kilometersPerHour: Double, @param:StringRes val format: Int) {
    KilometersPerHour("kmh", 1.0, R.string.weather_screen_speed_kmh),
    MilesPerHour("mph", 1.609344, R.string.weather_screen_speed_mph),
    ;

    /** [speed] in this unit converted to [target]. */
    fun convert(speed: Double, target: SpeedUnit): Double =
        if (this == target) speed else speed * kilometersPerHour / target.kilometersPerHour
}
