// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import me.ax4w.tessera.apps.AppKey
import me.ax4w.tessera.live.MediaFace
import me.ax4w.tessera.media.Artwork
import me.ax4w.tessera.ui.components.AppIcon

/**
 * Draws what plays: the cover cropped to fill the [modifier]'s area, which should be the whole tile (the tile's
 * shape clips it). A cover given as a URI is loaded by Coil. The playing [app]'s icon sits in the top start corner of
 * the shape's safe area, with the title and artist beside it where there is no cover.
 *
 * @param frame the shape's current [TileFaceFrame].
 * @param bottomReserve height the title leaves free at the bottom, for the media buttons.
 */
@Composable
internal fun MediaFaceContent(
    face: MediaFace,
    app: AppKey?,
    frame: () -> TileFaceFrame,
    modifier: Modifier = Modifier,
    bottomReserve: Dp = 0.dp,
) {
    Box(modifier) {
        when (val artwork = face.artwork) {
            is Artwork.Image -> {
                val bitmap = remember(artwork.bitmap) { artwork.bitmap.asImageBitmap() }
                Image(bitmap, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
            is Artwork.Link ->
                AsyncImage(artwork.uri, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            null -> Unit
        }
        Row(
            Modifier.fillMaxSize().faceBounds(frame, StartDimens.FacePadding, bottomReserve),
            horizontalArrangement = Arrangement.spacedBy(LOGO_GAP),
        ) {
            if (app != null) {
                Box(
                    Modifier.size(LOGO_BACK).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(app, tint = MaterialTheme.colorScheme.primary, size = LOGO_SIZE)
                }
            }
            if (face.artwork == null) {
                Column {
                    face.title?.let {
                        Text(it, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    face.artist?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

/** The app's icon on a playing tile, and the disc behind it that keeps it visible on any cover. */
private val LOGO_SIZE = 20.dp
private val LOGO_BACK = 26.dp
private val LOGO_GAP = 6.dp
