// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import me.ax4w.tessera.R

/**
 * The colors from music rows of the Colors page: the main switch, and while it is on, the way to grant
 * notification access (which reading covers needs) and the two parts it is made of.
 *
 * @param settings the current settings.
 */
@Composable
internal fun MusicColorSettingItems(settings: LauncherSettings) {
    val viewModel = settingsViewModel()
    SwitchSettingItem(
        title = stringResource(R.string.music_colors),
        supportingText = stringResource(R.string.music_colors_summary),
        checked = settings.musicColors,
        onCheckedChange = viewModel::setMusicColors,
    )
    if (settings.musicColors) {
        NotificationAccessItems(needed = true)
        SwitchSettingItem(
            title = stringResource(R.string.music_tile_colors),
            supportingText = stringResource(R.string.music_tile_colors_summary),
            checked = settings.musicTileColors,
            onCheckedChange = viewModel::setMusicTileColors,
        )
        SwitchSettingItem(
            title = stringResource(R.string.music_background),
            supportingText = stringResource(R.string.music_background_summary),
            checked = settings.musicBackground,
            onCheckedChange = viewModel::setMusicBackground,
        )
    }
}
