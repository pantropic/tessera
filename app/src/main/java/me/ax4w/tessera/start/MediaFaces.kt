// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import me.ax4w.tessera.live.MediaFace
import me.ax4w.tessera.media.Artwork

/**
 * Draws the cover of what plays: nothing but the picture, cropped to fill the [modifier]'s area,
 * which should be the whole tile; the tile's shape clips it. A cover given as a URI is loaded by Coil.
 */
@Composable
internal fun MediaFaceContent(face: MediaFace, modifier: Modifier = Modifier) {
    when (val artwork = face.artwork) {
        is Artwork.Image -> {
            val bitmap = remember(artwork.bitmap) { artwork.bitmap.asImageBitmap() }
            Image(bitmap, contentDescription = null, modifier = modifier, contentScale = ContentScale.Crop)
        }
        is Artwork.Link -> AsyncImage(artwork.uri, contentDescription = null, modifier = modifier, contentScale = ContentScale.Crop)
    }
}
