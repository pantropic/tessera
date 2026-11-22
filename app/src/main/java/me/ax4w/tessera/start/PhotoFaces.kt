// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Size
import me.ax4w.tessera.live.PhotoFace

/**
 * Where a tile's photo slideshow stands: which photo comes next. One per tile, kept by the tile's
 * content (not by the face, which leaves the composition while another face is up), so each visit
 * of the face shows the next photo.
 */
internal class PhotoCursor {

    private var next = 0

    /** The index of the photo to show now among [count] photos; the following call gives the next one. */
    fun take(count: Int): Int {
        val index = next % count
        next = index + 1
        return index
    }
}

/**
 * A photo face: the tile's current photo, center-cropped over the whole tile, without text. The
 * tile's surface clips it to the tile's shape. The photo advances each time the face comes up (see
 * [PhotoCursor]) and stays put while it is shown, even if the photos are re-read meanwhile. The
 * photo is decoded at the tile's pixel size, and the next one is fetched in the background so the
 * following change shows it at once.
 *
 * @param face the slideshow's photos.
 * @param cursor the tile's slideshow position.
 */
@Composable
internal fun PhotoFaceContent(face: PhotoFace, cursor: PhotoCursor, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    BoxWithConstraints(modifier) {
        val size = Size(constraints.maxWidth, constraints.maxHeight)
        val index = remember { cursor.take(face.photos.size) }
        val photo = face.photos[index % face.photos.size]
        val upcoming = face.photos[(index + 1) % face.photos.size]
        val request = remember(photo, size) { photoRequest(context, photo, size, crossfade = true) }
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        LaunchedEffect(upcoming, size) {
            SingletonImageLoader.get(context).enqueue(photoRequest(context, upcoming, size, crossfade = false))
        }
    }
}

/** A request for [photo] decoded at [size]. */
private fun photoRequest(context: android.content.Context, photo: String, size: Size, crossfade: Boolean): ImageRequest =
    ImageRequest.Builder(context).data(photo).size(size).crossfade(crossfade).build()
