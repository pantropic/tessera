// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp

/** How far the list must be pulled down past its top before search opens. */
private val PULL_TO_SEARCH_DISTANCE = 56.dp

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
    private var pulled = 0f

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

    /** The finger lifted: the next gesture counts from zero. */
    fun onGestureEnd() {
        pulled = 0f
        opened = false
    }
}

/**
 * Calls [onOpenSearch] when the user pulls the scrollable list inside this modifier down past its
 * top (see [PullToSearch]). Only drags count, not flings, and the list's own overscroll effect
 * still shows.
 */
@Composable
internal fun Modifier.pullToSearch(onOpenSearch: () -> Unit): Modifier {
    val thresholdPx = with(LocalDensity.current) { PULL_TO_SEARCH_DISTANCE.toPx() }
    val currentOnOpenSearch by rememberUpdatedState(onOpenSearch)
    val connection = remember(thresholdPx) {
        val pull = PullToSearch(thresholdPx)
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && pull.onDrag(available.y)) currentOnOpenSearch()
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                pull.onGestureEnd()
                return Velocity.Zero
            }
        }
    }
    return nestedScroll(connection)
}
