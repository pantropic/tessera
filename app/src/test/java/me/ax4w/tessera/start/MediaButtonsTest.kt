// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.ui.geometry.Size
import me.ax4w.tessera.media.MediaCommand
import org.junit.Assert.assertEquals
import org.junit.Test

class MediaButtonsTest {

    @Test
    fun aTileTheSizeOfAnIconHasNoButtons() {
        assertEquals(emptyList<MediaCommand>(), mediaCommands(Size(56f, 56f)))
        assertEquals(emptyList<MediaCommand>(), mediaCommands(Size(300f, 56f)))
    }

    @Test
    fun biggerTilesHaveMoreButtons() {
        assertEquals(listOf(MediaCommand.PlayPause), mediaCommands(Size(80f, 80f)))
        assertEquals(listOf(MediaCommand.PlayPause, MediaCommand.Next), mediaCommands(Size(110f, 110f)))
        assertEquals(MediaCommand.entries, mediaCommands(Size(240f, 110f)))
    }
}
