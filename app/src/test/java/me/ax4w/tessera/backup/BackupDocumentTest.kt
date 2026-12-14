// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.backup

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import java.time.LocalDate
import me.ax4w.tessera.tiles.LEGACY_GRID_VERSION
import me.ax4w.tessera.tiles.Tile
import me.ax4w.tessera.tiles.TileCell
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.TileLayout
import me.ax4w.tessera.tiles.TileSize
import me.ax4w.tessera.tiles.WidgetProvider
import me.ax4w.tessera.tiles.appKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for the backup document, the generic settings encoding and the restore preparation. */
class BackupDocumentTest {

    private val provider = WidgetProvider("com.example.clock", "com.example.clock.Widget", userSerial = 0)

    private val layout = TileLayout(
        tiles = listOf(
            Tile("weather", TileKind.Weather, TileSize.Wide),
            Tile("app", TileKind.App(appKey("app")), TileSize.Medium),
            Tile("widget", TileKind.Widget("widget", appWidgetId = 7, provider = provider), TileSize.FullWidth),
        ),
        seeded = true,
    )

    private fun readable(text: String): Backup =
        (BackupDocument.decode(text) as BackupParse.Readable).backup

    /** What is written is read back unchanged, including the version information. */
    @Test
    fun roundTrip() {
        val settings = listOf(
            BackupSetting("theme_mode", SettingValue.Text("Dark")),
            BackupSetting("glass_tiles", SettingValue.Bool(true)),
        )
        val backup = readable(BackupDocument.encode(layout, settings, appVersion = "0.6.0"))
        assertEquals(Backup(BackupDocument.FORMAT_VERSION, "0.6.0", layout, settings), backup)
    }

    /** A hand-written minimal document: no settings, no app version. */
    @Test
    fun minimalDocumentLoads() {
        val backup = readable("""{"format":"tessera-backup","formatVersion":1,"layout":{"tiles":[]}}""")
        // Without a grid version the layout is from before the 1×1 grid; the start screen reorders it.
        assertEquals(Backup(1, "", TileLayout(gridVersion = LEGACY_GRID_VERSION), emptyList()), backup)
    }

    /** A tile kind this build does not know is skipped, and the others survive. */
    @Test
    fun unknownTileKindIsSkipped() {
        val backup = readable(
            """
            {"format":"tessera-backup","formatVersion":1,"layout":{"tiles":[
              {"id":"future","kind":{"type":"hologram"},"size":"Medium"},
              {"id":"weather","kind":{"type":"weather"},"size":"Wide"}
            ]}}
            """.trimIndent(),
        )
        assertEquals(listOf(Tile("weather", TileKind.Weather, TileSize.Wide)), backup.layout.tiles)
    }

    /** Settings of unknown type or with a value that does not fit are skipped one by one. */
    @Test
    fun badSettingsAreSkipped() {
        val backup = readable(
            """
            {"format":"tessera-backup","formatVersion":1,"layout":{"tiles":[]},"settings":[
              {"key":"a","type":"quaternion","value":1},
              {"key":"b","type":"int","value":"nope"},
              {"key":"c","type":"stringSet","value":["x",3]},
              "junk",
              {"key":"d","type":"int","value":5}
            ]}
            """.trimIndent(),
        )
        assertEquals(listOf(BackupSetting("d", SettingValue.IntValue(5))), backup.settings)
    }

    /** A backup from a newer format is refused, not half-read. */
    @Test
    fun newerFormatVersionIsTooNew() {
        val text = """{"format":"tessera-backup","formatVersion":${BackupDocument.FORMAT_VERSION + 1},"layout":{"tiles":[]}}"""
        assertEquals(BackupParse.TooNew, BackupDocument.decode(text))
    }

    /** Anything else is not a backup: garbage, other JSON, arrays, a missing layout, a bad version. */
    @Test
    fun garbageIsNotABackup() {
        val inputs = listOf(
            "",
            "not json at all",
            "[1,2,3]",
            "{}",
            """{"tiles":[]}""",
            """{"format":"tessera-backup","formatVersion":1}""",
            """{"format":"tessera-backup","formatVersion":"one","layout":{}}""",
            """{"format":"tessera-backup","formatVersion":0,"layout":{}}""",
            """{"format":"tessera-backup","formatVersion":1,"layout":[]}""",
            """{"format":"tessera-backup","formatVersion":1,"layout":{""",
        )
        for (input in inputs) assertEquals(input, BackupParse.NotABackup, BackupDocument.decode(input))
    }

    /** Widget slots come back empty but keep their identity and size; other tiles are untouched. */
    @Test
    fun widgetSlotsAreEmptied() {
        val prepared = layout.withWidgetsEmptied()
        assertEquals(Tile("widget", TileKind.Widget("widget"), TileSize.FullWidth), prepared.tiles[2])
        assertEquals(layout.tiles.take(2), prepared.tiles.take(2))
        assertTrue(prepared.seeded)
    }

    /** Every Preferences value type is dumped with its key and restored under the same key and type. */
    @Test
    fun everyPreferencesTypeRoundTrips() {
        val source = mutablePreferencesOf(
            booleanPreferencesKey("bool") to true,
            intPreferencesKey("int") to -3,
            longPreferencesKey("long") to 5_000_000_000L,
            floatPreferencesKey("float") to 1.5f,
            doublePreferencesKey("double") to 2.25,
            stringPreferencesKey("string") to "héllo \"quoted\"",
            stringSetPreferencesKey("set") to setOf("a", "b"),
        )
        val text = BackupDocument.encode(TileLayout(), source.toBackupSettings(), "test")
        val target = mutablePreferencesOf(stringPreferencesKey("stale") to "gone")
        target.clear()
        readable(text).settings.applyTo(target)
        assertEquals(source.asMap(), target.asMap())
    }

    @Test
    fun tileCoordinatesSurviveBackupAndRestore() {
        val placed = layout.copy(tiles = layout.tiles.mapIndexed { i, tile -> tile.copy(startCell = TileCell(0, i * 4)) })
        val restored = readable(BackupDocument.encode(placed, emptyList(), "test")).layout
        assertEquals(placed.tiles.map { it.startCell }, restored.withWidgetsEmptied().tiles.map { it.startCell })
    }

    /** The default file name carries the date. */
    @Test
    fun fileNameHasTheDate() {
        assertEquals("tessera-backup-2026-11-23.json", backupFileName(LocalDate.of(2026, 11, 23)))
    }
}
