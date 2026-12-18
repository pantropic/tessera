// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.musiccolors

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests the song seed and the random numbers drawn from it, which must never change between versions. */
class SongSeedTest {

    private val blue = 0xFF3A7BD5.toInt()
    private val red = 0xFFD0312D.toInt()

    /** Pinned, so a change to the hash (which would give every song a new background) fails here. */
    @Test
    fun aSongsSeedStaysTheSameAcrossVersions() {
        assertEquals(1042704105388310370L, SongSeed.of("One More Time", "Daft Punk", emptyList()))
    }

    /** Apps spell the same song differently; it should still look the same. */
    @Test
    fun caseAndSurroundingSpacesDontCount() {
        assertEquals(
            SongSeed.of("One More Time", "Daft Punk", emptyList()),
            SongSeed.of("  one more time ", "DAFT PUNK", listOf(blue)),
        )
    }

    @Test
    fun differentSongsGetDifferentSeeds() {
        assertNotEquals(SongSeed.of("One More Time", "Daft Punk", emptyList()), SongSeed.of("Aerodynamic", "Daft Punk", emptyList()))
    }

    /** Title and artist are kept apart, so swapping or splitting them differently is another song. */
    @Test
    fun titleAndArtistDontRunTogether() {
        assertNotEquals(SongSeed.of("A", "B", emptyList()), SongSeed.of("B", "A", emptyList()))
        assertNotEquals(SongSeed.of("BC", "A", emptyList()), SongSeed.of("C", "AB", emptyList()))
    }

    /** Radio and some podcasts give no names; their cover still picks one look every time. */
    @Test
    fun withoutNamesTheCoverColorsDecide() {
        assertEquals(SongSeed.of(null, " ", listOf(blue, red)), SongSeed.of("", null, listOf(blue, red)))
        assertNotEquals(SongSeed.of(null, null, listOf(blue)), SongSeed.of(null, null, listOf(red)))
    }

    /** SplitMix64's published first value for seed 0: the generator is the standard one, not a lookalike. */
    @Test
    fun theRandomNumbersAreSplitMix64() {
        val random = SeededRandom(0L)
        assertEquals(-0x1ddf57c684e23251L, random.nextLong())
        assertEquals(7960286522194355700L, random.nextLong())
    }

    @Test
    fun theSameSeedGivesTheSameNumbers() {
        val a = SeededRandom(42L)
        val b = SeededRandom(42L)
        repeat(20) { assertEquals(a.nextFloat(), b.nextFloat()) }
    }

    @Test
    fun numbersStayInTheirRanges() {
        val random = SeededRandom(7L)
        repeat(1_000) {
            val unit = random.nextFloat()
            assertTrue(unit >= 0f && unit < 1f)
            val ranged = random.nextFloat(-0.5f, 2f)
            assertTrue(ranged >= -0.5f && ranged < 2f)
            val whole = random.nextInt(3)
            assertTrue(whole in 0..2)
        }
    }

    /** A weight of 3 against 1 comes up about three times as often, and a weight below 1 still counts as 1. */
    @Test
    fun pickWeightedFollowsTheWeights() {
        val random = SeededRandom(11L)
        val counts = List(4_000) {
            random.pickWeighted(listOf("heavy", "light", "none")) {
                if (it ==
                    "heavy"
                ) {
                    3
                } else if (it == "light") {
                    1
                } else {
                    0
                }
            }
        }
            .groupingBy { it }.eachCount()
        assertTrue(counts.getValue("heavy") in 2_100..2_700)
        assertTrue(counts.getValue("light") in 600..1_000)
        assertTrue(counts.getValue("none") in 600..1_000)
    }

    /** Over many draws every item gets picked: no item is out of reach. */
    @Test
    fun pickReachesEveryItem() {
        val random = SeededRandom(3L)
        val picked = List(200) { random.pick(listOf("a", "b", "c")) }.toSet()
        assertEquals(setOf("a", "b", "c"), picked)
    }
}
