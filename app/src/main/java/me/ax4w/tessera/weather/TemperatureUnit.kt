// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.weather

import java.util.Locale
import kotlinx.serialization.Serializable

/**
 * The unit a temperature is measured and shown in.
 *
 * Stored by name inside the weather cache; the names are persisted, so never rename them.
 *
 * @property apiName the value of Open-Meteo's `temperature_unit` parameter.
 */
@Serializable
enum class TemperatureScale(val apiName: String) {
    Celsius("celsius"),
    Fahrenheit("fahrenheit");

    /** [degrees] of this scale converted to [target]. */
    fun convert(degrees: Double, target: TemperatureScale): Double = when {
        this == target -> degrees
        this == Celsius -> degrees * 9 / 5 + 32
        else -> (degrees - 32) * 5 / 9
    }
}

/**
 * The user's temperature unit choice: a fixed scale, or whatever the locale uses.
 *
 * Stored by [name]; the names are persisted, so never rename them.
 */
enum class TemperatureUnit {
    /** Fahrenheit where the locale's country uses it, Celsius elsewhere. */
    System,

    /** Always Celsius. */
    Celsius,

    /** Always Fahrenheit. */
    Fahrenheit,
    ;

    /** The scale to use for this choice in [locale]. */
    fun resolve(locale: Locale = Locale.getDefault()): TemperatureScale = when (this) {
        Celsius -> TemperatureScale.Celsius
        Fahrenheit -> TemperatureScale.Fahrenheit
        System -> if (locale.country in FAHRENHEIT_COUNTRIES) TemperatureScale.Fahrenheit else TemperatureScale.Celsius
    }

    companion object {

        /** Countries (ISO 3166 alpha-2) whose everyday temperatures are in Fahrenheit. */
        private val FAHRENHEIT_COUNTRIES = setOf("US", "LR", "MM", "BS", "BZ", "KY", "PW")

        /** The unit stored as [name], or [default] if [name] is null or unknown. */
        fun fromName(name: String?, default: TemperatureUnit = System): TemperatureUnit =
            entries.firstOrNull { it.name == name } ?: default
    }
}
