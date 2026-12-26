// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import androidx.datastore.preferences.core.mutablePreferencesOf
import me.ax4w.tessera.backup.BackupSetting
import me.ax4w.tessera.backup.SettingValue
import me.ax4w.tessera.backup.applyTo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests which entries of a backup are restored, and that the rest can't stop the launcher from starting. */
class SettingsRestoreTest {

    @Test
    fun entriesOfTheWrongTypeAreLeftOut() {
        val good = BackupSetting("glass_tiles", SettingValue.Bool(true))
        val unknown = BackupSetting("from_a_later_version", SettingValue.LongValue(1))
        val wrong = listOf(
            BackupSetting("start_blur", SettingValue.Text("yes")),
            BackupSetting("tiles_per_row", SettingValue.IntValue(2)),
            BackupSetting("wallpaper_dim_percent", SettingValue.LongValue(20)),
            BackupSetting("hidden_apps", SettingValue.Text("app")),
        )
        val kept = SettingsRepository.readable(wrong + good + unknown)
        assertEquals(listOf(good, unknown), kept)
        assertTrue(SettingsRepository.readSettings(mutablePreferencesOf().also(kept::applyTo)).glassTiles)
    }

    /** Values of the right type but far out of range fall back or are limited when read. */
    @Test
    fun valuesOutOfRangeAreLimited() {
        val entries = listOf(
            BackupSetting("wallpaper_dim_percent", SettingValue.IntValue(Int.MAX_VALUE)),
            BackupSetting("open_apps_delay_ms", SettingValue.IntValue(Int.MAX_VALUE)),
            BackupSetting("lock_screen_cover_height", SettingValue.IntValue(-5)),
            BackupSetting("tiles_per_row", SettingValue.Text("Hundred")),
        )
        val settings = SettingsRepository.readSettings(mutablePreferencesOf().also(entries::applyTo))
        assertTrue(settings.wallpaperDimPercent in 0..100)
        assertTrue(settings.expressiveMotion.openAppsDelayMillis in 0..1000)
        assertTrue(settings.lockScreenCoverHeight in 0..100)
        assertEquals(TilesPerRow.Three, settings.tilesPerRow)
    }
}
