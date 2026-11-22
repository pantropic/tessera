// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
    // A change of icon settings (theme, pack) reloads every visible icon.
    val style by loader.style.collectAsState()
    val icons by produceState(initialValue = loader.cached(key, size.value), key, size, style) {
        value = loader.load(key, size.value)
    }
    return icons
}

/**
 * An app icon, drawn the way the user's icon settings say: a glyph tinted with [tint] or the
 * full-color icon. Shows nothing (but keeps its size) while loading.
 *
 * @param key the app.
 * @param size rendered width and height.
 * @param tint the color glyphs are drawn in; full-color icons ignore it.
 */
@Composable
fun AppIcon(
    key: AppKey,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
) {
    AppIconImage(key, size, modifier.size(size), tint)
}

/**
 * An app icon that fills the fixed size its parent gives it (a tile icon, whose size depends on
 * the tile), rendered at that size. See [AppIcon] for [tint].
 */
@Composable
fun FittedAppIcon(
    key: AppKey,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier) {
        AppIconImage(key, maxWidth, Modifier.fillMaxSize(), tint)
    }
}

/** Draws [key]'s icon at [size] into [modifier]'s bounds, with filtering. */
@Composable
private fun AppIconImage(key: AppKey, size: Dp, modifier: Modifier, tint: Color) {
    val icons = rememberAppIcons(key, size)
    if (icons == null) {
        Box(modifier)
    } else {
        Image(
            bitmap = icons.image,
            contentDescription = null,
            modifier = modifier,
            colorFilter = if (icons.tintable) ColorFilter.tint(tint) else null,
            filterQuality = FilterQuality.Medium,
        )
    }
}
