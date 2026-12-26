// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.ax4w.tessera.R

/**
 * The "Colors from music" page: the main switch, and while it is on, the way to grant
 * notification access (which reading covers needs) and the tile colors. The cover behind the tiles is the music
 * wallpaper's (Experimental), never the launcher's own.
 *
 * @param onBack called when the back arrow is tapped.
 */
@Composable
internal fun MusicColorSettingsScreen(onBack: () -> Unit) {
    val viewModel = settingsViewModel()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    SettingsTopicScreen(SettingsPage.MusicColors, onBack) {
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
        }
    }
}
