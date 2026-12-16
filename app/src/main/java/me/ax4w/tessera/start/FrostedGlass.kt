// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

/** Opacity of the even milky veil over the whole surface. Kept low: in dark themes it also lightens behind light text. */
private const val VEIL_ALPHA = 0.12f

/** Opacity of the soft sheen at the very top, where light would fall on the glass. */
private const val SHEEN_ALPHA = 0.14f

/** How far down the sheen reaches before it is gone, as a fraction of the surface's height. */
private const val SHEEN_REACH = 0.55f

/** Width of the thin edge inside the outline. */
private val EDGE_WIDTH = 1.dp

/** Opacity of the edge at the top, where light would catch the glass. */
private const val EDGE_TOP_ALPHA = 0.4f

/** Opacity of the edge at the bottom; it fades down from the top. */
private const val EDGE_BOTTOM_ALPHA = 0.1f

/**
 * The light the frosted look ([frostedGlass]) is drawn in: the brightest neutral of the current theme,
 * the lowest surface in light themes and the text on surfaces in dark ones, so it lightens in both.
 */
@Composable
internal fun frostLight(): Color = MaterialTheme.colorScheme.let { listOf(it.surfaceContainerLowest, it.onSurface) }
    .maxBy(Color::luminance)

/**
 * Draws the frosted tile look ([me.ax4w.tessera.settings.TileSurface.Frosted]) over the surface's
 * see-through color and below its content, in [light] (see [frostLight]): an even milky veil, a soft sheen
 * fading down from the top, and a thin edge inside [shape] that is brightest at the top.
 *
 * There is no blur: apps can only blur a whole window's background, never the wallpaper behind one
 * shape. The veil and a slightly more opaque color hide the wallpaper's detail instead, and with the
 * "Blur wallpaper" setting on the glass is truly frosted. (A grain was tried and looked like dirt.)
 *
 * Everything is clipped to [shape], so it also works on a surface that isn't clipped itself.
 */
internal fun Modifier.frostedGlass(shape: Shape, light: Color): Modifier = drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    val clip = Path().apply { addOutline(outline) }
    val sheen = Brush.verticalGradient(
        listOf(light.copy(alpha = SHEEN_ALPHA), light.copy(alpha = 0f)),
        endY = size.height * SHEEN_REACH,
    )
    val edge = Brush.verticalGradient(listOf(light.copy(alpha = EDGE_TOP_ALPHA), light.copy(alpha = EDGE_BOTTOM_ALPHA)))
    // Centered on the outline, so the half inside the clip is EDGE_WIDTH wide.
    val edgeStroke = Stroke(width = 2 * EDGE_WIDTH.toPx())
    onDrawBehind {
        clipPath(clip) {
            drawRect(light, alpha = VEIL_ALPHA)
            drawRect(sheen)
            drawOutline(outline, edge, style = edgeStroke)
        }
    }
}
