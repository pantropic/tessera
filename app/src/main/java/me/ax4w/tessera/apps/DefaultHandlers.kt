// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.apps

import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.net.toUri

/**
 * Packages that host the system's disambiguation dialog. A default-only resolve returns one of
 * these when the user has not picked a default app yet; they must never become tiles.
 */
private val RESOLVER_PACKAGES = setOf("android", "com.android.intentresolver")

/**
 * Finds which apps handle an intent: the one the system would open without asking (the user's
 * default), and all that could. Shared by the starter layout, the photo slideshow and the clock face.
 *
 * @param packageManager used to resolve intents; call from a background thread.
 */
class DefaultHandlers(private val packageManager: PackageManager) {

    /** Package of the default activity for [intent], or null if there is none or no default yet. */
    fun defaultPackage(intent: Intent): String? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.resolveActivity(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        }
    }.getOrNull()?.activityInfo?.packageName?.takeUnless { it in RESOLVER_PACKAGES }

    /** Packages that have an activity handling [intent], default or not. */
    fun handlerPackages(intent: Intent): Set<String> = runCatching {
        val handlers: List<ResolveInfo> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(intent, 0)
        }
        handlers.mapNotNull { it.activityInfo?.packageName }.toSet()
    }.getOrDefault(emptySet())

    companion object {

        /** Intent for opening a web page, whose default handler is the browser. */
        fun browserIntent(): Intent = Intent(Intent.ACTION_VIEW, "https://".toUri())

        /** Intent for showing the alarms, whose default handler is the clock app. */
        fun clockIntent(): Intent = Intent(AlarmClock.ACTION_SHOW_ALARMS)

        /** Intents for opening the calendar; apps handle one or both. */
        fun calendarIntents(): List<Intent> = listOf(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR),
            Intent(Intent.ACTION_VIEW).setDataAndType("content://com.android.calendar/time/0".toUri(), "time/epoch"),
        )

        /** Intent for the system settings. */
        fun settingsIntent(): Intent = Intent(Settings.ACTION_SETTINGS)

        /** Intent that apps reading or writing health data must handle. */
        fun healthIntent(): Intent =
            Intent("android.intent.action.VIEW_PERMISSION_USAGE").addCategory("android.intent.category.HEALTH_PERMISSIONS")

        /** Intent for viewing an image, whose default handler is the gallery app. */
        fun imageViewIntent(): Intent =
            Intent(Intent.ACTION_VIEW).setDataAndType(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*")
    }
}
