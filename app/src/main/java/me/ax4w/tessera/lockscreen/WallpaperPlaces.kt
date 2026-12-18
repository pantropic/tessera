// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.lockscreen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect

/**
 * Where Tessera's wallpaper is set.
 *
 * @property lock whether it is the lock screen's ([LockScreenWallpaper.isSet]).
 * @property home whether it is the home screen's too ([LockScreenWallpaper.isOnHome]).
 */
data class WallpaperPlaces(val lock: Boolean, val home: Boolean)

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
