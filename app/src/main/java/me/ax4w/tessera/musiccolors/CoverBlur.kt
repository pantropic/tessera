// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.musiccolors

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.Shader
import me.ax4w.tessera.colorthemes.ColorMath

/**
 * The look of a playing cover behind everything, the same on the home screen (colors from music) and on the
 * music wallpaper: the cover filling the screen, blurred until only its colors and their places are left, a
 * little more colorful, under a light shade at the top and bottom. Blurred that much, the cover's resolution
 * doesn't matter. The blur is drawn by the system into a layer of its own, so it is worked out again only when
 * the cover changes, not when the tiles in front of it move.
 */
object CoverBlur {
    /** How far the blur reaches, as a share of the screen's shorter side. */
    const val RADIUS_SHARE = 0.15f

    /** How much more colorful the blurred cover is than the cover, so it glows rather than turns muddy. */
    private const val SATURATION = 1.35f

    /** How dark the top of the screen gets, behind the clock and the status bar, 0 to 255. */
    private const val TOP_SHADE = 0x40

    /** How dark the bottom of the screen gets, behind the shortcuts and the navigation bar, 0 to 255. */
    private const val BOTTOM_SHADE = 0x50

    /** Where the top shade has faded out and the bottom shade starts, as shares of the height. */
    private const val TOP_SHADE_END = 0.3f
    private const val BOTTOM_SHADE_START = 0.7f

    /** Below this brightness (relative luminance, 0 to 1) under the top shade, the status bar needs light icons. */
    private const val DARK_TEXT_LUMINANCE = 0.45f

    /** The shade's colors from top to bottom, as ARGB, at [SHADE_STOPS]. */
    val SHADE_COLORS: IntArray = intArrayOf(TOP_SHADE shl 24, 0, 0, BOTTOM_SHADE shl 24)

    /** Where the shade's colors sit, as shares of the height. */
    val SHADE_STOPS: FloatArray = floatArrayOf(0f, TOP_SHADE_END, BOTTOM_SHADE_START, 1f)

    /** The blur, then the color boost, for a cover drawn on a screen whose shorter side is [shortSide] pixels. */
    fun effect(shortSide: Float): RenderEffect {
        val radius = shortSide * RADIUS_SHARE
        val saturation = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(SATURATION) })
        return RenderEffect.createChainEffect(
            RenderEffect.createColorFilterEffect(saturation),
            RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP),
        )
    }

    /**
     * Whether dark status bar icons read well over the blurred cover made of [pixels] (a small copy, ARGB): its
     * average brightness, darkened by the top shade, is light enough. No pixels count as dark.
     */
    fun supportsDarkText(pixels: IntArray): Boolean {
        if (pixels.isEmpty()) return false
        val average = pixels.sumOf { ColorMath.luminance(it) } / pixels.size
        return average * (1 - TOP_SHADE / 255.0) >= DARK_TEXT_LUMINANCE
    }
}
