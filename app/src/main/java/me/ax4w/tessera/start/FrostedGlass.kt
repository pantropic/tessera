// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.dp

/** Size of one grain cell; smoothed between cells, so the grain reads as soft speckles rather than pixels. */
private val GRAIN_CELL = 1.dp

/** Opacity of the grain at its strongest cells, in the surface's content color. */
private const val GRAIN_ALPHA = 0.12f

/** Width of the thin edge inside the outline. */
private val EDGE_WIDTH = 1.dp

/** Opacity of the edge at the top, where light would catch the glass. */
private const val EDGE_TOP_ALPHA = 0.32f

/** Opacity of the edge at the bottom; it fades down from the top. */
private const val EDGE_BOTTOM_ALPHA = 0.08f

/** The grain texture, made once for the whole launcher (a few kilobytes). */
private val GrainImage: ImageBitmap by lazy {
    Bitmap.createBitmap(frostGrainPixels(), GRAIN_SIDE, GRAIN_SIDE, Bitmap.Config.ARGB_8888).asImageBitmap()
}

/**
 * Draws the frosted tile look ([me.ax4w.tessera.settings.TileSurface.Frosted]) over the surface's
 * see-through color and below its content: a fine grain and a thin edge inside [shape] that is
 * brightest at the top, both in [tint], the color of the surface's content, so they follow the theme.
 *
 * There is no blur: apps can only blur a whole window's background, never the wallpaper behind one
 * shape. The grain and a slightly more opaque color hide the wallpaper's detail instead, and with the
 * "Blur wallpaper" setting on the glass is truly frosted.
 *
 * Everything is clipped to [shape], so it also works on a surface that isn't clipped itself.
 */
internal fun Modifier.frostedGlass(shape: Shape, tint: Color): Modifier = drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    val clip = Path().apply { addOutline(outline) }
    val cell = GRAIN_CELL.toPx()
    val grainShader = ImageShader(GrainImage, TileMode.Repeated, TileMode.Repeated).apply {
        setLocalMatrix(Matrix().apply { setScale(cell, cell) })
    }
    val grain = ShaderBrush(grainShader)
    val grainTint = ColorFilter.tint(tint, BlendMode.SrcIn)
    val edge = Brush.verticalGradient(listOf(tint.copy(alpha = EDGE_TOP_ALPHA), tint.copy(alpha = EDGE_BOTTOM_ALPHA)))
    // Centered on the outline, so the half inside the clip is EDGE_WIDTH wide.
    val edgeStroke = Stroke(width = 2 * EDGE_WIDTH.toPx())
    onDrawBehind {
        clipPath(clip) {
            drawRect(grain, alpha = GRAIN_ALPHA, colorFilter = grainTint)
            drawOutline(outline, edge, style = edgeStroke)
        }
    }
}
