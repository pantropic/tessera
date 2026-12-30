// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import me.ax4w.tessera.apps.AppRepository
import me.ax4w.tessera.apps.DefaultHandlers
import me.ax4w.tessera.apps.HandlerApps
import me.ax4w.tessera.backup.BackupRepository
import me.ax4w.tessera.calendar.CalendarRepository
import me.ax4w.tessera.clock.ClockRepository
import me.ax4w.tessera.iconpacks.IconStyleSync
import me.ax4w.tessera.live.CalendarFace
import me.ax4w.tessera.live.ClockLiveSource
import me.ax4w.tessera.live.CompositeLiveSource
import me.ax4w.tessera.live.FolderLiveSource
import me.ax4w.tessera.live.HandlerLiveSource
import me.ax4w.tessera.live.LiveSource
import me.ax4w.tessera.live.MediaLiveSource
import me.ax4w.tessera.live.NotificationLiveSource
import me.ax4w.tessera.live.PhotoLiveSource
import me.ax4w.tessera.live.ScreenTimeLiveSource
import me.ax4w.tessera.live.StepsFace
import me.ax4w.tessera.live.WeatherLiveSource
import me.ax4w.tessera.lockscreen.LockScreenPicture
import me.ax4w.tessera.media.MediaSessionRepository
import me.ax4w.tessera.musiccolors.MusicColorsRepository
import me.ax4w.tessera.notifications.NotificationAccess
import me.ax4w.tessera.notifications.NotificationRepository
import me.ax4w.tessera.photos.PhotoRepository
import me.ax4w.tessera.photos.PhotoSource
import me.ax4w.tessera.settings.SettingsRepository
import me.ax4w.tessera.stats.StatsRepository
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.TileRepository
import me.ax4w.tessera.tiles.TileSize
import me.ax4w.tessera.weather.WeatherRepository
import me.ax4w.tessera.widgets.WidgetHost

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

    /** Installed apps (under the names the user gave them), launching, and icons. */
    val appRepository: AppRepository by lazy {
        AppRepository(context, applicationScope, settingsRepository.settings.map { it.appNames }.distinctUntilChanged())
    }

    /** Applies the icon settings (theme, pack) to the icon loader and drops a pack that was uninstalled. */
    val iconStyleSync: IconStyleSync by lazy { IconStyleSync(appRepository, settingsRepository) }

    /** The start screen layout. */
    val tileRepository: TileRepository by lazy { TileRepository(context) }

    /** The widget host: widget ids, bindings and the views that show app widgets on the start screen. */
    val widgetHost: WidgetHost by lazy { WidgetHost(context) }

    /** User preferences. */
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(context) }

    /** Saving the layout and settings to a file and restoring them. */
    val backupRepository: BackupRepository by lazy {
        BackupRepository(context, tileRepository, settingsRepository, widgetHost)
    }

    /** Current weather, its refresh schedule and city search. */
    val weatherRepository: WeatherRepository by lazy {
        WeatherRepository(
            context,
            settingsRepository,
            hasWeatherTile = tileRepository.tiles.map { tiles -> tiles.any { it.kind == TileKind.Weather } }.distinctUntilChanged(),
        )
    }

    /** Whether the user has granted notification access. */
    val notificationAccess: NotificationAccess by lazy { NotificationAccess(context) }

    /** The notifications tiles can show; filled by the notification listener service. */
    val notificationRepository: NotificationRepository by lazy { NotificationRepository() }

    /** Which apps are playing something with a cover. Starts following the sessions when first used. */
    val mediaSessionRepository: MediaSessionRepository by lazy {
        MediaSessionRepository(context, notificationAccess).also { it.start(applicationScope) }
    }

    /** Colors from music: the cover's colors and background while something plays, if the user wants them. */
    val musicColorsRepository: MusicColorsRepository by lazy {
        MusicColorsRepository(context, mediaSessionRepository.nowPlaying, settingsRepository.settings)
    }

    /** The user's picture for the lock screen wallpaper (Experimental), kept in Tessera's files. */
    val lockScreenPicture: LockScreenPicture by lazy { LockScreenPicture(context) }

    /** Default and installed image-viewing apps, which decide the gallery tiles. */
    val galleryApps: HandlerApps by lazy { HandlerApps(DefaultHandlers(context.packageManager), DefaultHandlers.imageViewIntent()) }

    /** Default and installed clock apps, which decide the tiles that show the time. */
    val clockApps: HandlerApps by lazy { HandlerApps(DefaultHandlers(context.packageManager), DefaultHandlers.clockIntent()) }

    /** Calendar apps, whose tiles can show the date and the next event. */
    val calendarApps: HandlerApps by lazy {
        val (main, view) = DefaultHandlers.calendarIntents()
        HandlerApps(DefaultHandlers(context.packageManager), main, view)
    }

    /** The system settings, whose tile can show battery and storage. */
    val settingsApps: HandlerApps by lazy { HandlerApps(DefaultHandlers(context.packageManager), DefaultHandlers.settingsIntent()) }

    /** Fitness apps, whose tiles can show today's steps. */
    val healthApps: HandlerApps by lazy { HandlerApps(DefaultHandlers(context.packageManager), DefaultHandlers.healthIntent()) }

    /** The next event for calendar tiles. */
    val calendarRepository: CalendarRepository by lazy { CalendarRepository(context, clockRepository.reading) }

    /** Battery, storage, app usage and steps for tiles. */
    val statsRepository: StatsRepository by lazy { StatsRepository(context, clockRepository.reading, applicationScope) }

    /** The time and next alarm for clock faces; read only while a clock tile is on screen. */
    val clockRepository: ClockRepository by lazy { ClockRepository(context, applicationScope) }

    /** The device's photos for the slideshow, and the permission to read them. */
    val photoRepository: PhotoRepository by lazy {
        PhotoRepository(context, settingsRepository.settings, applicationScope) {
            settingsRepository.setPhotoSource(PhotoSource.Recent)
        }
    }

    /**
     * Live faces for tiles; add each new source to the list. Sources whose face rests on the tile
     * (weather, clock) come first, as only a tile's first face can rest. Media comes after
     * notifications, but the order does not matter for the override: a media face wins over
     * notification faces wherever the faces are arranged (see [me.ax4w.tessera.live.FaceStack.of]).
     */
    val liveSource: LiveSource by lazy {
        val settings = settingsRepository.settings
        val tileSources = CompositeLiveSource(
            listOf(
                WeatherLiveSource(weatherRepository, settings),
                ClockLiveSource(clockApps, clockRepository.reading),
                HandlerLiveSource(calendarApps, settings, { it.liveCalendar }) {
                    calendarRepository.reading.map { (now, event) -> listOf(CalendarFace(now, event)) }
                },
                NotificationLiveSource(notificationRepository.notifications, settings),
                MediaLiveSource(mediaSessionRepository.nowPlaying, settings, mediaSessionRepository.paused),
                PhotoLiveSource(photoRepository, galleryApps, settings),
                HandlerLiveSource(settingsApps, settings, { it.deviceStats }) { tile ->
                    statsRepository.device.map { listOf(it) }.takeUnless { tile.size == TileSize.Small } ?: flowOf(emptyList())
                },
                HandlerLiveSource(healthApps, settings, { it.steps }) { tile ->
                    statsRepository.steps.map { listOfNotNull(it?.let(::StepsFace)) }.takeUnless { tile.size == TileSize.Small }
                        ?: flowOf(emptyList())
                },
                ScreenTimeLiveSource(statsRepository.usage, settings),
            ),
        )
        // Folders summarize their apps, so they sit on top of the sources that serve single tiles.
        CompositeLiveSource(listOf(tileSources, FolderLiveSource(tileSources)))
    }
}
