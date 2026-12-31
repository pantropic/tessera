// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import android.media.session.PlaybackState
import androidx.compose.ui.geometry.Size
import me.ax4w.tessera.media.CustomControl
import me.ax4w.tessera.media.MediaCommand
import me.ax4w.tessera.media.MediaControls
import me.ax4w.tessera.media.mediaControls
import org.junit.Assert.assertEquals
import org.junit.Test

class MediaButtonsTest {

    private val music = MediaControls("music", playing = true)
    private val shuffle = CustomControl("shuffle", "Shuffle", 1)

    @Test
    fun aTileTheSizeOfAnIconHasNoButtons() {
        assertEquals(emptyList<List<MediaCommand>>(), mediaButtonRows(Size(56f, 56f), music))
        assertEquals(emptyList<List<MediaCommand>>(), mediaButtonRows(Size(300f, 56f), music))
    }

    @Test
    fun biggerTilesHaveMoreButtons() {
        assertEquals(listOf(listOf(MediaCommand.PlayPause)), mediaButtonRows(Size(80f, 80f), music))
        assertEquals(listOf(listOf(MediaCommand.PlayPause, MediaCommand.Next)), mediaButtonRows(Size(110f, 110f), music))
        assertEquals(
            listOf(
                listOf(MediaCommand.Previous, MediaCommand.PlayPause, MediaCommand.Next),
            ),
            mediaButtonRows(Size(144f, 110f), music),
        )
    }

    @Test
    fun aTallTileAddsTheAppsOwnButtonsAbove() {
        val rows = mediaButtonRows(Size(144f, 200f), music.copy(custom = listOf(shuffle)))
        assertEquals(listOf(MediaCommand.Custom(shuffle), MediaCommand.Output), rows.first())
    }

    @Test
    fun aButtonTheAppListsTwiceShowsOnce() {
        val twice = listOf(shuffle, shuffle.copy(icon = 2))
        assertEquals(listOf(shuffle), mediaControls("music", playing = true, actions = 0, custom = twice).custom)
    }

    @Test
    fun aPlayerThatCannotSkipWindsInstead() {
        val podcast = mediaControls(
            "podcast",
            playing = true,
            actions = PlaybackState.ACTION_REWIND or PlaybackState.ACTION_FAST_FORWARD,
            custom = emptyList(),
        )
        assertEquals(
            listOf(listOf(MediaCommand.Rewind, MediaCommand.PlayPause, MediaCommand.FastForward)),
            mediaButtonRows(Size(144f, 110f), podcast),
        )
    }
}
