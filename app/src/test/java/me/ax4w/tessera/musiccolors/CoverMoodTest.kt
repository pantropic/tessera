// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.musiccolors

import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests judging a cover's mood from how much strong color it has. */
class CoverMoodTest {

    private val grey = 0xFF808080.toInt()
    private val nearBlack = 0xFF101418.toInt()
    private val paleBlue = 0xFFC8D4E0.toInt()
    private val brightRed = 0xFFE53935.toInt()
    private val brightYellow = 0xFFFDD835.toInt()

    private fun cover(vararg parts: Pair<Int, Int>): IntArray = parts.flatMap { (color, count) -> List(count) { color } }.toIntArray()

    @Test
    fun aMutedCoverIsCalm() {
        assertEquals(CoverMood.Calm, CoverMood.of(cover(grey to 50, nearBlack to 40, paleBlue to 10)))
    }

    @Test
    fun aColorfulCoverIsVivid() {
        assertEquals(CoverMood.Vivid, CoverMood.of(cover(brightRed to 50, brightYellow to 30, nearBlack to 20)))
    }

    /** A dark cover with one bright spot is neither: either kind of background fits. */
    @Test
    fun aCoverWithSomeColorIsInBetween() {
        assertEquals(CoverMood.Between, CoverMood.of(cover(brightRed to 30, nearBlack to 70)))
    }

    @Test
    fun noPixelsIsCalm() {
        assertEquals(CoverMood.Calm, CoverMood.of(IntArray(0)))
    }
}
