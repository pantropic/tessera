// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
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
     * The app's themed (monochrome) glyph tinted with [tint].
     *
     * @property useGenerated for apps without their own glyph, use the silhouette Tessera
     *   generated instead; when false (or no silhouette exists) such apps fall back to [Full].
     */
    data class Monochrome(val tint: Color, val useGenerated: Boolean = true) : AppIconStyle
}

/**
 * Loads an app's icons asynchronously, returning cached icons immediately when available.
 *
 * @param size the size the icons will be drawn at; they are rendered at least that large, so the
 *   result stays sharp on dense screens.
 * @return the icons, or null while loading or if the app can't be resolved.
 */
@Composable
fun rememberAppIcons(key: AppKey, size: Dp): AppIcons? {
    val loader = appContainer().appRepository.icons
    val icons by produceState(initialValue = loader.cached(key, size.value), key, size) {
        value = loader.load(key, size.value)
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
    AppIconImage(key, size, modifier.size(size), style)
}

/**
 * An app icon that fills the fixed size its parent gives it (a tile icon, whose size depends on
 * the tile), rendered at that size.
 */
@Composable
fun FittedAppIcon(
    key: AppKey,
    modifier: Modifier = Modifier,
    style: AppIconStyle = AppIconStyle.Full,
) {
    BoxWithConstraints(modifier) {
        AppIconImage(key, maxWidth, Modifier.fillMaxSize(), style)
    }
}

/** Draws [key]'s icon in [style] at [size] into [modifier]'s bounds, with filtering. */
@Composable
private fun AppIconImage(key: AppKey, size: Dp, modifier: Modifier, style: AppIconStyle) {
    val icons = rememberAppIcons(key, size)
    val mono = style as? AppIconStyle.Monochrome
    val glyph = mono?.let { icons?.monochrome ?: icons?.generatedMonochrome?.takeIf { mono.useGenerated } }
    when {
        icons == null -> Box(modifier)
        mono != null && glyph != null -> Image(
            bitmap = glyph,
            contentDescription = null,
            modifier = modifier,
            colorFilter = ColorFilter.tint(mono.tint),
            filterQuality = FilterQuality.Medium,
        )
        else -> Image(
            bitmap = icons.full,
            contentDescription = null,
            modifier = modifier,
            filterQuality = FilterQuality.Medium,
        )
    }
}
