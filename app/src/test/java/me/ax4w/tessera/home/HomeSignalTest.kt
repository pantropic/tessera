// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.home

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests the animate-or-snap decision for home intents and the [HomeSignal] counter. */
class HomeSignalTest {
    private val homeFlags = Intent.FLAG_ACTIVITY_NEW_TASK

    @Test
    fun focusedAndStartedWithoutBroughtToFrontIsAlreadyOnHome() {
        assertTrue(isAlreadyOnHome(hasWindowFocus = true, started = true, intentFlags = homeFlags))
    }

    @Test
    fun broughtToFrontMeansReturning() {
        val flags = homeFlags or Intent.FLAG_ACTIVITY_BROUGHT_TO_FRONT
        assertFalse(isAlreadyOnHome(hasWindowFocus = true, started = true, intentFlags = flags))
    }

    @Test
    fun withoutFocusOrStartMeansReturning() {
        assertFalse(isAlreadyOnHome(hasWindowFocus = false, started = true, intentFlags = homeFlags))
        assertFalse(isAlreadyOnHome(hasWindowFocus = true, started = false, intentFlags = homeFlags))
    }

    @Test
    fun nextAlwaysIncrementsCount() {
        val first = HomeSignal().next(animate = true)
        val second = first.next(animate = true)
        assertEquals(1, first.count)
        assertEquals(2, second.count)
        assertTrue(second.animate)
    }
}
