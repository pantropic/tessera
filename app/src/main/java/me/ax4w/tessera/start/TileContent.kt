// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import kotlin.math.min
import kotlin.math.roundToInt
import me.ax4w.tessera.R
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.TileSize
import me.ax4w.tessera.ui.components.AppIcon
import me.ax4w.tessera.ui.components.AppIconStyle

/**
 * Icon and name of one of Tessera's own tiles, shown until its live content exists.
 *
 * @property icon placeholder glyph.
 * @property label tile name, also its accessibility label.
 */
private data class SpecialTileInfo(@param:DrawableRes val icon: Int, @param:StringRes val label: Int)

/** Placeholder icon and name for Tessera's own tile kinds; null for app tiles. */
private fun TileKind.specialInfo(): SpecialTileInfo? = when (this) {
    is TileKind.App -> null
    TileKind.Clock -> SpecialTileInfo(R.drawable.ic_tile_clock, R.string.start_tile_clock)
    TileKind.Photos -> SpecialTileInfo(R.drawable.ic_tile_photos, R.string.start_tile_photos)
    TileKind.Music -> SpecialTileInfo(R.drawable.ic_tile_music, R.string.start_tile_music)
    TileKind.Weather -> SpecialTileInfo(R.drawable.ic_tile_weather, R.string.start_tile_weather)
}

/** The name of [tile]: the app's label, or the special tile's name. Empty while apps load. */
@Composable
@ReadOnlyComposable
internal fun tileLabel(tile: StartTileUi): String =
    tile.appLabel ?: tile.tile.kind.specialInfo()?.let { stringResource(it.label) }.orEmpty()

/**
 * What a tile shows inside its surface. This is the seam for live tiles: each [TileKind] gets its
 * own branch, and live content (time, photos, now playing, weather, notification previews) will
 * replace the static faces here without touching the grid or gesture code.
 *
 * Colors come from `LocalContentColor`, which the tile surface sets to its role's on-color.
 */
@Composable
internal fun TileContent(tile: StartTileUi, modifier: Modifier = Modifier) {
    val label = tileLabel(tile)
    when (val kind = tile.tile.kind) {
        is TileKind.App -> TileFace(tile.tile.size, label, modifier) { iconModifier ->
            AppIcon(
                key = kind.app,
                modifier = iconModifier,
                style = AppIconStyle.Monochrome(LocalContentColor.current),
            )
        }
        // Placeholder faces until the live tiles exist; specialInfo() covers every other kind.
        else -> kind.specialInfo()?.let { info ->
            TileFace(tile.tile.size, label, modifier) { iconModifier ->
                Icon(painterResource(info.icon), contentDescription = null, modifier = iconModifier)
            }
        }
    }
}

/**
 * The static tile face: a centered glyph and, except on small tiles, the name at the bottom
 * start.
 *
 * @param size the tile's size class; picks the icon proportion and whether the label shows.
 * @param icon draws the glyph using the given modifier, which sizes it relative to the tile.
 */
@Composable
private fun TileFace(
    size: TileSize,
    label: String,
    modifier: Modifier = Modifier,
    icon: @Composable (Modifier) -> Unit,
) {
    val small = size == TileSize.Small
    Box(modifier.fillMaxSize()) {
        icon(
            Modifier
                .align(Alignment.Center)
                .squareFractionOfShorterSide(if (small) StartDimens.SMALL_ICON_FRACTION else StartDimens.ICON_FRACTION),
        )
        if (!small) {
            Text(
                text = label,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(StartDimens.LabelPadding),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Sizes the element to a square whose side is [fraction] of the shorter side of the space it is
 * given. Done at layout time so icons scale smoothly while a tile's size animates.
 */
private fun Modifier.squareFractionOfShorterSide(fraction: Float): Modifier = layout { measurable, constraints ->
    val side = (min(constraints.maxWidth, constraints.maxHeight) * fraction).roundToInt()
    val placeable = measurable.measure(Constraints.fixed(side, side))
    layout(side, side) { placeable.place(0, 0) }
}
