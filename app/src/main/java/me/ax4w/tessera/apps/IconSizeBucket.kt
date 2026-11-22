// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.apps

/**
 * The sizes app icons are rendered at. Callers ask for the size they draw at and get the smallest
 * bucket that is at least that large, so an icon is never upscaled, while the cache holds only a
 * handful of variants per app instead of one per distinct size.
 */
internal object IconSizeBucket {

    /**
     * Render sizes in dp, ascending: list rows (40dp), small and medium tile icons (up to ~80dp),
     * large tile icons on phones (~150dp) and on tablets.
     */
    private val BUCKETS_DP = intArrayOf(48, 96, 160, 256)

    /** The bucket in dp for an icon drawn [requestedDp] wide; the largest bucket caps bigger requests. */
    fun forDp(requestedDp: Float): Int = BUCKETS_DP.firstOrNull { it >= requestedDp } ?: BUCKETS_DP.last()
}
