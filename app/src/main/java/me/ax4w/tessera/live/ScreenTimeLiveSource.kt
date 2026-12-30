// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.live

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import me.ax4w.tessera.settings.LauncherSettings
import me.ax4w.tessera.tiles.Tile
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.TileSize

/**
 * Gives app tiles the time their app was used today, from a minute on.
 *
 * @param usage today's minutes by package.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ScreenTimeLiveSource(
    private val usage: Flow<Map<String, Long>>,
    private val settings: Flow<LauncherSettings>,
) : LiveSource {

    override fun faces(tile: Tile): Flow<List<TileFace>> {
        val app = (tile.kind as? TileKind.App)?.app?.takeIf { tile.size != TileSize.Small } ?: return flowOf(emptyList())
        return settings.map { it.screenTime }.distinctUntilChanged().flatMapLatest { on ->
            if (!on) return@flatMapLatest flowOf(emptyList())
            usage.map { all -> listOfNotNull(all[app.packageName]?.takeIf { it > 0 }?.let(::ScreenTimeFace)) }
        }
    }
}
