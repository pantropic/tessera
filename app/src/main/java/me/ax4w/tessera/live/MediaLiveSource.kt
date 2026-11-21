// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.live

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import me.ax4w.tessera.media.NowPlaying
import me.ax4w.tessera.settings.LauncherSettings
import me.ax4w.tessera.tiles.Tile
import me.ax4w.tessera.tiles.TileKind

/**
 * Gives the tile of an app that is playing something with a cover a [MediaFace], matched by
 * package. With the "Now playing" setting off it gives nothing. Because a [MediaFace] overrides
 * the notification faces on the tile (see [FaceStack.of]), the tile shows only the cover while the
 * app plays.
 *
 * @param nowPlaying what plays, by package.
 * @param settings the launcher settings, for [LauncherSettings.liveMedia].
 */
class MediaLiveSource(
    private val nowPlaying: Flow<Map<String, NowPlaying>>,
    private val settings: Flow<LauncherSettings>,
) : LiveSource {

    override fun faces(tile: Tile): Flow<List<TileFace>> {
        val kind = tile.kind as? TileKind.App ?: return flowOf(emptyList())
        return combine(nowPlaying, settings) { playing, settings ->
            playing[kind.app.packageName]?.takeIf { settings.liveMedia }?.let { listOf(MediaFace(it.artwork)) }.orEmpty()
        }
    }
}
