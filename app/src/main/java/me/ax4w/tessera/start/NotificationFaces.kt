// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import me.ax4w.tessera.live.NotificationFace
import me.ax4w.tessera.tiles.TileSize

/** Frame value from which a tile's shape counts as the centered layout (rounded squares are 0). */
private const val CENTERED_FROM = 0.5f

/** How many lines of text a notification face of a tile of [size] shows before it ends in an ellipsis. */
internal fun notificationTextLines(size: TileSize): Int = when (size) {
    TileSize.Small, TileSize.Medium, TileSize.Wide -> 2
    TileSize.Large, TileSize.FullWidth, TileSize.FullWidthTall -> 4
}

/**
 * Draws one notification: the sender or conversation in bold on one line and the message below it,
 * both in the content color. Rounded squares get start-aligned text; on every other shape the text is
 * centered, as the shape leaves free the area in the middle. Fills the area it is given, which the
 * caller has already fitted to the tile's shape.
 *
 * @param size the tile's size class, which picks the type size and the number of text lines.
 * @param frame the shape's current [TileFaceFrame].
 */
@Composable
internal fun NotificationFaceContent(
    face: NotificationFace,
    size: TileSize,
    frame: () -> TileFaceFrame,
    modifier: Modifier = Modifier,
) {
    val centered by remember(frame) { derivedStateOf { frame().centered >= CENTERED_FROM } }
    val typography = MaterialTheme.typography
    val medium = size == TileSize.Medium
    val align = if (centered) TextAlign.Center else TextAlign.Start
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        face.title?.let {
            Text(
                it,
                style = if (medium) typography.titleSmall else typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = align,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        face.text?.let {
            Text(
                it,
                style = if (medium) typography.bodySmall else typography.bodyMedium,
                textAlign = align,
                maxLines = notificationTextLines(size),
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
