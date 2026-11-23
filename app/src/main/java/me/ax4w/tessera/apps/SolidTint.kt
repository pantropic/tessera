// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.apps

/**
 * Pure logic for drawing a tintable icon mask on a see-through ("glass") tile as if the tile were
 * solid behind it.
 *
 * A mask carries its tones in alpha (see [IconDuotone]): drawn with a plain tint on a solid tile,
 * a half-transparent pixel shows as a solid mix of glyph and tile color. On a glass tile the
 * wallpaper would show through that pixel instead, and the icon would look washed out. This color
 * matrix paints every pixel in that solid mix of [tint] and the tile's opaque color, and makes it
 * opaque from [OPAQUE_FROM] alpha on. Empty pixels (alpha 0) stay empty, so the glass still shows
 * around and inside the glyph, and faint pixels fade into it instead of forming a plate.
 *
 * The matrix follows Android's `ColorMatrix` layout: four rows (red, green, blue, alpha) of five
 * values, multiplying the unpremultiplied R, G, B, A (0..255) plus an offset (0..255).
 */
internal object SolidTint {

    /**
     * Mask alpha (0..1) from which a pixel is drawn fully opaque. Low enough that the duotone's
     * dimmer tones read as solid, high enough that antialiased edges stay soft.
     */
    const val OPAQUE_FROM = 0.25f

    /** Number of values in a 4 x 5 color matrix. */
    private const val SIZE = 20

    /**
     * The color matrix for a mask drawn in [tint] over [backdrop], both ARGB colors whose alpha is
     * ignored (the backdrop is the tile's color as if it were opaque).
     *
     * @param opaqueFrom see [OPAQUE_FROM]; must be above 0.
     */
    fun matrix(tint: Int, backdrop: Int, opaqueFrom: Float = OPAQUE_FROM): FloatArray {
        require(opaqueFrom > 0f) { "opaqueFrom must be positive" }
        val m = FloatArray(SIZE)
        for (channel in 0 until 3) {
            val shift = 16 - channel * 8
            val glyph = (tint shr shift) and 0xFF
            val behind = (backdrop shr shift) and 0xFF
            // Output = behind + (glyph - behind) * A / 255: the mix a plain tint shows over a solid tile.
            m[channel * 5 + 3] = (glyph - behind) / 255f
            m[channel * 5 + 4] = behind.toFloat()
        }
        m[3 * 5 + 3] = 1f / opaqueFrom
        return m
    }
}
