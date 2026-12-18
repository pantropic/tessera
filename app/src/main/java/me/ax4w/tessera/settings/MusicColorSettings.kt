// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import me.ax4w.tessera.R
import me.ax4w.tessera.lockscreen.rememberWallpaperPlaces

/**
 * The colors from music rows of the Colors page: the main switch, and while it is on, the way to grant
 * notification access (which reading covers needs) and the two parts it is made of. The background part is
 * left to the music wallpaper (Experimental) while that is on the home screen.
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
        // The music wallpaper on the home screen shows the music itself; the stored choice is kept for later.
        val byWallpaper = rememberWallpaperPlaces().showsMusicBehindTiles(settings.backgroundMode)
        SwitchSettingItem(
            title = stringResource(R.string.music_background),
            supportingText = stringResource(if (byWallpaper) R.string.music_background_by_wallpaper else R.string.music_background_summary),
            checked = settings.musicBackground && !byWallpaper,
            onCheckedChange = viewModel::setMusicBackground,
            enabled = !byWallpaper,
        )
    }
}
