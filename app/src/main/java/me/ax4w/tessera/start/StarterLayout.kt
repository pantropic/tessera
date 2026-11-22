// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import android.content.Intent
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.net.toUri
import me.ax4w.tessera.apps.AppEntry
import me.ax4w.tessera.apps.AppKey
import me.ax4w.tessera.apps.DefaultHandlers
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.TileSize

/** Tessera's own tiles at the top of a fresh start screen, in order. */
private val STARTER_SPECIAL_TILES: List<Pair<TileKind, TileSize>> = listOf(
    TileKind.Weather to TileSize.Medium,
)

/**
 * The first-run tile layout: Tessera's special tiles, a wide tile for the [gallery] app, then
 * medium tiles for the default apps in [defaultApps] order. Missing (null) and repeated apps are
 * skipped; an app that is both the gallery and another default keeps only the wide tile.
 */
internal fun starterTiles(gallery: AppKey?, defaultApps: List<AppKey?>): List<Pair<TileKind, TileSize>> =
    STARTER_SPECIAL_TILES +
        listOfNotNull(gallery).map { TileKind.App(it) to TileSize.Wide } +
        defaultApps.filterNotNull().distinct().filterNot { it == gallery }.map { TileKind.App(it) to TileSize.Medium }

/**
 * Builds the starter layout from the device's default apps.
 *
 * Each default (gallery, clock, dialer, messages, camera, browser, settings) is looked up through the same
 * intent the system would use, then matched by package to a launchable app in the main profile.
 *
 * @param handlers resolves the default handlers; queried off the main thread.
 */
class StarterLayout(private val handlers: DefaultHandlers) {

    /** Returns the starter tiles for the given installed [apps]. Call on a background thread. */
    fun build(apps: List<AppEntry>): List<Pair<TileKind, TileSize>> {
        val mainProfileApps = apps.filterNot { it.isSecondaryProfile }

        /** The launchable main-profile app that is the default handler of an intent. */
        fun defaultApp(intent: Intent): AppKey? = handlers.defaultPackage(intent)
            ?.let { pkg -> mainProfileApps.firstOrNull { it.key.packageName == pkg }?.key }
        return starterTiles(defaultApp(DefaultHandlers.imageViewIntent()), defaultAppIntents().map(::defaultApp))
    }

    /** Intents whose default handlers make up the starter app tiles, in display order. */
    private fun defaultAppIntents(): List<Intent> = listOf(
        Intent(AlarmClock.ACTION_SHOW_ALARMS),
        Intent(Intent.ACTION_DIAL),
        Intent(Intent.ACTION_SENDTO, "smsto:".toUri()),
        Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
        Intent(Intent.ACTION_VIEW, "https://".toUri()),
        Intent(Settings.ACTION_SETTINGS),
    )
}
