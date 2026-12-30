// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.ax4w.tessera.R

/**
 * The Experimental page: features that lean on unofficial parts of Android, so they may do nothing on
 * some phones or stop working after a system update. All of them are off by default.
 *
 * @param onBack called when the back arrow is tapped.
 * @param onOpenLockScreenMusic called to open the "Music wallpaper" page.
 */
@Composable
internal fun ExperimentalSettingsScreen(onBack: () -> Unit, onOpenLockScreenMusic: () -> Unit) {
    val viewModel = settingsViewModel()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    SettingsTopicScreen(SettingsPage.Experimental, onBack, intro = stringResource(R.string.experimental_intro)) {
        SwitchSettingItem(
            title = stringResource(R.string.experimental_close_into_tiles),
            supportingText = stringResource(R.string.experimental_close_into_tiles_summary),
            checked = settings.closeAppsIntoTiles,
            onCheckedChange = viewModel::setCloseAppsIntoTiles,
        )
        LockScreenMusicItem(onOpen = onOpenLockScreenMusic)
        ExperimentalTileItems(settings, viewModel)
    }
}
