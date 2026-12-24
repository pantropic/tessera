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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
 * returns to the page's parent; on the page settings opened on it calls [onExit]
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
    val back = { SettingsPage.backFrom(page, entry)?.let { page = it } ?: onExit() }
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
        when (current) {
            SettingsPage.Main -> SettingsMainScreen(onBack = onExit, onOpen = { page = it })
            SettingsPage.Colors -> ColorSettingsScreen(onBack = back, onChooseColorTheme = { page = SettingsPage.ColorThemes })
            SettingsPage.StartScreen -> StartScreenSettingsScreen(onBack = back)
            SettingsPage.Icons -> IconSettingsScreen(
                onBack = back,
                onChooseIconPack = { page = SettingsPage.IconPacks },
                onChooseAppIcons = { page = SettingsPage.AppIcons },
            )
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
            SettingsPage.IconPacks -> IconPackScreen(onBack = back)
            SettingsPage.AppIcons -> AppIconsScreen(onBack = back)
            SettingsPage.PhotoFolders -> PhotoFolderScreen(onBack = back, onPick = back)
            SettingsPage.CitySearch -> CitySearchScreen(onBack = back, onPick = back)
            SettingsPage.Libraries -> LibrariesScreen(onBack = back)
            SettingsPage.Changelog -> ChangelogScreen(onBack = back)
            SettingsPage.HiddenApps -> HiddenAppsScreen(onBack = back)
            SettingsPage.Motion -> MotionSettingsScreen(onBack = back)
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

/**
 * The main settings list: one row per topic, each with a short line of what it holds.
 *
 * @param onBack called when the back arrow is tapped.
 * @param onOpen opens a topic page.
 */
@Composable
private fun SettingsMainScreen(onBack: () -> Unit, onOpen: (SettingsPage) -> Unit) {
    SettingsScaffold(title = stringResource(R.string.settings_screen_title), onBack = onBack) {
        SettingsSection(title = null) {
            for (topic in SettingsPage.topics) {
                NavigationSettingItem(
                    title = stringResource(topic.titleRes()),
                    supportingText = stringResource(topic.summaryRes()),
                    onClick = { onOpen(topic) },
                )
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

/** The title of a topic page, also its row on the main list. */
@StringRes
internal fun SettingsPage.titleRes(): Int = when (this) {
    SettingsPage.Colors -> R.string.settings_section_colors
    SettingsPage.StartScreen -> R.string.settings_section_start_screen
    SettingsPage.Icons -> R.string.settings_section_icons
    SettingsPage.Motion -> R.string.motion_page_title
    SettingsPage.AppList -> R.string.settings_section_app_list
    SettingsPage.LiveTiles -> R.string.settings_section_live_tiles
    SettingsPage.Weather -> R.string.weather_settings_section
    SettingsPage.Backup -> R.string.settings_section_backup
    SettingsPage.Experimental -> R.string.experimental_section
    SettingsPage.About -> R.string.settings_section_about
    else -> R.string.settings_screen_title
}

/** What a topic holds, as shown under its row on the main list. */
@StringRes
private fun SettingsPage.summaryRes(): Int = when (this) {
    SettingsPage.Colors -> R.string.settings_colors_summary
    SettingsPage.StartScreen -> R.string.settings_start_screen_summary
    SettingsPage.Icons -> R.string.settings_icons_summary
    SettingsPage.Motion -> R.string.motion_summary
    SettingsPage.AppList -> R.string.settings_app_list_summary
    SettingsPage.LiveTiles -> R.string.settings_live_tiles_summary
    SettingsPage.Weather -> R.string.weather_settings_summary
    SettingsPage.Backup -> R.string.settings_backup_summary
    SettingsPage.Experimental -> R.string.experimental_summary
    SettingsPage.About -> R.string.settings_about_summary
    else -> R.string.settings_screen_title
}
