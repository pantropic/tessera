// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.musiccolors

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer

/** Opacity of a glow pool at its center, a little see-through so pools melt into each other. */
private const val GLOW_CENTER_ALPHA = 0.9f

/** Opacity of a glow pool halfway out; it fades to nothing at its edge. */
private const val GLOW_MIDDLE_ALPHA = 0.4f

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

/** Draws [plan] in [colors]: the background color, then every pool, back to front. */
internal fun DrawScope.drawBackdrop(plan: BackdropPlan, colors: BackdropColors) {
    drawRect(Color(colors.background))
    for (pool in plan.pools) {
        val color = Color(colors.of(pool))
        val center = Offset(pool.x * size.width, pool.y * size.height)
        val radius = pool.radius * size.width
        drawCircle(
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
    }
}
