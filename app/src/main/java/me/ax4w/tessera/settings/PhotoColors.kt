// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import android.content.Context
import android.graphics.ImageDecoder
import android.net.Uri
import java.io.IOException
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.ax4w.tessera.ui.COLOR_SAMPLE_SIDE
import me.ax4w.tessera.ui.colorSamplePixels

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
            val scale = COLOR_SAMPLE_SIDE.toFloat() / max(info.size.width, info.size.height)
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
    colorSamplePixels(bitmap)
}
