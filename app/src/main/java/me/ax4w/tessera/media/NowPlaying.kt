// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.media

import android.graphics.Bitmap
import android.media.session.PlaybackState

/**
 * The cover of what an app is playing, either already in memory or a URI to load. Generic over the
 * bitmap type [B] so the choice between the two ([pickArtwork]) can be tested without Android.
 */
sealed interface Artwork<out B> {

    /** A cover the app handed over as a bitmap. */
    data class Image<out B>(val bitmap: B) : Artwork<B>

    /** A cover the app gave as a [uri] (content or file) for the UI to load. */
    data class Link(val uri: String) : Artwork<Nothing>
}

/**
 * What an app is playing right now, as far as a tile and the colors from music need it.
 *
 * @property artwork the cover; apps without one are not "now playing" for tiles.
 * @property title the item's title, if the app gives one; picks the background of colors from music.
 * @property artist the item's artist, if the app gives one.
 */
data class NowPlaying(val artwork: Artwork<Bitmap>, val title: String? = null, val artist: String? = null)

/**
 * The cover to show out of what a media item offers: a bitmap beats a URI, and within each the art
 * beats the album art beats the display icon (the `METADATA_KEY_ART`, `ALBUM_ART` and `DISPLAY_ICON`
 * keys and their `_URI` variants). Null if the item has none; blank URIs count as missing.
 */
fun <B : Any> pickArtwork(
    art: B?,
    albumArt: B?,
    displayIcon: B?,
    artUri: String?,
    albumArtUri: String?,
    displayIconUri: String?,
): Artwork<B>? {
    val bitmap = art ?: albumArt ?: displayIcon
    if (bitmap != null) return Artwork.Image(bitmap)
    return listOf(artUri, albumArtUri, displayIconUri).firstOrNull { !it.isNullOrBlank() }?.let { Artwork.Link(it) }
}

/** Whether a media session in playback [state] counts as playing: playing or buffering to play. */
fun isNowPlayingState(state: Int?): Boolean = state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING
