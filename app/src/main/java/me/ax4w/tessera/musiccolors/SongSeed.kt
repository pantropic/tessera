// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.musiccolors

import me.ax4w.tessera.colorthemes.ColorMath

/**
 * A number that stands for one song, the same every time it plays, so its background looks the same every
 * time too: same song, same seed, same [SeededRandom] numbers, same background.
 *
 * Our own hash (64-bit FNV-1a) rather than [String.hashCode] or [kotlin.random.Random], whose results a
 * future version may change: a song's background should survive updates.
 */
object SongSeed {

    /** FNV-1a's 64-bit offset basis, 0xcbf29ce484222325. */
    private const val FNV_OFFSET_BASIS = -0x340d631b7bdddcdbL

    /** FNV-1a's 64-bit prime. */
    private const val FNV_PRIME = 0x100000001b3L

    /** Keeps "AB" + "C" apart from "A" + "BC". */
    private const val SEPARATOR = '\u0000'

    /**
     * The seed of the song called [title] by [artist]. Case and surrounding spaces don't count, as apps
     * spell the same song differently. A song without either name (radio, some podcasts) is known by its
     * [coverColors] instead, which are the same every time that cover plays.
     */
    fun of(title: String?, artist: String?, coverColors: List<Int>): Long {
        val name = if (title.isNullOrBlank() && artist.isNullOrBlank()) {
            coverColors.joinToString(SEPARATOR.toString()) { ColorMath.toHex(it) }
        } else {
            listOf(artist, title).joinToString(SEPARATOR.toString()) { it.orEmpty().trim().lowercase() }
        }
        var hash = FNV_OFFSET_BASIS
        for (char in name) hash = (hash xor char.code.toLong()) * FNV_PRIME
        return hash
    }
}

/**
 * Random numbers that only depend on the seed they start from (SplitMix64), so a song's background can be
 * drawn again from its [SongSeed] at any time, in any version.
 *
 * @param seed where the sequence starts.
 */
class SeededRandom(seed: Long) {

    private var state = seed

    /** The next 64 random bits. */
    fun nextLong(): Long {
        state += GOLDEN_GAMMA
        var z = state
        z = (z xor (z ushr 30)) * MIX_1
        z = (z xor (z ushr 27)) * MIX_2
        return z xor (z ushr 31)
    }

    /** A random number from 0 (included) to 1 (excluded). */
    fun nextFloat(): Float = (nextLong() ushr FLOAT_SHIFT).toFloat() / FLOAT_STEPS

    /** A random number from [from] (included) to [until] (excluded). */
    fun nextFloat(from: Float, until: Float): Float = from + (until - from) * nextFloat()

    /** A random whole number from 0 (included) to [bound] (excluded). */
    fun nextInt(bound: Int): Int {
        require(bound > 0) { "The bound must be positive" }
        return ((nextLong() ushr 1) % bound).toInt()
    }

    /** One of [items], picked at random. */
    fun <T> pick(items: List<T>): T = items[nextInt(items.size)]

    /** One of [items], picked at random, each as likely as its [weight] (at least 1) says. */
    fun <T> pickWeighted(items: List<T>, weight: (T) -> Int): T {
        val weights = items.map { weight(it).coerceAtLeast(1) }
        var roll = nextInt(weights.sum())
        items.forEachIndexed { index, item ->
            roll -= weights[index]
            if (roll < 0) return item
        }
        return items.last()
    }

    private companion object {
        /** SplitMix64's step, 0x9E3779B97F4A7C15. */
        const val GOLDEN_GAMMA = -0x61c8864680b583ebL

        /** SplitMix64's first mixing constant, 0xBF58476D1CE4E5B9. */
        const val MIX_1 = -0x40a7b892e31b1a47L

        /** SplitMix64's second mixing constant, 0x94D049BB133111EB. */
        const val MIX_2 = -0x6b2fb644ecceee15L

        /** Bits dropped so the rest fit a float's 24-bit fraction exactly. */
        const val FLOAT_SHIFT = 40

        /** 2^24: how many different values [nextFloat] gives. */
        const val FLOAT_STEPS = 16_777_216f
    }
}
