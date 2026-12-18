// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.musiccolors

import android.content.Context
import android.graphics.Bitmap
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Size
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.withContext
import me.ax4w.tessera.media.Artwork
import me.ax4w.tessera.media.NowPlaying
import me.ax4w.tessera.settings.LauncherSettings
import me.ax4w.tessera.ui.COLOR_SAMPLE_SIDE
import me.ax4w.tessera.ui.colorSamplePixels

/**
 * How long the music's look stays after nothing plays any more, in milliseconds, so skipping a song or a
 * short pause doesn't flash back to the usual look and over again.
 */
private const val STOPPED_GRACE_MS = 1_000L

/**
 * Colors from music: while something plays, the launcher takes the cover's colors and shows a background
 * made from them ([MusicLook]); when the music stops it goes back to the usual look on its own, as nothing
 * of it is ever stored.
 *
 * Covers come from [nowPlaying], which follows the media sessions only while someone collects it; this
 * collects it only while the setting is on and [colors] is collected (by the launcher, while it is
 * visible). A cover's colors are counted once per song, off the main thread.
 *
 * @param context the application context, for loading covers apps give as a link.
 * @param nowPlaying the playing apps with a cover, by package.
 * @param settings the launcher settings, for the colors from music switches.
 */
class MusicColorsRepository(
    private val context: Context,
    private val nowPlaying: Flow<Map<String, NowPlaying>>,
    settings: Flow<LauncherSettings>,
) {
    /** The switches this depends on, so other settings changes don't restart anything. */
    private data class Switches(val on: Boolean, val tiles: Boolean, val background: Boolean)

    /**
     * What follows the music right now, or null while nothing plays (a moment after it stopped), the setting
     * is off, or both its parts are.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val colors: Flow<MusicColors?> = settings
        .map { Switches(it.musicColors, it.musicTileColors, it.musicBackground) }
        .distinctUntilChanged()
        .flatMapLatest { switches ->
            if (!switches.on || !(switches.tiles || switches.background)) {
                flowOf(null)
            } else {
                looks().map { look ->
                    look?.let {
                        MusicColors(
                            themeColors = it.coverColors.takeIf { switches.tiles },
                            backdrop = it.takeIf { switches.background },
                        )
                    }
                }
            }
        }
        .distinctUntilChanged()

    /** The look of what plays, kept [STOPPED_GRACE_MS] after it stopped. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun looks(): Flow<MusicLook?> = nowPlaying
        // Apps can play at once (a game's music, a video beside a song, casting); the first is the system's
        // pick, the most recently active one.
        .map { it.values.firstOrNull() }
        .distinctUntilChanged()
        .mapLatest { playing -> playing?.let { lookOf(it) } }
        .transformLatest { look ->
            if (look == null) delay(STOPPED_GRACE_MS)
            emit(look)
        }
        .distinctUntilChanged()

    /** The look of [playing]'s cover and song; null if the cover can't be read. */
    private suspend fun lookOf(playing: NowPlaying): MusicLook? = withContext(Dispatchers.Default) {
        val bitmap = when (val artwork = playing.artwork) {
            is Artwork.Image -> artwork.bitmap
            is Artwork.Link -> load(artwork.uri)
        }
        bitmap?.let { MusicLook.of(colorSamplePixels(it), playing.title, playing.artist) }
    }

    /**
     * The cover at [uri], small, through the same image loader the tiles show it with; null if it can't be
     * loaded (gone, not allowed, not an image).
     */
    private suspend fun load(uri: String): Bitmap? {
        val request = ImageRequest.Builder(context)
            .data(uri)
            .size(Size(COLOR_SAMPLE_SIDE, COLOR_SAMPLE_SIDE))
            .allowHardware(false)
            .build()
        return (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toBitmap()
    }
}
