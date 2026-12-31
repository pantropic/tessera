// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.live

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import me.ax4w.tessera.media.Player
import me.ax4w.tessera.settings.LauncherSettings
import me.ax4w.tessera.tiles.Tile
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.TileSize

/**
 * Gives the tile of an app that is playing something a [MediaFace], matched by package. With the "Now playing"
 * setting off it gives nothing. Because a [MediaFace] overrides the notification faces on the tile (see
 * [FaceStack.of]), the tile shows only what plays.
 *
 * A session with no title and no cover gives no face, so it can't hide the tile's notifications.
 *
 * @param players what plays or was just paused, by package; a paused one stays only with the buttons on.
 * @param settings the launcher settings, for [LauncherSettings.liveMedia] and [LauncherSettings.mediaButtons].
 */
class MediaLiveSource(
    private val players: Flow<Map<String, Player>>,
    private val settings: Flow<LauncherSettings>,
) : LiveSource {

    override fun faces(tile: Tile): Flow<List<TileFace>> {
        val kind = tile.kind as? TileKind.App ?: return flowOf(emptyList())
        val app = kind.app.packageName
        return combine(players, settings) { players, settings ->
            // A small tile has no room for buttons or a title, so only a playing cover shows there.
            val small = tile.size == TileSize.Small
            val buttons = settings.mediaButtons && !small
            val shown = players[app]?.takeIf {
                val hasContent = it.artwork != null || (!small && !it.title.isNullOrBlank())
                settings.liveMedia && (it.playing || buttons) && hasContent
            }
            listOfNotNull(shown?.let { MediaFace(it.artwork, it.controls.takeIf { buttons }, it.title, it.artist) })
        }
    }
}
