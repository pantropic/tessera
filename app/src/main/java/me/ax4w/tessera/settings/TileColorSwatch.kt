// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import me.ax4w.tessera.tiles.TileColorRole
import me.ax4w.tessera.tiles.colors

/** Diameter of a tile color swatch; small enough to sit beside a segment's checkmark in a quarter of the row. */
private val SWATCH_SIZE = 20.dp

/** Width of the outline that keeps a swatch visible on a background of nearly the same color. */
private val SWATCH_OUTLINE = 1.dp

/** Where the first slice of a split swatch starts: at the top, in degrees as [androidx.compose.ui.graphics.drawscope.DrawScope.drawArc] counts. */
private const val SWATCH_START_ANGLE = -90f

/** A whole circle, in degrees. */
private const val FULL_CIRCLE = 360f

/**
 * A round sample of what [mode] does to the tiles, in the current theme: a dot in its one color, or
 * for [TileColorMode.Mixed] a dot cut into the three tile colors. It draws only; the choice it sits
 * in names it for screen readers.
 */
@Composable
internal fun TileColorSwatch(mode: TileColorMode, modifier: Modifier = Modifier) {
    val colors = (mode.sharedRole?.let(::listOf) ?: TileColorRole.entries).map { it.colors().container }
    val outline = MaterialTheme.colorScheme.outline
    Canvas(modifier.size(SWATCH_SIZE)) {
        val sweep = FULL_CIRCLE / colors.size
        colors.forEachIndexed { index, color ->
            drawArc(color, startAngle = SWATCH_START_ANGLE + index * sweep, sweepAngle = sweep, useCenter = true)
        }
        val stroke = SWATCH_OUTLINE.toPx()
        drawCircle(outline, radius = (size.minDimension - stroke) / 2, style = Stroke(stroke))
    }
}
