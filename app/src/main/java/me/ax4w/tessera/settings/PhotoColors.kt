// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import java.io.IOException
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Longest side, in pixels, a photo is shrunk to before its colors are counted: plenty for its main colors. */
private const val PHOTO_SAMPLE_SIDE = 96

/**
 * The pixels of a small copy of the photo at [uri] (one the user picked), as ARGB, for
 * [me.ax4w.tessera.colorthemes.SeedColors.fromPixels]. Decoded off the main thread; the photo is only
 * read, never stored or sent anywhere.
 *
 * @return null if the photo can't be read: gone, not an image, or not allowed.
 */
internal suspend fun readPhotoPixels(context: Context, uri: Uri): IntArray? = withContext(Dispatchers.IO) {
    val bitmap = try {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
            val scale = PHOTO_SAMPLE_SIDE.toFloat() / max(info.size.width, info.size.height)
            if (scale < 1f) {
                decoder.setTargetSize(
                    (info.size.width * scale).roundToInt().coerceAtLeast(1),
                    (info.size.height * scale).roundToInt().coerceAtLeast(1),
                )
            }
            // A software bitmap, so its pixels can be read.
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    } catch (_: IOException) {
        return@withContext null
    } catch (_: SecurityException) {
        return@withContext null
    }
    val pixels = IntArray(bitmap.width * bitmap.height)
    bitmap.copy(Bitmap.Config.ARGB_8888, false).getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
    pixels
}
