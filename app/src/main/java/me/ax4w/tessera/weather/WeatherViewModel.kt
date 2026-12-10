// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.weather

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import me.ax4w.tessera.settings.SettingsRepository

/**
 * What the weather screen shows.
 *
 * @property weather the same state the Weather tile shows.
 * @property place the name of the place the weather is for; null while it isn't known.
 * @property isCurrentLocation whether [place] is the device's own location rather than a chosen city.
 */
data class WeatherScreenState(val weather: WeatherState, val place: String?, val isCurrentLocation: Boolean)

/**
 * Holds the weather screen's state and refreshes on request (pull to refresh, "Try again").
 *
 * @param weatherRepository the weather and its refresh.
 * @param settingsRepository the chosen location, for the place's name.
 */
class WeatherViewModel(
    private val weatherRepository: WeatherRepository,
    settingsRepository: SettingsRepository,
) : ViewModel() {

    /** What to show; null until the settings and the cache have been read. */
    val state: StateFlow<WeatherScreenState?> = combine(
        weatherRepository.state,
        settingsRepository.settings,
        weatherRepository.detectedPlace,
    ) { weather, settings, detected ->
        val location = settings.weatherLocation
        WeatherScreenState(
            weather = weather,
            place = location?.placeName(detected),
            isCurrentLocation = location == WeatherLocation.Automatic,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val refreshingFlow = MutableStateFlow(false)

    /** Whether a refresh asked for on this screen is running. */
    val refreshing: StateFlow<Boolean> = refreshingFlow.asStateFlow()

    /**
     * Fetches the weather now, finding the device's position anew for "current location", unless a
     * fetch from this screen is already running.
     */
    fun refresh() {
        if (refreshingFlow.value) return
        refreshingFlow.value = true
        viewModelScope.launch {
            try {
                weatherRepository.refreshOnDemand()
            } finally {
                refreshingFlow.value = false
            }
        }
    }

    private companion object {
        /** How long the state stays collected after the screen stops, so a rotation doesn't restart it. */
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
