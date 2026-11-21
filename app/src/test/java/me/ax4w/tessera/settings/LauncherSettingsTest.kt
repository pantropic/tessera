// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for the defaults of [LauncherSettings]. */
class LauncherSettingsTest {

    /** A fresh install shows labels and themes every app icon. */
    @Test
    fun `defaults show labels and theme all icons`() {
        val defaults = LauncherSettings()
        assertTrue(defaults.showTileLabels)
        assertTrue(defaults.themeAllAppIcons)
    }
}
