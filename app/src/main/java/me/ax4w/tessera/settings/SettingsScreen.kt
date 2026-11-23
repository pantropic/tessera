// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.ax4w.tessera.R
import me.ax4w.tessera.notifications.RestrictedSettingsHint
import me.ax4w.tessera.notifications.rememberMayHaveRestrictedSettings
import me.ax4w.tessera.photos.PhotoSource
import me.ax4w.tessera.ui.startActivitySafely
import kotlin.math.roundToInt

/** External addresses linked from the About section. */
private object SettingsLinks {
    /** Required attribution target for Open-Meteo weather data (CC BY 4.0). */
    const val OPEN_METEO = "https://open-meteo.com/"

    /** Public repository on GitLab; the other project links derive from it. */
    const val REPOSITORY = "https://gitlab.com/ax4w/tessera"

    /** Where users report problems. */
    const val NEW_ISSUE = "$REPOSITORY/-/issues/new"
}

/** Fraction (1/n) of the width a page travels while sliding between the two screens. */
private const val SLIDE_DIVISOR = 8

/** The pages of the settings UI: the main list and the screens it leads to. */
private enum class SettingsPage { Main, Libraries, CitySearch, PhotoFolders, IconPacks }

/**
 * Root of the settings UI: the main list, and the libraries list, icon pack picker, city search and photo folder
 * picker as second screens that slide in. Back from a second screen returns to the main list; back from the main list
 * calls [onExit].
 *
 * @param onExit called when the user leaves settings.
 * @param initialTarget the section the main list scrolls to when it first appears, if any. It
 *   scrolls there again when coming back from the city search and the photo folder picker, which
 *   belong to the weather and live tiles sections.
 */
@Composable
fun SettingsApp(onExit: () -> Unit, initialTarget: SettingsTarget? = null) {
    var page by rememberSaveable { mutableStateOf(SettingsPage.Main) }
    var scrollTarget by rememberSaveable { mutableStateOf(initialTarget) }
    BackHandler(enabled = page != SettingsPage.Main) { page = SettingsPage.Main }

    AnimatedContent(
        targetState = page,
        transitionSpec = {
            val direction = if (targetState == SettingsPage.Main) -1 else 1
            (slideInHorizontally { direction * it / SLIDE_DIVISOR } + fadeIn()) togetherWith
                (slideOutHorizontally { -direction * it / SLIDE_DIVISOR } + fadeOut())
        },
        label = "settings-page",
    ) { current ->
        when (current) {
            SettingsPage.IconPacks -> IconPackScreen(onBack = { page = SettingsPage.Main })
            SettingsPage.Libraries -> LibrariesScreen(onBack = { page = SettingsPage.Main })
            SettingsPage.CitySearch -> CitySearchScreen(
                onBack = { page = SettingsPage.Main },
                onPicked = { page = SettingsPage.Main },
            )
            SettingsPage.PhotoFolders -> PhotoFolderScreen(
                onBack = { page = SettingsPage.Main },
                onPicked = { page = SettingsPage.Main },
            )
            SettingsPage.Main -> SettingsScreen(
                onBack = onExit,
                onOpenLibraries = { page = SettingsPage.Libraries },
                onChooseIconPack = { page = SettingsPage.IconPacks },
                onChooseCity = {
                    scrollTarget = SettingsTarget.Weather
                    page = SettingsPage.CitySearch
                },
                onChoosePhotoFolder = {
                    scrollTarget = SettingsTarget.LiveTiles
                    page = SettingsPage.PhotoFolders
                },
                scrollTarget = scrollTarget,
            )
        }
    }
}

/**
 * The main settings list.
 *
 * @param onBack called when the back arrow is tapped.
 * @param onOpenLibraries opens the open-source libraries list.
 * @param onChooseIconPack opens the icon pack picker.
 * @param onChooseCity opens the city search for the weather location.
 * @param onChoosePhotoFolder opens the folder picker for the photo slideshow.
 * @param scrollTarget the section to scroll to once it has been laid out, or null to stay at the top.
 */
@Composable
private fun SettingsScreen(
    onBack: () -> Unit,
    onOpenLibraries: () -> Unit,
    onChooseIconPack: () -> Unit,
    onChooseCity: () -> Unit,
    onChoosePhotoFolder: () -> Unit,
    scrollTarget: SettingsTarget?,
) {
    val viewModel = settingsViewModel()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val detectedPlace by viewModel.detectedPlace.collectAsStateWithLifecycle()
    val accessGranted by viewModel.notificationAccessGranted.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // The user grants access on a system screen; check again when they come back.
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshNotificationAccess()
        onPauseOrDispose {}
    }
    val mayHaveRestrictedSettings = rememberMayHaveRestrictedSettings()
    val versionName = remember(context) { context.versionName() }
    val scrollState = rememberScrollState()
    var weatherTop by remember { mutableIntStateOf(-1) }
    var liveTilesTop by remember { mutableIntStateOf(-1) }
    LaunchedEffect(scrollTarget, weatherTop, liveTilesTop) {
        val top = when (scrollTarget) {
            SettingsTarget.Weather -> weatherTop
            SettingsTarget.LiveTiles -> liveTilesTop
            null -> -1
        }
        if (top >= 0) scrollState.animateScrollTo(top)
    }

    SettingsScaffold(
        title = stringResource(R.string.settings_screen_title),
        onBack = onBack,
        scrollState = scrollState,
    ) {
        SettingsSection(stringResource(R.string.settings_section_appearance)) {
            SingleChoiceSettingItem(
                title = stringResource(R.string.settings_theme),
                options = ThemeMode.entries,
                selected = settings.themeMode,
                onSelect = viewModel::setThemeMode,
                label = { stringResource(it.labelRes()) },
            )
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
                if (settings.startBlur) {
                    SwitchSettingItem(
                        title = stringResource(R.string.settings_glass_tiles),
                        supportingText = stringResource(R.string.settings_glass_tiles_summary),
                        checked = settings.glassTiles,
                        onCheckedChange = viewModel::setGlassTiles,
                    )
                }
            }
        }
        SettingsSection(stringResource(R.string.settings_section_tiles)) {
            SingleChoiceSettingItem(
                title = stringResource(R.string.settings_tile_spacing),
                options = TileSpacing.entries,
                selected = settings.tileSpacing,
                onSelect = viewModel::setTileSpacing,
                label = { stringResource(it.labelRes()) },
            )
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
                title = stringResource(R.string.settings_show_tile_labels),
                supportingText = stringResource(R.string.settings_show_tile_labels_summary),
                checked = settings.showTileLabels,
                onCheckedChange = viewModel::setShowTileLabels,
            )
        }
        SettingsSection(stringResource(R.string.settings_section_app_list)) {
            SwitchSettingItem(
                title = stringResource(R.string.settings_search_on_open),
                supportingText = stringResource(R.string.settings_search_on_open_summary),
                checked = settings.searchOnOpen,
                onCheckedChange = viewModel::setSearchOnOpen,
            )
            SwitchSettingItem(
                title = stringResource(R.string.settings_app_list_blur),
                supportingText = stringResource(R.string.settings_app_list_blur_summary),
                checked = settings.appListBlur,
                onCheckedChange = viewModel::setAppListBlur,
            )
        }
        SettingsSection(
            stringResource(R.string.settings_section_live_tiles),
            Modifier.onGloballyPositioned { liveTilesTop = it.positionInParent().y.roundToInt() },
        ) {
            SingleChoiceSettingItem(
                title = stringResource(R.string.settings_notifications),
                options = NotificationDisplay.entries,
                selected = settings.notificationDisplay,
                onSelect = viewModel::setNotificationDisplay,
                label = { stringResource(it.labelRes()) },
            )
            if (!accessGranted && (settings.notificationDisplay != NotificationDisplay.Off || settings.liveMedia)) {
                NavigationSettingItem(
                    title = stringResource(R.string.settings_notification_access),
                    supportingText = stringResource(R.string.settings_notification_access_summary),
                    trailingIcon = R.drawable.ic_settings_open_in_new,
                    onClick = { context.startActivitySafely(viewModel.notificationAccessIntent()) },
                )
                if (mayHaveRestrictedSettings) {
                    SettingsItem(
                        title = stringResource(R.string.restricted_settings_title),
                        belowContent = { RestrictedSettingsHint() },
                    )
                }
            }
            SwitchSettingItem(
                title = stringResource(R.string.settings_live_photos),
                supportingText = stringResource(R.string.settings_live_photos_summary),
                checked = settings.livePhotos,
                onCheckedChange = viewModel::setLivePhotos,
            )
            if (settings.livePhotos) {
                PhotoSourceSettingItem(
                    source = settings.photoSource,
                    onUseRecent = { viewModel.setPhotoSource(PhotoSource.Recent) },
                    onChooseFolder = onChoosePhotoFolder,
                )
            }
            SwitchSettingItem(
                title = stringResource(R.string.settings_live_media),
                supportingText = stringResource(R.string.settings_live_media_summary),
                checked = settings.liveMedia,
                onCheckedChange = viewModel::setLiveMedia,
            )
            SwitchSettingItem(
                title = stringResource(R.string.settings_live_weather),
                supportingText = stringResource(R.string.settings_live_weather_summary),
                checked = settings.liveWeather,
                onCheckedChange = viewModel::setLiveWeather,
            )
        }
        WeatherSettingsSection(
            location = settings.weatherLocation,
            detectedPlace = detectedPlace,
            unit = settings.temperatureUnit,
            onSetLocation = viewModel::setWeatherLocation,
            onSetUnit = viewModel::setTemperatureUnit,
            onChooseCity = onChooseCity,
            modifier = Modifier.onGloballyPositioned { weatherTop = it.positionInParent().y.roundToInt() },
        )
        SettingsSection(stringResource(R.string.settings_section_about)) {
            SettingsItem(title = stringResource(R.string.settings_version), supportingText = versionName)
            SettingsItem(
                title = stringResource(R.string.settings_license),
                supportingText = stringResource(R.string.settings_license_summary),
            )
            NavigationSettingItem(
                title = stringResource(R.string.settings_libraries),
                supportingText = stringResource(R.string.settings_libraries_summary),
                onClick = onOpenLibraries,
            )
            OpenMeteoCreditItem(onClick = { context.openUrl(SettingsLinks.OPEN_METEO) })
            NavigationSettingItem(
                title = stringResource(R.string.settings_source_code),
                supportingText = stringResource(R.string.settings_source_code_summary),
                trailingIcon = R.drawable.ic_settings_open_in_new,
                onClick = { context.openUrl(SettingsLinks.REPOSITORY) },
            )
            NavigationSettingItem(
                title = stringResource(R.string.settings_report_problem),
                // Shown so users can paste the versions into their report.
                supportingText = stringResource(R.string.settings_report_problem_summary, versionName, Build.VERSION.RELEASE),
                trailingIcon = R.drawable.ic_settings_open_in_new,
                onClick = { context.openUrl(SettingsLinks.NEW_ISSUE) },
            )
        }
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

/** Granularity of the wallpaper dim slider, in percent. */
private const val WALLPAPER_DIM_STEP_PERCENT = 5

/** Short name of this display in the "Notifications" choice. */
@StringRes
private fun NotificationDisplay.labelRes(): Int = when (this) {
    NotificationDisplay.Previews -> R.string.settings_notifications_previews
    NotificationDisplay.CountOnly -> R.string.settings_notifications_count_only
    NotificationDisplay.Off -> R.string.settings_notifications_off
}

/** Opens [url] in the user's browser. */
private fun Context.openUrl(url: String) {
    startActivitySafely(Intent(Intent.ACTION_VIEW, url.toUri()))
}

/** The app's version name as declared in the build, or an empty string if unavailable. */
@Suppress("DEPRECATION") // The flags overload needs API 33; the int overload works from API 31.
private fun Context.versionName(): String =
    runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull().orEmpty()
