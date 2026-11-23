// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.backup

import android.content.Context
import android.net.Uri
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import me.ax4w.tessera.settings.SettingsRepository
import me.ax4w.tessera.tiles.TileRepository
import me.ax4w.tessera.widgets.WidgetHost

/**
 * Saves the layout and settings to a file the user picked and restores them from one. The Android
 * glue only: the document itself is [BackupDocument], and the restored layout is prepared by
 * [withWidgetsEmptied]. Files are reached through the system file picker's `content://` URIs, so no
 * storage permission is involved, and all file work runs off the main thread.
 *
 * @param context the application context, for its content resolver.
 */
class BackupRepository(
    private val context: Context,
    private val tiles: TileRepository,
    private val settings: SettingsRepository,
    private val widgetHost: WidgetHost,
) {

    /** Writes the current layout and settings to [uri], replacing what the file held; [appVersion] is recorded in it. */
    suspend fun save(uri: Uri, appVersion: String): BackupOutcome = withContext(Dispatchers.IO) {
        try {
            val text = BackupDocument.encode(tiles.layout.first(), settings.exportSettings(), appVersion)
            // "wt" truncates, so a shorter backup never leaves the tail of an older file behind.
            val output = context.contentResolver.openOutputStream(uri, "wt") ?: return@withContext BackupOutcome.SaveFailed
            output.use { it.write(text.encodeToByteArray()) }
            BackupOutcome.Saved
        } catch (_: IOException) {
            BackupOutcome.SaveFailed
        } catch (_: SecurityException) {
            BackupOutcome.SaveFailed
        }
    }

    /**
     * Replaces the layout and settings with the ones in [uri]. The whole file is decoded first, so a
     * file that is not a backup, is damaged or is too new changes nothing. Widgets are not carried
     * over: their slots come back empty and every widget id this install holds is freed.
     */
    suspend fun restore(uri: Uri): BackupOutcome = withContext(Dispatchers.IO) {
        val text = try {
            readLimited(uri) ?: return@withContext BackupOutcome.NotABackup
        } catch (_: IOException) {
            return@withContext BackupOutcome.RestoreFailed
        } catch (_: SecurityException) {
            return@withContext BackupOutcome.RestoreFailed
        }
        when (val parsed = BackupDocument.decode(text)) {
            BackupParse.NotABackup -> BackupOutcome.NotABackup
            BackupParse.TooNew -> BackupOutcome.TooNew
            is BackupParse.Readable -> try {
                val idsToDelete = tiles.replaceLayout(parsed.backup.layout.withWidgetsEmptied(), widgetHost.hostIds())
                idsToDelete.forEach(widgetHost::deleteId)
                settings.restoreSettings(parsed.backup.settings)
                BackupOutcome.Restored
            } catch (_: IOException) {
                BackupOutcome.RestoreFailed
            }
        }
    }

    /** The text of [uri], or null if it is larger than [MAX_BYTES] (no real backup is, so it is not one). */
    private fun readLimited(uri: Uri): String? {
        val input = context.contentResolver.openInputStream(uri) ?: throw IOException("Cannot open $uri")
        return input.use { stream ->
            val buffer = ByteArray(MAX_BYTES + 1)
            var length = 0
            while (length < buffer.size) {
                val read = stream.read(buffer, length, buffer.size - length)
                if (read < 0) break
                length += read
            }
            if (length > MAX_BYTES) null else buffer.decodeToString(endIndex = length)
        }
    }

    private companion object {
        /** Upper bound for a backup file; a layout with hundreds of tiles is well under 1 MB. */
        const val MAX_BYTES = 4 * 1024 * 1024
    }
}
