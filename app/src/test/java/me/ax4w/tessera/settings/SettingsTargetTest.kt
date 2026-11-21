// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Tests for [SettingsTarget.fromName]. */
class SettingsTargetTest {

    @Test
    fun everyTargetRoundTripsThroughItsName() {
        for (target in SettingsTarget.entries) assertEquals(target, SettingsTarget.fromName(target.name))
    }

    @Test
    fun missingOrUnknownNamesGiveNoTarget() {
        assertNull(SettingsTarget.fromName(null))
        assertNull(SettingsTarget.fromName("Nonsense"))
    }
}
