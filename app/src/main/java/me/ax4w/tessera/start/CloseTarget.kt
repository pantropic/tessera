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

/** How well a tile fits a closing app, best first. */
enum class CloseMatch {
    /** An app tile of exactly the closing activity. */
    Activity,

    /** An app tile of the same app, which may start another of its activities. */
    App,

    /** A folder holding the app. */
    Folder,
}

/**
 * The grid tile a closing app shrinks into.
 *
 * @property tileId the tile's id.
 * @property match why it was chosen.
 */
data class CloseTarget(val tileId: String, val match: CloseMatch)

/**
 * The grid tile the closing app shrinks into, or null if the grid has no place for it.
 *
 * In order: an app tile of exactly [className], an app tile of the same [packageName] (the window's
 * activity may not be the one the tile starts), then a folder holding the app. Only apps of the same
 * profile ([userSerial]) count, so a work app never lands on its personal twin.
 *
 * @param tiles the grid's tiles, in grid order.
 */
fun closeTarget(tiles: List<Tile>, packageName: String, className: String, userSerial: Long): CloseTarget? {
    fun TileKind.App.matches(exact: Boolean) = app.packageName == packageName && app.userSerial == userSerial &&
        (!exact || app.className == className)
    val apps = tiles.filter { it.kind is TileKind.App }
    apps.firstOrNull { (it.kind as TileKind.App).matches(exact = true) }?.let { return CloseTarget(it.id, CloseMatch.Activity) }
    apps.firstOrNull { (it.kind as TileKind.App).matches(exact = false) }?.let { return CloseTarget(it.id, CloseMatch.App) }
    return tiles.firstOrNull { tile ->
        val folder = tile.kind as? TileKind.Folder
        folder?.apps?.any { it.app.packageName == packageName && it.app.userSerial == userSerial } == true
    }?.let { CloseTarget(it.id, CloseMatch.Folder) }
}

/**
 * The rank of an offer to land a closing app on a tile of [match], lower is better: a better match
 * wins on whichever grid it is, and of two equal ones the [mainGrid]'s (the one phones and the cover
 * screen show).
 */
fun closeRank(match: CloseMatch, mainGrid: Boolean): Int = match.ordinal * 2 + if (mainGrid) 0 else 1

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
