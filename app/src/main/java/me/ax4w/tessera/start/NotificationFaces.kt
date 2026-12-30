// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import me.ax4w.tessera.live.NotificationFace
import me.ax4w.tessera.live.NotificationListFace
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
        val photo = rememberIconBitmap(face.photo, with(LocalDensity.current) { PHOTO_SIZE.roundToPx() })
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            photo?.let {
                Image(
                    it,
                    contentDescription = null,
                    modifier = Modifier.size(if (medium) SMALL_PHOTO_SIZE else PHOTO_SIZE).clip(CircleShape),
                    contentScale = ContentScale.Crop,
                )
            }
            face.title?.let {
                Text(
                    it,
                    modifier = Modifier.weight(1f, fill = false),
                    style = if (medium) typography.titleSmall else typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = align,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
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

/** A notification over the picture it brought: the picture fills the tile, darkened so the text stays readable. */
@Composable
internal fun PictureNotificationContent(
    face: NotificationFace,
    size: TileSize,
    frame: () -> TileFaceFrame,
    bottomReserve: Dp,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier) {
        val picture = rememberIconBitmap(face.picture, maxOf(constraints.maxWidth, constraints.maxHeight))
        val onPicture = picture != null
        picture?.let { Image(it, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        val shade = if (onPicture) Modifier.background(Color.Black.copy(alpha = SHADE_ALPHA)) else Modifier
        CompositionLocalProvider(LocalContentColor provides if (onPicture) Color.White else LocalContentColor.current) {
            Box(Modifier.fillMaxSize().then(shade)) {
                NotificationFaceContent(
                    face, size, frame,
                    Modifier.fillMaxSize().faceBounds(frame, StartDimens.LabelPadding, bottomReserve),
                )
            }
        }
    }
}

/** Several messages, one line each on wide tiles and two on large ones, each led by its sender. */
@Composable
internal fun NotificationListContent(face: NotificationListFace, size: TileSize, modifier: Modifier = Modifier) {
    val rows = if (size == TileSize.Large || size == TileSize.FullWidthTall) 2 else 1
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)) {
        face.lines.forEach { line ->
            Text(
                buildAnnotatedString {
                    line.sender?.let {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(it) }
                        append("  ")
                    }
                    append(line.text)
                },
                style = MaterialTheme.typography.bodySmall,
                maxLines = rows,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private val PHOTO_SIZE = 40.dp
private val SMALL_PHOTO_SIZE = 28.dp
private const val SHADE_ALPHA = 0.45f
