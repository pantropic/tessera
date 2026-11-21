// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import me.ax4w.tessera.apps.AppIcons
import me.ax4w.tessera.apps.AppKey
import me.ax4w.tessera.ui.appContainer

/** How an [AppIcon] is drawn. */
sealed interface AppIconStyle {

    /** The app's regular colored icon. */
    data object Full : AppIconStyle

    /**
     * The app's themed (monochrome) glyph tinted with [tint]. Falls back to [Full] for apps
     * that don't provide a monochrome layer.
     */
    data class Monochrome(val tint: Color) : AppIconStyle
}

/**
 * Loads an app's icons asynchronously, returning cached icons immediately when available.
 *
 * @return the icons, or null while loading or if the app can't be resolved.
 */
@Composable
fun rememberAppIcons(key: AppKey): AppIcons? {
    val loader = appContainer().appRepository.icons
    val icons by produceState(initialValue = loader.cached(key), key) {
        value = loader.load(key)
    }
    return icons
}

/**
 * An app icon in the given [style]. Shows nothing (but keeps its size) while loading.
 *
 * @param key the app.
 * @param size rendered width and height.
 * @param style full color or tinted monochrome.
 */
@Composable
fun AppIcon(
    key: AppKey,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    style: AppIconStyle = AppIconStyle.Full,
) {
    val icons = rememberAppIcons(key)
    val monochrome = icons?.monochrome.takeIf { style is AppIconStyle.Monochrome }
    when {
        icons == null -> Box(modifier.size(size))
        monochrome != null -> Image(
            bitmap = monochrome,
            contentDescription = null,
            modifier = modifier.size(size),
            colorFilter = ColorFilter.tint((style as AppIconStyle.Monochrome).tint),
        )
        else -> Image(bitmap = icons.full, contentDescription = null, modifier = modifier.size(size))
    }
}
