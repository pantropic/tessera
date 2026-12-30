// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.live

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import me.ax4w.tessera.media.MediaControls
import me.ax4w.tessera.media.NowPlaying
import me.ax4w.tessera.settings.LauncherSettings
import me.ax4w.tessera.tiles.Tile
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.TileSize

/**
 * Gives the tile of an app that is playing something with a cover a [MediaFace], matched by
 * package. With the "Now playing" setting off it gives nothing. Because a [MediaFace] overrides
 * the notification faces on the tile (see [FaceStack.of]), the tile shows only the cover while the
 * app plays.
 *
 * @param nowPlaying what plays, by package.
 * @param settings the launcher settings, for [LauncherSettings.liveMedia] and [LauncherSettings.mediaButtons].
 * @param paused what was just paused, by package; its cover stays only with the buttons on.
 */
class MediaLiveSource(
    private val nowPlaying: Flow<Map<String, NowPlaying>>,
    private val settings: Flow<LauncherSettings>,
    private val paused: Flow<Map<String, NowPlaying>> = flowOf(emptyMap()),
) : LiveSource {

    override fun faces(tile: Tile): Flow<List<TileFace>> {
        val kind = tile.kind as? TileKind.App ?: return flowOf(emptyList())
        val app = kind.app.packageName
        return combine(nowPlaying, paused, settings) { playing, paused, settings ->
            val now = playing[app]
            // A small tile has no room for buttons, so nothing would bring a paused cover back to life there.
            val buttons = settings.mediaButtons && tile.size != TileSize.Small
            val shown = now ?: paused[app].takeIf { buttons }
            val controls = MediaControls(app, playing = now != null).takeIf { buttons }
            listOfNotNull(shown?.takeIf { settings.liveMedia }?.let { MediaFace(it.artwork, controls) })
        }
    }
}
