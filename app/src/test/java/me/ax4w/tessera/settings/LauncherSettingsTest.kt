// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import me.ax4w.tessera.photos.PhotoSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for the defaults of [LauncherSettings]. */
class LauncherSettingsTest {

    /** A fresh install shows labels, themes every app icon and has live photos and media on. */
    @Test
    fun `defaults show labels theme all icons and are live`() {
        val defaults = LauncherSettings()
        assertTrue(defaults.showTileLabels)
        assertTrue(defaults.themeAllAppIcons)
        assertTrue(defaults.livePhotos)
        assertTrue(defaults.liveMedia)
        assertTrue(defaults.liveWeather)
        assertEquals(ThemeMode.System, defaults.themeMode)
        assertEquals(PhotoSource.Recent, defaults.photoSource)
    }

    /** Theme modes round-trip through their stored names; unknown names follow the device. */
    @Test
    fun `theme mode is stored by name`() {
        for (mode in ThemeMode.entries) assertEquals(mode, ThemeMode.fromName(mode.name))
        assertEquals(ThemeMode.System, ThemeMode.fromName(null))
        assertEquals(ThemeMode.System, ThemeMode.fromName("Sepia"))
    }
}
