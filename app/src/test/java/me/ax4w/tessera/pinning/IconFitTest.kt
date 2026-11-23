// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.pinning

import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests for [fitWithin]. */
class IconFitTest {

    @Test
    fun smallDrawablesKeepTheirSize() {
        assertEquals(100 to 50, fitWithin(100, 50, maxSide = 384))
    }

    @Test
    fun largeDrawablesShrinkKeepingProportions() {
        assertEquals(384 to 192, fitWithin(1536, 768, maxSide = 384))
        assertEquals(96 to 384, fitWithin(250, 1000, maxSide = 384))
    }

    @Test
    fun drawablesWithoutAnIntrinsicSizeUseTheMaximum() {
        assertEquals(384 to 384, fitWithin(-1, -1, maxSide = 384))
    }

    @Test
    fun extremeProportionsNeverCollapseToZero() {
        assertEquals(1 to 384, fitWithin(1, 100_000, maxSide = 384))
    }
}
