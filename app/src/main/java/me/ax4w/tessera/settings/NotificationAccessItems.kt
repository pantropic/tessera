// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.ax4w.tessera.R
import me.ax4w.tessera.notifications.RestrictedSettingsHint
import me.ax4w.tessera.notifications.rememberMayHaveRestrictedSettings
import me.ax4w.tessera.ui.startActivitySafely

/**
 * The row that leads to the system's notification access screen, plus the hint for systems that block it
 * for sideloaded apps; shown only while access is [needed] by a choice on the page and not granted yet.
 * Access is checked again whenever the page comes back, as the user grants it on a system screen.
 *
 * @param needed whether something switched on on this page needs notification access.
 */
@Composable
internal fun NotificationAccessItems(needed: Boolean) {
    val viewModel = settingsViewModel()
    val granted by viewModel.notificationAccessGranted.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshNotificationAccess()
        onPauseOrDispose {}
    }
    val mayHaveRestrictedSettings = rememberMayHaveRestrictedSettings()
    if (!needed || granted) return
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
