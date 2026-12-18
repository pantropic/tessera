// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.lockscreen

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.view.WindowManager
import java.io.File
import java.io.IOException
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/** Quality of the kept picture, high enough that compression doesn't show on a phone screen. */
private const val KEPT_QUALITY = 95

/** Width of the small copy the picture's colors are counted on; its height follows the picture. */
const val COLOR_COPY_WIDTH = 120

/**
 * The picture the user chose for the lock screen, kept in Tessera's own files at the size the screen needs
 * ([PictureFit.keptSize]), so the original may be moved or deleted. Only the lock screen wallpaper reads it.
 *
 * @param context the application context.
 */
class LockScreenPicture(private val context: Context) {
    private val file = File(context.filesDir, "lock_screen_picture.webp")

    private val changeCount = MutableStateFlow(0)

    /** Counts up whenever a new picture is kept, so a shown wallpaper knows to load it again. */
    val changes: StateFlow<Int> = changeCount.asStateFlow()

    /**
     * Keeps the picture at [uri] (from the photo picker) in place of the last one.
     *
     * @return false if it can't be read (gone, not an image, not allowed) or written; the last one stays.
     */
    suspend fun keep(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val bounds = context.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
        val screen = PixelSize(bounds.width(), bounds.height())
        val bitmap = decode({ ImageDecoder.createSource(context.contentResolver, uri) }) { picture ->
            PictureFit.keptSize(picture, screen)
        } ?: return@withContext false
        val temporary = File(file.path + ".new")
        try {
            temporary.outputStream().use { bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSY, KEPT_QUALITY, it) }
            if (!temporary.renameTo(file)) return@withContext false
        } catch (_: IOException) {
            return@withContext false
        } finally {
            temporary.delete()
        }
        changeCount.value++
        true
    }

    /** The kept picture for drawing (in graphics memory), or null if there is none or it can't be read. */
    suspend fun load(): Bitmap? = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext null
        decode({ ImageDecoder.createSource(file) }, software = false) { it }
    }

    /** A small copy of the kept picture whose pixels can be read, for its colors; null if there is none. */
    suspend fun loadSmall(): Bitmap? = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext null
        decode({ ImageDecoder.createSource(file) }) { picture ->
            PixelSize(COLOR_COPY_WIDTH, (COLOR_COPY_WIDTH.toFloat() * picture.height / picture.width).roundToInt().coerceAtLeast(1))
        }
    }

    /**
     * Decodes the picture from [source] at the size [size] picks for its full size; a [software] bitmap can
     * be read and written, the other is only for drawing. Null if it can't be read.
     */
    private fun decode(
        source: () -> ImageDecoder.Source,
        software: Boolean = true,
        size: (PixelSize) -> PixelSize,
    ): Bitmap? = try {
        ImageDecoder.decodeBitmap(source()) { decoder, info, _ ->
            val target = size(PixelSize(info.size.width, info.size.height))
            if (target.width != info.size.width || target.height != info.size.height) decoder.setTargetSize(target.width, target.height)
            if (software) decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    }
}
