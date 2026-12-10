// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.weather

import kotlinx.serialization.Serializable

/** Cached weather older than this is refreshed when the launcher comes to the foreground. */
const val WEATHER_STALE_AFTER_MS = 30 * 60 * 1000L

/** What the weather tile has to show. */
sealed interface WeatherState {

    /** The user has not chosen a location yet. */
    data object NoLocation : WeatherState

    /** The location is "current location", but the permission to read it is missing. */
    data object NeedsPermission : WeatherState

    /** There is no data for the current location yet; it is being fetched. */
    data object Loading : WeatherState

    /**
     * Weather is available.
     *
     * @property weather the data, in the user's unit.
     * @property stale true if the latest refresh failed, so the data may be out of date.
     */
    data class Loaded(val weather: Weather, val stale: Boolean) : WeatherState

    /** Fetching failed and there is nothing cached for the current location. */
    data object Error : WeatherState
}

/**
 * Everything the weather repository remembers between runs.
 *
 * @property weather the last successful result, with the coordinates it is for; null before the
 *   first one.
 * @property deviceLocation where the device was when "current location" was last resolved, rounded;
 *   kept so the background worker, which may not read the location, can refresh.
 * @property deviceLocationAt when [deviceLocation] was resolved, in epoch milliseconds.
 * @property deviceLocationName the town at [deviceLocation], shown in settings as feedback; null if
 *   the device can't name it.
 * @property refreshFailed whether the latest refresh failed; cleared by the next success.
 */
@Serializable
data class WeatherCache(
    val weather: Weather? = null,
    val deviceLocation: Coordinates? = null,
    val deviceLocationAt: Long = 0,
    val deviceLocationName: String? = null,
    val refreshFailed: Boolean = false,
)

/**
 * The position to fetch weather for under [location], or null if there is none (yet): not set, or
 * "current location" before the device position was resolved.
 */
fun targetCoordinates(location: WeatherLocation?, cache: WeatherCache): Coordinates? = when (location) {
    null -> null
    WeatherLocation.Automatic -> cache.deviceLocation
    is WeatherLocation.City -> location.coordinates.rounded()
}

/** The cached weather if it is for [target], converted to [scale]; null if there is none for that place. */
private fun WeatherCache.weatherFor(target: Coordinates?, scale: TemperatureScale): Weather? =
    weather?.takeIf { it.coordinates == target }?.convertedTo(scale)

/**
 * The [WeatherState] for the user's [location] and [scale] given what is [cache]d and whether the
 * location permission is [permissionGranted].
 *
 * Cached data for another place is never shown; data in another unit is converted on the spot, so
 * switching units needs no wait.
 */
fun deriveWeatherState(
    location: WeatherLocation?,
    scale: TemperatureScale,
    permissionGranted: Boolean,
    cache: WeatherCache,
): WeatherState {
    if (location == null) return WeatherState.NoLocation
    if (location == WeatherLocation.Automatic && !permissionGranted) return WeatherState.NeedsPermission
    val weather = cache.weatherFor(targetCoordinates(location, cache), scale)
    return when {
        weather != null -> WeatherState.Loaded(weather, stale = cache.refreshFailed)
        cache.refreshFailed -> WeatherState.Error
        else -> WeatherState.Loading
    }
}

/**
 * Whether the foreground should fetch now: there is a place to fetch for, and the cache has no
 * data for it, the data is older than [WEATHER_STALE_AFTER_MS] at [now] or was fetched by an older
 * Tessera (its [Weather.dataVersion]), or the last refresh failed.
 */
fun needsRefresh(location: WeatherLocation?, cache: WeatherCache, now: Long): Boolean {
    val target = targetCoordinates(location, cache) ?: return false
    val weather = cache.weather?.takeIf { it.coordinates == target } ?: return true
    return cache.refreshFailed || weather.isOlderThan(WEATHER_STALE_AFTER_MS, now) || weather.dataVersion < WEATHER_DATA_VERSION
}
