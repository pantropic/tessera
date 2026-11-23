// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.ax4w.tessera.R
import me.ax4w.tessera.notifications.RestrictedSettingsHint
import me.ax4w.tessera.notifications.rememberMayHaveRestrictedSettings
import me.ax4w.tessera.photos.PhotoSource
import me.ax4w.tessera.ui.startActivitySafely

/**
 * The Live tiles page: notification previews (with the way to grant access when they need it), the
 * photo slideshow and its source, now playing covers and the weather forecast faces.
 *
 * @param onBack called when the back arrow is tapped.
 * @param onChoosePhotoFolder opens the folder picker for the photo slideshow.
 */
@Composable
internal fun LiveTileSettingsScreen(onBack: () -> Unit, onChoosePhotoFolder: () -> Unit) {
    val viewModel = settingsViewModel()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val accessGranted by viewModel.notificationAccessGranted.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // The user grants access on a system screen; check again when they come back.
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshNotificationAccess()
        onPauseOrDispose {}
    }
    val mayHaveRestrictedSettings = rememberMayHaveRestrictedSettings()

    SettingsTopicScreen(SettingsPage.LiveTiles, onBack) {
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
}

/** Short name of this display in the "Notifications" choice. */
@StringRes
private fun NotificationDisplay.labelRes(): Int = when (this) {
    NotificationDisplay.Previews -> R.string.settings_notifications_previews
    NotificationDisplay.CountOnly -> R.string.settings_notifications_count_only
    NotificationDisplay.Off -> R.string.settings_notifications_off
}
