// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import me.ax4w.tessera.tiles.TileColors
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.TilePaint
import me.ax4w.tessera.tiles.colors
import me.ax4w.tessera.ui.appContainer

/** The background and content colors [tile] is drawn with. */
@Composable
internal fun tileColors(tile: StartTileUi): TileColors = when (val paint = tile.paint) {
    TilePaint.Theme -> tile.colorRole.colors()
    is TilePaint.Custom -> Color(paint.argb).let { TileColors(it, readableOn(it)) }
    TilePaint.AppColor -> appColors(tile)
}

/** Light theme: the app's color with a white glyph. Dark theme: a dark tile with the glyph in the app's color. */
@Composable
private fun appColors(tile: StartTileUi): TileColors {
    val app = (tile.tile.kind as? TileKind.App)?.app ?: return tile.colorRole.colors()
    val loader = appContainer().appRepository.icons
    val brand by produceState<Int?>(null, app) { value = loader.brandColor(app) }
    val color = brand?.let { Color(it) } ?: return tile.colorRole.colors()
    val scheme = MaterialTheme.colorScheme
    return if (scheme.surface.luminance() < DARK_SURFACE) {
        var glyph = color
        while (glyph.luminance() < MIN_GLYPH_LUMINANCE) glyph = lerp(glyph, Color.White, 0.15f)
        TileColors(scheme.surfaceContainerHigh, glyph)
    } else {
        TileColors(color, readableOn(color))
    }
}

private fun readableOn(background: Color): Color = if (background.luminance() > LIGHT_BACKGROUND) Color.Black else Color.White

private const val LIGHT_BACKGROUND = 0.5f
private const val DARK_SURFACE = 0.5f
private const val MIN_GLYPH_LUMINANCE = 0.25f
