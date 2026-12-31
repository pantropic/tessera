// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import androidx.annotation.StringRes
import me.ax4w.tessera.R
import me.ax4w.tessera.lockscreen.CoverScreens
import me.ax4w.tessera.lockscreen.LockScreenWallpaper
import me.ax4w.tessera.motion.ExpressiveEffect

/**
 * One result the settings search can show.
 *
 * @property page the page it is on, which a tap opens.
 * @property title its name, the same string its row has: the row is found by it ([LocalFoundSetting]).
 * @property summary the explanation under it, also searched; null for none.
 * @property keywords other words people may look for it by; null for none.
 * @property dependsOn the settings that have to be set first for this one to show, in the order to set them.
 */
internal data class SettingsEntry(
    val page: SettingsPage,
    @param:StringRes val title: Int,
    @param:StringRes val summary: Int? = null,
    @param:StringRes val keywords: Int? = null,
    val dependsOn: List<SettingsDependency> = emptyList(),
) {
    /** The row to open with [settings]: this setting's, or the first one that has to be set for it to show. */
    fun target(settings: LauncherSettings): SettingsRow =
        dependsOn.firstOrNull { !it.isMet(settings) }?.row ?: SettingsRow(page, title)
}

/**
 * A row on a settings page.
 *
 * @property page the page it is on.
 * @property title its title.
 */
internal data class SettingsRow(val page: SettingsPage, @param:StringRes val title: Int)

/**
 * A setting that decides whether others show.
 *
 * @property row where it is.
 * @property isMet whether the settings that depend on it show.
 */
internal class SettingsDependency(val row: SettingsRow, val isMet: (LauncherSettings) -> Boolean)

/** Dimming, blurring and glass tiles only mean something over the wallpaper. */
private val WallpaperBehindTiles =
    needs(SettingsPage.Background, R.string.settings_background) { it.backgroundMode == BackgroundMode.Wallpaper }

/** Bounciness and the effects are part of expressive motion. */
private val ExpressiveMotionOn = needs(SettingsPage.Motion, R.string.motion_expressive) { it.expressiveMotion.enabled }

/** The [SettingsDependency] on the setting called [title] on [page]. */
private fun needs(page: SettingsPage, @StringRes title: Int, isMet: (LauncherSettings) -> Boolean) =
    listOf(SettingsDependency(SettingsRow(page, title), isMet))

/**
 * Everything the settings search finds: every topic, then every setting, page by page. A new setting gets an
 * entry here.
 */
internal val SETTINGS_INDEX: List<SettingsEntry> = buildList {
    for (topic in SettingsPage.topics) add(SettingsEntry(topic, topic.titleRes(), topic.summaryRes()))

    fun on(page: SettingsPage, vararg entries: SettingsEntry) = entries.forEach { add(it.copy(page = page)) }

    fun setting(
        @StringRes title: Int,
        @StringRes summary: Int? = null,
        @StringRes keywords: Int? = null,
        dependsOn: List<SettingsDependency> = emptyList(),
    ) = SettingsEntry(SettingsPage.Main, title, summary, keywords, dependsOn)

    val searchOn = needs(SettingsPage.StartButtons, R.string.settings_home_search) { it.homeSearch != HomeSearch.Off }
    on(
        SettingsPage.Colors,
        setting(R.string.settings_theme, keywords = R.string.settings_keywords_theme),
        setting(R.string.color_wallpaper_colors, R.string.color_wallpaper_colors_summary, R.string.settings_keywords_wallpaper_colors),
        setting(
            R.string.color_theme,
            keywords = R.string.settings_keywords_color_theme,
            dependsOn = needs(SettingsPage.Colors, R.string.color_wallpaper_colors) { !it.useWallpaperColors },
        ),
        setting(R.string.settings_color_source, R.string.settings_color_source_summary, R.string.settings_keywords_tile_color),
        setting(
            R.string.settings_custom_colors,
            dependsOn = needs(SettingsPage.Colors, R.string.settings_color_source) { it.tileColorSource == TileColorSource.Custom },
        ),
        setting(
            R.string.settings_tile_color,
            keywords = R.string.settings_keywords_tile_color,
            dependsOn = needs(SettingsPage.Colors, R.string.settings_color_source) { it.tileColorSource == TileColorSource.Theme },
        ),
        setting(R.string.settings_solid_colors, R.string.settings_solid_colors_summary),
        setting(R.string.settings_search_bar_style, dependsOn = searchOn),
        setting(
            R.string.settings_search_bar_own_color,
            dependsOn = searchOn +
                needs(SettingsPage.Colors, R.string.settings_search_bar_style) { it.searchBarStyle != SearchBarStyle.Frosted },
        ),
    )
    val drawerOn = needs(SettingsPage.AppList, R.string.settings_drawer_grid) { it.appDrawerGrid }
    on(
        SettingsPage.Tiles,
        setting(R.string.add_apps_title, R.string.add_apps_summary),
        setting(R.string.settings_hide_folder_names, R.string.settings_hide_folder_names_summary),
        setting(R.string.settings_top_spacing),
    )
    on(
        SettingsPage.AppList,
        setting(R.string.settings_list_colors),
        setting(R.string.settings_drawer_grid, R.string.settings_drawer_grid_summary),
        setting(R.string.settings_drawer_columns, dependsOn = drawerOn),
        setting(R.string.settings_drawer_icon_size, dependsOn = drawerOn),
        setting(R.string.settings_drawer_labels, dependsOn = drawerOn),
    )
    on(
        SettingsPage.MusicColors,
        setting(R.string.music_colors, R.string.music_colors_summary, R.string.settings_keywords_music),
        setting(
            R.string.music_tile_colors,
            R.string.music_tile_colors_summary,
            dependsOn = needs(SettingsPage.MusicColors, R.string.music_colors) { it.musicColors },
        ),
    )
    on(
        SettingsPage.Background,
        setting(R.string.settings_background, keywords = R.string.settings_keywords_background),
        setting(R.string.settings_wallpaper_dim, keywords = R.string.settings_keywords_dim, dependsOn = WallpaperBehindTiles),
        setting(R.string.settings_blur_strength),
        setting(R.string.settings_start_blur, R.string.settings_start_blur_summary, dependsOn = WallpaperBehindTiles),
        setting(
            R.string.settings_glass_tiles,
            R.string.settings_glass_tiles_summary,
            R.string.settings_keywords_glass,
            WallpaperBehindTiles,
        ),
    )
    on(
        SettingsPage.Icons,
        setting(R.string.settings_theme_all_icons, R.string.settings_theme_all_icons_summary, R.string.settings_keywords_theme_icons),
        setting(R.string.settings_icon_pack, R.string.settings_icon_pack_summary),
    )
    on(SettingsPage.IconPacks, setting(R.string.settings_app_icons, keywords = R.string.settings_keywords_app_icons))
    on(
        SettingsPage.Motion,
        setting(R.string.motion_expressive, R.string.motion_expressive_summary, R.string.settings_keywords_motion),
        setting(R.string.motion_bounciness, keywords = R.string.settings_keywords_motion, dependsOn = ExpressiveMotionOn),
    )
    for (effect in ExpressiveEffect.entries) {
        on(
            SettingsPage.MotionEffects,
            setting(effect.titleRes(), effect.summaryRes(), R.string.settings_keywords_motion, ExpressiveMotionOn),
        )
    }
    on(
        SettingsPage.MotionEffects,
        setting(
            R.string.motion_open_apps_delay,
            dependsOn = ExpressiveMotionOn +
                needs(SettingsPage.MotionEffects, R.string.motion_effect_open_apps) { it.expressiveMotion.isOn(ExpressiveEffect.OpenApps) },
        ),
    )
    on(
        SettingsPage.Tiles,
        setting(R.string.settings_tiles_per_row, R.string.settings_tiles_per_row_summary, R.string.settings_keywords_tiles_per_row),
        setting(R.string.settings_tile_spacing, keywords = R.string.settings_keywords_tile_spacing),
        setting(R.string.settings_tile_gaps, R.string.settings_tile_gaps_summary, R.string.settings_keywords_tile_gaps),
        setting(R.string.settings_show_tile_labels, R.string.settings_show_tile_labels_summary, R.string.settings_keywords_labels),
        setting(R.string.settings_large_tile_shortcuts, R.string.settings_large_tile_shortcuts_summary),
        setting(
            R.string.settings_theme_tile_shortcuts,
            R.string.settings_theme_tile_shortcuts_summary,
            dependsOn = needs(SettingsPage.Tiles, R.string.settings_large_tile_shortcuts) { it.largeTileShortcuts } +
                needs(SettingsPage.Icons, R.string.settings_theme_all_icons) { it.themeAllAppIcons },
        ),
    )
    on(
        SettingsPage.StartButtons,
        setting(R.string.settings_show_settings_button, R.string.settings_show_settings_button_summary),
        setting(R.string.settings_show_search_button, R.string.settings_show_search_button_summary),
        setting(R.string.settings_home_search, R.string.settings_home_search_bar_summary),
        setting(
            R.string.settings_search_button_size,
            dependsOn = needs(SettingsPage.StartButtons, R.string.settings_home_search) {
                it.homeSearch == HomeSearch.ButtonLeft || it.homeSearch == HomeSearch.ButtonRight
            },
        ),
        setting(R.string.settings_show_all_apps_button, R.string.settings_show_all_apps_button_summary),
        setting(
            R.string.settings_buttons_beside_tiles,
            R.string.settings_buttons_beside_tiles_summary,
            dependsOn = needs(SettingsPage.Tiles, R.string.settings_tiles_per_row) { it.tilesPerRow == TilesPerRow.Two },
        ),
    )
    on(
        SettingsPage.AppList,
        setting(R.string.settings_search_on_open, R.string.settings_search_on_open_summary),
        setting(R.string.settings_web_search, R.string.settings_web_search_summary, R.string.settings_keywords_web_search),
        setting(
            R.string.settings_letter_slider,
            R.string.settings_letter_slider_summary,
            R.string.settings_keywords_letter_slider,
            needs(SettingsPage.AppList, R.string.settings_drawer_grid) { !it.appDrawerGrid },
        ),
        setting(R.string.drawer_folder_new, R.string.drawer_folders_summary),
        setting(R.string.settings_app_list_blur, R.string.settings_app_list_blur_summary),
        setting(R.string.settings_hidden_apps, keywords = R.string.settings_keywords_hidden_apps),
    )
    on(
        SettingsPage.Notifications,
        setting(R.string.settings_notifications, R.string.settings_notifications_summary, R.string.settings_keywords_notifications),
        setting(
            R.string.settings_badge_position,
            keywords = R.string.settings_keywords_notifications,
            dependsOn = needs(SettingsPage.Notifications, R.string.settings_notifications) {
                it.notificationDisplay !=
                    NotificationDisplay.Off
            },
        ),
    )
    on(
        SettingsPage.LiveTiles,
        setting(R.string.settings_live_photos, R.string.settings_live_photos_summary, R.string.settings_keywords_photos),
        setting(
            R.string.photos_source_title,
            keywords = R.string.settings_keywords_photos,
            dependsOn = needs(SettingsPage.LiveTiles, R.string.settings_live_photos) { it.livePhotos },
        ),
        setting(R.string.settings_live_media, R.string.settings_live_media_summary, R.string.settings_keywords_music),
        setting(
            R.string.media_buttons,
            R.string.media_buttons_summary,
            R.string.settings_keywords_music,
            needs(SettingsPage.LiveTiles, R.string.settings_live_media) { it.liveMedia },
        ),
        setting(R.string.live_calendar, R.string.live_calendar_summary),
        setting(R.string.settings_live_weather, R.string.settings_live_weather_summary),
    )
    on(
        SettingsPage.Weather,
        setting(R.string.weather_location, keywords = R.string.settings_keywords_weather_location),
        setting(R.string.weather_units, keywords = R.string.settings_keywords_units),
    )
    on(
        SettingsPage.Backup,
        setting(R.string.backup_save, R.string.backup_save_summary, R.string.settings_keywords_backup),
        setting(R.string.backup_restore, R.string.backup_restore_summary, R.string.settings_keywords_backup),
    )
    val previewsOn = needs(SettingsPage.Notifications, R.string.settings_notifications) {
        it.notificationDisplay == NotificationDisplay.Previews
    }
    on(
        SettingsPage.Notifications,
        setting(R.string.sender_photos, R.string.sender_photos_summary, dependsOn = previewsOn),
        setting(R.string.message_lists, R.string.message_lists_summary, dependsOn = previewsOn),
        setting(R.string.notification_pictures, R.string.notification_pictures_summary, dependsOn = previewsOn),
    )
    on(
        SettingsPage.Experimental,
        setting(R.string.experimental_close_into_tiles, R.string.experimental_close_into_tiles_summary),
        setting(R.string.live_progress, R.string.live_progress_summary),
        setting(R.string.people_tiles, R.string.people_tiles_summary),
        setting(
            R.string.people_add,
            R.string.people_add_summary,
            dependsOn = needs(SettingsPage.Experimental, R.string.people_tiles) { it.peopleTiles },
        ),
        setting(R.string.device_stats, R.string.device_stats_summary),
        setting(R.string.screen_time, R.string.screen_time_summary),
    )
    if (LockScreenWallpaper.supported) {
        on(SettingsPage.Experimental, setting(R.string.lock_screen_music, R.string.lock_screen_music_summary))
        on(
            SettingsPage.LockScreenMusic,
            setting(R.string.lock_screen_picture),
            setting(R.string.lock_screen_cover, R.string.lock_screen_cover_summary, R.string.settings_keywords_music),
            setting(
                R.string.lock_screen_cover_height,
                dependsOn = needs(SettingsPage.LockScreenMusic, R.string.lock_screen_cover) { it.lockScreenCover != CoverScreens.Off },
            ),
        )
    }
    on(
        SettingsPage.About,
        setting(R.string.settings_version),
        setting(R.string.settings_changelog, R.string.settings_changelog_summary, R.string.settings_keywords_changelog),
        setting(R.string.settings_license, R.string.settings_license_summary),
        setting(R.string.settings_libraries, R.string.settings_libraries_summary),
        setting(R.string.settings_open_meteo),
        setting(R.string.settings_source_code, R.string.settings_source_code_summary),
        setting(R.string.settings_report_problem, keywords = R.string.settings_keywords_report),
    )
}
