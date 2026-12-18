// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import androidx.core.graphics.get
import androidx.core.graphics.scale
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import me.ax4w.tessera.notifications.NotificationAccess

/** Longest side of a cover kept in memory, in pixels; tiles are at most about 400dp. */
private const val MAX_ARTWORK_SIDE = 640

/**
 * How long sessions stay followed after the last tile stopped watching, so a tile restarting its faces
 * (a resize, a settings change) doesn't drop and re-read every session.
 */
private const val UNWATCHED_GRACE_MS = 5_000L

/**
 * How long a new item offered with only a link to its cover waits for the app to hand over the picture itself.
 * Spotify sends a new song first with a link into its own provider, which answers with a placeholder record until
 * the cover is fetched, and the picture about 400 ms later; loading the link at once flashed the placeholder.
 */
private const val LINK_ONLY_WAIT_MS = 1_000L

/**
 * Which apps are playing something with a cover, from the system's media sessions.
 *
 * Reading other apps' sessions needs notification access, so this listens to the sessions only while
 * [access] is granted, and only while a tile or the colors from music watch [nowPlaying] (the launcher
 * is visible): music playing with the screen off or in another app costs nothing here. When the
 * launcher comes back, the
 * sessions are read once and then followed through their callbacks, which hand over the new playback
 * state or metadata; a cover is scaled down only when the item changes, never on a play, pause or seek.
 *
 * @param context the application context.
 * @param access whether notification access is granted, and the listener it is granted to.
 */
class MediaSessionRepository(
    context: Context,
    private val access: NotificationAccess,
) {
    private val manager = context.getSystemService(MediaSessionManager::class.java)
    private val state = MutableStateFlow<Map<String, NowPlaying>>(emptyMap())

    /** The sessions being followed. Touched on the main thread only. */
    private val sessions = mutableListOf<FollowedSession>()

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { follow(it.orEmpty()) }

    /**
     * The playing apps with a cover, by package, in the system's order: the most recently active first. Emits
     * again whenever one starts, stops or changes. Kept while nobody watches, so tiles coming back show the
     * last covers at once, then the current ones.
     */
    val nowPlaying: StateFlow<Map<String, NowPlaying>> = state.asStateFlow()

    /**
     * Follows the media sessions while [access] is granted and something watches, until [scope] ends. Runs
     * on the main thread, where the system delivers session callbacks and where all state lives.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun start(scope: CoroutineScope) {
        val watched = state.subscriptionCount
            .map { it > 0 }
            .distinctUntilChanged()
            .transformLatest { watched ->
                if (!watched) delay(UNWATCHED_GRACE_MS)
                emit(watched)
            }
        scope.launch(Dispatchers.Main) {
            combine(access.granted, watched) { granted, isWatched -> granted to isWatched }
                .distinctUntilChanged()
                .collectLatest { (granted, isWatched) ->
                    if (!granted) state.value = emptyMap()
                    if (granted && isWatched) {
                        try {
                            listen()
                        } finally {
                            stop()
                        }
                    }
                }
        }
    }

    /** Listens to the sessions until cancelled; gives up quietly if the system refuses. */
    private suspend fun listen() {
        try {
            manager.addOnActiveSessionsChangedListener(sessionsListener, access.listener)
            follow(manager.getActiveSessions(access.listener))
        } catch (_: SecurityException) {
            return
        }
        suspendCancellableCoroutine<Unit> { }
    }

    /** Stops listening and releases every session; what was playing stays in [nowPlaying]. */
    private fun stop() {
        manager.removeOnActiveSessionsChangedListener(sessionsListener)
        sessions.forEach { it.release() }
        sessions.clear()
    }

    /**
     * Follows exactly [controllers]: new ones are read once and get a callback, gone ones are released. Keeps
     * the sessions in the system's order (most recently active first), which the system reports again when
     * that order changes.
     */
    private fun follow(controllers: List<MediaController>) {
        val gone = sessions.filter { old -> controllers.none { it.sessionToken == old.controller.sessionToken } }
        gone.forEach { it.release() }
        sessions.removeAll(gone)
        controllers
            .filter { new -> sessions.none { it.controller.sessionToken == new.sessionToken } }
            .forEach { sessions += FollowedSession(it) }
        sessions.sortBy { session -> controllers.indexOfFirst { it.sessionToken == session.controller.sessionToken } }
        publish()
    }

    /** Recomputes [nowPlaying] from what the followed sessions last reported; no calls to the apps. */
    private fun publish() {
        state.value = sessions
            .filter { it.playing }
            .mapNotNull { session -> session.cover?.let { session.controller.packageName to it } }
            .distinctBy { it.first }
            .toMap()
    }

    /**
     * One followed session: its playback state and cover as its callbacks last reported them, read once
     * when following starts.
     */
    private inner class FollowedSession(val controller: MediaController) : MediaController.Callback() {
        /** Whether it plays (or buffers to play). */
        var playing = isNowPlayingState(controller.playbackState?.state)
            private set

        /** Its item's cover, scaled down, or null if it has none. */
        var cover: NowPlaying? = null
            private set

        /** What the [cover] was made from, so metadata re-sent for the same item doesn't scale it again. */
        private var coverSource: CoverSource? = null

        /**
         * A new item offered with only a link, and that link, waiting [LINK_ONLY_WAIT_MS] for its picture; null if
         * none waits.
         */
        private var waiting: Pair<CoverSource, Artwork<Bitmap>>? = null
        private val handler = Handler(Looper.getMainLooper())

        init {
            updateCover(controller.metadata)
            controller.registerCallback(this)
        }

        fun release() {
            handler.removeCallbacksAndMessages(null)
            controller.unregisterCallback(this)
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            val now = isNowPlayingState(state?.state)
            if (now == playing) return
            playing = now
            publish()
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            if (updateCover(metadata)) publish()
        }

        override fun onSessionDestroyed() {
            release()
            sessions.remove(this)
            publish()
        }

        /** Takes the cover from [metadata], scaling it only if the item changed; returns whether the cover changed. */
        private fun updateCover(metadata: MediaMetadata?): Boolean {
            val artwork = metadata?.let {
                pickArtwork(
                    art = it.cover(MediaMetadata.METADATA_KEY_ART),
                    albumArt = it.cover(MediaMetadata.METADATA_KEY_ALBUM_ART),
                    displayIcon = it.cover(MediaMetadata.METADATA_KEY_DISPLAY_ICON),
                    artUri = it.getString(MediaMetadata.METADATA_KEY_ART_URI),
                    albumArtUri = it.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI),
                    displayIconUri = it.getString(MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI),
                )
            }
            val source = metadata?.let { CoverSource.of(it, artwork) }
            if (source != null && source == coverSource) return false
            val previous = coverSource
            if (artwork is Artwork.Link && source != null && previous != null && !previous.isSameItem(source)) {
                // The next item, with only a link: the picture itself usually follows; keep the last cover meanwhile.
                // The first item read (coming home) shows at once.
                if (waiting?.first?.isSameItem(source) != true) {
                    handler.removeCallbacksAndMessages(null)
                    handler.postDelayed(::takeWaiting, LINK_ONLY_WAIT_MS)
                }
                waiting = source to artwork
                return false
            }
            return take(source, artwork)
        }

        /** Shows the waiting link after all: no picture came. */
        private fun takeWaiting() {
            val (source, artwork) = waiting ?: return
            if (take(source, artwork)) publish()
        }

        /** Shows [artwork] for the item [source] describes; returns whether the cover changed. */
        private fun take(source: CoverSource?, artwork: Artwork<Bitmap>?): Boolean {
            handler.removeCallbacksAndMessages(null)
            waiting = null
            coverSource = source
            val old = cover
            val shown = when (artwork) {
                null -> null
                is Artwork.Image -> Artwork.Image(scaledDown(artwork.bitmap))
                is Artwork.Link -> artwork
            }
            cover = shown?.let { NowPlaying(it, title = source?.title, artist = source?.artist) }
            return cover != old
        }
    }

    /**
     * Identifies the item a cover belongs to: its id and names, and the picked artwork's link or bitmap
     * size. Bitmaps arrive as new copies with every metadata update, so they can't be compared by identity.
     */
    private data class CoverSource(val id: String?, val title: String?, val artist: String?, val album: String?, val art: String?) {
        /** Whether [other] describes the same item, whatever its cover. */
        fun isSameItem(other: CoverSource): Boolean = copy(art = null) == other.copy(art = null)

        companion object {
            fun of(metadata: MediaMetadata, artwork: Artwork<Bitmap>?) = CoverSource(
                id = metadata.getString(MediaMetadata.METADATA_KEY_MEDIA_ID),
                title = metadata.getString(MediaMetadata.METADATA_KEY_TITLE),
                artist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST),
                album = metadata.getString(MediaMetadata.METADATA_KEY_ALBUM),
                art = when (artwork) {
                    null -> null
                    is Artwork.Image -> "${artwork.bitmap.width}x${artwork.bitmap.height}"
                    is Artwork.Link -> artwork.uri
                },
            )
        }
    }
}

/** The picture under [key], or null if there is none or it is blank ([isBlankCover]). */
private fun MediaMetadata.cover(key: String): Bitmap? = getBitmap(key)?.takeUnless { it.isBlank() }

/** Whether this picture is blank ([isBlankCover]), checked at a few points; pictures that can't be read count as not. */
private fun Bitmap.isBlank(): Boolean {
    if (config == Bitmap.Config.HARDWARE || width <= 0 || height <= 0) return false
    val samples = IntArray(BLANK_CHECK_GRID * BLANK_CHECK_GRID) { i ->
        val x = (i % BLANK_CHECK_GRID * 2 + 1) * width / (BLANK_CHECK_GRID * 2)
        val y = (i / BLANK_CHECK_GRID * 2 + 1) * height / (BLANK_CHECK_GRID * 2)
        this[x, y]
    }
    return isBlankCover(samples)
}

/** [source] limited to [MAX_ARTWORK_SIDE] on its longer side. */
private fun scaledDown(source: Bitmap): Bitmap {
    val longest = max(source.width, source.height)
    if (longest <= MAX_ARTWORK_SIDE) return source
    val factor = MAX_ARTWORK_SIDE.toFloat() / longest
    return source.scale(
        (source.width * factor).roundToInt().coerceAtLeast(1),
        (source.height * factor).roundToInt().coerceAtLeast(1),
    )
}
