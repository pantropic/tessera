// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.musiccolors

import me.ax4w.tessera.colorthemes.ColorMath

/**
 * How a cover feels, judged by how much of it is strong color: a muted, dark or pale cover is calm, a
 * bright, colorful one vivid. It tilts which kind of background ([BackdropStyle]) the song picks.
 */
enum class CoverMood {
    /** Nearly all muted, dark or pale: leans toward a calm background. */
    Calm,

    /** Much strong, bright color: leans toward a lively background. */
    Vivid,

    /** Somewhere in between: every background is as likely. */
    Between,
    ;

    companion object {
        /** A pixel at least this saturated (and at least [VIVID_VALUE] bright) counts as strong color. */
        private const val VIVID_SATURATION = 0.45f

        /** A pixel at least this bright (and at least [VIVID_SATURATION] saturated) counts as strong color. */
        private const val VIVID_VALUE = 0.45f

        /** A cover with less than this share of strong color is calm: nearly all muted, dark or pale. */
        private const val CALM_BELOW = 0.1f

        /**
         * A cover with more than this share of strong color is vivid. Low, as most covers are largely dark or
         * muted around a colorful subject: with 0.45 (and calm below 0.2), nearly every Spotify cover came out
         * calm on a Pixel.
         */
        private const val VIVID_ABOVE = 0.3f

        /**
         * The mood of a cover from its [pixels] (ARGB; a small copy is plenty). No pixels is calm: there
         * is nothing lively to match.
         */
        fun of(pixels: IntArray): CoverMood {
            if (pixels.isEmpty()) return Calm
            val vivid = pixels.count { pixel ->
                val hsv = ColorMath.toHsv(pixel)
                hsv.saturation >= VIVID_SATURATION && hsv.value >= VIVID_VALUE
            }
            val share = vivid.toFloat() / pixels.size
            return when {
                share < CALM_BELOW -> Calm
                share > VIVID_ABOVE -> Vivid
                else -> Between
            }
        }
    }
}
