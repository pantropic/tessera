// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.live

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import me.ax4w.tessera.apps.HandlerApps
import me.ax4w.tessera.settings.LauncherSettings
import me.ax4w.tessera.tiles.Tile
import me.ax4w.tessera.tiles.TileKind

/**
 * Gives the tiles of the apps that [apps] knows the faces of [content], while the setting [enabled] is on.
 * [content] is only collected then.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HandlerLiveSource(
    private val apps: HandlerApps,
    private val settings: Flow<LauncherSettings>,
    private val enabled: (LauncherSettings) -> Boolean,
    private val content: (Tile) -> Flow<List<TileFace>>,
) : LiveSource {

    override fun faces(tile: Tile): Flow<List<TileFace>> {
        val app = (tile.kind as? TileKind.App)?.app ?: return flowOf(emptyList())
        return combine(apps.info, settings) { info, settings -> enabled(settings) && info.handles(app) }
            .distinctUntilChanged()
            .flatMapLatest { if (it) content(tile) else flowOf(emptyList()) }
    }
}
