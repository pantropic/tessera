// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.backup

import java.time.LocalDate
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.TileLayout
import me.ax4w.tessera.widgets.emptied

/** How a save or restore ended, for the message shown to the user. */
enum class BackupOutcome { Saved, SaveFailed, Restored, NotABackup, TooNew, RestoreFailed }

/**
 * This layout ready to be restored: widget slots come back empty. A widget id belongs to the widget
 * host of the install that made the backup and means nothing here, so the user fills the slots again
 * with "Choose widget". The slots keep their size and identity.
 */
fun TileLayout.withWidgetsEmptied(): TileLayout =
    copy(tiles = tiles.map { tile -> (tile.kind as? TileKind.Widget)?.let { tile.copy(kind = it.emptied()) } ?: tile })

/** The suggested file name of a backup made on [date], e.g. `tessera-backup-2026-11-23.json`. */
fun backupFileName(date: LocalDate): String = "tessera-backup-$date.json"
