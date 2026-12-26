// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp

/** The same row width makes the different tile sizes comparable. */
private val ROW_WIDTH = 24.dp

/** Height of the preview: a little more than the biggest tiles need. */
private val ROW_HEIGHT = 12.dp

/** Space between neighboring tiles in the preview. */
private val TILE_GAP = 1.5.dp

/** Rounded corners take up a quarter of each miniature tile's side. */
private const val CORNER_FRACTION = 0.25f

/** A row of medium tiles with [choice], shown beside its number. */
@Composable
internal fun TilesPerRowPreview(choice: TilesPerRow, modifier: Modifier = Modifier) {
    val color = LocalContentColor.current
    val count = choice.count
    Canvas(modifier.size(width = ROW_WIDTH, height = ROW_HEIGHT)) {
        val gap = TILE_GAP.toPx()
        val side = ((size.width - (count - 1) * gap) / count).coerceIn(0f, size.height)
        repeat(count) { index ->
            drawRoundRect(
                color = color,
                topLeft = Offset(index * (side + gap), (size.height - side) / 2),
                size = Size(side, side),
                cornerRadius = CornerRadius(side * CORNER_FRACTION),
            )
        }
    }
}
