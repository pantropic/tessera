// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.weather

import kotlinx.serialization.Serializable

/**
 * The unit a temperature is measured and shown in; also the user's unit choice in settings.
 *
 * Stored by name in settings and in the weather cache; the names are persisted, so never rename
 * them.
 *
 * The choice also picks the wind speed's unit (there is no setting of its own): km/h with °C,
 * mph with °F, as weather apps do in the countries that use either.
 *
 * @property apiName the value of Open-Meteo's `temperature_unit` parameter.
 * @property speedUnit the unit of wind speeds shown with this scale.
 */
@Serializable
enum class TemperatureScale(val apiName: String, val speedUnit: SpeedUnit) {
    Celsius("celsius", SpeedUnit.KilometersPerHour),
    Fahrenheit("fahrenheit", SpeedUnit.MilesPerHour),
    ;

    /** [degrees] of this scale converted to [target]. */
    fun convert(degrees: Double, target: TemperatureScale): Double = when {
        this == target -> degrees
        this == Celsius -> degrees * 9 / 5 + 32
        else -> (degrees - 32) * 5 / 9
    }

    companion object {
        /**
         * The scale stored as [name], or [default] if [name] is null or unknown (including the
         * retired "System" choice, which followed the locale).
         */
        fun fromName(name: String?, default: TemperatureScale = Celsius): TemperatureScale =
            entries.firstOrNull { it.name == name } ?: default
    }
}

/**
 * The unit of a wind speed.
 *
 * @property apiName the value of Open-Meteo's `wind_speed_unit` parameter.
 * @property kilometersPerHour one of this unit in km/h.
 */
enum class SpeedUnit(val apiName: String, private val kilometersPerHour: Double) {
    KilometersPerHour("kmh", 1.0),
    MilesPerHour("mph", 1.609344),
    ;

    /** [speed] in this unit converted to [target]. */
    fun convert(speed: Double, target: SpeedUnit): Double =
        if (this == target) speed else speed * kilometersPerHour / target.kilometersPerHour
}
