// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.weather

import android.content.Context
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.withIndex
import kotlinx.coroutines.launch
import me.ax4w.tessera.settings.LauncherSettings
import me.ax4w.tessera.settings.SettingsRepository

/**
 * The weather: what the tile should show ([state]), and the work of keeping it fresh.
 *
 * The user's choices (location and unit) live in [SettingsRepository]; the last result lives in
 * its own DataStore. Refreshing happens in three places: the hourly [WeatherWorker] (no location
 * access), [onForeground] when the launcher becomes visible (the only place that reads the device's
 * location), and straight away when the location or unit changes (see [start]). Without a Weather
 * tile on the start screen nothing refreshes in the background and the location isn't read: nobody
 * would see the result.
 *
 * @param context the application context.
 * @param settingsRepository where the location and unit come from.
 * @param hasWeatherTile whether the start screen has a Weather tile.
 * @param client the network access, replaceable in tests.
 */
class WeatherRepository(
    context: Context,
    private val settingsRepository: SettingsRepository,
    private val hasWeatherTile: Flow<Boolean>,
    private val client: OpenMeteoClient = OpenMeteoClient(),
    private val deviceLocation: DeviceLocationProvider = DeviceLocationProvider(context),
    private val scheduler: WeatherScheduler = WeatherScheduler(context),
    private val clock: () -> Long = System::currentTimeMillis,
) {

    private val cache = context.weatherCacheStore

    /** Whether the location permission is granted, re-read whenever the launcher comes to the foreground. */
    private val permissionGranted = MutableStateFlow(deviceLocation.hasPermission())

    /** What the weather tile should show; emits again after every change. */
    val state: Flow<WeatherState> = combine(
        settingsRepository.settings,
        cache.data,
        permissionGranted,
    ) { settings, cached, permission ->
        deriveWeatherState(settings.weatherLocation, settings.temperatureUnit, permission, cached)
    }.distinctUntilChanged()

    /**
     * Where "current location" was last found: the town's name, or the rounded coordinates if the
     * device can't name places; null before the first position.
     */
    val detectedPlace: Flow<String?> = cache.data
        .map { it.deviceLocationName ?: it.deviceLocation?.let { c -> "%.2f, %.2f".format(Locale.ROOT, c.latitude, c.longitude) } }
        .distinctUntilChanged()

    /**
     * Keeps the hourly refresh scheduled exactly while there is a place and a Weather tile (refreshing at
     * once if a new tile shows old data), and reacts to the user changing the weather location or unit by
     * refreshing at once. Collects in [scope] for as long as it lives.
     */
    fun start(scope: CoroutineScope) {
        scope.launch {
            combine(settingsRepository.settings.map { it.weatherLocation != null }, hasWeatherTile) { hasPlace, hasTile ->
                hasPlace && hasTile
            }
                .distinctUntilChanged()
                .withIndex()
                .collect { (index, needed) ->
                    if (needed) {
                        scheduler.schedule()
                        // Only for a tile pinned now; at startup the launcher may not even be visible.
                        if (index > 0) refreshIfStale()
                    } else {
                        scheduler.cancel()
                    }
                }
        }
        scope.launch {
            settingsRepository.settings
                .map { it.weatherLocation to it.temperatureUnit }
                .distinctUntilChanged()
                .drop(1) // The value at startup is not a change; the foreground handles it.
                .collect { (location, _) ->
                    permissionGranted.value = deviceLocation.hasPermission()
                    if (location != null) {
                        // The choice is made in settings, so the launcher is in the foreground and
                        // may read the position; this gives the user feedback right away.
                        if (location == WeatherLocation.Automatic && permissionGranted.value) {
                            resolveDeviceLocation(force = true)
                        }
                        refresh()
                    }
                }
        }
    }

    /**
     * Called whenever the launcher becomes visible. Re-checks the location permission, resolves
     * "current location" (at most every [WEATHER_STALE_AFTER_MS]), makes sure the hourly refresh is
     * scheduled and refreshes if the data is missing or old.
     */
    suspend fun onForeground() {
        permissionGranted.value = deviceLocation.hasPermission()
        if (!hasWeatherTile.first()) return
        val settings = settingsRepository.settings.first()
        val location = settings.weatherLocation ?: return
        scheduler.schedule()
        if (location == WeatherLocation.Automatic && permissionGranted.value) resolveDeviceLocation()
        if (needsRefresh(location, cache.data.first(), clock())) refresh(settings)
    }

    /**
     * Fetches the weather for the saved place and stores it, keeping the previous data if that
     * fails. Returns false if the fetch failed, so the caller may retry; true on success and when
     * there is nothing to fetch.
     */
    suspend fun refresh(): Boolean = refresh(settingsRepository.settings.first())

    /**
     * The [WeatherWorker]'s refresh: fetches only if the data is missing, old or failed last time (the
     * launcher may have refreshed it minutes ago), and stops the schedule if the Weather tile is gone.
     * Returns false if the fetch failed, so the worker may retry.
     */
    suspend fun backgroundRefresh(): Boolean {
        if (!hasWeatherTile.first()) {
            scheduler.cancel()
            return true
        }
        return refreshIfStale()
    }

    /** [refresh] if the data is missing, old or failed last time ([needsRefresh]); true if nothing was needed. */
    private suspend fun refreshIfStale(): Boolean {
        val settings = settingsRepository.settings.first()
        return !needsRefresh(settings.weatherLocation, cache.data.first(), clock()) || refresh(settings)
    }

    /**
     * The refresh the user asked for on the weather screen: for "current location" it first finds
     * the device's position anew, as they may have moved since the launcher last looked; the screen
     * is in the foreground, so reading the position is allowed. Returns false if the fetch failed.
     */
    suspend fun refreshOnDemand(): Boolean {
        permissionGranted.value = deviceLocation.hasPermission()
        val settings = settingsRepository.settings.first()
        if (settings.weatherLocation == WeatherLocation.Automatic && permissionGranted.value) {
            resolveDeviceLocation(force = true, recentFixMs = ON_DEMAND_FIX_MS)
        }
        return refresh(settings)
    }

    /** [refresh] for the given [settings]. */
    private suspend fun refresh(settings: LauncherSettings): Boolean {
        val location = settings.weatherLocation ?: return true
        if (location == WeatherLocation.Automatic && !deviceLocation.hasPermission()) return true
        val target = targetCoordinates(location, cache.data.first()) ?: return true
        val result = try {
            client.forecast(target, settings.temperatureUnit)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) { // Network, server or parse errors all mean "keep the old data".
            null
        }
        cache.updateData { old ->
            if (result == null) old.copy(refreshFailed = true) else old.copy(weather = result, refreshFailed = false)
        }
        return result != null
    }

    /** Cities named like [query], with names in the device's language. Throws on network failure. */
    suspend fun searchCities(query: String): List<GeocodedCity> =
        client.searchCities(query, Locale.getDefault().language)

    /**
     * Reads the device position and the town's name and saves them for the worker and settings,
     * unless they were resolved recently and [force] is false. A position the system already has is
     * used if it is at most [recentFixMs] old (see [DeviceLocationProvider.currentCoordinates]).
     */
    private suspend fun resolveDeviceLocation(force: Boolean = false, recentFixMs: Long = RECENT_FIX_MS) {
        val saved = cache.data.first()
        val recent = saved.deviceLocation != null && clock() - saved.deviceLocationAt < WEATHER_STALE_AFTER_MS
        if (recent && !force) return
        val position = deviceLocation.currentCoordinates(recentFixMs)
        // Only look the name up again when the position moved.
        val name = when {
            position == null -> null
            position == saved.deviceLocation && saved.deviceLocationName != null -> saved.deviceLocationName
            else -> deviceLocation.placeName(position)
        }
        cache.updateData { old ->
            when {
                position != null -> old.copy(
                    deviceLocation = position,
                    deviceLocationAt = clock(),
                    deviceLocationName = name,
                    refreshFailed = false,
                )
                old.deviceLocation == null -> old.copy(refreshFailed = true) // Nothing to show weather for.
                else -> old // Keep using the last position.
            }
        }
    }
}
