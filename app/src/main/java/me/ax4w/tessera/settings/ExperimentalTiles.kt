// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import me.ax4w.tessera.R
import me.ax4w.tessera.apps.ChatShortcut
import me.ax4w.tessera.apps.ShortcutKey
import me.ax4w.tessera.notifications.RestrictedSettingsHint
import me.ax4w.tessera.notifications.rememberMayHaveRestrictedSettings
import me.ax4w.tessera.stats.READ_STEPS
import me.ax4w.tessera.stats.hasStepsPermission
import me.ax4w.tessera.stats.hasUsageAccess
import me.ax4w.tessera.stats.stepsSupported
import me.ax4w.tessera.ui.PermissionOutcome
import me.ax4w.tessera.ui.appContainer
import me.ax4w.tessera.ui.components.FittedShortcutIcon
import me.ax4w.tessera.ui.openAppInfo
import me.ax4w.tessera.ui.rememberPermissionRequest
import me.ax4w.tessera.ui.startActivitySafely

/** The Experimental page's live tiles, which depend on what other apps and the phone hand out. */
@Composable
internal fun ExperimentalTileItems(settings: LauncherSettings, viewModel: SettingsViewModel) {
    SwitchSettingItem(
        title = stringResource(R.string.live_progress),
        supportingText = stringResource(R.string.live_progress_summary),
        checked = settings.liveProgress,
        onCheckedChange = viewModel::setLiveProgress,
    )
    SwitchSettingItem(
        title = stringResource(R.string.people_tiles),
        supportingText = stringResource(R.string.people_tiles_summary),
        checked = settings.peopleTiles,
        onCheckedChange = viewModel::setPeopleTiles,
    )
    if (settings.peopleTiles) AddChatItem(viewModel::addChat)
    NotificationAccessItems(needed = settings.liveProgress || settings.peopleTiles)
    SwitchSettingItem(
        title = stringResource(R.string.device_stats),
        supportingText = stringResource(R.string.device_stats_summary),
        checked = settings.deviceStats,
        onCheckedChange = viewModel::setDeviceStats,
    )
    SwitchSettingItem(
        title = stringResource(R.string.screen_time),
        supportingText = stringResource(R.string.screen_time_summary),
        checked = settings.screenTime,
        onCheckedChange = viewModel::setScreenTime,
    )
    if (settings.screenTime) UsageAccessItems()
    if (stepsSupported) {
        val context = LocalContext.current
        PermissionSwitchItem(
            title = stringResource(R.string.steps),
            supportingText = stringResource(R.string.steps_summary),
            permission = READ_STEPS,
            isGranted = { context.hasStepsPermission() },
            checked = settings.steps,
            onCheckedChange = viewModel::setSteps,
        )
    }
}

/**
 * A switch that needs [permission]: turning it on asks first, and it stays off if refused. If Android no
 * longer asks, the app's info screen opens, where it can be allowed. On without the permission (after a
 * restore, say), it shows as off.
 */
@Composable
internal fun PermissionSwitchItem(
    title: String,
    supportingText: String,
    permission: String,
    isGranted: () -> Boolean,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val currentIsGranted by rememberUpdatedState(isGranted)
    var granted by remember { mutableStateOf(currentIsGranted()) }
    LifecycleResumeEffect(permission) {
        granted = currentIsGranted()
        onPauseOrDispose {}
    }
    val request = rememberPermissionRequest(remember(permission) { arrayOf(permission) }) { outcome ->
        granted = currentIsGranted()
        when (outcome) {
            PermissionOutcome.Granted -> onCheckedChange(true)
            PermissionOutcome.Denied -> Unit
            PermissionOutcome.PermanentlyDenied -> context.openAppInfo()
        }
    }
    SwitchSettingItem(
        title = title,
        supportingText = supportingText,
        modifier = modifier,
        checked = checked && granted,
        onCheckedChange = { on -> if (on && !granted) request() else onCheckedChange(on) },
    )
}

/** The way to Android's usage access screen, while access is missing. */
@Composable
private fun UsageAccessItems() {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(context.hasUsageAccess()) }
    LifecycleResumeEffect(Unit) {
        granted = context.hasUsageAccess()
        onPauseOrDispose {}
    }
    val mayBeRestricted = rememberMayHaveRestrictedSettings()
    if (granted) return
    NavigationSettingItem(
        title = stringResource(R.string.usage_access),
        supportingText = stringResource(R.string.usage_access_summary),
        trailingIcon = R.drawable.ic_settings_open_in_new,
        onClick = { context.startActivitySafely(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) },
    )
    if (mayBeRestricted) {
        SettingsItem(title = stringResource(R.string.restricted_settings_title), belowContent = { RestrictedSettingsHint() })
    }
}

/** Opens the list of chats, to put one on the home screen. */
@Composable
private fun AddChatItem(onAdd: (ShortcutKey, String) -> Unit) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    val shortcuts = appContainer().appRepository.shortcuts
    NavigationSettingItem(
        title = stringResource(R.string.people_add),
        supportingText = stringResource(R.string.people_add_summary),
        onClick = { choosing = true },
    )
    if (choosing) {
        ChatPicker(
            onPick = { chat ->
                if (shortcuts.pin(chat.key)) onAdd(chat.key, chat.label)
                choosing = false
            },
            onDismiss = { choosing = false },
        )
    }
}

@Composable
private fun ChatPicker(onPick: (ChatShortcut) -> Unit, onDismiss: () -> Unit) {
    val container = appContainer()
    val chats by produceState<List<ChatShortcut>?>(null) {
        val known = container.notificationRepository.notifications.value
            .filterValues { app -> app.items.any { it.shortcutId != null } }.keys
        value = container.appRepository.shortcuts.chats(known)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.people_add)) },
        text = {
            if (chats?.isEmpty() == true) Text(stringResource(R.string.people_none))
            LazyColumn(Modifier.heightIn(max = 360.dp)) {
                items(chats.orEmpty(), key = { it.key.toString() }) { chat ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onPick(chat) }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        FittedShortcutIcon(chat.key, MaterialTheme.colorScheme.primary, Modifier.size(40.dp), followTheme = false)
                        Text(chat.label)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}
