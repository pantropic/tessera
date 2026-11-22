// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.ui

import androidx.compose.runtime.compositionLocalOf

/**
 * Lets a view that swallows touches (an app widget) hand a horizontal swipe to the home pager, which
 * would otherwise never see it. Distances are in screen pixels, x growing to the right; the
 * implementation takes care of right-to-left layouts.
 */
interface PageSwipeRelay {

    /** The finger moved by [dx] pixels: scroll the pager along. */
    fun swipeBy(dx: Float)

    /** The finger lifted at [velocityX] pixels per second: settle on a page. */
    fun fling(velocityX: Float)
}

/** The home pager's [PageSwipeRelay]; null where there is no pager to relay to. */
val LocalPageSwipeRelay = compositionLocalOf<PageSwipeRelay?> { null }
