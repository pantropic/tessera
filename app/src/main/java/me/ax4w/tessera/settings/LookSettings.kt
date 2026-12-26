// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.ax4w.tessera.R
import me.ax4w.tessera.apps.HiddenApps

/** Granularity of the wallpaper dim slider, in percent. */
private const val WALLPAPER_DIM_STEP_PERCENT = 5

/**
 * The Colors page: light or dark theme, wallpaper colors or a color theme, the tiles' color, and colors
 * from music.
 *
 * @param onBack called when the back arrow is tapped.
 * @param onChooseColorTheme opens the color theme list.
 */
@Composable
internal fun ColorSettingsScreen(onBack: () -> Unit, onChooseColorTheme: () -> Unit) {
    val viewModel = settingsViewModel()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    SettingsTopicScreen(SettingsPage.Colors, onBack) {
        SingleChoiceSettingItem(
            title = stringResource(R.string.settings_theme),
            options = ThemeMode.entries,
            selected = settings.themeMode,
            onSelect = viewModel::setThemeMode,
            label = { stringResource(it.labelRes()) },
        )
        ColorThemeSettingItems(settings, onChooseTheme = onChooseColorTheme)
        SingleChoiceSettingItem(
            title = stringResource(R.string.settings_tile_color),
            options = TileColorMode.entries,
            selected = settings.tileColorMode,
            onSelect = viewModel::setTileColorMode,
            label = { stringResource(it.labelRes()) },
            supportingText = settings.tileColorMode.summary(),
            glyph = { TileColorSwatch(it) },
        )
        MusicColorSettingItems(settings)
    }
}

/**
 * The Start screen page, in three groups: what is behind the tiles (the wallpaper's dim and blur and
 * glass tiles only show with the wallpaper background, as a solid one hides the wallpaper), how the
 * tiles are laid out, and where the start buttons appear.
 *
 * @param onBack called when the back arrow is tapped.
 */
@Composable
internal fun StartScreenSettingsScreen(onBack: () -> Unit) {
    val viewModel = settingsViewModel()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    SettingsScaffold(title = stringResource(SettingsPage.StartScreen.titleRes()), onBack = onBack) {
        SettingsSection(title = stringResource(R.string.settings_group_background)) {
            SingleChoiceSettingItem(
                title = stringResource(R.string.settings_background),
                options = BackgroundMode.entries,
                selected = settings.backgroundMode,
                onSelect = viewModel::setBackgroundMode,
                label = { stringResource(it.labelRes()) },
            )
            if (settings.backgroundMode == BackgroundMode.Wallpaper) {
                SliderSettingItem(
                    title = stringResource(R.string.settings_wallpaper_dim),
                    value = settings.wallpaperDimPercent,
                    valueRange = 0..MAX_WALLPAPER_DIM_PERCENT,
                    step = WALLPAPER_DIM_STEP_PERCENT,
                    valueLabel = { stringResource(R.string.settings_percent, it) },
                    onValueChangeFinished = viewModel::setWallpaperDimPercent,
                )
                SwitchSettingItem(
                    title = stringResource(R.string.settings_start_blur),
                    supportingText = stringResource(R.string.settings_start_blur_summary),
                    checked = settings.startBlur,
                    onCheckedChange = viewModel::setStartBlur,
                )
                SwitchSettingItem(
                    title = stringResource(R.string.settings_glass_tiles),
                    supportingText = stringResource(R.string.settings_glass_tiles_summary),
                    checked = settings.glassTiles,
                    onCheckedChange = viewModel::setGlassTiles,
                )
            }
        }
        SettingsSection(title = stringResource(R.string.settings_group_layout)) {
            SingleChoiceSettingItem(
                title = stringResource(R.string.settings_tile_density),
                options = TileDensity.entries,
                selected = settings.tileDensity,
                onSelect = viewModel::setTileDensity,
                supportingText = stringResource(settings.tileDensity.summaryRes()),
                glyph = { TileDensityPreview(it) },
                label = { stringResource(it.labelRes()) },
            )
            if (settings.tileDensity == TileDensity.Large) {
                SwitchSettingItem(
                    title = stringResource(R.string.settings_scale_large_badges),
                    supportingText = stringResource(R.string.settings_scale_large_badges_summary),
                    checked = settings.scaleLargeBadges,
                    onCheckedChange = viewModel::setScaleLargeBadges,
                )
            }
            SingleChoiceSettingItem(
                title = stringResource(R.string.settings_tile_spacing),
                options = TileSpacing.entries,
                selected = settings.tileSpacing,
                onSelect = viewModel::setTileSpacing,
                label = { stringResource(it.labelRes()) },
            )
            SwitchSettingItem(
                title = stringResource(R.string.settings_tile_gaps),
                supportingText = stringResource(R.string.settings_tile_gaps_summary),
                checked = settings.tileGaps,
                onCheckedChange = viewModel::setTileGaps,
            )
            SwitchSettingItem(
                title = stringResource(R.string.settings_show_tile_labels),
                supportingText = stringResource(R.string.settings_show_tile_labels_summary),
                checked = settings.showTileLabels,
                onCheckedChange = viewModel::setShowTileLabels,
            )
        }
        SettingsSection(title = stringResource(R.string.settings_group_start_buttons)) {
            if (settings.tileDensity == TileDensity.Large) {
                SwitchSettingItem(
                    title = stringResource(R.string.settings_buttons_beside_tiles),
                    supportingText = stringResource(R.string.settings_buttons_beside_tiles_summary),
                    checked = settings.buttonsBesideTiles,
                    onCheckedChange = viewModel::setButtonsBesideTiles,
                )
            }
            SwitchSettingItem(
                title = stringResource(R.string.settings_show_settings_button),
                supportingText = stringResource(R.string.settings_show_settings_button_summary),
                checked = settings.showSettingsButton,
                onCheckedChange = viewModel::setShowSettingsButton,
            )
            SwitchSettingItem(
                title = stringResource(R.string.settings_show_search_button),
                supportingText = stringResource(R.string.settings_show_search_button_summary),
                checked = settings.showSearchButton,
                onCheckedChange = viewModel::setShowSearchButton,
            )
            SwitchSettingItem(
                title = stringResource(R.string.settings_show_all_apps_button),
                supportingText = stringResource(R.string.settings_show_all_apps_button_summary),
                checked = settings.showAllAppsButton,
                onCheckedChange = viewModel::setShowAllAppsButton,
            )
        }
    }
}

/**
 * The Icons page: themed or colorful icons, the icon pack, and the shortcut buttons on large tiles
 * with their own icon theming (shown only while both apply).
 *
 * @param onBack called when the back arrow is tapped.
 * @param onChooseIconPack opens the icon pack picker.
 */
@Composable
internal fun IconSettingsScreen(onBack: () -> Unit, onChooseIconPack: () -> Unit) {
    val viewModel = settingsViewModel()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    SettingsTopicScreen(SettingsPage.Icons, onBack) {
        SwitchSettingItem(
            title = stringResource(R.string.settings_theme_all_icons),
            supportingText = stringResource(R.string.settings_theme_all_icons_summary),
            checked = settings.themeAllAppIcons,
            onCheckedChange = viewModel::setThemeAllAppIcons,
        )
        NavigationSettingItem(
            title = stringResource(R.string.settings_icon_pack),
            supportingText = stringResource(R.string.settings_icon_pack_summary),
            onClick = onChooseIconPack,
        )
        SwitchSettingItem(
            title = stringResource(R.string.settings_large_tile_shortcuts),
            supportingText = stringResource(R.string.settings_large_tile_shortcuts_summary),
            checked = settings.largeTileShortcuts,
            onCheckedChange = viewModel::setLargeTileShortcuts,
        )
        if (settings.offersShortcutTheming) {
            SwitchSettingItem(
                title = stringResource(R.string.settings_theme_tile_shortcuts),
                supportingText = stringResource(R.string.settings_theme_tile_shortcuts_summary),
                checked = settings.themeTileShortcuts,
                onCheckedChange = viewModel::setThemeTileShortcuts,
            )
        }
    }
}

/**
 * The App list page: the keyboard on opening, web search, the letter slider, and the blurred wallpaper behind the list.
 *
 * @param onBack called when the back arrow is tapped.
 * @param onOpenHiddenApps opens the list of hidden apps.
 */
@Composable
internal fun AppListSettingsScreen(onBack: () -> Unit, onOpenHiddenApps: () -> Unit) {
    val viewModel = settingsViewModel()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    SettingsTopicScreen(SettingsPage.AppList, onBack) {
        SwitchSettingItem(
            title = stringResource(R.string.settings_search_on_open),
            supportingText = stringResource(R.string.settings_search_on_open_summary),
            checked = settings.searchOnOpen,
            onCheckedChange = viewModel::setSearchOnOpen,
        )
        SwitchSettingItem(
            title = stringResource(R.string.settings_web_search),
            supportingText = stringResource(R.string.settings_web_search_summary),
            checked = settings.webSearch,
            onCheckedChange = viewModel::setWebSearch,
        )
        SwitchSettingItem(
            title = stringResource(R.string.settings_letter_slider),
            supportingText = stringResource(R.string.settings_letter_slider_summary),
            checked = settings.letterSlider,
            onCheckedChange = viewModel::setLetterSlider,
        )
        SwitchSettingItem(
            title = stringResource(R.string.settings_app_list_blur),
            supportingText = stringResource(R.string.settings_app_list_blur_summary),
            checked = settings.appListBlur,
            onCheckedChange = viewModel::setAppListBlur,
        )
        val hiddenCount = remember(settings.hiddenApps) { HiddenApps.decodeAll(settings.hiddenApps).size }
        NavigationSettingItem(
            title = stringResource(R.string.settings_hidden_apps),
            supportingText = if (hiddenCount == 0) {
                stringResource(R.string.settings_hidden_apps_none)
            } else {
                pluralStringResource(R.plurals.settings_hidden_apps_count, hiddenCount, hiddenCount)
            },
            onClick = onOpenHiddenApps,
        )
    }
}

/** Short name of this mode in the "Theme" choice. */
@StringRes
private fun ThemeMode.labelRes(): Int = when (this) {
    ThemeMode.System -> R.string.settings_theme_system
    ThemeMode.Light -> R.string.settings_theme_light
    ThemeMode.Dark -> R.string.settings_theme_dark
}

/** Short name of this background in the "Start screen background" choice. */
@StringRes
private fun BackgroundMode.labelRes(): Int = when (this) {
    BackgroundMode.Wallpaper -> R.string.settings_background_wallpaper
    BackgroundMode.SolidColor -> R.string.settings_background_solid
}

/** Explain the selected row even when the segments show only pictures. */
@StringRes
private fun TileDensity.summaryRes(): Int = when (this) {
    TileDensity.Large -> R.string.settings_tile_density_large_summary
    TileDensity.Medium -> R.string.settings_tile_density_medium_summary
    TileDensity.Dense -> R.string.settings_tile_density_dense_summary
}

/** Short name of this density option in the "Tile density" choice. */
@StringRes
private fun TileDensity.labelRes(): Int = when (this) {
    TileDensity.Large -> R.string.settings_tile_density_large
    TileDensity.Medium -> R.string.settings_tile_density_medium
    TileDensity.Dense -> R.string.settings_tile_density_dense
}

/** Short name of this spacing in the "Tile spacing" choice. */
@StringRes
private fun TileSpacing.labelRes(): Int = when (this) {
    TileSpacing.Compact -> R.string.settings_tile_spacing_compact
    TileSpacing.Normal -> R.string.settings_tile_spacing_normal
    TileSpacing.Roomy -> R.string.settings_tile_spacing_roomy
}

/**
 * Name of this choice in "Tile color": what screen readers announce for its swatch, and the text of
 * its row at large font sizes. The three colors keep the names the color theme editor gives them.
 */
@StringRes
private fun TileColorMode.labelRes(): Int = when (this) {
    TileColorMode.Mixed -> R.string.settings_tile_color_mixed
    TileColorMode.Primary -> R.string.color_slot_primary
    TileColorMode.Secondary -> R.string.color_slot_secondary
    TileColorMode.Tertiary -> R.string.color_slot_tertiary
}

/** What this choice does, under the "Tile color" title; the swatches alone don't say it. */
@Composable
private fun TileColorMode.summary(): String = if (this == TileColorMode.Mixed) {
    stringResource(R.string.settings_tile_color_mixed_summary)
} else {
    stringResource(R.string.settings_tile_color_shared_summary, stringResource(labelRes()))
}
