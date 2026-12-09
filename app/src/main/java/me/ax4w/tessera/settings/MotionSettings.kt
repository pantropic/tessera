// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import me.ax4w.tessera.R
import me.ax4w.tessera.motion.ExpressiveEffect
import me.ax4w.tessera.motion.ExpressiveMotion
import me.ax4w.tessera.motion.MotionIntensity
import me.ax4w.tessera.motion.OPEN_APPS_DELAY_RANGE_MS
import me.ax4w.tessera.motion.OPEN_APPS_DELAY_STEP_MS
import me.ax4w.tessera.motion.WaveOrigin
import me.ax4w.tessera.motion.pop

/**
 * The expressive motion rows of the Appearance page: the switch, and while it is on, the row that
 * leads to the page where bounciness and effects are chosen ([MotionSettingsScreen]).
 *
 * @param motion the current choice.
 * @param onCustomize opens the expressive motion page.
 */
@Composable
internal fun ExpressiveMotionSettingItems(motion: ExpressiveMotion, onCustomize: () -> Unit) {
    val viewModel = settingsViewModel()
    SwitchSettingItem(
        title = stringResource(R.string.motion_expressive),
        supportingText = stringResource(R.string.motion_expressive_summary),
        checked = motion.enabled,
        onCheckedChange = viewModel::setExpressiveMotion,
    )
    if (motion.enabled) {
        NavigationSettingItem(
            title = stringResource(R.string.motion_customize),
            supportingText = pluralStringResource(
                R.plurals.motion_customize_summary,
                motion.activeCount,
                stringResource(motion.intensity.labelRes()),
                motion.activeCount,
            ),
            onClick = onCustomize,
        )
    }
}

/**
 * The expressive motion page: a preview that bounces with the chosen intensity, one slider for how
 * bouncy every effect is, and a switch per effect. While "Opening apps" is on, a slider under it sets how
 * long a launch waits for the tiles, in fixed steps; while it or "Unlock and return home" is on, a choice
 * under it sets where the tiles' wave starts.
 *
 * @param onBack called when the back arrow is tapped.
 */
@Composable
internal fun MotionSettingsScreen(onBack: () -> Unit) {
    val viewModel = settingsViewModel()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val motion = settings.expressiveMotion
    SettingsScaffold(title = stringResource(R.string.motion_page_title), onBack = onBack) {
        SettingsSection(title = null) {
            MotionPreview(motion.intensity)
            SliderSettingItem(
                title = stringResource(R.string.motion_bounciness),
                value = motion.intensity.ordinal,
                valueRange = 0..MotionIntensity.entries.lastIndex,
                step = 1,
                valueLabel = { stringResource(MotionIntensity.atIndex(it).labelRes()) },
                onValueChangeFinished = { viewModel.setMotionIntensity(MotionIntensity.atIndex(it)) },
            )
        }
        SettingsSection(title = stringResource(R.string.motion_effects)) {
            for (effect in ExpressiveEffect.entries) {
                SwitchSettingItem(
                    title = stringResource(effect.titleRes()),
                    supportingText = stringResource(effect.summaryRes()),
                    checked = motion.isOn(effect),
                    onCheckedChange = { viewModel.setExpressiveEffect(effect, it) },
                )
                if (effect == ExpressiveEffect.OpenApps && motion.isOn(effect)) {
                    SliderSettingItem(
                        title = stringResource(R.string.motion_open_apps_delay),
                        value = motion.openAppsDelayMillis,
                        valueRange = OPEN_APPS_DELAY_RANGE_MS,
                        step = OPEN_APPS_DELAY_STEP_MS,
                        valueLabel = { stringResource(R.string.motion_open_apps_delay_value, it / 1000f) },
                        onValueChangeFinished = viewModel::setOpenAppsDelay,
                    )
                }
                // Both tile waves start from the same place; the choice follows the two effects it shapes.
                if (effect == ExpressiveEffect.OpenApps && (motion.isOn(effect) || motion.isOn(ExpressiveEffect.HomeEntrance))) {
                    SingleChoiceSettingItem(
                        title = stringResource(R.string.motion_wave_origin),
                        supportingText = stringResource(motion.waveOrigin.summaryRes()),
                        options = WaveOrigin.entries,
                        selected = motion.waveOrigin,
                        onSelect = viewModel::setWaveOrigin,
                        label = { stringResource(it.labelRes(LocalLayoutDirection.current)) },
                        stacked = true,
                    )
                }
            }
        }
    }
}

/** Side of the preview shape. */
private val PreviewSize = 72.dp

/** Corner radius of the preview shape, like a small tile's. */
private val PreviewCornerRadius = 24.dp

/**
 * A tile-like shape that pops with [intensity]'s spring whenever the intensity changes and when it is
 * tapped, so the slider's positions can be felt before leaving settings.
 */
@Composable
private fun MotionPreview(intensity: MotionIntensity) {
    val scale = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val description = stringResource(R.string.motion_preview_description)
    LaunchedEffect(intensity) { scale.pop(intensity) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.motion_preview_hint)) {
                scope.launch { scale.pop(intensity) }
            }
            .semantics { contentDescription = description }
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            Modifier
                .size(PreviewSize)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                }
                .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(PreviewCornerRadius)),
        )
        Text(
            text = stringResource(R.string.motion_preview_hint),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Short name of this intensity, shown beside the "Bounciness" slider. */
@StringRes
internal fun MotionIntensity.labelRes(): Int = when (this) {
    MotionIntensity.Gentle -> R.string.motion_intensity_gentle
    MotionIntensity.Lively -> R.string.motion_intensity_lively
    MotionIntensity.Bouncy -> R.string.motion_intensity_bouncy
    MotionIntensity.Wild -> R.string.motion_intensity_wild
}

/**
 * Short name of this wave origin. The grid's start and end follow [direction], so the corners are named
 * by the side they are on screen.
 */
@StringRes
private fun WaveOrigin.labelRes(direction: LayoutDirection): Int {
    val rtl = direction == LayoutDirection.Rtl
    return when (this) {
        WaveOrigin.Tile -> R.string.motion_wave_origin_tile
        WaveOrigin.Center -> R.string.motion_wave_origin_center
        WaveOrigin.TopStart -> if (rtl) R.string.motion_wave_origin_top_right else R.string.motion_wave_origin_top_left
        WaveOrigin.TopEnd -> if (rtl) R.string.motion_wave_origin_top_left else R.string.motion_wave_origin_top_right
        WaveOrigin.BottomStart -> if (rtl) R.string.motion_wave_origin_bottom_right else R.string.motion_wave_origin_bottom_left
        WaveOrigin.BottomEnd -> if (rtl) R.string.motion_wave_origin_bottom_left else R.string.motion_wave_origin_bottom_right
    }
}

/** What the tiles do with this wave origin, under the choice. */
@StringRes
private fun WaveOrigin.summaryRes(): Int = when (this) {
    WaveOrigin.Tile -> R.string.motion_wave_origin_tile_summary
    WaveOrigin.Center -> R.string.motion_wave_origin_center_summary
    WaveOrigin.TopStart, WaveOrigin.TopEnd, WaveOrigin.BottomStart, WaveOrigin.BottomEnd -> R.string.motion_wave_origin_corner_summary
}

/** Title of this effect's switch. */
@StringRes
private fun ExpressiveEffect.titleRes(): Int = when (this) {
    ExpressiveEffect.LiveTiles -> R.string.motion_effect_live_tiles
    ExpressiveEffect.Folders -> R.string.motion_effect_folders
    ExpressiveEffect.PullToSearch -> R.string.motion_effect_pull_to_search
    ExpressiveEffect.Tiles -> R.string.motion_effect_tiles
    ExpressiveEffect.HomeEntrance -> R.string.motion_effect_home_entrance
    ExpressiveEffect.OpenApps -> R.string.motion_effect_open_apps
    ExpressiveEffect.LetterSlider -> R.string.motion_effect_letter_slider
}

/** What this effect does, under its switch. */
@StringRes
private fun ExpressiveEffect.summaryRes(): Int = when (this) {
    ExpressiveEffect.LiveTiles -> R.string.motion_effect_live_tiles_summary
    ExpressiveEffect.Folders -> R.string.motion_effect_folders_summary
    ExpressiveEffect.PullToSearch -> R.string.motion_effect_pull_to_search_summary
    ExpressiveEffect.Tiles -> R.string.motion_effect_tiles_summary
    ExpressiveEffect.HomeEntrance -> R.string.motion_effect_home_entrance_summary
    ExpressiveEffect.OpenApps -> R.string.motion_effect_open_apps_summary
    ExpressiveEffect.LetterSlider -> R.string.motion_effect_letter_slider_summary
}
