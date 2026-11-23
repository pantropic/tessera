// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.pinning

import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The pixel size to render a drawable of [width] x [height] at so that its longer side is at most
 * [maxSide], keeping its proportions. Drawables without an intrinsic size (zero or negative) and
 * ones that are small enough are rendered at [maxSide] square and their own size respectively;
 * a side never gets below one pixel.
 */
fun fitWithin(width: Int, height: Int, maxSide: Int): Pair<Int, Int> {
    if (width <= 0 || height <= 0) return maxSide to maxSide
    val longest = max(width, height)
    if (longest <= maxSide) return width to height
    val scale = maxSide.toFloat() / longest
    return (width * scale).roundToInt().coerceAtLeast(1) to (height * scale).roundToInt().coerceAtLeast(1)
}
