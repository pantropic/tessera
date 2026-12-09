// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import kotlin.math.floor
import me.ax4w.tessera.apps.AppShortcut
import me.ax4w.tessera.tiles.Tile
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.TileSize

/*
 * App shortcuts on large tiles ("Shortcuts on large tiles", on by default): a row of round buttons
 * along the bottom of the tile's face, one per shortcut the app publishes, as many as fit. Pure, so the
 * decisions and the geometry are unit-tested; the buttons themselves are in TileShortcutRow.kt.
 */

/**
 * Whether [tile] shows its app's shortcuts: only large app tiles have room for them, and only while
 * the user wants them ([enabled]).
 */
fun tileShowsShortcuts(tile: Tile, enabled: Boolean): Boolean =
    enabled && tile.size == TileSize.Large && tile.kind is TileKind.App

/**
 * The shortcuts of [all] that [tile]'s buttons show: none while the user switched them off for the tile
 * ([Tile.showShortcuts]), else every one the user did not hide ([Tile.hiddenShortcuts]).
 */
fun shownShortcuts(all: List<AppShortcut>, tile: Tile): List<AppShortcut> = when {
    !tile.showShortcuts -> emptyList()
    tile.hiddenShortcuts.isEmpty() -> all
    else -> all.filter { it.id !in tile.hiddenShortcuts }
}

/**
 * How many buttons [button] pixels wide, [gap] pixels apart, fit in a row [width] pixels wide (at most
 * [count], the shortcuts there are).
 */
fun shortcutsThatFit(count: Int, width: Float, button: Float, gap: Float): Int {
    if (width < button || button <= 0f) return 0
    return floor((width + gap) / (button + gap)).toInt().coerceAtMost(count)
}

/**
 * Where the row of shortcut buttons, [rowHeight] pixels tall, goes on a tile of size [tile]: across the
 * bottom of the area its shape leaves for the face ([faceContentBounds] with [padding]), so a rounded
 * shape never cuts a button. The face keeps clear of it by reserving the row's height and a gap.
 */
fun tileShortcutRow(tile: Size, frame: TileFaceFrame, padding: Float, rowHeight: Float): Rect {
    val area = faceContentBounds(tile, frame, padding)
    return Rect(area.left, (area.bottom - rowHeight).coerceAtLeast(area.top), area.right, area.bottom)
}

/**
 * Left edge of a group [groupWidth] pixels wide in [row]: at the row's start on rounded squares, under
 * the name in the corner layout, and centered on every other shape, in between while it morphs
 * ([TileFaceFrame.centered]).
 */
fun shortcutGroupLeft(row: Rect, groupWidth: Float, frame: TileFaceFrame): Float {
    val centered = row.left + (row.width - groupWidth) / 2
    return row.left + (centered - row.left) * frame.centered.coerceIn(0f, 1f)
}
