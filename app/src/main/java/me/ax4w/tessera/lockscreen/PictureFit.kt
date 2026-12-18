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

    /** The cover's heights the user can pick: from touching the top of the screen to touching the bottom, in percent. */
    val COVER_HEIGHTS = 0..100

    /** Steps between the cover's heights, in percent. */
    const val COVER_HEIGHT_STEP = 5

    /**
     * Where the cover sits unless the user moves it: about two thirds down, below where notifications and the
     * media player usually stack up from the top, and above the lock screen's shortcuts.
     */
    const val DEFAULT_COVER_HEIGHT = 70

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

    /**
     * Where the cover goes in [frame]: a square [COVER_SHARE] of the shorter side wide, centered across, and
     * [height] percent of the way from touching the top to touching the bottom (out of range is clamped).
     */
    fun cover(frame: PixelSize, height: Int): PixelRect = square(frame, coverSide(frame), centerY(frame, height))

    /** Where the blurred copy of the cover goes in [frame]: [HALO_SCALE] times the cover, around the same center. */
    fun halo(frame: PixelSize, height: Int): PixelRect = square(frame, coverSide(frame) * HALO_SCALE, centerY(frame, height))

    /** The cover's side in [frame]. */
    private fun coverSide(frame: PixelSize) = min(frame.width, frame.height) * COVER_SHARE

    /** The cover's center down [frame] at [height] percent of the room it has. */
    private fun centerY(frame: PixelSize, height: Int): Float {
        val side = coverSide(frame)
        val share = height.coerceIn(COVER_HEIGHTS) / COVER_HEIGHTS.last.toFloat()
        return side / 2 + (frame.height - side) * share
    }

    /** A square [side] pixels wide, centered across [frame] and around [centerY] down it. */
    private fun square(frame: PixelSize, side: Float, centerY: Float): PixelRect {
        val size = side.roundToInt()
        val left = (frame.width - size) / 2
        val top = (centerY - size / 2f).roundToInt()
        return PixelRect(left, top, left + size, top + size)
    }
}
