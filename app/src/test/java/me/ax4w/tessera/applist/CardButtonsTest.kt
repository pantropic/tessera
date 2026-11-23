// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests how an options card spreads its buttons over rows. */
class CardButtonsTest {

    /** Up to three buttons share one row; four make two rows of two. */
    @Test
    fun fourButtonsWrapIntoTwoRows() {
        assertEquals(1, cardButtonsPerRow(1))
        assertEquals(2, cardButtonsPerRow(2))
        assertEquals(3, cardButtonsPerRow(3))
        assertEquals(2, cardButtonsPerRow(4))
    }
}
