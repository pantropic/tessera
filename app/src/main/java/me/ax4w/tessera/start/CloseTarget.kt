// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import me.ax4w.tessera.tiles.Tile
import me.ax4w.tessera.tiles.TileKind

/*
 * Where an app's window goes when the user swipes home from it ("Close apps into their tiles",
 * experimental): the system's recents asks the launcher for the app's spot, and the window shrinks
 * into it instead of into the middle of the screen. Pure, so the choice is unit-tested; the
 * handshake itself is in home/GestureNavContract.kt.
 */

/**
 * The id of the grid tile the closing app shrinks into, or null if the start screen has no place for it.
 *
 * In order: an app tile of exactly [className], an app tile of the same [packageName] (the window's
 * activity may not be the one the tile starts), then a folder holding the app. Only apps of the same
 * profile ([userSerial]) count, so a work app never lands on its personal twin.
 *
 * @param tiles the start screen's tiles, in grid order.
 */
fun closeTargetTileId(tiles: List<Tile>, packageName: String, className: String, userSerial: Long): String? {
    fun TileKind.App.matches(exact: Boolean) = app.packageName == packageName && app.userSerial == userSerial &&
        (!exact || app.className == className)
    val apps = tiles.filter { it.kind is TileKind.App }
    return apps.firstOrNull { (it.kind as TileKind.App).matches(exact = true) }?.id
        ?: apps.firstOrNull { (it.kind as TileKind.App).matches(exact = false) }?.id
        ?: tiles.firstOrNull { tile ->
            val folder = tile.kind as? TileKind.Folder
            folder?.apps?.mapNotNull { it.app }?.any { it.packageName == packageName && it.userSerial == userSerial } == true
        }?.id
}

/**
 * Whether a tile at [left], [top], [right], [bottom] lies wholly on a window of [width] by [height]
 * (all in pixels). A tile scrolled partly out of sight is no place for a window to land; the system's
 * own animation is better then.
 */
fun isWhollyOnScreen(left: Float, top: Float, right: Float, bottom: Float, width: Float, height: Float): Boolean =
    left < right && top < bottom && left >= 0f && top >= 0f && right <= width && bottom <= height

/**
 * Whether the launcher's last layout, [laidOutWidth] by [laidOutHeight], is for its window as it is now,
 * [windowWidth] by [windowHeight] (all in pixels). While an app is open the launcher is stopped and
 * isn't laid out; if the screen changed meanwhile (a foldable opened or closed, a tablet turned), its
 * tiles' places and pictures are those of the old screen until the next frame, and landing an app there
 * jumps. The system's own animation is better then.
 */
fun isLaidOutFor(laidOutWidth: Int, laidOutHeight: Int, windowWidth: Int, windowHeight: Int): Boolean =
    laidOutWidth == windowWidth && laidOutHeight == windowHeight

/** Pager progress up to which the start page counts as in place, for a rounding rest after a swipe. */
private const val PAGE_TOLERANCE = 0.005f

/**
 * Whether the start screen is where going home puts it: its page in place ([pageProgress] towards the app
 * list, 0 to 1) and scrolled to the top ([scroll] pixels). Only then does a surface over a tile match it.
 */
fun isAtHomePosition(pageProgress: Float, scroll: Int): Boolean = pageProgress <= PAGE_TOLERANCE && scroll == 0
