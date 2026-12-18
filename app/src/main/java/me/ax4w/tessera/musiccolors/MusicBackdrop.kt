// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.musiccolors

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity

/**
 * The playing cover behind the start screen's tiles, blurred and filling the screen, the same look as the music
 * wallpaper's ([CoverBlur]). A new song's fades over the last one, and it fades out when [playing] goes away,
 * showing what is behind it again; a change that arrives as the launcher comes back on screen shows at once
 * ([rememberMusicLookFadeAllowed]). The blur sits in its own layer, worked out once per song: scrolling the
 * tiles doesn't redraw it.
 *
 * @param playing the playing song with its cover, or null to show nothing.
 */
@Composable
internal fun MusicBackdrop(playing: PlayingLook?, modifier: Modifier = Modifier) {
    val mayFade = rememberMusicLookFadeAllowed()
    val fade = remember(playing) { mayFade() }
    Crossfade(
        targetState = playing,
        modifier = modifier,
        animationSpec = if (fade) tween(MUSIC_LOOK_FADE_MS) else snap(),
        label = "music background",
    ) { shown ->
        if (shown != null) BlurredCover(shown)
    }
}

/** [playing]'s cover filling the screen, blurred, under the top and bottom shade. */
@Composable
private fun BlurredCover(playing: PlayingLook) {
    val image = remember(playing.cover) { playing.cover.asImageBitmap() }
    val shade = remember {
        Brush.verticalGradient(*CoverBlur.SHADE_STOPS.zip(CoverBlur.SHADE_COLORS.map(::Color)).toTypedArray())
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val shortSide = with(LocalDensity.current) { minOf(maxWidth, maxHeight).toPx() }
        val effect = remember(shortSide) { CoverBlur.effect(shortSide).asComposeRenderEffect() }
        Image(
            bitmap = image,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                renderEffect = effect
                clip = true
            },
        )
        Box(Modifier.fillMaxSize().background(shade))
    }
}
