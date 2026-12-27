// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.apps

import android.os.UserManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests which profiles count as work profiles, whose apps get a briefcase. */
class WorkProfilesTest {

    @Test
    fun `a managed profile is a work profile`() {
        assertTrue(isWorkProfile(isOwnProfile = false, tellsType = true, type = UserManager.USER_TYPE_PROFILE_MANAGED))
    }

    /** They are second profiles too, but have nothing to do with work. */
    @Test
    fun `private space and cloned apps are not work`() {
        assertFalse(isWorkProfile(isOwnProfile = false, tellsType = true, type = UserManager.USER_TYPE_PROFILE_PRIVATE))
        assertFalse(isWorkProfile(isOwnProfile = false, tellsType = true, type = UserManager.USER_TYPE_PROFILE_CLONE))
        assertFalse(isWorkProfile(isOwnProfile = false, tellsType = true, type = null))
    }

    @Test
    fun `a second profile counts as work where Android does not tell its type`() {
        assertTrue(isWorkProfile(isOwnProfile = false, tellsType = false, type = null))
    }

    @Test
    fun `the own profile is never marked`() {
        assertFalse(isWorkProfile(isOwnProfile = true, tellsType = false, type = null))
        assertFalse(isWorkProfile(isOwnProfile = true, tellsType = true, type = UserManager.USER_TYPE_PROFILE_MANAGED))
    }
}
