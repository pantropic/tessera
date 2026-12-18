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

/** How many points across and down a cover is checked at for [isBlankCover] and [isOpaqueCover]. */
const val COVER_CHECK_GRID = 5

/**
 * Whether a cover whose pixels (ARGB) at a [COVER_CHECK_GRID] by [COVER_CHECK_GRID] grid are [samples] is
 * blank: fully transparent everywhere. Spotify hands the lock screen such an empty picture for a moment before the
 * real cover; drawing it flashed.
 */
fun isBlankCover(samples: IntArray): Boolean = samples.isNotEmpty() && samples.all { it ushr ALPHA_SHIFT == 0 }

/**
 * Whether a cover whose pixels (ARGB) at a [COVER_CHECK_GRID] by [COVER_CHECK_GRID] grid are [samples] is fully
 * opaque, as album covers are. Stand-ins are not: Spotify shows the lock screen a placeholder record with a
 * see-through hole before the real cover, and app icons have see-through corners.
 */
fun isOpaqueCover(samples: IntArray): Boolean = samples.all { it ushr ALPHA_SHIFT == OPAQUE }

/** A fully opaque alpha. */
private const val OPAQUE = 0xFF

/** Where a color's alpha starts in ARGB. */
private const val ALPHA_SHIFT = 24

/**
 * Whether a media session in playback [state] counts as playing: playing, or on the way to the next sound (buffering,
 * connecting, skipping). Players report skipping for a moment between songs; counting it as stopped flashed the
 * tile's icon between two covers.
 */
fun isNowPlayingState(state: Int?): Boolean = state in NOW_PLAYING_STATES

/** The playback states that count as playing ([isNowPlayingState]). */
private val NOW_PLAYING_STATES = setOf(
    PlaybackState.STATE_PLAYING,
    PlaybackState.STATE_BUFFERING,
    PlaybackState.STATE_CONNECTING,
    PlaybackState.STATE_SKIPPING_TO_NEXT,
    PlaybackState.STATE_SKIPPING_TO_PREVIOUS,
    PlaybackState.STATE_SKIPPING_TO_QUEUE_ITEM,
)
