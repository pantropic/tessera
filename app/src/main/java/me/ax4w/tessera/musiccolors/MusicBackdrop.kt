// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.musiccolors

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.graphics.shapes.toPath
import java.util.concurrent.ConcurrentHashMap

/** Opacity of a glow pool at its center, a little see-through so pools melt into each other. */
private const val GLOW_CENTER_ALPHA = 0.9f

/** Opacity of a glow pool halfway out; it fades to nothing at its edge. */
private const val GLOW_MIDDLE_ALPHA = 0.4f

/** A pill's length and thickness, relative to its radius. */
private const val PILL_LENGTH = 2.2f
private const val PILL_THICKNESS = 1f

/**
 * The background made from the playing cover's colors, behind the start screen's tiles ([BackdropPlan]).
 * A new song's background fades over the last one, and it fades out when [look] goes away, showing what
 * is behind it again; a change that arrives as the launcher comes back on screen shows at once
 * ([rememberMusicLookFadeAllowed]). Drawn in its own layer, once per song: scrolling the tiles doesn't
 * redraw it.
 *
 * @param look the playing song's look, or null to show nothing.
 */
@Composable
internal fun MusicBackdrop(look: MusicLook?, modifier: Modifier = Modifier) {
    val dark = isSystemInDarkTheme()
    val mayFade = rememberMusicLookFadeAllowed()
    val fade = remember(look) { mayFade() }
    Crossfade(
        targetState = look,
        modifier = modifier,
        animationSpec = if (fade) tween(MUSIC_LOOK_FADE_MS) else snap(),
        label = "music background",
    ) { shown ->
        if (shown != null) {
            val colors = remember(shown, dark) { BackdropColors.of(shown.coverColors, dark) }
            Canvas(Modifier.fillMaxSize().graphicsLayer()) { drawBackdrop(shown.backdrop, colors) }
        }
    }
}

/** Draws [plan] in [colors]: the background color, then every item, back to front. */
private fun DrawScope.drawBackdrop(plan: BackdropPlan, colors: BackdropColors) {
    drawRect(Color(colors.background))
    for (item in plan.items) {
        val color = Color(colors.of(item))
        val center = Offset(item.x * size.width, item.y * size.height)
        val radius = item.radius * size.width
        when (item.shape) {
            BackdropShape.Glow -> drawCircle(
                brush = Brush.radialGradient(
                    0f to color.copy(alpha = GLOW_CENTER_ALPHA),
                    0.5f to color.copy(alpha = GLOW_MIDDLE_ALPHA),
                    1f to color.copy(alpha = 0f),
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
            )
            BackdropShape.Pill -> rotate(item.rotation, pivot = center) {
                val pill = Size(radius * PILL_LENGTH, radius * PILL_THICKNESS)
                drawRoundRect(
                    color = color,
                    topLeft = center - Offset(pill.width / 2, pill.height / 2),
                    size = pill,
                    cornerRadius = CornerRadius(pill.height / 2),
                )
            }
            else -> withTransform({
                rotate(item.rotation, pivot = center)
                translate(center.x - radius, center.y - radius)
                scale(radius * 2, radius * 2, pivot = Offset.Zero)
            }) {
                drawPath(unitPath(item.shape), color)
            }
        }
    }
}

/** Outlines of the Material shapes in the unit square, made once each. */
private val unitPaths = ConcurrentHashMap<BackdropShape, Path>()

/** [shape]'s outline in the unit square. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun unitPath(shape: BackdropShape): Path = unitPaths.getOrPut(shape) {
    val polygon = when (shape) {
        BackdropShape.Cookie4 -> MaterialShapes.Cookie4Sided
        BackdropShape.Cookie6 -> MaterialShapes.Cookie6Sided
        BackdropShape.Cookie9 -> MaterialShapes.Cookie9Sided
        BackdropShape.Cookie12 -> MaterialShapes.Cookie12Sided
        BackdropShape.Clover4 -> MaterialShapes.Clover4Leaf
        BackdropShape.Sunny -> MaterialShapes.Sunny
        BackdropShape.Flower -> MaterialShapes.Flower
        BackdropShape.Puffy -> MaterialShapes.Puffy
        BackdropShape.SoftBurst -> MaterialShapes.SoftBurst
        // Glow and Pill are drawn without a polygon; a circle keeps this total.
        BackdropShape.Circle, BackdropShape.Glow, BackdropShape.Pill -> MaterialShapes.Circle
    }
    polygon.toPath().asComposePath()
}
