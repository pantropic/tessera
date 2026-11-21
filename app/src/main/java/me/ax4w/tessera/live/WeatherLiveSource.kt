// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.live

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import me.ax4w.tessera.tiles.Tile
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.weather.WeatherRepository
import me.ax4w.tessera.weather.WeatherState

/**
 * Gives the weather tile its faces from the [WeatherRepository]. Without data (no location, still
 * loading, failed with nothing cached) the tile has no live faces and keeps its normal face.
 *
 * @param repository where the weather comes from.
 */
class WeatherLiveSource(private val repository: WeatherRepository) : LiveSource {

    override fun faces(tile: Tile): Flow<List<TileFace>> =
        if (tile.kind != TileKind.Weather) {
            flowOf(emptyList())
        } else {
            repository.state.map { state ->
                (state as? WeatherState.Loaded)?.let { weatherFaces(it.weather, tile.size) }.orEmpty()
            }
        }
}
