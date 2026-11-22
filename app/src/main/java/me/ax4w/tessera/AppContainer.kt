// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import me.ax4w.tessera.apps.AppRepository
import me.ax4w.tessera.live.CompositeLiveSource
import me.ax4w.tessera.apps.DefaultHandlers
import me.ax4w.tessera.live.LiveSource
import me.ax4w.tessera.live.PhotoLiveSource
import me.ax4w.tessera.live.WeatherLiveSource
import me.ax4w.tessera.photos.GalleryApps
import me.ax4w.tessera.photos.PhotoRepository
import me.ax4w.tessera.settings.SettingsRepository
import me.ax4w.tessera.tiles.TileRepository
import me.ax4w.tessera.weather.WeatherRepository

/**
 * Manual dependency container.
 *
 * Every repository is created lazily here and lives as long as the process. Add new
 * dependencies as `val ... by lazy { ... }` so nothing is built before it is first needed.
 * Screens get their dependencies through [me.ax4w.tessera.ui.tesseraViewModel].
 *
 * @param context the application context; never an Activity, to avoid leaks.
 */
class AppContainer(private val context: Context) {

    /** Scope for work that outlives any single screen, such as repository observers. */
    val applicationScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Installed apps, launching, and icons. */
    val appRepository: AppRepository by lazy { AppRepository(context, applicationScope) }

    /** The start screen layout. */
    val tileRepository: TileRepository by lazy { TileRepository(context) }

    /** User preferences. */
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(context) }

    /** Current weather, its refresh schedule and city search. */
    val weatherRepository: WeatherRepository by lazy { WeatherRepository(context, settingsRepository) }

    /** Default and installed image-viewing apps, which decide the gallery tiles. */
    val galleryApps: GalleryApps by lazy { GalleryApps(DefaultHandlers(context.packageManager)) }

    /** The device's photos for the slideshow, and the permission to read them. */
    val photoRepository: PhotoRepository by lazy {
        PhotoRepository(context, settingsRepository.settings, applicationScope)
    }

    /** Live faces for tiles; add each new source to the list. */
    val liveSource: LiveSource by lazy {
        CompositeLiveSource(
            listOf(
                WeatherLiveSource(weatherRepository, settingsRepository.settings),
                PhotoLiveSource(photoRepository, galleryApps, settingsRepository.settings),
            ),
        )
    }
}
