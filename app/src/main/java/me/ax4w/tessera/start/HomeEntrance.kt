// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.GraphicsLayerScope
import kotlin.coroutines.coroutineContext
import me.ax4w.tessera.motion.ExpressiveEffect
import me.ax4w.tessera.motion.GridArea
import me.ax4w.tessera.motion.HOME_ENTRANCE_LONGEST_DELAY_MS
import me.ax4w.tessera.motion.MotionIntensity
import me.ax4w.tessera.motion.homeEntranceAlpha
import me.ax4w.tessera.motion.homeEntranceDelayMillis
import me.ax4w.tessera.motion.homeEntranceRingDelayMillis
import me.ax4w.tessera.motion.homeEntranceRiseDp
import me.ax4w.tessera.motion.homeEntranceStartScale
import me.ax4w.tessera.motion.launchGrowScale

/** Stiffness of a tile's entrance spring: brisk, so the start screen is usable almost at once. */
private const val ENTRANCE_STIFFNESS = 600f

/** [HomeEntrance.elapsedMillis] while no entrance is armed or playing: every tile rests. */
private const val RESTING = -1f

/**
 * The expressive "Unlock and return home" entrance ([ExpressiveEffect.HomeEntrance]): when the start
 * screen comes back into view (unlocking, returning from an app or from settings), its tiles spring in.
 * They come as a wave from the top of the screen, or, when the entrance has an [origin] (the tile an app
 * opened from or is closing into), ring by ring outward from that tile, the inverse of [LaunchExit].
 *
 * Armed when the launcher stops, so the tiles are already hidden in the first frame the window shows
 * again, and played from the next start ([HomeMotion] does both). One clock drives every tile; each tile
 * works out its own frame from it in its graphics layer ([applyTo]), so the entrance never recomposes the grid.
 */
@Stable
internal class HomeEntrance {
    /** Milliseconds since the entrance began (0 while armed), or [RESTING]. */
    private var elapsedMillis by mutableFloatStateOf(RESTING)

    /** The tile the entrance spreads out from, or null for the wave from the top. */
    private var origin: GridArea? by mutableStateOf(null)

    /** The intensity tiles enter with, or null while the effect is off (tiles then always rest). */
    var intensity: MotionIntensity? by mutableStateOf(null)

    /** The top visible grid row, so the wave starts at the top of the screen, not of the grid. */
    var topRow: () -> Int = { 0 }

    /** The one spring every tile follows, from 0 (start) to 1 (in place), cached per intensity. */
    private var spring: Pair<MotionIntensity, TargetBasedAnimation<Float, *>>? = null

    private fun springOf(intensity: MotionIntensity): TargetBasedAnimation<Float, *> =
        spring?.takeIf { it.first == intensity }?.second
            ?: TargetBasedAnimation(
                animationSpec = spring(dampingRatio = intensity.dampingRatio, stiffness = ENTRANCE_STIFFNESS),
                typeConverter = Float.VectorConverter,
                initialValue = 0f,
                targetValue = 1f,
            ).also { spring = intensity to it }

    /** Hides the tiles until [play], which then brings them in from [origin] (null: from the top). */
    fun arm(origin: GridArea?) {
        elapsedMillis = 0f
        this.origin = origin
    }

    /**
     * Makes an armed or playing entrance spread out from [origin] instead: the tile a closing app lands on,
     * which the system names only as the launcher comes back. Does nothing while resting.
     */
    fun spreadFrom(origin: GridArea) {
        if (elapsedMillis != RESTING) this.origin = origin
    }

    /** Lets the tiles rest where they are, for instance when the launcher stops halfway through. */
    fun reset() {
        elapsedMillis = RESTING
        origin = null
    }

    /**
     * Plays an armed entrance to its end; returns at once if none is armed. A cancelled entrance leaves
     * the clock where it was: whoever cancels it (the launcher stopping) arms or resets it right away,
     * and a late reset from here would undo that.
     */
    suspend fun play() {
        if (elapsedMillis != 0f) return
        val total = HOME_ENTRANCE_LONGEST_DELAY_MS + (intensity?.let { springOf(it).durationNanos / 1_000_000 } ?: 0L)
        // Follows the system's animation speed (developer options), like Compose's own animations.
        val speed = coroutineContext[MotionDurationScale]?.scaleFactor?.takeIf { it > 0f } ?: 1f
        val start = withFrameMillis { it }
        while (true) {
            val elapsed = (withFrameMillis { it } - start) / speed
            if (elapsed >= total) break
            elapsedMillis = elapsed
        }
        reset()
    }

    /**
     * Applies the entrance's current frame to the layer of the tile covering [area] of the grid: scales,
     * lifts and fades it on top of whatever the layer already holds. Does nothing while resting.
     *
     * The [origin] tile itself doesn't fade: it settles from the size it grew to as its app opened.
     */
    fun GraphicsLayerScope.applyTo(area: GridArea) {
        val elapsed = elapsedMillis
        val intensity = intensity
        if (elapsed == RESTING || intensity == null) return
        val origin = origin
        val ring = origin?.let { area.ringsTo(it) }
        val delay = when (ring) {
            null -> homeEntranceDelayMillis(area.row - topRow(), area.column)
            else -> homeEntranceRingDelayMillis(ring)
        }
        val sinceTurn = elapsed - delay
        val progress = if (sinceTurn <= 0f) 0f else springOf(intensity).getValueFromNanos((sinceTurn * 1_000_000).toLong())
        val start = if (ring == 0) launchGrowScale(intensity) else homeEntranceStartScale(intensity)
        val scale = start + (1f - start) * progress
        scaleX *= scale
        scaleY *= scale
        if (ring == 0) return
        // Only the wave from the top rises; spreading from a tile, the others just grow back around it.
        if (ring == null) translationY += (1f - progress) * homeEntranceRiseDp(intensity) * density
        alpha *= homeEntranceAlpha(sinceTurn)
    }
}
