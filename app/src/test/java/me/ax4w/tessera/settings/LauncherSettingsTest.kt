// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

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
    }
}
