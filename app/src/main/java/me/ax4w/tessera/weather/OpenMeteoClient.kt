// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.weather

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val TIMEOUT_MS = 15_000

/**
 * Talks to the Open-Meteo forecast and geocoding APIs (free, no key). Requests run on
 * [Dispatchers.IO]; parsing and URL building live in `OpenMeteoParsing.kt`.
 *
 * Every function throws [IOException] if the network fails or the server answers with an error,
 * and a serialization exception if the answer cannot be read.
 *
 * @param clock supplies the current time in epoch milliseconds, for [Weather.fetchedAt].
 */
class OpenMeteoClient(private val clock: () -> Long = System::currentTimeMillis) {

    /** The current weather and forecast at [coordinates] in [scale]. */
    suspend fun forecast(coordinates: Coordinates, scale: TemperatureScale): Weather {
        val point = coordinates.rounded()
        val body = get(forecastUrl(point, scale))
        return parseForecast(body, point, scale, fetchedAt = clock())
    }

    /** Cities matching [query], with names in [language] (an ISO 639-1 code). */
    suspend fun searchCities(query: String, language: String): List<GeocodedCity> =
        parseCities(get(geocodingUrl(query, language)))

    /** The body of a successful GET of [address]. */
    private suspend fun get(address: String): String = withContext(Dispatchers.IO) {
        val connection = URL(address).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.setRequestProperty("Accept", "application/json")
            val status = connection.responseCode
            if (status != HttpURLConnection.HTTP_OK) throw IOException("Open-Meteo answered HTTP $status")
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}
