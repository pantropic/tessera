// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.media

import android.content.Context
import android.content.Intent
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
const val MAX_ARTWORK_SIDE = 640

/**
 * How long sessions stay followed after the last tile stopped watching, so a tile restarting its faces
 * (a resize, a settings change) doesn't drop and re-read every session.
 */
private const val UNWATCHED_GRACE_MS = 5_000L

/**
 * How long the next item's proper cover must stay the same before it shows, in milliseconds, in case another
 * follows ([nextCoverStep]).
 */
private const val NEXT_COVER_SETTLE_MS = 200L

/**
 * How long the next item waits for a proper cover when it comes with a stand-in (a link or a see-through picture,
 * [nextCoverStep]), before the stand-in shows after all. Spotify's real cover follows its stand-ins within a few
 * hundred milliseconds (logged on a Pixel).
 */
private const val STAND_IN_WAIT_MS = 1_000L

/**
 * Which apps are playing something with a cover, from the system's media sessions.
 *
 * Reading other apps' sessions needs notification access, so this listens to the sessions only while
 * [access] is granted, and only while someone watches [nowPlaying]: tiles and the colors from music while the
 * launcher is visible, and the music wallpaper for as long as it is set. Without the music wallpaper, music
 * playing with the screen off or in another app costs nothing here. When watching starts, the sessions are read
 * once and then followed through their callbacks, which hand over the new playback state or metadata; a cover is
 * scaled down only when it changes, never on a play, pause or seek. The next item's cover shows once it settled
 * ([nextCoverStep]), so stand-ins sent before the real cover never flash.
 *
 * @param context the application context.
 * @param access whether notification access is granted, and the listener it is granted to.
 */
class MediaSessionRepository(
    private val context: Context,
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

    private val playerState = MutableStateFlow<Map<String, Player>>(emptyMap())

    /** Every playing app, and what was paused while someone watched, for tiles; a cover is not required. */
    val players: StateFlow<Map<String, Player>> = playerState.asStateFlow()

    /** Asks the player of [packageName] to do [command]. Call on the main thread. */
    fun control(packageName: String, command: MediaCommand) {
        val session = sessions.firstOrNull { it.controller.packageName == packageName && (it.playing || it.paused) } ?: return
        val controls = session.controller.transportControls
        when (command) {
            MediaCommand.Previous -> controls.skipToPrevious()
            MediaCommand.Next -> controls.skipToNext()
            MediaCommand.PlayPause -> if (session.playing) controls.pause() else controls.play()
            MediaCommand.Rewind -> controls.rewind()
            MediaCommand.FastForward -> controls.fastForward()
            MediaCommand.Output -> openOutputSwitcher(packageName)
            is MediaCommand.Custom -> {
                // Looked up again: the app may have changed its buttons, and their extras go back with the action.
                val action = session.controller.playbackState?.customActions?.firstOrNull { it.action == command.control.action }
                if (action != null) controls.sendCustomAction(action, action.extras)
            }
        }
    }

    /**
     * Asks System UI for its output chooser (speakers, headphones, cast) for [packageName]'s sound. This is not a
     * public API: where System UI doesn't have it, nothing happens.
     */
    private fun openOutputSwitcher(packageName: String) {
        context.sendBroadcast(
            Intent("com.android.systemui.action.LAUNCH_MEDIA_OUTPUT_DIALOG")
                .setPackage("com.android.systemui")
                .putExtra("package_name", packageName),
        )
    }

    /**
     * Follows the media sessions while [access] is granted and something watches, until [scope] ends. Runs
     * on the main thread, where the system delivers session callbacks and where all state lives.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun start(scope: CoroutineScope) {
        val watched = combine(state.subscriptionCount, playerState.subscriptionCount) { covers, tiles -> covers + tiles > 0 }
            .distinctUntilChanged()
            .transformLatest { watched ->
                if (!watched) delay(UNWATCHED_GRACE_MS)
                emit(watched)
            }
        scope.launch(Dispatchers.Main) {
            combine(access.granted, watched) { granted, isWatched -> granted to isWatched }
                .distinctUntilChanged()
                .collectLatest { (granted, isWatched) ->
                    if (!granted) {
                        state.value = emptyMap()
                        playerState.value = emptyMap()
                    }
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
        playerState.value = playerState.value.filterValues { it.playing }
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
        // Playing sessions first, so a paused one never hides a playing one of the same app.
        playerState.value = (sessions.filter { it.playing } + sessions.filter { it.paused })
            .distinctBy { it.controller.packageName }
            .associate { it.controller.packageName to it.player() }
    }

    /**
     * One followed session: its playback state and cover as its callbacks last reported them, read once
     * when following starts.
     */
    private inner class FollowedSession(val controller: MediaController) : MediaController.Callback() {
        /** Whether it plays, or is on the way to the next sound ([isNowPlayingState]). */
        var playing = isNowPlayingState(controller.playbackState?.state)
            private set

        /** Whether it was paused since it is followed. */
        var paused = false
            private set

        private var playbackState: PlaybackState? = controller.playbackState

        private var metadata: MediaMetadata? = controller.metadata

        /** The session as a tile shows it. */
        fun player() = Player(
            playing = playing,
            artwork = cover?.artwork,
            title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE),
            artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST),
            controls = mediaControls(
                packageName = controller.packageName,
                playing = playing,
                actions = playbackState?.actions ?: 0L,
                custom = playbackState?.customActions.orEmpty().map { CustomControl(it.action, it.name.toString(), it.icon) },
            ),
        )

        /** Its item's cover, scaled down, or null if it has none. */
        var cover: NowPlaying? = null
            private set

        /** What the [cover] was made from, so metadata re-sent for the same item doesn't scale it again. */
        private var shownOffer: CoverOffer<ItemId>? = null

        /**
         * The next item's latest cover and what it was made from, waiting to settle ([NEXT_COVER_SETTLE_MS],
         * [STAND_IN_WAIT_MS]) while the last item's cover still shows; null if none waits.
         */
        private var waiting: Pair<CoverOffer<ItemId>, Artwork<Bitmap>?>? = null

        /** Runs the wait for [waiting] on the main thread, where the session callbacks arrive. */
        private val handler = Handler(Looper.getMainLooper())

        init {
            updateCover(controller.metadata)
            controller.registerCallback(this)
        }

        /** Stops following the session, and drops a cover waiting to settle. */
        fun release() {
            handler.removeCallbacksAndMessages(null)
            controller.unregisterCallback(this)
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            playbackState = state
            val now = isNowPlayingState(state?.state)
            val pausedNow = !now && state?.state == PlaybackState.STATE_PAUSED && (playing || paused)
            // Published even if neither changed, for new buttons; the flows drop what looks the same.
            playing = now
            paused = pausedNow
            publish()
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            this.metadata = metadata
            updateCover(metadata)
            publish()
        }

        override fun onSessionDestroyed() {
            release()
            sessions.remove(this)
            publish()
        }

        /**
         * Takes the cover from [metadata], at once or once it settled ([nextCoverStep]), scaling it only if it
         * changed; returns whether the cover shown changed now.
         */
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
            val offer = metadata?.let { offerOf(it, artwork) }
            return when (nextCoverStep(shownOffer, waiting?.first, offer)) {
                CoverStep.Show -> take(offer, artwork)
                CoverStep.Ignore -> false
                CoverStep.StopWaiting -> {
                    handler.removeCallbacksAndMessages(null)
                    waiting = null
                    false
                }
                CoverStep.Wait -> waitFor(offer, artwork, STAND_IN_WAIT_MS)
                CoverStep.Settle -> waitFor(offer, artwork, NEXT_COVER_SETTLE_MS)
                CoverStep.Swap -> {
                    waiting = offer?.let { it to artwork }
                    false
                }
            }
        }

        /** Lets [artwork] wait [delayMs] before it shows, in place of any cover waiting; returns false. */
        private fun waitFor(offer: CoverOffer<ItemId>?, artwork: Artwork<Bitmap>?, delayMs: Long): Boolean {
            waiting = offer?.let { it to artwork }
            handler.removeCallbacksAndMessages(null)
            handler.postDelayed(::takeWaiting, delayMs)
            return false
        }

        /** Shows the waiting cover: it settled, or no proper cover came. */
        private fun takeWaiting() {
            val (offer, artwork) = waiting ?: return
            if (take(offer, artwork)) publish()
        }

        /** Shows [artwork], described by [offer], dropping any cover waiting; returns whether the cover changed. */
        private fun take(offer: CoverOffer<ItemId>?, artwork: Artwork<Bitmap>?): Boolean {
            handler.removeCallbacksAndMessages(null)
            waiting = null
            shownOffer = offer
            val old = cover
            val shown = when (artwork) {
                null -> null
                is Artwork.Image -> Artwork.Image(scaledDown(artwork.bitmap))
                is Artwork.Link -> artwork
            }
            cover = shown?.let(::NowPlaying)
            return cover != old
        }
    }

    /** Identifies a media item, whatever its cover: its id and names. */
    private data class ItemId(val id: String?, val title: String?, val artist: String?, val album: String?)

    /**
     * The cover [artwork] of the item [metadata] describes, as an offer: the link, or the picture's size and
     * whether it is opaque. Bitmaps arrive as new copies with every metadata update, so they can't be compared by
     * identity; the opacity tells a see-through stand-in from a real cover of the same size.
     */
    private fun offerOf(metadata: MediaMetadata, artwork: Artwork<Bitmap>?): CoverOffer<ItemId> {
        val opaque = (artwork as? Artwork.Image)?.bitmap?.samples()?.let(::isOpaqueCover) ?: true
        return CoverOffer(
            item = ItemId(
                id = metadata.getString(MediaMetadata.METADATA_KEY_MEDIA_ID),
                title = metadata.getString(MediaMetadata.METADATA_KEY_TITLE),
                artist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST),
                album = metadata.getString(MediaMetadata.METADATA_KEY_ALBUM),
            ),
            art = when (artwork) {
                null -> null
                is Artwork.Image -> "${artwork.bitmap.width}x${artwork.bitmap.height}" + if (opaque) "" else "/see-through"
                is Artwork.Link -> artwork.uri
            },
            standIn = artwork is Artwork.Link || !opaque,
            isPicture = artwork is Artwork.Image,
        )
    }
}

/** The picture under [key], or null if there is none or it is blank ([isBlankCover]). */
private fun MediaMetadata.cover(
    key: String,
): Bitmap? = getBitmap(key)?.takeUnless { bitmap -> bitmap.samples()?.let(::isBlankCover) == true }

/** This picture's pixels at a [COVER_CHECK_GRID] grid, or null for a picture that can't be read. */
private fun Bitmap.samples(): IntArray? {
    if (config == Bitmap.Config.HARDWARE || width <= 0 || height <= 0) return null
    return IntArray(COVER_CHECK_GRID * COVER_CHECK_GRID) { i ->
        val x = (i % COVER_CHECK_GRID * 2 + 1) * width / (COVER_CHECK_GRID * 2)
        val y = (i / COVER_CHECK_GRID * 2 + 1) * height / (COVER_CHECK_GRID * 2)
        this[x, y]
    }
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
