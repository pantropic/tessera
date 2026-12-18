// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.lockscreen

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.annotation.RequiresApi

/** Setting up Tessera's lock screen wallpaper ([LockScreenWallpaperService]) with the system. */
object LockScreenWallpaper {

    /** Whether this Android lets the lock screen have a live wallpaper of its own: 14 and newer. */
    @ChecksSdkIntAtLeast(api = Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    val supported: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE

    /** Whether Tessera's wallpaper is on the lock screen right now (also when it is on the home screen too). */
    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    fun isSet(context: Context): Boolean =
        WallpaperManager.getInstance(context).getWallpaperInfo(WallpaperManager.FLAG_LOCK)?.component == component(context)

    /** The system's preview of Tessera's wallpaper, where the user sets it and picks the lock screen for it. */
    fun previewIntent(context: Context): Intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
        .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, component(context))

    /** The wallpaper service's name. */
    private fun component(context: Context) = ComponentName(context, LockScreenWallpaperService::class.java)
}
