// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import me.ax4w.tessera.motion.MotionIntensity
import me.ax4w.tessera.motion.rubberBand
import me.ax4w.tessera.motion.spring

/** How far the list must be pulled down past its top before search opens. */
private val PULL_TO_SEARCH_DISTANCE = 56.dp

/** The furthest the list follows the finger under expressive motion (see [rubberBand]). */
private val PULL_STRETCH_LIMIT = 96.dp

/**
 * Decides when pulling the list down past its top opens search: once the finger has pulled
 * [thresholdPx] further than the list could scroll, and only once per gesture.
 *
 * Only pulls at the top count. Scrolling the list back down (or a gesture that never reaches the
 * top) starts the count over, so a drag that merely scrolls to the top does not open the keyboard
 * on its own.
 */
internal class PullToSearch(private val thresholdPx: Float) {

    /** Downward pull beyond the top in the current gesture, in pixels. */
    var pulled = 0f
        private set

    /** Whether search already opened in this gesture. */
    private var opened = false

    /**
     * Feeds one step of the user's drag: [overscrollPx] is the part of a downward drag the list
     * could not scroll (0 when the list moved). Returns true on the step that should open search.
     */
    fun onDrag(overscrollPx: Float): Boolean {
        if (overscrollPx <= 0f) {
            pulled = 0f
            return false
        }
        if (opened) return false
        pulled += overscrollPx
        opened = pulled >= thresholdPx
        return opened
    }

    /**
     * The finger moved back up by [px] while the list is stretched: the pull shrinks first, before
     * the list scrolls. Returns the part of [px] the pull took. Search stays open if it opened.
     */
    fun onPushBack(px: Float): Float {
        val taken = px.coerceIn(0f, pulled)
        pulled -= taken
        return taken
    }

    /** The finger lifted: the next gesture counts from zero. */
    fun onGestureEnd() {
        pulled = 0f
        opened = false
    }
}

/**
 * How far the list is drawn below its place while stretched by a pull. Follows the finger during the
 * gesture and springs back to 0 when it lifts. Hoisted, so the search bar above the list can stretch
 * along (see [searchBarStretch]).
 */
@Stable
internal class PullStretch {

    /** Current displacement of the list, in pixels; may dip below 0 while a bouncy release overshoots. */
    var offset by mutableFloatStateOf(0f)
        private set

    /** The spring back to rest, while it runs. */
    private var release: Job? = null

    /** Moves the list to [px] under the finger, stopping a running release. */
    internal fun follow(px: Float) {
        release?.cancel()
        release = null
        offset = px
    }

    /** Springs the list back to its place on [intensity]'s bouncy spring. */
    internal fun release(scope: CoroutineScope, intensity: MotionIntensity) {
        if (offset == 0f) return
        release?.cancel()
        release = scope.launch {
            animate(offset, 0f, animationSpec = intensity.spring(Spring.StiffnessMediumLow)) { value, _ -> offset = value }
        }
    }
}

/**
 * Calls [onOpenSearch] when the user pulls the scrollable list inside this modifier down past its
 * top (see [PullToSearch]). Only drags count, not flings.
 *
 * Without [bounce] the list's own overscroll effect shows. With it (expressive motion), the list
 * itself follows the finger like a rubber band ([rubberBand]) instead, by [stretch], and springs back
 * with a bounce when the finger lifts; pushing back up shrinks the stretch before the list scrolls.
 */
@Composable
internal fun Modifier.pullToSearch(
    onOpenSearch: () -> Unit,
    bounce: MotionIntensity? = null,
    stretch: PullStretch = remember { PullStretch() },
): Modifier {
    val density = LocalDensity.current
    val thresholdPx = with(density) { PULL_TO_SEARCH_DISTANCE.toPx() }
    val limitPx = with(density) { PULL_STRETCH_LIMIT.toPx() }
    val currentOnOpenSearch by rememberUpdatedState(onOpenSearch)
    val currentBounce by rememberUpdatedState(bounce)
    val scope = rememberCoroutineScope()
    val connection = remember(thresholdPx, limitPx, stretch) {
        val pull = PullToSearch(thresholdPx)
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (currentBounce == null || source != NestedScrollSource.UserInput || available.y >= 0f || pull.pulled <= 0f) {
                    return Offset.Zero
                }
                val taken = pull.onPushBack(-available.y)
                stretch.follow(rubberBand(pull.pulled, limitPx))
                return Offset(0f, -taken)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                // Nothing moved: the stretch took the whole step in onPreScroll.
                if (source != NestedScrollSource.UserInput || (consumed.y == 0f && available.y == 0f)) return Offset.Zero
                if (pull.onDrag(available.y)) currentOnOpenSearch()
                if (currentBounce == null || available.y <= 0f) return Offset.Zero
                stretch.follow(rubberBand(pull.pulled, limitPx))
                // Taken by the stretch, so the system's overscroll effect doesn't stretch the list as well.
                return Offset(0f, available.y)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                pull.onGestureEnd()
                currentBounce?.let { stretch.release(scope, it) } ?: stretch.follow(0f)
                return Velocity.Zero
            }
        }
    }
    val pulling = nestedScroll(connection)
    // Clipped, so the list never draws over the search field while a release overshoots upwards.
    return if (bounce == null) pulling else pulling.clipToBounds().graphicsLayer { translationY = stretch.offset }
}
