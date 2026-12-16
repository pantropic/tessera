// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import kotlin.random.Random

/** Side of the square grain texture, in grain cells; it repeats over larger surfaces. Big enough that the repeat doesn't show. */
internal const val GRAIN_SIDE = 128

/** Seed of the grain, so every tile and every start of the launcher shows the same texture. */
private const val GRAIN_SEED = 0x7E55E7A

/** Opaque white in ARGB, without its alpha byte. */
private const val WHITE_RGB = 0x00FFFFFF

/** Largest value of one ARGB channel. */
private const val CHANNEL_MAX = 255

/** Bit position of the alpha byte in an ARGB pixel. */
private const val ALPHA_SHIFT = 24

/**
 * The frosted tile look's grain: [side] × [side] pixels in ARGB, white with a random alpha each. White
 * so the drawing can tint it in the tile's own content color; the alpha is the grain.
 *
 * @param seed the random seed; the same seed gives the same grain.
 */
internal fun frostGrainPixels(side: Int = GRAIN_SIDE, seed: Int = GRAIN_SEED): IntArray {
    val random = Random(seed)
    return IntArray(side * side) { (random.nextInt(CHANNEL_MAX + 1) shl ALPHA_SHIFT) or WHITE_RGB }
}
