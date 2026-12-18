// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.lockscreen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import me.ax4w.tessera.settings.BackgroundMode

/**
 * Where Tessera's wallpaper is set.
 *
 * @property lock whether it is the lock screen's ([LockScreenWallpaper.isSet]).
 * @property home whether it is the home screen's too ([LockScreenWallpaper.isOnHome]).
 */
data class WallpaperPlaces(val lock: Boolean, val home: Boolean) {

    /**
     * Whether the music wallpaper shows the music behind the start screen's tiles itself, so the launcher's own
     * music background (colors from music) stays off: it is the home screen's wallpaper and the start screen
     * shows the wallpaper ([backgroundMode]). Drawing both would also flash the music wallpaper on the way home,
     * before the launcher's background is drawn.
     */
    fun showsMusicBehindTiles(backgroundMode: BackgroundMode): Boolean = home && backgroundMode == BackgroundMode.Wallpaper
}

/** Where Tessera's wallpaper is set, read again whenever the screen comes back, as it is set on a system screen. */
@Composable
fun rememberWallpaperPlaces(): WallpaperPlaces {
    val context = LocalContext.current
    fun read() = WallpaperPlaces(LockScreenWallpaper.isSet(context), LockScreenWallpaper.isOnHome(context))
    var places by remember { mutableStateOf(read()) }
    LifecycleResumeEffect(context) {
        places = read()
        onPauseOrDispose {}
    }
    return places
}
