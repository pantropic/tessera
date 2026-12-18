// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.lockscreen

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** A size in whole pixels. */
data class PixelSize(val width: Int, val height: Int)

/** A rectangle in whole pixels, right and bottom excluded, like Android's own `Rect`. */
data class PixelRect(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    /** How wide it is. */
    val width: Int get() = right - left

    /** How tall it is. */
    val height: Int get() = bottom - top
}

/**
 * Where things go on the lock screen wallpaper: the user's picture, cropped to fill the screen, and the playing
 * cover. Pure numbers, so they can be tested without a device.
 */
object PictureFit {
    /** The cover's side as a share of the screen's width: large, yet clear of the screen's edges. */
    const val COVER_SHARE = 0.62f

    /**
     * Where the cover's center sits, as a share of the screen's height: a little above the middle, below the
     * lock screen's clock and above where notifications usually end.
     */
    const val COVER_CENTER = 0.45f

    /** How far the blurred copy behind the cover reaches, as a multiple of the cover's side. */
    const val HALO_SCALE = 1.7f

    /**
     * The size [picture] is kept at so it still fills [screen] held upright (a phone's lock screen doesn't
     * turn) when cropped: scaled down until it just covers it, never up.
     */
    fun keptSize(picture: PixelSize, screen: PixelSize): PixelSize {
        val width = min(screen.width, screen.height)
        val height = max(screen.width, screen.height)
        val scale = max(width.toFloat() / picture.width, height.toFloat() / picture.height)
        if (scale >= 1f) return picture
        return PixelSize(
            (picture.width * scale).roundToInt().coerceAtLeast(1),
            (picture.height * scale).roundToInt().coerceAtLeast(1),
        )
    }

    /** The part of [picture] that fills [frame] with nothing stretched: the middle, as wide or tall as fits. */
    fun crop(picture: PixelSize, frame: PixelSize): PixelRect {
        val pictureRatio = picture.width.toFloat() / picture.height
        val frameRatio = frame.width.toFloat() / frame.height
        return if (pictureRatio > frameRatio) {
            val width = (picture.height * frameRatio).roundToInt().coerceIn(1, picture.width)
            val left = (picture.width - width) / 2
            PixelRect(left, 0, left + width, picture.height)
        } else {
            val height = (picture.width / frameRatio).roundToInt().coerceIn(1, picture.height)
            val top = (picture.height - height) / 2
            PixelRect(0, top, picture.width, top + height)
        }
    }

    /** Where the cover goes in [frame]: a square [COVER_SHARE] of the shorter side wide, centered at [COVER_CENTER]. */
    fun cover(frame: PixelSize): PixelRect = square(frame, min(frame.width, frame.height) * COVER_SHARE)

    /** Where the blurred copy of the cover goes in [frame]: [HALO_SCALE] times the cover, around the same center. */
    fun halo(frame: PixelSize): PixelRect = square(frame, min(frame.width, frame.height) * COVER_SHARE * HALO_SCALE)

    /** A square [side] pixels wide, centered across [frame] and at [COVER_CENTER] down it. */
    private fun square(frame: PixelSize, side: Float): PixelRect {
        val size = side.roundToInt()
        val left = (frame.width - size) / 2
        val top = (frame.height * COVER_CENTER - size / 2f).roundToInt()
        return PixelRect(left, top, left + size, top + size)
    }
}
