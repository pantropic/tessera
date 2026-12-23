// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.tiles

import me.ax4w.tessera.apps.AppKey
import me.ax4w.tessera.apps.ShortcutKey

/** A tile with a readable [id], showing an app named after it. */
fun tile(id: String, size: TileSize = TileSize.Medium): Tile = Tile(id, TileKind.App(appKey(id)), size)

/** An [AppKey] for a fake package named after [name]. */
fun appKey(name: String): AppKey = AppKey("com.example.$name", "com.example.$name.Main", userSerial = 0)

/** A pinned shortcut for a fake web app named [id]. */
fun shortcut(id: String, label: String = id): TileKind.Shortcut =
    TileKind.Shortcut(ShortcutKey("com.example.browser", id, userSerial = 0), label)

/** Tiles named `t0`, `t1`, … with the given [sizes]. */
fun tiles(vararg sizes: TileSize): List<Tile> = sizes.mapIndexed { index, size -> tile("t$index", size) }

/** The placement of the tile with [id]. */
fun List<TilePlacement>.of(id: String): TilePlacement = first { it.tile.id == id }
