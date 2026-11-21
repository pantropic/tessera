// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.ax4w.tessera.R
import me.ax4w.tessera.ui.startActivitySafely
import me.ax4w.tessera.ui.tesseraViewModel

/** External addresses linked from the About section. */
private object SettingsLinks {
    /** Required attribution target for Open-Meteo weather data (CC BY 4.0). */
    const val OPEN_METEO = "https://open-meteo.com/"

    /**
     * Public repository. Null until the GitLab project is published; the "Source code" entry
     * stays hidden until then so users never see a dead link.
     */
    val SOURCE_CODE: String? = null
}

/** Fraction (1/n) of the width a page travels while sliding between the two screens. */
private const val SLIDE_DIVISOR = 8

/**
 * Root of the settings UI: the main list, and the libraries list as a second screen that
 * slides in. Back from the libraries list returns to the main list; back from the main list
 * calls [onExit].
 *
 * @param onExit called when the user leaves settings.
 */
@Composable
fun SettingsApp(onExit: () -> Unit) {
    var showLibraries by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = showLibraries) { showLibraries = false }

    AnimatedContent(
        targetState = showLibraries,
        transitionSpec = {
            val direction = if (targetState) 1 else -1
            (slideInHorizontally { direction * it / SLIDE_DIVISOR } + fadeIn()) togetherWith
                (slideOutHorizontally { -direction * it / SLIDE_DIVISOR } + fadeOut())
        },
        label = "settings-page",
    ) { libraries ->
        if (libraries) {
            LibrariesScreen(onBack = { showLibraries = false })
        } else {
            SettingsScreen(onBack = onExit, onOpenLibraries = { showLibraries = true })
        }
    }
}

/**
 * The main settings list.
 *
 * @param onBack called when the back arrow is tapped.
 * @param onOpenLibraries opens the open-source libraries list.
 */
@Composable
private fun SettingsScreen(onBack: () -> Unit, onOpenLibraries: () -> Unit) {
    val viewModel = tesseraViewModel { SettingsViewModel(it.settingsRepository) }
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val versionName = remember(context) { context.versionName() }

    SettingsScaffold(title = stringResource(R.string.settings_screen_title), onBack = onBack) {
        SettingsSection(stringResource(R.string.settings_section_appearance)) {
            SingleChoiceSettingItem(
                title = stringResource(R.string.settings_theme),
                options = ThemeMode.entries,
                selected = settings.themeMode,
                onSelect = viewModel::setThemeMode,
                label = { stringResource(it.labelRes()) },
            )
        }
        SettingsSection(stringResource(R.string.settings_section_tiles)) {
            SwitchSettingItem(
                title = stringResource(R.string.settings_theme_all_icons),
                supportingText = stringResource(R.string.settings_theme_all_icons_summary),
                checked = settings.themeAllAppIcons,
                onCheckedChange = viewModel::setThemeAllAppIcons,
            )
            SwitchSettingItem(
                title = stringResource(R.string.settings_show_tile_labels),
                supportingText = stringResource(R.string.settings_show_tile_labels_summary),
                checked = settings.showTileLabels,
                onCheckedChange = viewModel::setShowTileLabels,
            )
        }
        SettingsSection(stringResource(R.string.settings_section_live_tiles)) {
            SwitchSettingItem(
                title = stringResource(R.string.settings_live_photos),
                supportingText = stringResource(R.string.settings_live_photos_summary),
                checked = settings.livePhotos,
                onCheckedChange = viewModel::setLivePhotos,
            )
            SwitchSettingItem(
                title = stringResource(R.string.settings_live_media),
                supportingText = stringResource(R.string.settings_live_media_summary),
                checked = settings.liveMedia,
                onCheckedChange = viewModel::setLiveMedia,
            )
        }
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
            NavigationSettingItem(
                title = stringResource(R.string.settings_open_meteo),
                supportingText = stringResource(R.string.settings_open_meteo_summary),
                trailingIcon = R.drawable.ic_settings_open_in_new,
                onClick = { context.openUrl(SettingsLinks.OPEN_METEO) },
            )
            SettingsLinks.SOURCE_CODE?.let { url ->
                NavigationSettingItem(
                    title = stringResource(R.string.settings_source_code),
                    supportingText = stringResource(R.string.settings_source_code_summary),
                    trailingIcon = R.drawable.ic_settings_open_in_new,
                    onClick = { context.openUrl(url) },
                )
            }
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

/** Opens [url] in the user's browser. */
private fun Context.openUrl(url: String) {
    startActivitySafely(Intent(Intent.ACTION_VIEW, url.toUri()))
}

/** The app's version name as declared in the build, or an empty string if unavailable. */
@Suppress("DEPRECATION") // The flags overload needs API 33; the int overload works from API 31.
private fun Context.versionName(): String =
    runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull().orEmpty()
