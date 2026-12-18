// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import android.content.ActivityNotFoundException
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
 * "Music on the lock screen" (Experimental): touching it picks the lock screen picture with the system's photo
 * picker (no permission), keeps a copy and, unless Tessera is the lock screen wallpaper already, opens the
 * system's preview to set it there. While it is set, the cover can be hidden or moved up and down (Samsung's
 * Now Bar sits at the bottom, most other phones stack notifications from the top). Whether it is set is the system's to say, read again whenever the page
 * comes back, so there is no switch: it is turned off by setting another lock screen wallpaper. Hidden before
 * Android 14, which can't give the lock screen a live wallpaper of its own.
 */
@Composable
internal fun LockScreenMusicItem() {
    if (!LockScreenWallpaper.supported) return
    val context = LocalContext.current
    val pictures = appContainer().lockScreenPicture
    val scope = rememberCoroutineScope()
    var isSet by remember { mutableStateOf(LockScreenWallpaper.isSet(context)) }
    var problem by remember { mutableStateOf<LockScreenProblem?>(null) }
    LifecycleResumeEffect(context) {
        isSet = LockScreenWallpaper.isSet(context)
        onPauseOrDispose {}
    }
    val pickPicture = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            problem = when {
                !pictures.keep(uri) -> LockScreenProblem.UnreadablePicture
                isSet -> null
                else -> try {
                    context.startActivity(LockScreenWallpaper.previewIntent(context))
                    null
                } catch (_: ActivityNotFoundException) {
                    LockScreenProblem.NoPreview
                }
            }
        }
    }
    NavigationSettingItem(
        title = stringResource(R.string.lock_screen_music),
        supportingText = stringResource(
            when (problem) {
                LockScreenProblem.UnreadablePicture -> R.string.lock_screen_music_unreadable
                LockScreenProblem.NoPreview -> R.string.lock_screen_music_no_preview
                null -> if (isSet) R.string.lock_screen_music_on else R.string.lock_screen_music_off
            },
        ),
        onClick = { pickPicture.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
    )
    if (isSet) {
        val viewModel = settingsViewModel()
        val settings by viewModel.settings.collectAsStateWithLifecycle()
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
    NotificationAccessItems(needed = isSet)
}
