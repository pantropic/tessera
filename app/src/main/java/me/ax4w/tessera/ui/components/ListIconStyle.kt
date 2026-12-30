// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import me.ax4w.tessera.apps.AppKey
import me.ax4w.tessera.settings.DEFAULT_CUSTOM_TILE_COLORS
import me.ax4w.tessera.settings.TileColorSource
import me.ax4w.tessera.ui.appContainer

/**
 * How the app list colors its icons.
 *
 * @property source where each icon's color comes from.
 * @property colors the user's own colors, repeated down the list.
 * @property solid whether icons sit on a filled circle of their color.
 * @property order each app's place in the list, which picks its own color.
 */
@Immutable
data class ListIconStyle(
    val source: TileColorSource = TileColorSource.Theme,
    val colors: List<Int> = DEFAULT_CUSTOM_TILE_COLORS,
    val solid: Boolean = false,
    val order: Map<AppKey, Int> = emptyMap(),
)

/** The app list's icon colors, set by the list for every row and grid cell in it. */
val LocalListIconStyle = compositionLocalOf { ListIconStyle() }

/** The icon of the app [key] as the app list draws it, following [LocalListIconStyle]. */
@Composable
fun ListAppIcon(key: AppKey, size: Dp, modifier: Modifier = Modifier) {
    val style = LocalListIconStyle.current
    val scheme = MaterialTheme.colorScheme
    if (style.source == TileColorSource.Theme && !style.solid) {
        AppIcon(key, tint = scheme.primary, size = size, modifier = modifier)
        return
    }
    val color = when (style.source) {
        TileColorSource.Theme -> scheme.primary

        TileColorSource.Custom -> Color(style.colors[(style.order[key] ?: 0).mod(style.colors.size)])

        TileColorSource.Apps -> {
            val loader = appContainer().appRepository.icons
            val brand by produceState(loader.cachedBrandColor(key), key) { value = loader.brandColor(key) }
            brand?.let { Color(it) } ?: scheme.primary
        }
    }
    if (style.solid) {
        Box(modifier.size(size).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
            AppIcon(key, tint = readableOn(color), size = size * GLYPH_SHARE, glyph = true)
        }
    } else {
        val dark = scheme.surface.luminance() < HALF
        AppIcon(key, tint = standingOut(color, dark), size = size, modifier = modifier, glyph = true)
    }
}

/** Black or white, whichever has more contrast on [background]. */
internal fun readableOn(background: Color): Color = if (background.luminance() > EQUAL_CONTRAST) Color.Black else Color.White

/** [color], lightened on a [dark] surface or darkened on a light one until it can be seen there. */
internal fun standingOut(color: Color, dark: Boolean): Color {
    var result = color
    while (if (dark) result.luminance() < DARKEST_GLYPH else result.luminance() > LIGHTEST_GLYPH) {
        result = lerp(result, if (dark) Color.White else Color.Black, STEP)
    }
    return result
}

private const val HALF = 0.5f

/** The luminance on which black and white have the same contrast. */
private const val EQUAL_CONTRAST = 0.179f
private const val DARKEST_GLYPH = 0.25f
private const val LIGHTEST_GLYPH = 0.45f
private const val STEP = 0.15f
private const val GLYPH_SHARE = 0.6f
