// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.ax4w.tessera.home.EnterAnimationSignal
import me.ax4w.tessera.motion.DEFAULT_OPEN_APPS_DELAY_MS
import me.ax4w.tessera.motion.ExpressiveEffect
import me.ax4w.tessera.motion.GridArea
import me.ax4w.tessera.motion.LAUNCH_EXIT_TOTAL_MS
import me.ax4w.tessera.motion.LocalExpressiveMotion
import me.ax4w.tessera.motion.MotionIntensity
import me.ax4w.tessera.motion.animationSpeedScale
import me.ax4w.tessera.motion.expressiveIntensity
import me.ax4w.tessera.motion.launchExitDelayMillis
import me.ax4w.tessera.motion.launchExitProgress
import me.ax4w.tessera.motion.launchExitScale
import me.ax4w.tessera.motion.launchExitTimeline
import me.ax4w.tessera.motion.launchGrowProgress
import me.ax4w.tessera.motion.launchGrowScale
import me.ax4w.tessera.tiles.TilePlacement

/** [LaunchExit.elapsedMillis] while no launch is under way: every tile rests. */
private const val RESTING = -1f

/**
 * How long the tiles stay gone after a launch that never covered the launcher (the app failed to start,
 * or started nothing on screen) before they come back.
 */
private const val UNCOVERED_LAUNCH_MS = 1_000L

/**
 * The longest the returning tiles wait for the system to finish animating the launcher in. That takes a
 * third to half a second after a return from an app (longer after a swipe home); waiting it out entirely
 * felt late, so the tiles start while the app's window is still on its way out and grow in as it leaves.
 * An unlock finishes well before this, and the tiles start right then.
 */
private const val ENTER_ANIMATION_WAIT_MS = 200L

/** The cells this placement covers on the grid, [rowOffset] rows further down (an open panel's apps sit below the folder's row). */
internal fun TilePlacement.area(rowOffset: Int = 0): GridArea = GridArea(row + rowOffset, column, rowSpan, columnSpan)

/**
 * The expressive "Opening apps" exit ([ExpressiveEffect.OpenApps]): before an app opens from a tile, the
 * other tiles shrink and fade away ring by ring around it while it grows a little. The app starts only
 * once they are gone (after [delayMillis], a fifth of a second unless the user chose otherwise), because
 * the system's own opening animation would
 * otherwise cover it; Tessera can't animate the app's window itself. The tiles stay gone until the
 * launcher stops, when [HomeEntrance] takes over and brings them back around the same tile.
 *
 * Like the entrance, one clock drives every tile, applied in each tile's graphics layer ([applyTo]).
 */
@Stable
internal class LaunchExit {
    /** Milliseconds since the tiles started leaving, or [RESTING]. Stays at the end once they are gone. */
    private var elapsedMillis by mutableFloatStateOf(RESTING)

    /** The tile the app opens from, while a launch is under way. */
    var origin: GridArea? by mutableStateOf(null)
        private set

    /** The intensity tiles leave with, or null while the effect is off (apps then open at once). */
    var intensity: MotionIntensity? by mutableStateOf(null)

    /** How long a launch waits for the tiles to leave, the user's choice; the exit is stretched to fit. */
    var delayMillis = DEFAULT_OPEN_APPS_DELAY_MS

    /** Whether a launch is under way, or its tiles are still gone. */
    val isActive: Boolean get() = elapsedMillis != RESTING

    /** Lets the tiles leave around [origin], returning once they are gone; they stay gone until [reset]. */
    suspend fun play(origin: GridArea) {
        this.origin = origin
        elapsedMillis = 0f
        // Follows the system's animation speed (developer options), like Compose's own animations.
        val speed = animationSpeedScale()
        val delay = delayMillis
        val start = withFrameMillis { it }
        while (elapsedMillis < LAUNCH_EXIT_TOTAL_MS) {
            elapsedMillis = launchExitTimeline((withFrameMillis { it } - start) / speed, delay)
        }
    }

    /** Puts every tile back in place at once. */
    fun reset() {
        elapsedMillis = RESTING
        origin = null
    }

    /**
     * Applies the exit's current frame to the layer of the tile covering [area]: the [origin] tile grows,
     * the others shrink and fade. Does nothing while resting.
     */
    fun GraphicsLayerScope.applyTo(area: GridArea) {
        val elapsed = elapsedMillis
        val intensity = intensity
        val origin = origin
        if (elapsed == RESTING || intensity == null || origin == null) return
        val ring = area.ringsTo(origin)
        if (ring == 0) {
            val scale = 1f + (launchGrowScale(intensity) - 1f) * launchGrowProgress(elapsed)
            scaleX *= scale
            scaleY *= scale
            return
        }
        val progress = launchExitProgress(elapsed - launchExitDelayMillis(ring))
        val scale = 1f + (launchExitScale(intensity) - 1f) * progress
        scaleX *= scale
        scaleY *= scale
        alpha *= 1f - progress
    }
}

/**
 * The start screen's tiles leaving as an app opens ([LaunchExit]) and coming back when the start screen
 * shows again ([HomeEntrance]), tied to the launcher's lifecycle in [rememberHomeMotion]. They hand over
 * the tile an app opened from, so the tiles return around the tile they left from.
 */
@Stable
internal class HomeMotion(private val scope: CoroutineScope, private val enterAnimations: EnterAnimationSignal) {
    val entrance = HomeEntrance()
    val exit = LaunchExit()

    /** Whether the entrance plays the next time the launcher comes back; set on every composition. */
    var entranceEnabled = false

    /**
     * Told the tile an app opens from as the tiles start leaving, so the other grid of an unfolded screen
     * leaves with them ([echoLaunch]).
     */
    var onLaunch: (GridArea) -> Unit = {}

    /** Told the tile an app closes into, so the other grid of an unfolded screen returns from it too ([echoClosingInto]). */
    var onClosingInto: (GridArea) -> Unit = {}

    private var entranceJob: Job? = null
    private var launchJob: Job? = null

    /**
     * Opens something from the tile covering [from]: with the exit on, lets the other tiles leave first,
     * then calls [launch]; otherwise calls it at once. A tap while a launch is under way does nothing.
     */
    fun launch(from: GridArea, launch: () -> Unit) {
        if (exit.isActive) return
        if (exit.intensity == null) {
            launch()
            return
        }
        onLaunch(from)
        launchJob = scope.launch {
            exit.play(from)
            launch()
            // Normally the launcher pauses right away, which cancels this.
            delay(UNCOVERED_LAUNCH_MS)
            comeBack()
        }
    }

    /**
     * An app opens from the other grid of an unfolded screen, at [from] (a place beside this grid, see
     * [acrossCrease]): this grid's tiles leave around it too, and come back with the launcher like after
     * a launch of their own. Launches nothing.
     */
    fun echoLaunch(from: GridArea) {
        if (exit.isActive || exit.intensity == null) return
        launchJob = scope.launch {
            exit.play(from)
            delay(UNCOVERED_LAUNCH_MS)
            comeBack()
        }
    }

    /** The launcher is no longer in front (the app opened): it now stops, or comes back on [onResume]. */
    fun onPause() {
        launchJob?.cancel()
    }

    /** Back in front without having stopped (a launch interrupted, a translucent app closed): tiles come back. */
    fun onResume() {
        if (exit.isActive && launchJob?.isActive != true) comeBack()
    }

    /** Arms the entrance for the next start, around the tile an app opened from if there was one. */
    fun onStop() {
        entranceJob?.cancel()
        launchJob?.cancel()
        val from = exit.origin
        exit.reset()
        if (entranceEnabled) entrance.arm(from) else entrance.reset()
    }

    /**
     * Plays the armed entrance once the system has finished animating the launcher in, or after
     * [ENTER_ANIMATION_WAIT_MS], whichever comes first: started on start, the closing app or the keyguard
     * would still hide most of it. The tiles stay hidden meanwhile
     * (the tile an app opened from shows, at its grown size), as on Windows Phone.
     */
    fun onStart() {
        val seen = enterAnimations.count
        entranceJob = scope.launch {
            enterAnimations.awaitAfter(seen, ENTER_ANIMATION_WAIT_MS)
            entrance.play()
        }
    }

    /** An app is closing into the tile covering [area]: the returning tiles spread out from it. */
    fun closingInto(area: GridArea) {
        entrance.spreadFrom(area)
        onClosingInto(area)
    }

    /** An app is closing into a tile of the other grid of an unfolded screen, at [area] beside this one. */
    fun echoClosingInto(area: GridArea) = entrance.spreadFrom(area)

    /** Brings the tiles back after a launch that didn't hide the launcher: with the entrance, or at once. */
    private fun comeBack() {
        val from = exit.origin
        exit.reset()
        entranceJob?.cancel()
        if (entranceEnabled) {
            entrance.arm(from)
            entranceJob = scope.launch { entrance.play() }
        }
    }

    /** Applies both effects' current frame to the layer of the tile covering [area]. */
    fun GraphicsLayerScope.applyTo(area: GridArea) {
        with(exit) { applyTo(area) }
        with(entrance) { applyTo(area) }
    }
}

/**
 * Remembers the start screen's [HomeMotion], following the launcher's lifecycle. Both effects stay at
 * rest while they are off (or system animations are) and in edit mode, where tiles must stay where the
 * user put them. The entrance waits for [enterAnimations].
 */
@Composable
internal fun rememberHomeMotion(editing: Boolean, enterAnimations: EnterAnimationSignal): HomeMotion {
    val scope = rememberCoroutineScope()
    val motion = remember(scope, enterAnimations) { HomeMotion(scope, enterAnimations) }
    val entranceIntensity = expressiveIntensity(ExpressiveEffect.HomeEntrance)
    motion.entrance.intensity = entranceIntensity
    motion.exit.intensity = expressiveIntensity(ExpressiveEffect.OpenApps)?.takeUnless { editing }
    motion.exit.delayMillis = LocalExpressiveMotion.current.openAppsDelayMillis
    motion.entranceEnabled = entranceIntensity != null && !editing
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { motion.onStop() }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { motion.onStart() }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { motion.onPause() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { motion.onResume() }
    return motion
}
