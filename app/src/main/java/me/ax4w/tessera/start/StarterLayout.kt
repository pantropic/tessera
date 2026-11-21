// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.net.toUri
import me.ax4w.tessera.apps.AppEntry
import me.ax4w.tessera.apps.AppKey
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.TileSize

/** Tessera's own tiles at the top of a fresh start screen, in order. */
private val STARTER_SPECIAL_TILES: List<Pair<TileKind, TileSize>> = listOf(
    TileKind.Clock to TileSize.Wide,
    TileKind.Photos to TileSize.Medium,
    TileKind.Music to TileSize.Medium,
    TileKind.Weather to TileSize.Medium,
)

/**
 * Packages that host the system's disambiguation dialog. A default-only resolve returns one of
 * these when the user has not picked a default app yet; they must never become tiles.
 */
private val RESOLVER_PACKAGES = setOf("android", "com.android.intentresolver")

/**
 * The first-run tile layout: Tessera's special tiles, then medium tiles for the default apps in
 * [defaultApps] order. Missing (null) and repeated apps are skipped.
 */
internal fun starterTiles(defaultApps: List<AppKey?>): List<Pair<TileKind, TileSize>> =
    STARTER_SPECIAL_TILES + defaultApps.filterNotNull().distinct().map { TileKind.App(it) to TileSize.Medium }

/**
 * Builds the starter layout from the device's default apps.
 *
 * Each default (dialer, messages, camera, browser, settings) is looked up through the same
 * intent the system would use, then matched by package to a launchable app in the main profile.
 *
 * @param packageManager used to resolve the default handlers; queried off the main thread.
 */
class StarterLayout(private val packageManager: PackageManager) {

    /** Returns the starter tiles for the given installed [apps]. Call on a background thread. */
    fun build(apps: List<AppEntry>): List<Pair<TileKind, TileSize>> {
        val mainProfileApps = apps.filterNot { it.isSecondaryProfile }
        return starterTiles(
            defaultAppIntents().map { intent ->
                defaultPackageFor(intent)?.let { pkg -> mainProfileApps.firstOrNull { it.key.packageName == pkg }?.key }
            },
        )
    }

    /** Intents whose default handlers make up the starter app tiles, in display order. */
    private fun defaultAppIntents(): List<Intent> = listOf(
        Intent(Intent.ACTION_DIAL),
        Intent(Intent.ACTION_SENDTO, "smsto:".toUri()),
        Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
        Intent(Intent.ACTION_VIEW, "https://".toUri()),
        Intent(Settings.ACTION_SETTINGS),
    )

    /** Package of the default activity for [intent], or null if there is none or no default yet. */
    private fun defaultPackageFor(intent: Intent): String? =
        resolveDefault(intent)?.activityInfo?.packageName?.takeUnless { it in RESOLVER_PACKAGES }

    /** Resolves [intent] to its default activity using the API level's preferred overload. */
    private fun resolveDefault(intent: Intent): ResolveInfo? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.resolveActivity(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        }
    }.getOrNull()
}
