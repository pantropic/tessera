// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.lockscreen

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.KeyguardManager
import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.RenderNode
import android.os.Build
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.ax4w.tessera.TesseraApp
import me.ax4w.tessera.musiccolors.MUSIC_COVER_SIDE
import me.ax4w.tessera.musiccolors.MUSIC_LOOK_FADE_MS
import me.ax4w.tessera.musiccolors.PlayingLook
import me.ax4w.tessera.musiccolors.mayFadeMusicLook

/** How long the cover takes to come in or go as the phone locks or unlocks, in milliseconds: quick, to keep up. */
private const val LOCK_FADE_MS = 200

/**
 * The music wallpaper (Experimental, Android 14 and newer, which tell a live wallpaper where it is set): the
 * user's picture, and while music plays the song's cover, blurred, filling it, with the cover itself in front on
 * the screens the user picked ([CoverScreens]). The user sets it on the lock screen, the home screen or both in
 * the system's preview; on both it is one wallpaper, so it tells the screens apart by the phone's lock.
 *
 * The music is followed as long as the wallpaper exists, hidden too, so it never shows the last song for a moment
 * when it comes into view; the media sessions report their changes and each song's cover is read once. On the lock screen
 * alone the system is told the colors of what is shown, so the clock and text there stay readable. On the home
 * screen it tells the colors of the picture only: the system builds its own colors from the home screen
 * wallpaper, and with the music's they would change with every song and make apps start over.
 */
class LockScreenWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = LockScreenEngine()

    /** What is shown, with the colors the system was told for it. */
    private data class Shown(val scene: LockScene, val colors: WallpaperColors?)

    /** A song drawn without the cover, and with it ([withCover], null while the cover shows nowhere). */
    private data class Song(val plain: Shown, val withCover: Shown?)

    /** One drawn wallpaper: the lock screen's, or the system's preview of it. */
    private inner class LockScreenEngine : Engine() {
        /** Tessera's repositories. */
        private val container get() = (application as TesseraApp).container

        /** Runs this engine's work on the main thread, until it is destroyed. */
        private val scope = MainScope()

        /** Since when the wallpaper has been visible ([SystemClock.uptimeMillis]); null while it isn't. */
        private var visibleSince: Long? = null

        /** The surface's size, in pixels; zero until the system tells it. */
        private var frame = PixelSize(0, 0)

        /** Whether the dark theme is on, as of the last check. */
        private var dark = false

        /** On which screens the cover shows, and where, in percent down the screen. */
        private var coverScreens = CoverScreens.Off
        private var coverHeight = PictureFit.DEFAULT_COVER_HEIGHT

        /** Whether the phone is locked, as of the last screen off, unlock or showing. */
        private var locked = false

        /** Hears the phone lock (screen off) and unlock, which matter while the wallpaper is on both screens. */
        private val lockReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                when (intent.action) {
                    Intent.ACTION_SCREEN_OFF -> followLock(LockEvent.ScreenOff)
                    Intent.ACTION_SCREEN_ON -> followLock(LockEvent.ScreenOn)
                    Intent.ACTION_USER_PRESENT -> followLock(LockEvent.Unlocked)
                }
            }
        }

        /** The user's picture, the song that plays, and what shows when neither does. */
        private var picture: Shown? = null
        private var song: Song? = null
        private var resting: Shown? = null

        /** The song that plays, as last reported; [song] is drawn from it ([refresh]). */
        private var playing: PlayingLook? = null

        /** The one [refresh] running, if any: a newer one replaces it, so an older result never wins. */
        private var refreshing: Job? = null

        /** Whether the next [refresh] must also count the resting grey again and record what is shown again. */
        private var redrawPending = false

        /** The song as the screen shown now wants it: with the cover or without. */
        private val music: Shown?
            get() = song?.let { if (coverScreens.showsOn(isLockScreen())) it.withCover ?: it.plain else it.plain }

        /** What is shown or fading in. */
        private var shown: Shown? = null

        /** Drawn fully, under [top]. */
        private var base: RenderNode? = null

        /** Fading in over [base], or null. */
        private var top: RenderNode? = null

        /** The fade of [top] over [base] running, if any. */
        private var fade: ValueAnimator? = null

        /** The colors the system was last told, so it hears of a change only when there is one. */
        private var reported: WallpaperColors? = null

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            dark = isDark()
            locked = isLocked()
            val lockChanges = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            // Exported, as Android 17 doesn't hand the unlock (USER_PRESENT) to a receiver that isn't. All three are
            // protected broadcasts: only the system can send them.
            ContextCompat.registerReceiver(this@LockScreenWallpaperService, lockReceiver, lockChanges, ContextCompat.RECEIVER_EXPORTED)
            scope.launch {
                container.settingsRepository.settings
                    .map { it.lockScreenCover to it.lockScreenCoverHeight }
                    .distinctUntilChanged()
                    .collect { (screens, height) ->
                        coverScreens = screens
                        coverHeight = height
                        refresh()
                    }
            }
            // Follows the music even while hidden (screen off, an app in front), so the lock screen or home
            // screen already shows the song that plays, or the picture once it stopped, when it comes into view.
            // Sessions report their changes; nothing polls, and each song's cover is read once.
            scope.launch {
                container.musicColorsRepository.playingWithCover(MUSIC_COVER_SIDE).collect { now ->
                    playing = now
                    refresh()
                }
            }
            scope.launch {
                container.lockScreenPicture.changes.collect {
                    picture = loadPicture()
                    showWhatFits()
                }
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            val size = PixelSize(width, height)
            if (size == frame) return
            frame = size
            refresh(all = true)
        }

        override fun onSurfaceRedrawNeeded(holder: SurfaceHolder) = draw()

        override fun onVisibilityChanged(visible: Boolean) {
            if (!visible) {
                visibleSince = null
                return
            }
            visibleSince = SystemClock.uptimeMillis()
            if (isDark() != dark) {
                dark = isDark()
                refresh(all = true)
            }
            draw()
        }

        override fun onComputeColors(): WallpaperColors? = colorsToReport().also { reported = it }

        override fun onWallpaperFlagsChanged(which: Int) {
            super.onWallpaperFlagsChanged(which)
            reportColors()
            switchCover()
        }

        /** Whether the phone is locked right now. */
        private fun isLocked() = getSystemService(KeyguardManager::class.java).isKeyguardLocked

        /** Follows the phone's lock after [event] and, if it changed, puts the cover in or takes it out. */
        private fun followLock(event: LockEvent) {
            val now = lockedAfter(event, isLocked())
            if (now == locked) return
            locked = now
            switchCover()
        }

        private fun isLockScreen(): Boolean = isPreview ||
            CoverScreens.isLockScreen(onLock = screens() and WallpaperManager.FLAG_LOCK != 0, onHome = isOnHome(), locked = locked)

        /**
         * Draws the song that plays again from [playing] and shows what fits; with [all] (a new size or theme), the
         * resting grey and what is shown too. The only place [song] is set: a refresh still running is cancelled, so
         * a stopped or older song never comes back after a newer one.
         */
        private fun refresh(all: Boolean = false) {
            redrawPending = redrawPending || all
            refreshing?.cancel()
            refreshing = scope.launch {
                if (redrawPending) resting = shownOf(LockScene.Resting)
                song = playing?.let { songOf(it) }
                if (redrawPending) {
                    redrawPending = false
                    redraw()
                }
                showWhatFits()
            }
        }

        /**
         * [playing] drawn without the cover and, while the cover shows on any screen, with it: both are ready, so
         * locking and unlocking only switch between them.
         */
        private suspend fun songOf(playing: PlayingLook): Song = Song(
            plain = shownOf(LockScene.Music(playing, coverHeight = null)),
            withCover = if (coverScreens == CoverScreens.Off) null else shownOf(LockScene.Music(playing, coverHeight)),
        )

        /** Puts the cover in or takes it out at once as the phone locks or unlocks, with a short fade while in view. */
        private fun switchCover() {
            val next = music ?: return
            if (next == shown) return
            show(next, if (isVisible) LOCK_FADE_MS else 0)
            reportColors()
        }

        /**
         * The screens this wallpaper is set on ([WallpaperManager.FLAG_SYSTEM] for home, [WallpaperManager.FLAG_LOCK]):
         * so says the system from Android 14; before that a live wallpaper is always on both.
         */
        private fun screens(): Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            wallpaperFlags
        } else {
            WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
        }

        /** Whether this wallpaper is the home screen's (too). */
        private fun isOnHome(): Boolean = screens() and WallpaperManager.FLAG_SYSTEM != 0

        /** What is shown's colors on the lock screen alone; on the home screen too, the picture's whatever plays. */
        private fun colorsToReport(): WallpaperColors? =
            if (isOnHome() && !isPreview) (picture ?: resting)?.colors else shown?.colors

        /** Tells the system the colors to report if they changed. */
        private fun reportColors() {
            if (colorsToReport() != reported) notifyColorsChanged()
        }

        override fun onDestroy() {
            unregisterReceiver(lockReceiver)
            scope.cancel()
            fade?.cancel()
            base?.discardDisplayList()
            top?.discardDisplayList()
            super.onDestroy()
        }

        /** Whether the system is in its dark theme. */
        private fun isDark() =
            resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

        /** The kept picture, with its colors; null without one. */
        private suspend fun loadPicture(): Shown? {
            val pictures = container.lockScreenPicture
            val full = pictures.load() ?: return null
            val colors = pictures.loadSmall()?.let { small ->
                withContext(Dispatchers.Default) { colorsOf(LockScene.Picture(small), frame, dark) }
            }
            return Shown(LockScene.Picture(full), colors)
        }

        /** [scene] with its colors, counted off the main thread; without colors until the size is known. */
        private suspend fun shownOf(scene: LockScene): Shown {
            if (frame.width <= 0 || frame.height <= 0) return Shown(scene, null)
            val size = frame
            val dark = dark
            return Shown(scene, withContext(Dispatchers.Default) { colorsOf(scene, size, dark) })
        }

        /** Shows the music, else the picture, else plain grey: fading if the lock screen has been up a moment. */
        private suspend fun showWhatFits() {
            val next = music ?: picture ?: resting ?: shownOf(LockScene.Resting).also { resting = it }
            if (next == shown) return
            val fades = isVisible && mayFadeMusicLook(visibleSince, SystemClock.uptimeMillis())
            show(next, if (fades) MUSIC_LOOK_FADE_MS else 0)
            reportColors()
        }

        /** Shows [next] in place of what is shown, fading it in over [fadeMs] milliseconds (0 shows it at once). */
        private fun show(next: Shown, fadeMs: Int) {
            shown = next
            if (frame.width <= 0 || frame.height <= 0) return
            val node = recordScene(next.scene, frame, dark)
            // A fade still running ends where it was going, and the new one starts from there.
            fade?.cancel()
            top?.let { settled ->
                base?.discardDisplayList()
                base = settled
                top = null
            }
            if (fadeMs <= 0 || base == null) {
                base?.discardDisplayList()
                base = node
                draw()
                return
            }
            top = node.apply { setAlpha(0f) }
            fade = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = fadeMs.toLong()
                addUpdateListener {
                    node.setAlpha(it.animatedValue as Float)
                    draw()
                }
                addListener(
                    object : AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: Animator) {
                            if (top !== node) return
                            node.setAlpha(1f)
                            base?.discardDisplayList()
                            base = node
                            top = null
                            draw()
                        }
                    },
                )
                start()
            }
        }

        /** Records what is shown again (new size or colors) and draws it at once. */
        private fun redraw() {
            fade?.cancel()
            top?.discardDisplayList()
            top = null
            base?.discardDisplayList()
            base = shown?.takeIf { frame.width > 0 && frame.height > 0 }?.let { recordScene(it.scene, frame, dark) }
            draw()
        }

        /** Puts [base] and the fading [top] on the surface. */
        private fun draw() {
            val base = base ?: return
            val holder = surfaceHolder
            val canvas = try {
                holder.lockHardwareCanvas()
            } catch (_: IllegalStateException) {
                null
            } ?: return
            try {
                canvas.drawRenderNode(base)
                top?.let(canvas::drawRenderNode)
            } finally {
                holder.unlockCanvasAndPost(canvas)
            }
        }
    }
}
