// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt
import me.ax4w.tessera.R
import me.ax4w.tessera.settings.TileIconStyle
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
 *
 * @param showLabel whether the user wants names on tiles; small tiles never show one.
 * @param iconStyle how app tiles draw their icons; Tessera's own tiles always use their glyph in
 *   the content color.
 * @param themeAllAppIcons under [TileIconStyle.Themed], whether apps without a themed icon get a
 *   generated one.
 * @param frame where the tile's shape lets the face draw; read during layout so a morphing shape
 *   moves the face without recomposing it.
 */
@Composable
internal fun TileContent(
    tile: StartTileUi,
    showLabel: Boolean,
    iconStyle: TileIconStyle,
    themeAllAppIcons: Boolean,
    frame: () -> TileFaceFrame,
    modifier: Modifier = Modifier,
) {
    val size = tile.tile.size
    val label = tileLabel(tile).takeIf { showLabel && size != TileSize.Small }
    when (val kind = tile.tile.kind) {
        is TileKind.App -> TileFace(size, label, frame, modifier) { iconModifier ->
            AppIcon(
                key = kind.app,
                modifier = iconModifier,
                style = appIconStyle(iconStyle, LocalContentColor.current, themeAllAppIcons),
            )
        }
        // Placeholder faces until the live tiles exist; specialInfo() covers every other kind.
        else -> kind.specialInfo()?.let { info ->
            TileFace(size, label, frame, modifier) { iconModifier ->
                Icon(painterResource(info.icon), contentDescription = null, modifier = iconModifier)
            }
        }
    }
}

/**
 * The [AppIconStyle] for an app tile: [TileIconStyle.Themed] tints the app's themed icon with
 * [tint], [TileIconStyle.Colored] shows its regular icon.
 */
internal fun appIconStyle(style: TileIconStyle, tint: Color, themeAllAppIcons: Boolean): AppIconStyle = when (style) {
    TileIconStyle.Themed -> AppIconStyle.Monochrome(tint, useGenerated = themeAllAppIcons)
    TileIconStyle.Colored -> AppIconStyle.Full
}

/** The parts of a [TileFace], as layout ids. */
private enum class TileFacePart { Icon, Label }

/**
 * The static tile face: a glyph and an optional name, arranged by [placeTileFace] for the tile's
 * shape. Positions are computed at layout time so the face follows size and shape animations
 * smoothly.
 *
 * @param size the tile's size class; picks the icon proportion.
 * @param label the name to show, or null to show only the glyph (centered).
 * @param icon draws the glyph using the given modifier, which sizes and places it.
 */
@Composable
private fun TileFace(
    size: TileSize,
    label: String?,
    frame: () -> TileFaceFrame,
    modifier: Modifier = Modifier,
    icon: @Composable (Modifier) -> Unit,
) {
    val density = LocalDensity.current
    val metrics = remember(size, density) {
        with(density) {
            TileFaceMetrics(
                iconFraction = when (size) {
                    TileSize.Small -> StartDimens.SMALL_ICON_FRACTION
                    else -> StartDimens.ICON_FRACTION
                },
                padding = StartDimens.LabelPadding.toPx(),
                gap = StartDimens.LabelGap.toPx(),
            )
        }
    }
    Layout(
        modifier = modifier.fillMaxSize(),
        content = {
            icon(Modifier.layoutId(TileFacePart.Icon))
            if (label != null) {
                Text(
                    text = label,
                    modifier = Modifier.layoutId(TileFacePart.Label),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
    ) { measurables, constraints ->
        val tileSize = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        val currentFrame = frame()
        val labelPlaceable = measurables.firstOrNull { it.layoutId == TileFacePart.Label }?.measure(
            Constraints(maxWidth = tileLabelMaxWidth(tileSize, currentFrame, metrics).roundToInt()),
        )
        val labelSize = labelPlaceable?.let { Size(it.width.toFloat(), it.height.toFloat()) }
        val placement = placeTileFace(tileSize, currentFrame, metrics, labelSize)
        val side = placement.icon.width.roundToInt()
        val iconPlaceable = measurables.first { it.layoutId == TileFacePart.Icon }
            .measure(Constraints.fixed(side, side))
        layout(constraints.maxWidth, constraints.maxHeight) {
            iconPlaceable.placeRelative(placement.icon.left.roundToInt(), placement.icon.top.roundToInt())
            labelPlaceable?.placeRelative(placement.label.x.roundToInt(), placement.label.y.roundToInt())
        }
    }
}
