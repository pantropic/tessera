// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.lockscreen

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.annotation.ChecksSdkIntAtLeast

/** Setting up Tessera's lock screen wallpaper ([LockScreenWallpaperService]) with the system. */
object LockScreenWallpaper {

    /** Whether this Android lets the lock screen have a live wallpaper of its own: 14 and newer. */
    @ChecksSdkIntAtLeast(api = Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    val supported: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE

    /**
     * Whether Tessera's wallpaper is on the lock screen right now (also when it is on the home screen too); never
     * before Android 14.
     */
    fun isSet(context: Context): Boolean = supported &&
        WallpaperManager.getInstance(context).getWallpaperInfo(WallpaperManager.FLAG_LOCK)?.component == component(context)

    /**
     * Whether Tessera's wallpaper is on the home screen too (the system's "Home and lock screen"); never before
     * Android 14, where the lock screen music isn't offered.
     */
    fun isOnHome(context: Context): Boolean = supported &&
        WallpaperManager.getInstance(context).getWallpaperInfo(WallpaperManager.FLAG_SYSTEM)?.component == component(context)

    /** The system's wallpaper picker, to set another home screen wallpaper. */
    fun pickerIntent(): Intent = Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), null)

    /** The system's preview of Tessera's wallpaper, where the user sets it and picks the lock screen for it. */
    fun previewIntent(context: Context): Intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
        .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, component(context))

    /** The wallpaper service's name. */
    private fun component(context: Context) = ComponentName(context, LockScreenWallpaperService::class.java)
}
