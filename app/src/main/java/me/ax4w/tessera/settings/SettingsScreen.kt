// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.ax4w.tessera.R

/** Fraction (1/n) of the width a page travels while sliding between two pages. */
private const val SLIDE_DIVISOR = 8

/**
 * Root of the settings UI: a short main list of topics, each opening its own page, and the
 * pickers and lists some topics lead on to (see [SettingsPage] for the tree). Pages slide in from
 * the end when going deeper and from the start when going back. Back, from a page or its arrow,
 * returns to the page's parent (or to the search results that led there); on the page settings opened on it calls [onExit]
 * ([SettingsPage.backFrom]).
 *
 * @param onExit called when the user leaves settings.
 * @param initialTarget the topic a link from elsewhere in Tessera opens directly, if any; back
 *   from that topic leaves settings instead of showing the main list.
 */
@Composable
fun SettingsApp(onExit: () -> Unit, initialTarget: SettingsTarget? = null) {
    val entry = SettingsPage.forTarget(initialTarget)
    var page by rememberSaveable { mutableStateOf(entry) }
    // The custom theme the editor page shows; set when the editor is opened.
    var editingTheme by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    // The page a search result opened, from which back returns to the results.
    var foundPage by rememberSaveable { mutableStateOf<SettingsPage?>(null) }
    // The row that result is about, pointed at once.
    var foundRow by remember { mutableStateOf<SettingsRow?>(null) }
    val back = {
        val previous = SettingsPage.backFrom(page, entry, foundPage)
        if (page == foundPage) foundPage = null
        foundRow = null
        if (previous != null) page = previous else onExit()
    }
    BackHandler(enabled = page != entry) { back() }

    AnimatedContent(
        targetState = page,
        transitionSpec = {
            val direction = if (targetState.depth < initialState.depth) -1 else 1
            (slideInHorizontally { direction * it / SLIDE_DIVISOR } + fadeIn()) togetherWith
                (slideOutHorizontally { -direction * it / SLIDE_DIVISOR } + fadeOut())
        },
        label = "settings-page",
    ) { current ->
        val foundTitle = foundRow?.takeIf { it.page == current }?.let { stringResource(it.title) }
        CompositionLocalProvider(LocalFoundSetting provides foundTitle) {
            when (current) {
                SettingsPage.Main -> SettingsMainScreen(
                    query = query,
                    onQueryChange = { query = it },
                    onBack = onExit,
                    onOpen = { page = it },
                    onOpenResult = {
                        foundRow = it
                        foundPage = it.page
                        page = it.page
                    },
                )
                SettingsPage.Colors -> ColorSettingsScreen(
                    onBack = back,
                    onChooseColorTheme = { page = SettingsPage.ColorThemes },
                    onOpenMusicColors = { page = SettingsPage.MusicColors },
                )
                SettingsPage.MusicColors -> MusicColorSettingsScreen(onBack = back)
                SettingsPage.Background -> BackgroundSettingsScreen(onBack = back)
                SettingsPage.Tiles -> TileSettingsScreen(onBack = back)
                SettingsPage.StartButtons -> StartButtonSettingsScreen(onBack = back)
                SettingsPage.Notifications -> NotificationSettingsScreen(onBack = back)
                SettingsPage.Icons -> IconSettingsScreen(onBack = back, onChooseIconPack = { page = SettingsPage.IconPacks })
                SettingsPage.AppList -> AppListSettingsScreen(onBack = back, onOpenHiddenApps = { page = SettingsPage.HiddenApps })
                SettingsPage.LiveTiles -> LiveTileSettingsScreen(onBack = back, onChoosePhotoFolder = { page = SettingsPage.PhotoFolders })
                SettingsPage.Weather -> WeatherSettingsScreen(onBack = back, onChooseCity = { page = SettingsPage.CitySearch })
                SettingsPage.Backup -> BackupSettingsScreen(onBack = back)
                SettingsPage.Experimental -> ExperimentalSettingsScreen(
                    onBack = back,
                    onOpenLockScreenMusic = { page = SettingsPage.LockScreenMusic },
                )
                SettingsPage.LockScreenMusic -> LockScreenMusicScreen(onBack = back)
                SettingsPage.About -> AboutSettingsScreen(
                    onBack = back,
                    onOpenChangelog = { page = SettingsPage.Changelog },
                    onOpenLibraries = { page = SettingsPage.Libraries },
                )
                SettingsPage.IconPacks -> IconPackScreen(onBack = back, onChooseAppIcons = { page = SettingsPage.AppIcons })
                SettingsPage.AppIcons -> AppIconsScreen(onBack = back)
                SettingsPage.PhotoFolders -> PhotoFolderScreen(onBack = back, onPick = back)
                SettingsPage.CitySearch -> CitySearchScreen(onBack = back, onPick = back)
                SettingsPage.Libraries -> LibrariesScreen(onBack = back)
                SettingsPage.Changelog -> ChangelogScreen(onBack = back)
                SettingsPage.HiddenApps -> HiddenAppsScreen(onBack = back)
                SettingsPage.Motion -> MotionSettingsScreen(onBack = back, onOpenEffects = { page = SettingsPage.MotionEffects })
                SettingsPage.MotionEffects -> MotionEffectSettingsScreen(onBack = back)
                SettingsPage.ColorThemes -> ColorThemesScreen(
                    onBack = back,
                    onEdit = {
                        editingTheme = it
                        page = SettingsPage.ColorThemeEditor
                    },
                )
                SettingsPage.ColorThemeEditor -> ColorThemeEditorScreen(themeId = editingTheme, onBack = back)
            }
        }
    }
}

/**
 * The frame of a topic page: the topic's title in the app bar, an optional explanation above, and its settings as
 * one group.
 *
 * @param topic the page, for its title.
 * @param onBack called when the back arrow is tapped.
 * @param intro what the page is about, shown above its settings; null for none.
 */
@Composable
internal fun SettingsTopicScreen(
    topic: SettingsPage,
    onBack: () -> Unit,
    intro: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    SettingsScaffold(title = stringResource(topic.titleRes()), onBack = onBack) {
        if (intro != null) {
            Text(
                text = intro,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            )
        }
        SettingsSection(title = null, content = content)
    }
}

/** The title of a page, also its row on the page above. */
@StringRes
internal fun SettingsPage.titleRes(): Int = when (this) {
    SettingsPage.Main -> R.string.settings_screen_title
    SettingsPage.Colors -> R.string.settings_section_colors
    SettingsPage.Background -> R.string.settings_section_background
    SettingsPage.Icons -> R.string.settings_section_icons
    SettingsPage.Motion -> R.string.motion_page_title
    SettingsPage.Tiles -> R.string.settings_section_tiles
    SettingsPage.StartButtons -> R.string.settings_section_start_buttons
    SettingsPage.AppList -> R.string.settings_section_app_list
    SettingsPage.Notifications -> R.string.settings_section_notifications
    SettingsPage.LiveTiles -> R.string.settings_section_live_tiles
    SettingsPage.Weather -> R.string.weather_settings_section
    SettingsPage.Backup -> R.string.settings_section_backup
    SettingsPage.Experimental -> R.string.experimental_section
    SettingsPage.About -> R.string.settings_section_about
    SettingsPage.ColorThemes, SettingsPage.ColorThemeEditor -> R.string.color_themes_title
    SettingsPage.MusicColors -> R.string.music_colors
    SettingsPage.IconPacks -> R.string.settings_icon_pack
    SettingsPage.AppIcons -> R.string.settings_app_icons
    SettingsPage.MotionEffects -> R.string.motion_effects
    SettingsPage.HiddenApps -> R.string.settings_hidden_apps
    SettingsPage.PhotoFolders -> R.string.photos_folders_title
    SettingsPage.CitySearch -> R.string.weather_city_search_title
    SettingsPage.LockScreenMusic -> R.string.lock_screen_music
    SettingsPage.Changelog -> R.string.settings_changelog
    SettingsPage.Libraries -> R.string.settings_libraries
}

/** What a topic holds, as shown under its row on the main list; null for the pages below the topics. */
@StringRes
internal fun SettingsPage.summaryRes(): Int? = when (this) {
    SettingsPage.Colors -> R.string.settings_colors_summary
    SettingsPage.Background -> R.string.settings_background_summary
    SettingsPage.Icons -> R.string.settings_icons_summary
    SettingsPage.Motion -> R.string.motion_summary
    SettingsPage.Tiles -> R.string.settings_tiles_summary
    SettingsPage.StartButtons -> R.string.settings_start_buttons_summary
    SettingsPage.AppList -> R.string.settings_app_list_summary
    SettingsPage.Notifications -> R.string.settings_notifications_page_summary
    SettingsPage.LiveTiles -> R.string.settings_live_tiles_summary
    SettingsPage.Weather -> R.string.weather_settings_summary
    SettingsPage.Backup -> R.string.settings_backup_summary
    SettingsPage.Experimental -> R.string.experimental_summary
    SettingsPage.About -> R.string.settings_about_summary
    else -> null
}
