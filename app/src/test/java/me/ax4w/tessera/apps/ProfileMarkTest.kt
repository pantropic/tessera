// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.apps

import android.os.UserManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Tests which profiles' apps get which mark on their icon. */
class ProfileMarkTest {

    @Test
    fun `work and cloned apps get their own marks`() {
        assertEquals(ProfileMark.Work, markOf(UserManager.USER_TYPE_PROFILE_MANAGED))
        assertEquals(ProfileMark.Clone, markOf(UserManager.USER_TYPE_PROFILE_CLONE))
    }

    /** They are second profiles too, but neither work nor a clone. */
    @Test
    fun `private space and unknown profiles are not marked`() {
        assertNull(markOf(UserManager.USER_TYPE_PROFILE_PRIVATE))
        assertNull(markOf(null))
    }

    @Test
    fun `a second profile counts as work where Android does not tell its type`() {
        assertEquals(ProfileMark.Work, ProfileMark.of(isOwnProfile = false, tellsType = false, type = null))
    }

    @Test
    fun `the own profile is never marked`() {
        assertNull(ProfileMark.of(isOwnProfile = true, tellsType = false, type = null))
        assertNull(ProfileMark.of(isOwnProfile = true, tellsType = true, type = UserManager.USER_TYPE_PROFILE_MANAGED))
    }

    /** The mark of another profile of [type] on an Android version that tells it. */
    private fun markOf(type: String?) = ProfileMark.of(isOwnProfile = false, tellsType = true, type = type)
}
