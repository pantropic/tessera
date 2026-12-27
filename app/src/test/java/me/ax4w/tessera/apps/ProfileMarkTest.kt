// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.apps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Tests which profiles' apps get which mark on their icon. */
class ProfileMarkTest {

    @Test
    fun `work and cloned apps get their own marks`() {
        assertEquals(ProfileMark.Work, ProfileMark.of(ProfileKind.Work))
        assertEquals(ProfileMark.Clone, ProfileMark.of(ProfileKind.Clone))
    }

    /** The private space is a second profile too, but neither work nor a clone. */
    @Test
    fun `personal apps and other profiles are not marked`() {
        assertNull(ProfileMark.of(ProfileKind.Own))
        assertNull(ProfileMark.of(ProfileKind.Other))
    }

    @Test
    fun `a second profile counts as work where Android does not tell its kind`() {
        assertEquals(ProfileMark.Work, ProfileMark.of(ProfileKind.Untold))
    }
}
