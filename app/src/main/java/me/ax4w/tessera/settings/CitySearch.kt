// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import me.ax4w.tessera.R
import me.ax4w.tessera.applist.AppSearchField
import me.ax4w.tessera.ui.tesseraViewModel
import me.ax4w.tessera.weather.GeocodedCity

/** Shortest query worth sending to the geocoding service. */
private const val MIN_QUERY_LENGTH = 2

/** Pause after the last keystroke before the search runs. */
private const val DEBOUNCE_MS = 300L

/** Keeps the search alive across configuration changes. */
private const val STOP_TIMEOUT_MS = 5_000L

/** Whether [query] is long enough to search for, ignoring surrounding spaces. */
fun isSearchableCityQuery(query: String): Boolean = query.trim().length >= MIN_QUERY_LENGTH

/** What the city search page shows below the search field. */
sealed interface CitySearchState {

    /** Nothing typed yet, or too little to search for. */
    data object Idle : CitySearchState

    /** A search is running. */
    data object Loading : CitySearchState

    /** The search found cities. */
    data class Results(val cities: List<GeocodedCity>) : CitySearchState

    /** The search ran and found nothing. */
    data object Empty : CitySearchState

    /** The search failed, most likely for lack of a connection. */
    data object Error : CitySearchState
}

/**
 * State holder of the city search page: the typed [query] and the [state] of the search it
 * triggers, which runs [DEBOUNCE_MS] after the last keystroke and drops stale searches.
 *
 * @param search finds the cities matching a query; may throw on network failure.
 */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class CitySearchViewModel(search: suspend (String) -> List<GeocodedCity>) : ViewModel() {

    private val _query = MutableStateFlow("")

    /** The text in the search field. */
    val query: StateFlow<String> = _query

    /** The outcome of searching for [query]. */
    val state: StateFlow<CitySearchState> = _query
        .debounce(DEBOUNCE_MS)
        .map { it.trim() }
        .distinctUntilChanged()
        .flatMapLatest { text ->
            if (!isSearchableCityQuery(text)) {
                flowOf<CitySearchState>(CitySearchState.Idle)
            } else {
                flow<CitySearchState> {
                    emit(CitySearchState.Loading)
                    emit(runSearch(search, text))
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), CitySearchState.Idle)

    /** Replaces the typed text. */
    fun setQuery(text: String) {
        _query.value = text
    }

    /** Runs [search] for [text] and turns its outcome into a state. */
    private suspend fun runSearch(search: suspend (String) -> List<GeocodedCity>, text: String): CitySearchState =
        try {
            search(text).let { if (it.isEmpty()) CitySearchState.Empty else CitySearchState.Results(it) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            CitySearchState.Error
        }
}

/**
 * The page for choosing a city: a search field and the matching cities below it. Tapping a city
 * saves it as the weather location and returns to the main settings.
 *
 * @param onBack called when the back arrow is tapped.
 * @param onPicked called after a city was saved.
 */
@Composable
fun CitySearchScreen(onBack: () -> Unit, onPicked: () -> Unit) {
    val search = tesseraViewModel { CitySearchViewModel(it.weatherRepository::searchCities) }
    val settings = tesseraViewModel { SettingsViewModel(it.settingsRepository, it.weatherRepository, it.notificationAccess) }
    val query by search.query.collectAsStateWithLifecycle()
    val state by search.state.collectAsStateWithLifecycle()
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        search.setQuery("") // Start every visit with an empty search.
        focus.requestFocus()
    }

    SettingsScaffold(title = stringResource(R.string.weather_city_search_title), onBack = onBack) {
        AppSearchField(
            query = query,
            onQueryChange = search::setQuery,
            onClear = { search.setQuery("") },
            onGo = {},
            hint = stringResource(R.string.weather_city_search_hint),
            modifier = Modifier.padding(vertical = 8.dp).focusRequester(focus),
        )
        when (val current = state) {
            CitySearchState.Idle -> Unit
            CitySearchState.Loading -> CenteredMessage { CircularProgressIndicator() }
            CitySearchState.Empty -> CenteredMessage { MessageText(R.string.weather_city_search_empty) }
            CitySearchState.Error -> CenteredMessage { MessageText(R.string.weather_city_search_error) }
            is CitySearchState.Results -> SettingsSection(title = null, modifier = Modifier.padding(top = 8.dp)) {
                current.cities.forEach { city ->
                    SettingsItem(
                        title = city.name,
                        supportingText = city.description.ifEmpty { null },
                        onClick = {
                            settings.setWeatherLocation(city.toLocation())
                            onPicked()
                        },
                    )
                }
            }
        }
    }
}

/** Centers [content] in a band below the search field. */
@Composable
private fun CenteredMessage(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) { content() }
}

/** A line of secondary text for the search page's empty and error states. */
@Composable
private fun MessageText(@androidx.annotation.StringRes text: Int) {
    Text(
        text = stringResource(text),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
