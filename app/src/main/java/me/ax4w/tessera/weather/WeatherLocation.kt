// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.weather

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * Where the user wants the weather for. "Not set" is a null `WeatherLocation?` rather than a case,
 * so the settings default and the "Set location" prompt need no extra state.
 *
 * Stored as JSON (see [encode] and [decode]); each case has a stable [SerialName] because the name
 * is written to disk.
 */
@Serializable
sealed interface WeatherLocation {

    /** The device's own approximate location, read while the launcher is in the foreground. */
    @Serializable
    @SerialName("automatic")
    data object Automatic : WeatherLocation

    /**
     * A city the user searched for.
     *
     * @property name display name, e.g. "Berlin".
     * @property latitude degrees north.
     * @property longitude degrees east.
     */
    @Serializable
    @SerialName("city")
    data class City(val name: String, val latitude: Double, val longitude: Double) : WeatherLocation {

        /** The city's position. */
        val coordinates: Coordinates get() = Coordinates(latitude, longitude)
    }

    /**
     * The place's name for the weather screen: the city's own, or for the current location the
     * [detectedPlace] ([WeatherRepository.detectedPlace]), null while that isn't known yet.
     */
    fun placeName(detectedPlace: String?): String? = when (this) {
        Automatic -> detectedPlace
        is City -> name
    }

    companion object {

        private val json = Json { ignoreUnknownKeys = true }

        /** [location] as the string kept in the settings, or null for "not set". */
        fun encode(location: WeatherLocation?): String? =
            location?.let { json.encodeToString(serializer(), it) }

        /** The location stored as [text]; null if it is missing, unknown (e.g. from a newer build) or damaged. */
        fun decode(text: String?): WeatherLocation? {
            if (text == null) return null
            return try {
                json.decodeFromString(serializer(), text)
            } catch (_: SerializationException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
        }
    }
}
