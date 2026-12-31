// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.ax4w.tessera.R
import me.ax4w.tessera.apps.HiddenApps
import me.ax4w.tessera.ui.AddAppsDialog

/** Granularity of the wallpaper dim slider, in percent. */
private const val WALLPAPER_DIM_STEP_PERCENT = 5

/** Granularity of the top spacing and drawer icon size sliders, in dp. */
private const val TOP_SPACING_STEP_DP = 4
private const val DRAWER_ICON_STEP_DP = 8
private const val BLUR_STRENGTH_STEP = 25

/**
 * The Colors page: light or dark theme, wallpaper colors or a color theme, the tiles' color, and colors
 * from music.
 *
 * @param onBack called when the back arrow is tapped.
 * @param onChooseColorTheme opens the color theme list.
 * @param onOpenMusicColors opens the "Colors from music" page.
 */
@Composable
internal fun ColorSettingsScreen(onBack: () -> Unit, onChooseColorTheme: () -> Unit, onOpenMusicColors: () -> Unit) {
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
            title = stringResource(R.string.settings_color_source),
            supportingText = stringResource(R.string.settings_color_source_summary),
            options = TileColorSource.entries,
            selected = settings.tileColorSource,
            onSelect = viewModel::setTileColorSource,
            label = { stringResource(it.labelRes()) },
        )
        if (settings.tileColorSource == TileColorSource.Custom) {
            CustomTileColorsItem(settings.customTileColors, viewModel::setCustomTileColors)
        }
        if (settings.tileColorSource == TileColorSource.Theme) {
            SingleChoiceSettingItem(
                title = stringResource(R.string.settings_tile_color),
                options = TileColorMode.entries,
                selected = settings.tileColorMode,
                onSelect = viewModel::setTileColorMode,
                label = { stringResource(it.labelRes()) },
                supportingText = settings.tileColorMode.summary(),
                glyph = { TileColorSwatch(it) },
            )
        }
        SwitchSettingItem(
            title = stringResource(R.string.settings_solid_colors),
            supportingText = stringResource(R.string.settings_solid_colors_summary),
            checked = settings.solidColors,
            onCheckedChange = viewModel::setSolidColors,
        )
        if (settings.homeSearch != HomeSearch.Off) SearchBarColorItems(settings, viewModel)
        NavigationSettingItem(
            title = stringResource(R.string.music_colors),
            supportingText = stringResource(if (settings.musicColors) R.string.music_colors_on else R.string.music_colors_off),
            onClick = onOpenMusicColors,
        )
    }
}

/**
 * The Background page: what is behind the tiles. The wallpaper's dim and blur and glass tiles only show with
 * the wallpaper background, as a solid one hides the wallpaper.
 *
 * @param onBack called when the back arrow is tapped.
 */
@Composable
internal fun BackgroundSettingsScreen(onBack: () -> Unit) {
    val viewModel = settingsViewModel()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    SettingsTopicScreen(SettingsPage.Background, onBack) {
        SingleChoiceSettingItem(
            title = stringResource(R.string.settings_background),
            options = BackgroundMode.entries,
            selected = settings.backgroundMode,
            onSelect = viewModel::setBackgroundMode,
            label = { stringResource(it.labelRes()) },
        )
        SliderSettingItem(
            title = stringResource(R.string.settings_blur_strength),
            value = settings.blurStrengthPercent,
            valueRange = BLUR_STRENGTH_RANGE,
            step = BLUR_STRENGTH_STEP,
            valueLabel = { stringResource(R.string.settings_percent, it) },
            onValueChangeFinished = viewModel::setBlurStrength,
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
}

/**
 * The Tiles page: how many tiles fit in a row, how they are arranged and named, and the shortcut buttons on
 * large tiles with their own icon theming (shown only while both apply).
 *
 * @param onBack called when the back arrow is tapped.
 */
@Composable
internal fun TileSettingsScreen(onBack: () -> Unit) {
    val viewModel = settingsViewModel()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var addingApps by rememberSaveable { mutableStateOf(false) }
    if (addingApps) AddAppsDialog(onAdd = viewModel::addApps, onDismiss = { addingApps = false })
    SettingsTopicScreen(SettingsPage.Tiles, onBack) {
        NavigationSettingItem(
            title = stringResource(R.string.add_apps_title),
            supportingText = stringResource(R.string.add_apps_summary),
            onClick = { addingApps = true },
        )
        SingleChoiceSettingItem(
            title = stringResource(R.string.settings_tiles_per_row),
            supportingText = stringResource(R.string.settings_tiles_per_row_summary),
            options = TilesPerRow.entries,
            selected = settings.tilesPerRow,
            onSelect = viewModel::setTilesPerRow,
            label = { it.count.toString() },
            glyph = { TilesPerRowPreview(it) },
            labelBesideGlyph = true,
        )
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
        SwitchSettingItem(
            title = stringResource(R.string.settings_hide_folder_names),
            supportingText = stringResource(R.string.settings_hide_folder_names_summary),
            checked = settings.hideFolderNames,
            onCheckedChange = viewModel::setHideFolderNames,
        )
        SliderSettingItem(
            title = stringResource(R.string.settings_top_spacing),
            value = settings.topSpacingDp,
            valueRange = TOP_SPACING_RANGE,
            step = TOP_SPACING_STEP_DP,
            valueLabel = { stringResource(R.string.settings_top_spacing_value, it) },
            onValueChangeFinished = viewModel::setTopSpacingDp,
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
 * The Start screen buttons page: which round buttons the start screen shows and, with two tiles per row,
 * whether they sit beside the tiles.
 *
 * @param onBack called when the back arrow is tapped.
 */
@Composable
internal fun StartButtonSettingsScreen(onBack: () -> Unit) {
    val viewModel = settingsViewModel()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    SettingsTopicScreen(SettingsPage.StartButtons, onBack) {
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
        SingleChoiceSettingItem(
            title = stringResource(R.string.settings_home_search),
            supportingText = stringResource(settings.homeSearch.summaryRes()),
            options = HomeSearch.entries,
            selected = settings.homeSearch,
            onSelect = viewModel::setHomeSearch,
            label = { stringResource(it.labelRes()) },
        )
        if (settings.homeSearch == HomeSearch.ButtonLeft || settings.homeSearch == HomeSearch.ButtonRight) {
            SliderSettingItem(
                title = stringResource(R.string.settings_search_button_size),
                value = settings.searchButtonSizeDp,
                valueRange = SEARCH_BUTTON_RANGE,
                step = SEARCH_BUTTON_STEP,
                valueLabel = { stringResource(R.string.settings_search_button_size_value, it) },
                onValueChangeFinished = viewModel::setSearchButtonSize,
            )
        }
        SwitchSettingItem(
            title = stringResource(R.string.settings_show_all_apps_button),
            supportingText = stringResource(R.string.settings_show_all_apps_button_summary),
            checked = settings.showAllAppsButton,
            onCheckedChange = viewModel::setShowAllAppsButton,
        )
        if (settings.tilesPerRow == TilesPerRow.Two) {
            SwitchSettingItem(
                title = stringResource(R.string.settings_buttons_beside_tiles),
                supportingText = stringResource(R.string.settings_buttons_beside_tiles_summary),
                checked = settings.buttonsBesideTiles,
                onCheckedChange = viewModel::setButtonsBesideTiles,
            )
        }
    }
}

/**
 * The Icons page: themed or colorful icons, and the icon pack.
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
        SingleChoiceSettingItem(
            title = stringResource(R.string.settings_list_colors),
            options = TileColorSource.entries,
            selected = settings.listColorSource,
            onSelect = viewModel::setListColorSource,
            label = { stringResource(it.labelRes()) },
        )
        if (settings.listColorSource == TileColorSource.Custom) {
            CustomTileColorsItem(settings.listColors, viewModel::setListColors)
        }
        SwitchSettingItem(
            title = stringResource(R.string.settings_drawer_grid),
            supportingText = stringResource(R.string.settings_drawer_grid_summary),
            checked = settings.appDrawerGrid,
            onCheckedChange = viewModel::setAppDrawerGrid,
        )
        if (settings.appDrawerGrid) {
            SliderSettingItem(
                title = stringResource(R.string.settings_drawer_columns),
                value = settings.drawerColumns,
                valueRange = DRAWER_COLUMNS_RANGE,
                step = 1,
                valueLabel = { stringResource(R.string.settings_drawer_columns_value, it) },
                onValueChangeFinished = viewModel::setDrawerColumns,
            )
            SliderSettingItem(
                title = stringResource(R.string.settings_drawer_icon_size),
                value = settings.drawerIconSizeDp,
                valueRange = DRAWER_ICON_RANGE,
                step = DRAWER_ICON_STEP_DP,
                valueLabel = { stringResource(R.string.settings_top_spacing_value, it) },
                onValueChangeFinished = viewModel::setDrawerIconSizeDp,
            )
            SwitchSettingItem(
                title = stringResource(R.string.settings_drawer_labels),
                checked = settings.drawerLabels,
                onCheckedChange = viewModel::setDrawerLabels,
            )
        } else {
            SwitchSettingItem(
                title = stringResource(R.string.settings_letter_slider),
                supportingText = stringResource(R.string.settings_letter_slider_summary),
                checked = settings.letterSlider,
                onCheckedChange = viewModel::setLetterSlider,
            )
        }
        SwitchSettingItem(
            title = stringResource(R.string.settings_app_list_blur),
            supportingText = stringResource(R.string.settings_app_list_blur_summary),
            checked = settings.appListBlur,
            onCheckedChange = viewModel::setAppListBlur,
        )
        DrawerFolderSettings(settings.drawerFolders, viewModel::setDrawerFolders)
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
