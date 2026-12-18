// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.ui

import android.graphics.Bitmap
import androidx.core.graphics.scale
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Longest side, in pixels, a picture is shrunk to before its colors are counted
 * ([me.ax4w.tessera.colorthemes.SeedColors.fromPixels]): plenty for its main colors.
 */
internal const val COLOR_SAMPLE_SIDE = 96

/**
 * The pixels of [bitmap], shrunk to at most [COLOR_SAMPLE_SIDE] on its longer side, as ARGB: what
 * [me.ax4w.tessera.colorthemes.SeedColors.fromPixels] counts. Works on any bitmap, hardware ones too (by
 * copying), and leaves [bitmap] as it is. Call it off the main thread.
 */
internal fun colorSamplePixels(bitmap: Bitmap): IntArray {
    // Hardware bitmaps can't be read or scaled in software; a copy can.
    val readable = if (bitmap.config == Bitmap.Config.HARDWARE) bitmap.copy(Bitmap.Config.ARGB_8888, false) else bitmap
    val factor = COLOR_SAMPLE_SIDE.toFloat() / max(readable.width, readable.height)
    val small = if (factor < 1f) {
        readable.scale(
            (readable.width * factor).roundToInt().coerceAtLeast(1),
            (readable.height * factor).roundToInt().coerceAtLeast(1),
        )
    } else {
        readable
    }
    val argb = if (small.config == Bitmap.Config.ARGB_8888) small else small.copy(Bitmap.Config.ARGB_8888, false)
    val pixels = IntArray(argb.width * argb.height)
    argb.getPixels(pixels, 0, argb.width, 0, 0, argb.width, argb.height)
    return pixels
}
