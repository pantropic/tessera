// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import android.content.ActivityNotFoundException
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import me.ax4w.tessera.R
import me.ax4w.tessera.lockscreen.CoverScreens
import me.ax4w.tessera.lockscreen.LockScreenWallpaper
import me.ax4w.tessera.lockscreen.PictureFit
import me.ax4w.tessera.lockscreen.WallpaperPlaces
import me.ax4w.tessera.lockscreen.rememberWallpaperPlaces
import me.ax4w.tessera.ui.appContainer

/** Why the last try to set up the music wallpaper didn't work. */
private enum class LockScreenProblem { UnreadablePicture, NoPreview }

/**
 * The "Music wallpaper" row on the Experimental page: says whether and where it is set and leads to its own
 * page ([LockScreenMusicScreen]). Hidden before Android 14, which can't tell apart where a live wallpaper is set.
 *
 * @param onOpen called when the row is tapped.
 */
@Composable
internal fun LockScreenMusicItem(onOpen: () -> Unit) {
    if (!LockScreenWallpaper.supported) return
    val places = rememberWallpaperPlaces()
    NavigationSettingItem(
        title = stringResource(R.string.lock_screen_music),
        supportingText = places.nameRes()?.let { stringResource(R.string.lock_screen_music_summary_on, stringResource(it)) }
            ?: stringResource(R.string.lock_screen_music_summary),
        onClick = onOpen,
    )
}

/**
 * The "Music wallpaper" page: the picture shown while no music plays (picking one keeps a copy and, unless
 * Tessera's wallpaper is set already, opens the system's preview, where the user picks the lock screen, the home
 * screen or both), where it is set (touching it opens that preview again to add a screen, or on both screens the
 * system's wallpaper picker, as only another wallpaper takes a screen away), a way to turn it off (the system's
 * wallpaper picker: whether it is set is the system's to say, so there is no switch), notification access, which
 * the music needs, and whether the cover shows and where (Samsung's Now Bar sits at the bottom, most other phones
 * stack notifications from the top).
 *
 * @param onBack called when the back arrow is tapped.
 */
@Composable
internal fun LockScreenMusicScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val viewModel = settingsViewModel()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val pictures = appContainer().lockScreenPicture
    val scope = rememberCoroutineScope()
    val places = rememberWallpaperPlaces()
    var problem by remember { mutableStateOf<LockScreenProblem?>(null) }
    val pickPicture = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            problem = when {
                !pictures.keep(uri) -> LockScreenProblem.UnreadablePicture
                LockScreenWallpaper.isSet(context) || LockScreenWallpaper.isOnHome(context) -> null
                else -> openPreview(context)
            }
        }
    }
    val place = places.nameRes()
    SettingsScaffold(title = stringResource(R.string.lock_screen_music), onBack = onBack) {
        SettingsSection(title = null) {
            NavigationSettingItem(
                title = stringResource(R.string.lock_screen_picture),
                supportingText = stringResource(
                    when (problem) {
                        LockScreenProblem.UnreadablePicture -> R.string.lock_screen_music_unreadable
                        LockScreenProblem.NoPreview -> R.string.lock_screen_music_no_preview
                        null -> if (place != null) R.string.lock_screen_music_on else R.string.lock_screen_music_off
                    },
                ),
                onClick = { pickPicture.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            )
            if (place != null) {
                // The system's preview can add a screen but never take one away: it won't leave a screen without a
                // wallpaper. Going down to one screen means setting another wallpaper on the other.
                val onBoth = places.lock && places.home
                NavigationSettingItem(
                    title = stringResource(R.string.lock_screen_place),
                    supportingText = stringResource(
                        if (onBoth) R.string.lock_screen_place_both_summary else R.string.lock_screen_place_summary,
                        stringResource(place),
                    ),
                    onClick = {
                        if (onBoth) context.startActivity(LockScreenWallpaper.pickerIntent()) else problem = openPreview(context)
                    },
                )
                NavigationSettingItem(
                    title = stringResource(R.string.lock_screen_turn_off),
                    supportingText = stringResource(R.string.lock_screen_turn_off_summary),
                    onClick = { context.startActivity(LockScreenWallpaper.pickerIntent()) },
                )
            }
            NotificationAccessItems(needed = true)
            SingleChoiceSettingItem(
                title = stringResource(R.string.lock_screen_cover),
                supportingText = stringResource(R.string.lock_screen_cover_summary),
                options = CoverScreens.entries,
                selected = settings.lockScreenCover,
                onSelect = viewModel::setLockScreenCover,
                label = { stringResource(it.labelRes()) },
            )
            if (settings.lockScreenCover != CoverScreens.Off) {
                SliderSettingItem(
                    title = stringResource(R.string.lock_screen_cover_height),
                    value = settings.lockScreenCoverHeight,
                    valueRange = PictureFit.COVER_HEIGHTS,
                    step = PictureFit.COVER_HEIGHT_STEP,
                    valueLabel = { height ->
                        when (height) {
                            PictureFit.COVER_HEIGHTS.first -> stringResource(R.string.lock_screen_cover_height_top)
                            PictureFit.COVER_HEIGHTS.last -> stringResource(R.string.lock_screen_cover_height_bottom)
                            else -> stringResource(R.string.lock_screen_cover_height_value, height)
                        }
                    },
                    onValueChangeFinished = viewModel::setLockScreenCoverHeight,
                )
            }
        }
    }
}

/** The short name of this choice, for the segmented buttons. */
@StringRes
private fun CoverScreens.labelRes(): Int = when (this) {
    CoverScreens.Off -> R.string.lock_screen_cover_off
    CoverScreens.Lock -> R.string.lock_screen_cover_lock
    CoverScreens.Home -> R.string.lock_screen_cover_home
    CoverScreens.Both -> R.string.lock_screen_cover_both
}

/** The name of where the wallpaper is set, or null if it isn't. */
@StringRes
private fun WallpaperPlaces.nameRes(): Int? = when {
    lock && home -> R.string.lock_screen_place_both
    lock -> R.string.lock_screen_place_lock
    home -> R.string.lock_screen_place_home
    else -> null
}

/** Opens the system's preview of the wallpaper; the problem if this phone has none. */
private fun openPreview(context: Context): LockScreenProblem? = try {
    context.startActivity(LockScreenWallpaper.previewIntent(context))
    null
} catch (_: ActivityNotFoundException) {
    LockScreenProblem.NoPreview
}
