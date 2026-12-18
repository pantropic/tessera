// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.lockscreen

import me.ax4w.tessera.settings.BackgroundMode
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests when the music wallpaper takes over the launcher's own music background. */
class WallpaperPlacesTest {

    @Test
    fun onTheHomeScreenBehindTheTilesItTakesOver() {
        assertTrue(WallpaperPlaces(lock = false, home = true).showsMusicBehindTiles(BackgroundMode.Wallpaper))
        assertTrue(WallpaperPlaces(lock = true, home = true).showsMusicBehindTiles(BackgroundMode.Wallpaper))
    }

    @Test
    fun onTheLockScreenAloneItDoesnt() {
        assertFalse(WallpaperPlaces(lock = true, home = false).showsMusicBehindTiles(BackgroundMode.Wallpaper))
        assertFalse(WallpaperPlaces(lock = false, home = false).showsMusicBehindTiles(BackgroundMode.Wallpaper))
    }

    /** A solid start screen hides the wallpaper, so the launcher's own background still shows the music. */
    @Test
    fun behindASolidBackgroundItDoesnt() {
        assertFalse(WallpaperPlaces(lock = true, home = true).showsMusicBehindTiles(BackgroundMode.SolidColor))
    }
}
