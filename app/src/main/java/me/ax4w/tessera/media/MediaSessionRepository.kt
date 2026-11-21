// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import androidx.core.graphics.scale
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import me.ax4w.tessera.notifications.NotificationAccess

/** Longest side of a cover kept in memory, in pixels; tiles are at most about 400dp. */
private const val MAX_ARTWORK_SIDE = 640

/**
 * Which apps are playing something with a cover, from the system's media sessions.
 *
 * Reading other apps' sessions needs notification access, so this watches [access] and listens to
 * the sessions only while it is granted. Per session it follows metadata and playback state, and
 * lets go of every session that ends or whose app stops being listed.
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

    /** The sessions being followed, by package. Touched on the main thread only. */
    private val controllers = HashMap<String, MutableList<MediaController>>()

    /** The covers already scaled down, by package, keyed by their source bitmap so an unchanged cover is not scaled again. */
    private val scaled = HashMap<String, Pair<Bitmap, Bitmap>>()

    private val callback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = publish()
        override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
        override fun onSessionDestroyed() = publish()
    }

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { follow(it.orEmpty()) }

    /** The playing apps with a cover, by package; emits again whenever one starts, stops or changes. */
    val nowPlaying: StateFlow<Map<String, NowPlaying>> = state.asStateFlow()

    /**
     * Starts following the media sessions while [access] is granted, until [scope] ends. Runs on
     * the main thread, where the system delivers session callbacks and where all state lives.
     */
    fun start(scope: CoroutineScope) {
        scope.launch(Dispatchers.Main) {
            access.granted.collectLatest { isGranted ->
                if (isGranted) {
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

    /** Stops listening, releases every session and forgets what was playing. */
    private fun stop() {
        manager.removeOnActiveSessionsChangedListener(sessionsListener)
        controllers.values.flatten().forEach { it.unregisterCallback(callback) }
        controllers.clear()
        scaled.clear()
        state.value = emptyMap()
    }

    /** Follows exactly [sessions]: new ones get the callback, gone ones lose it. */
    private fun follow(sessions: List<MediaController>) {
        val current = controllers.values.flatten()
        current.filter { old -> sessions.none { it.sessionToken == old.sessionToken } }.forEach { it.unregisterCallback(callback) }
        val kept = sessions.map { new -> current.firstOrNull { it.sessionToken == new.sessionToken } ?: new.also { it.registerCallback(callback) } }
        controllers.clear()
        kept.forEach { controllers.getOrPut(it.packageName) { mutableListOf() }.add(it) }
        publish()
    }

    /** Recomputes [nowPlaying] from the followed sessions. */
    private fun publish() {
        val playing = controllers.mapNotNull { (pkg, sessions) ->
            sessions.firstNotNullOfOrNull { it.nowPlaying(pkg) }?.let { pkg to it }
        }.toMap()
        scaled.keys.retainAll(playing.keys)
        state.value = playing
    }

    /** What this session plays if it is playing and has a cover, with the cover scaled down. */
    private fun MediaController.nowPlaying(pkg: String): NowPlaying? {
        if (!isNowPlayingState(playbackState?.state)) return null
        val metadata = metadata ?: return null
        val artwork = pickArtwork(
            art = metadata.getBitmap(MediaMetadata.METADATA_KEY_ART),
            albumArt = metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART),
            displayIcon = metadata.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON),
            artUri = metadata.getString(MediaMetadata.METADATA_KEY_ART_URI),
            albumArtUri = metadata.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI),
            displayIconUri = metadata.getString(MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI),
        ) ?: return null
        return NowPlaying(
            when (artwork) {
                is Artwork.Image -> Artwork.Image(scaledDown(pkg, artwork.bitmap))
                is Artwork.Link -> artwork
            },
        )
    }

    /** [source] limited to [MAX_ARTWORK_SIDE] on its longer side, reusing the last result for the same source. */
    private fun scaledDown(pkg: String, source: Bitmap): Bitmap {
        scaled[pkg]?.takeIf { it.first === source }?.let { return it.second }
        val longest = max(source.width, source.height)
        val result = if (longest <= MAX_ARTWORK_SIDE) {
            source
        } else {
            val factor = MAX_ARTWORK_SIDE.toFloat() / longest
            source.scale(
                (source.width * factor).roundToInt().coerceAtLeast(1),
                (source.height * factor).roundToInt().coerceAtLeast(1),
            )
        }
        scaled[pkg] = source to result
        return result
    }
}
