// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.musiccolors

import me.ax4w.tessera.colorthemes.ColorMath

/**
 * How a cover feels, judged by how much of it is strong color: a muted, dark or pale cover is calm, a
 * bright, colorful one vivid. It picks the kind of background ([BackdropStyle]) that suits the music.
 */
enum class CoverMood {
    /** Mostly muted, dark or pale: gets a calm background. */
    Calm,

    /** Mostly strong, bright color: gets a lively background. */
    Vivid,

    /** Somewhere in between: any background fits, the song picks. */
    Between,
    ;

    companion object {
        /** A pixel at least this saturated (and at least [VIVID_VALUE] bright) counts as strong color. */
        private const val VIVID_SATURATION = 0.45f

        /** A pixel at least this bright (and at least [VIVID_SATURATION] saturated) counts as strong color. */
        private const val VIVID_VALUE = 0.45f

        /** A cover with less than this share of strong color is calm. */
        private const val CALM_BELOW = 0.2f

        /** A cover with more than this share of strong color is vivid. */
        private const val VIVID_ABOVE = 0.45f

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
