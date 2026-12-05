// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import me.ax4w.tessera.apps.AppEntry
import me.ax4w.tessera.tiles.OwnTileInfo
import me.ax4w.tessera.tiles.TileKind

/**
 * One row of the app list: an installed app, or one of Tessera's own tiles. Both share the row
 * and its options card; only apps launch, have shortcuts, app info and uninstall.
 */
sealed interface ListEntry {

    /** Stable, Bundle-saveable identity: the lazy-list key and what the open card refers to. */
    val key: String

    /** The name shown in the row, also what search matches and letter sections sort by. */
    val label: String

    /** Another name search finds the entry by: a renamed app's own name. Null for most entries. */
    val searchAlias: String? get() = null

    /** The start tile this entry pins; it counts as pinned while a tile of this kind exists. */
    val tileKind: TileKind

    /**
     * Whether the entry can be added to the start screen any number of times (widget slots). Such
     * an entry never counts as pinned, so its card always offers "Add to start".
     */
    val repeatable: Boolean get() = false

    /**
     * An installed app.
     *
     * @property app the app.
     */
    data class App(val app: AppEntry) : ListEntry {
        override val key: String = "app/${app.key.packageName}/${app.key.className}/${app.key.userSerial}"
        override val label: String get() = app.label
        override val searchAlias: String? get() = app.originalLabel.takeIf { app.isRenamed }
        override val tileKind: TileKind = TileKind.App(app.key)
    }

    /**
     * One of Tessera's own tile kinds, which can be pinned from the list.
     *
     * @property tile the kind with its glyph and name.
     * @property label the resolved name, from [OwnTileInfo.label].
     */
    data class OwnTile(val tile: OwnTileInfo, override val label: String) : ListEntry {
        override val key: String = "tile/${tile.kind}"
        override val tileKind: TileKind get() = tile.kind
        override val repeatable: Boolean get() = tile.repeatable
    }
}
