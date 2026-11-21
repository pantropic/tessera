// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.live

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import me.ax4w.tessera.settings.LauncherSettings
import me.ax4w.tessera.tiles.Tile
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.weather.WeatherRepository
import me.ax4w.tessera.weather.WeatherState

/**
 * Gives the weather tile its faces from the [WeatherRepository]. Without data (no location, still
 * loading, failed with nothing cached) the tile has no live faces and keeps its normal face. With the
 * "Weather forecast" setting off, only the current weather is given, so the tile doesn't cycle.
 *
 * @param repository where the weather comes from.
 * @param settings the launcher settings, for [LauncherSettings.liveWeather].
 */
class WeatherLiveSource(
    private val repository: WeatherRepository,
    private val settings: Flow<LauncherSettings>,
) : LiveSource {

    override fun faces(tile: Tile): Flow<List<TileFace>> =
        if (tile.kind != TileKind.Weather) {
            flowOf(emptyList())
        } else {
            combine(repository.state, settings) { state, settings ->
                val faces = (state as? WeatherState.Loaded)?.let { weatherFaces(it.weather, tile.size) }.orEmpty()
                if (settings.liveWeather) faces else faces.take(1)
            }
        }
}
