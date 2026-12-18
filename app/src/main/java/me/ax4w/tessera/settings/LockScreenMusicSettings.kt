// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import android.content.ActivityNotFoundException
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import me.ax4w.tessera.R
import me.ax4w.tessera.lockscreen.LockScreenWallpaper
import me.ax4w.tessera.lockscreen.PictureFit
import me.ax4w.tessera.ui.appContainer

/** Why the last try to set up the lock screen didn't work. */
private enum class LockScreenProblem { UnreadablePicture, NoPreview }

/**
 * The "Music on the lock screen" row on the Experimental page: says whether it is on and leads to its own page
 * ([LockScreenMusicScreen]). Hidden before Android 14, which can't give the lock screen a live wallpaper of
 * its own.
 *
 * @param onOpen called when the row is tapped.
 */
@Composable
internal fun LockScreenMusicItem(onOpen: () -> Unit) {
    if (!LockScreenWallpaper.supported) return
    val isSet = rememberLockScreenIsSet()
    NavigationSettingItem(
        title = stringResource(R.string.lock_screen_music),
        supportingText = stringResource(if (isSet) R.string.lock_screen_music_summary_on else R.string.lock_screen_music_summary),
        onClick = onOpen,
    )
}

/**
 * The "Music on the lock screen" page: the picture (picking one keeps a copy and, unless Tessera is the lock
 * screen wallpaper already, opens the system's preview to set it there), whether the cover shows and where
 * (Samsung's Now Bar sits at the bottom, most other phones stack notifications from the top), and notification
 * access, which the music needs. Whether it is on is the system's to say, read again whenever the page comes
 * back, so there is no switch: it is turned off by setting another lock screen wallpaper.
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
    val isSet = rememberLockScreenIsSet()
    var problem by remember { mutableStateOf<LockScreenProblem?>(null) }
    val pickPicture = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            problem = when {
                !pictures.keep(uri) -> LockScreenProblem.UnreadablePicture
                LockScreenWallpaper.isSet(context) -> null
                else -> openPreview(context)
            }
        }
    }
    SettingsScaffold(title = stringResource(R.string.lock_screen_music), onBack = onBack) {
        SettingsSection(title = null) {
            NavigationSettingItem(
                title = stringResource(R.string.lock_screen_picture),
                supportingText = stringResource(
                    when (problem) {
                        LockScreenProblem.UnreadablePicture -> R.string.lock_screen_music_unreadable
                        LockScreenProblem.NoPreview -> R.string.lock_screen_music_no_preview
                        null -> if (isSet) R.string.lock_screen_music_on else R.string.lock_screen_music_off
                    },
                ),
                onClick = { pickPicture.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            )
            NotificationAccessItems(needed = true)
            SwitchSettingItem(
                title = stringResource(R.string.lock_screen_cover),
                supportingText = stringResource(R.string.lock_screen_cover_summary),
                checked = settings.lockScreenCover,
                onCheckedChange = viewModel::setLockScreenCover,
            )
            if (settings.lockScreenCover) {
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

/** Whether Tessera is the lock screen wallpaper, read again whenever the screen comes back (set on a system screen). */
@Composable
private fun rememberLockScreenIsSet(): Boolean {
    val context = LocalContext.current
    var isSet by remember { mutableStateOf(LockScreenWallpaper.isSet(context)) }
    LifecycleResumeEffect(context) {
        isSet = LockScreenWallpaper.isSet(context)
        onPauseOrDispose {}
    }
    return isSet
}

/** Opens the system's preview of the wallpaper; the problem if this phone has none. */
private fun openPreview(context: Context): LockScreenProblem? = try {
    context.startActivity(LockScreenWallpaper.previewIntent(context))
    null
} catch (_: ActivityNotFoundException) {
    LockScreenProblem.NoPreview
}
