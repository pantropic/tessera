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
 * What an app is playing right now, as far as tiles, colors from music and the music wallpaper need it.
 *
 * @property artwork the cover; apps without one are not "now playing" for tiles.
 */
data class NowPlaying(val artwork: Artwork<Bitmap>)

/**
 * One app's player as its tile shows it, with or without a cover (many podcast and local players have none).
 *
 * @property playing false once paused.
 */
data class Player(
    val playing: Boolean,
    val artwork: Artwork<Bitmap>? = null,
    val title: String? = null,
    val artist: String? = null,
    val controls: MediaControls,
)

/**
 * The player of [packageName] as a tile's buttons need it.
 *
 * @property custom the app's own buttons, such as shuffle, like, add to playlist or skip 30 seconds.
 */
data class MediaControls(
    val packageName: String,
    val playing: Boolean,
    val canPrevious: Boolean = true,
    val canNext: Boolean = true,
    val canRewind: Boolean = false,
    val canFastForward: Boolean = false,
    val custom: List<CustomControl> = emptyList(),
)

/** A button an app publishes on its media session: its [action] id, spoken [label] and [icon] in the app's resources. */
data class CustomControl(val action: String, val label: String, val icon: Int)

/** What a tile's media buttons can ask of a player. */
sealed interface MediaCommand {
    /** Back to the item before. */
    data object Previous : MediaCommand

    /** Play or pause. */
    data object PlayPause : MediaCommand

    /** On to the next item. */
    data object Next : MediaCommand

    /** Back within the item. */
    data object Rewind : MediaCommand

    /** Ahead within the item. */
    data object FastForward : MediaCommand

    /** Opens the system's choice of where the sound plays. */
    data object Output : MediaCommand

    /** One of the app's own buttons. */
    data class Custom(val control: CustomControl) : MediaCommand
}

/** The buttons for a player whose session allows [actions] (`PlaybackState.ACTION_*`); 0 is a player that says nothing. */
fun mediaControls(packageName: String, playing: Boolean, actions: Long, custom: List<CustomControl>): MediaControls {
    fun allows(action: Long) = actions and action != 0L
    return MediaControls(
        packageName = packageName,
        playing = playing,
        canPrevious = actions == 0L || allows(PlaybackState.ACTION_SKIP_TO_PREVIOUS),
        canNext = actions == 0L || allows(PlaybackState.ACTION_SKIP_TO_NEXT),
        canRewind = allows(PlaybackState.ACTION_REWIND),
        canFastForward = allows(PlaybackState.ACTION_FAST_FORWARD),
        // Some apps list an action twice.
        custom = custom.distinctBy { it.action },
    )
}

/**
 * A cover a media session offers for one item, as far as choosing what to show needs it ([nextCoverStep]).
 *
 * @property item what identifies the item (its id and names), whatever its cover.
 * @property art what identifies the cover: a link, or a picture's size and whether it is opaque; null for none.
 * @property standIn whether the cover may stand in for the real one: a link, or a see-through picture
 *   ([isOpaqueCover]).
 * @property isPicture whether it is a picture rather than a link.
 */
data class CoverOffer<I>(val item: I, val art: String?, val standIn: Boolean, val isPicture: Boolean)

/** What to do with a cover a session just offered ([nextCoverStep]). */
enum class CoverStep {
    /** Show it now, dropping any cover waiting to settle. */
    Show,

    /** Nothing changes. */
    Ignore,

    /** Keep the cover shown, and drop the one waiting: the item shown came back. */
    StopWaiting,

    /** Let it wait, up to the long wait for a proper cover, as it may be a stand-in. */
    Wait,

    /** Let it wait the short settle, starting over: a proper cover, which a later one may still replace. */
    Settle,

    /** Let it take the waiting cover's place without starting the wait over: a picture beats a waiting link. */
    Swap,
}

/**
 * What to do with the cover [incoming] that a session just offered (null: the session dropped its item), given
 * the cover [shown] and the one [waiting] to settle. The first item, and any change to the item shown, shows at
 * once. The next item waits while the last cover still shows: players send stand-ins before the real cover (Spotify
 * a link into its own provider, which answers with a placeholder record, and for the lock screen a picture that is
 * empty or that record), so a stand-in waits for a proper cover, and a proper cover settles a moment in case another
 * follows. The same cover sent again changes nothing, and the item shown coming back (next, then previous) drops the
 * one waiting.
 */
fun <I> nextCoverStep(shown: CoverOffer<I>?, waiting: CoverOffer<I>?, incoming: CoverOffer<I>?): CoverStep = when {
    incoming == null || shown == null -> CoverStep.Show
    incoming.item == shown.item -> when {
        incoming != shown -> CoverStep.Show
        waiting != null -> CoverStep.StopWaiting
        else -> CoverStep.Ignore
    }
    incoming.art == null -> CoverStep.Show
    incoming == waiting -> CoverStep.Ignore
    waiting != null && waiting.item == incoming.item && incoming.standIn ->
        if (!waiting.isPicture && incoming.isPicture) CoverStep.Swap else CoverStep.Ignore
    incoming.standIn -> CoverStep.Wait
    else -> CoverStep.Settle
}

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
