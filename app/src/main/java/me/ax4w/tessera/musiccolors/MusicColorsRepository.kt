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
import me.ax4w.tessera.media.MAX_ARTWORK_SIDE
import me.ax4w.tessera.media.NowPlaying
import me.ax4w.tessera.settings.LauncherSettings
import me.ax4w.tessera.ui.COLOR_SAMPLE_SIDE
import me.ax4w.tessera.ui.colorSamplePixels

/**
 * How long the music's look stays after nothing plays any more, in milliseconds, so skipping a song or a
 * short pause doesn't flash back to the usual look and over again.
 */
private const val STOPPED_GRACE_MS = 1_000L

/** Longest side of a cover loaded from a link, in pixels: the same as covers apps hand over are kept at. */
const val MUSIC_COVER_SIDE = MAX_ARTWORK_SIDE

/**
 * Colors from music: while something plays, the launcher takes the cover's colors ([MusicLook]); when the music
 * stops it goes back to the usual look on its own, as nothing of it is ever stored. The music wallpaper
 * ([playingWithCover]) also gets the cover itself.
 *
 * Covers come from [nowPlaying], which follows the media sessions only while someone collects it: [colors]
 * while the setting is on and the launcher is visible, [playingWithCover] while the music wallpaper exists.
 * A cover's colors are counted once per song, off the main thread.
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
    private data class Switches(val on: Boolean, val tiles: Boolean)

    /**
     * The cover colors the launcher takes right now, or null while nothing plays (a moment after it stopped)
     * or the setting or its tile colors are off.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val colors: Flow<List<Int>?> = settings
        .map { Switches(it.musicColors, it.musicTileColors) }
        .distinctUntilChanged()
        .flatMapLatest { switches ->
            if (!switches.on || !switches.tiles) {
                flowOf(null)
            } else {
                playing(COLOR_SAMPLE_SIDE).map { it?.look?.coverColors }
            }
        }
        .distinctUntilChanged()

    /**
     * What plays with its cover up to [coverSide] pixels, kept [STOPPED_GRACE_MS] after it stopped, whatever
     * the colors from music switches say: for the music wallpaper, which the user turned on on its own.
     * Follows the music only while collected.
     */
    fun playingWithCover(coverSide: Int): Flow<PlayingLook?> = playing(coverSide)

    /**
     * What plays with its cover, a link's loaded at up to [coverSide] pixels, kept [STOPPED_GRACE_MS] after
     * it stopped.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun playing(coverSide: Int): Flow<PlayingLook?> = nowPlaying
        // Apps can play at once (a game's music, a video beside a song, casting); the first is the system's
        // pick, the most recently active one.
        .map { it.values.firstOrNull() }
        .distinctUntilChanged()
        .mapLatest { playing -> playing?.let { lookOf(it, coverSide) } }
        .transformLatest { look ->
            if (look == null) delay(STOPPED_GRACE_MS)
            emit(look)
        }
        .distinctUntilChanged()

    /** The look of [playing]'s cover and song, with the cover; null if the cover can't be read. */
    private suspend fun lookOf(playing: NowPlaying, coverSide: Int): PlayingLook? = withContext(Dispatchers.Default) {
        val bitmap = when (val artwork = playing.artwork) {
            is Artwork.Image -> artwork.bitmap
            is Artwork.Link -> load(artwork.uri, coverSide)
        } ?: return@withContext null
        MusicLook.of(colorSamplePixels(bitmap))?.let { PlayingLook(it, bitmap) }
    }

    /**
     * The cover at [uri], at most [side] pixels, through the same image loader the tiles show it with; null
     * if it can't be loaded (gone, not allowed, not an image).
     */
    private suspend fun load(uri: String, side: Int): Bitmap? {
        val request = ImageRequest.Builder(context)
            .data(uri)
            .size(Size(side, side))
            .allowHardware(false)
            .build()
        return (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toBitmap()
    }
}

/**
 * A playing song's look together with its cover.
 *
 * @property look the song's colors.
 * @property cover the cover the colors were read from, as big as the app gave it (at most what was asked for
 *   a link's).
 */
data class PlayingLook(val look: MusicLook, val cover: Bitmap)
