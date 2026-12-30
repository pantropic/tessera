// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ListIconStyleTest {
    @Test
    fun `the glyph is black on light fills and white on dark ones`() {
        assertEquals(Color.Black, readableOn(Color.Yellow))
        assertEquals(Color.White, readableOn(Color(0xFF102040)))
    }

    @Test
    fun `colors that would vanish into the surface are moved away from it`() {
        assertTrue(standingOut(Color.Black, dark = true).luminance() >= 0.25f)
        assertTrue(standingOut(Color.White, dark = false).luminance() <= 0.45f)
    }
}
