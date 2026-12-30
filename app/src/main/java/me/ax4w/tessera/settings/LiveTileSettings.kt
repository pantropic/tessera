// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import android.Manifest
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.ax4w.tessera.R
import me.ax4w.tessera.calendar.hasCalendarPermission
import me.ax4w.tessera.photos.PhotoSource

/**
 * The Live tiles page: the photo slideshow and its source, now playing covers (with the way to grant
 * notification access when they need it) and the weather forecast faces.
 *
 * @param onBack called when the back arrow is tapped.
 * @param onChoosePhotoFolder opens the folder picker for the photo slideshow.
 */
@Composable
internal fun LiveTileSettingsScreen(onBack: () -> Unit, onChoosePhotoFolder: () -> Unit) {
    val viewModel = settingsViewModel()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    SettingsTopicScreen(SettingsPage.LiveTiles, onBack) {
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
        if (settings.liveMedia) {
            SwitchSettingItem(
                title = stringResource(R.string.media_buttons),
                supportingText = stringResource(R.string.media_buttons_summary),
                checked = settings.mediaButtons,
                onCheckedChange = viewModel::setMediaButtons,
            )
        }
        NotificationAccessItems(needed = settings.liveMedia)
        val context = LocalContext.current
        PermissionSwitchItem(
            title = stringResource(R.string.live_calendar),
            supportingText = stringResource(R.string.live_calendar_summary),
            permission = Manifest.permission.READ_CALENDAR,
            isGranted = { context.hasCalendarPermission() },
            checked = settings.liveCalendar,
            onCheckedChange = viewModel::setLiveCalendar,
        )
        SwitchSettingItem(
            title = stringResource(R.string.settings_live_weather),
            supportingText = stringResource(R.string.settings_live_weather_summary),
            checked = settings.liveWeather,
            onCheckedChange = viewModel::setLiveWeather,
        )
    }
}

/**
 * The Notifications page: what app tiles show of their notifications, the way to grant access when that needs
 * it, and where the count sits.
 *
 * @param onBack called when the back arrow is tapped.
 */
@Composable
internal fun NotificationSettingsScreen(onBack: () -> Unit) {
    val viewModel = settingsViewModel()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    SettingsTopicScreen(SettingsPage.Notifications, onBack) {
        SingleChoiceSettingItem(
            title = stringResource(R.string.settings_notifications),
            supportingText = stringResource(R.string.settings_notifications_summary),
            options = NotificationDisplay.entries,
            selected = settings.notificationDisplay,
            onSelect = viewModel::setNotificationDisplay,
            label = { stringResource(it.labelRes()) },
        )
        if (settings.notificationDisplay == NotificationDisplay.Previews) {
            SwitchSettingItem(
                title = stringResource(R.string.sender_photos),
                supportingText = stringResource(R.string.sender_photos_summary),
                checked = settings.senderPhotos,
                onCheckedChange = viewModel::setSenderPhotos,
            )
            SwitchSettingItem(
                title = stringResource(R.string.message_lists),
                supportingText = stringResource(R.string.message_lists_summary),
                checked = settings.messageLists,
                onCheckedChange = viewModel::setMessageLists,
            )
            SwitchSettingItem(
                title = stringResource(R.string.notification_pictures),
                supportingText = stringResource(R.string.notification_pictures_summary),
                checked = settings.notificationPictures,
                onCheckedChange = viewModel::setNotificationPictures,
            )
        }
        if (settings.notificationDisplay != NotificationDisplay.Off) {
            val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
            SingleChoiceSettingItem(
                title = stringResource(R.string.settings_badge_position),
                options = BadgeCorner.entries,
                selected = settings.badgeCorner,
                onSelect = viewModel::setBadgeCorner,
                label = { stringResource(it.labelRes(rtl)) },
                glyph = { BadgePreview(it, rtl) },
            )
        }
        NotificationAccessItems(needed = settings.notificationDisplay != NotificationDisplay.Off)
    }
}

/** Short name of this display in the "Notifications on tiles" choice. */
@StringRes
private fun NotificationDisplay.labelRes(): Int = when (this) {
    NotificationDisplay.Previews -> R.string.settings_notifications_previews
    NotificationDisplay.CountOnly -> R.string.settings_notifications_count_only
    NotificationDisplay.Off -> R.string.settings_notifications_off
}

/** Name the physical corner shown in the preview, including for screen readers. */
@StringRes
private fun BadgeCorner.labelRes(rtl: Boolean): Int = when {
    bottom && isRight(rtl) -> R.string.settings_badge_bottom_right
    bottom -> R.string.settings_badge_bottom_left
    isRight(rtl) -> R.string.settings_badge_top_right
    else -> R.string.settings_badge_top_left
}

/** A miniature tile with the count dot on the chosen corner. */
@Composable
private fun BadgePreview(corner: BadgeCorner, rtl: Boolean) {
    val tile = MaterialTheme.colorScheme.onSurfaceVariant
    val badge = MaterialTheme.colorScheme.error
    Canvas(Modifier.size(24.dp)) {
        drawRoundRect(tile, Offset(4.dp.toPx(), 4.dp.toPx()), Size(16.dp.toPx(), 16.dp.toPx()), CornerRadius(4.dp.toPx()))
        val x = if (corner.isRight(rtl)) 19.dp else 5.dp
        val y = if (corner.bottom) 19.dp else 5.dp
        drawCircle(badge, 4.dp.toPx(), Offset(x.toPx(), y.toPx()))
    }
}
