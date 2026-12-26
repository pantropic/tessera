// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import me.ax4w.tessera.colorthemes.BuiltInColorTheme
import me.ax4w.tessera.photos.PhotoSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for the defaults of [LauncherSettings]. */
class LauncherSettingsTest {

    /**
     * A fresh install shows Settings and All apps, leaves experiments off, shows labels, keeps the
     * keyboard closed in the app list, themes every app icon, uses wallpaper colors and has live photos
     * and media on.
     */
    @Test
    fun `defaults show labels theme all icons and are live`() {
        val defaults = LauncherSettings()
        assertTrue(defaults.showTileLabels)
        assertTrue(defaults.showSettingsButton)
        assertFalse(defaults.showSearchButton)
        assertTrue(defaults.showAllAppsButton)
        assertFalse(defaults.closeAppsIntoTiles)
        assertTrue(defaults.largeTileShortcuts)
        assertTrue(defaults.themeTileShortcuts)
        assertTrue(defaults.themeAllAppIcons)
        assertTrue(defaults.livePhotos)
        assertTrue(defaults.liveMedia)
        assertTrue(defaults.liveWeather)
        assertFalse(defaults.searchOnOpen)
        assertFalse(defaults.startBlur)
        assertFalse(defaults.glassTiles)
        assertFalse(defaults.appListBlur)
        assertFalse(defaults.webSearch)
        assertTrue(defaults.letterSlider)
        assertTrue(defaults.expressiveMotion.enabled)
        assertEquals(null, defaults.iconPack)
        assertTrue(defaults.hiddenApps.isEmpty())
        assertEquals(ThemeMode.System, defaults.themeMode)
        assertTrue(defaults.useWallpaperColors)
        assertEquals(BuiltInColorTheme.Default.id, defaults.colorTheme)
        assertTrue(defaults.customColorThemes.isEmpty())
        assertEquals(PhotoSource.Recent, defaults.photoSource)
    }

    @Test
    fun badgeCornersRoundTripAndOlderSettingsKeepTopEnd() {
        assertEquals(BadgeCorner.TopEnd, LauncherSettings().badgeCorner)
        assertEquals(BadgeCorner.TopEnd, BadgeCorner.fromName(null))
        assertEquals(BadgeCorner.TopEnd, BadgeCorner.fromName("unknown"))
        for (corner in BadgeCorner.entries) assertEquals(corner, BadgeCorner.fromName(corner.name))
    }

    /** Notification displays round-trip through their stored names; unknown names show previews. */
    @Test
    fun `notification display is stored by name`() {
        for (display in NotificationDisplay.entries) assertEquals(display, NotificationDisplay.fromName(display.name))
        assertEquals(NotificationDisplay.Previews, NotificationDisplay.fromName(null))
        assertEquals(NotificationDisplay.Previews, NotificationDisplay.fromName("Loud"))
        assertEquals(NotificationDisplay.Previews, LauncherSettings().notificationDisplay)
    }

    /** Tile colors round-trip through their stored names; a missing or unknown name keeps the usual mix. */
    @Test
    fun tileColorModesAreStoredByName() {
        assertEquals(TileColorMode.Mixed, LauncherSettings().tileColorMode)
        assertEquals(TileColorMode.Mixed, TileColorMode.fromStored(null))
        assertEquals(TileColorMode.Mixed, TileColorMode.fromStored("Unknown"))
        for (mode in TileColorMode.entries) {
            assertEquals(mode, TileColorMode.fromStored(mode.name))
        }
    }

    /** Theme modes round-trip through their stored names; unknown names follow the device. */
    @Test
    fun `theme mode is stored by name`() {
        for (mode in ThemeMode.entries) assertEquals(mode, ThemeMode.fromName(mode.name))
        assertEquals(ThemeMode.System, ThemeMode.fromName(null))
        assertEquals(ThemeMode.System, ThemeMode.fromName("Sepia"))
    }

    /** Theming shortcut buttons is only offered while there are buttons and icons are themed at all. */
    @Test
    fun shortcutThemingIsOfferedOnlyWhenItMatters() {
        assertTrue(LauncherSettings().offersShortcutTheming)
        assertFalse(LauncherSettings(largeTileShortcuts = false).offersShortcutTheming)
        assertFalse(LauncherSettings(themeAllAppIcons = false).offersShortcutTheming)
    }
}
