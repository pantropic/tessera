// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.musiccolors

import me.ax4w.tessera.colorthemes.ColorMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests putting a song's look together and when a change of it may fade in. */
class MusicLookTest {

    private val cover = IntArray(100) { if (it < 60) 0xFFE53935.toInt() else 0xFF1E88E5.toInt() }

    @Test
    fun aSongsLookIsTheSameEveryTime() {
        assertEquals(MusicLook.of(cover, "Song", "Band"), MusicLook.of(cover, "Song", "Band"))
    }

    /** Songs of one album share the cover's colors but each gets its own background. */
    @Test
    fun songsWithTheSameCoverShareColorsNotTheBackground() {
        val first = MusicLook.of(cover, "First", "Band")
        val second = MusicLook.of(cover, "Second", "Band")
        assertEquals(first?.coverColors, second?.coverColors)
        assertNotEquals(first?.backdrop, second?.backdrop)
    }

    /** The cover is mostly red with some blue: both become colors, red first. */
    @Test
    fun theCoversMainColorComesFirst() {
        val colors = MusicLook.of(cover, "Song", "Band")!!.coverColors
        assertEquals(2, colors.size)
        val hue = ColorMath.toHsv(colors.first()).hue
        assertTrue(hue < 20f || hue > 340f)
    }

    @Test
    fun aCoverWithoutPixelsHasNoLook() {
        assertNull(MusicLook.of(IntArray(0), "Song", "Band"))
    }

    /** Coming back to the launcher snaps to the new look; once it has been on screen a moment, changes fade. */
    @Test
    fun changesFadeOnlyOnceTheLauncherHasBeenOnScreenAMoment() {
        assertFalse(mayFadeMusicLook(resumedAtMs = null, nowMs = 10_000L))
        assertFalse(mayFadeMusicLook(resumedAtMs = 10_000L, nowMs = 10_000L + MUSIC_LOOK_SETTLE_MS - 1))
        assertTrue(mayFadeMusicLook(resumedAtMs = 10_000L, nowMs = 10_000L + MUSIC_LOOK_SETTLE_MS))
    }
}
