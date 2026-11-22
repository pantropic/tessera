// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.notifications

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for [mayHaveRestrictedSettings]. */
class RestrictedSettingsTest {

    /** Before Android 13 nothing is restricted, whoever installed the app. */
    @Test
    fun `no restriction before android 13`() {
        assertFalse(mayHaveRestrictedSettings(sdk = 32, installer = null))
        assertFalse(mayHaveRestrictedSettings(sdk = 31, installer = "com.example.files"))
    }

    /** Apps from a known store are not restricted. */
    @Test
    fun `store installs are not restricted`() {
        assertFalse(mayHaveRestrictedSettings(sdk = 37, installer = "com.android.vending"))
        assertFalse(mayHaveRestrictedSettings(sdk = 33, installer = "com.sec.android.app.samsungapps"))
    }

    /** adb, unknown and file-manager installs, and F-Droid's client, may be restricted. */
    @Test
    fun `sideloads may be restricted from android 13`() {
        assertTrue(mayHaveRestrictedSettings(sdk = 33, installer = null))
        assertTrue(mayHaveRestrictedSettings(sdk = 37, installer = "com.google.android.packageinstaller"))
        assertTrue(mayHaveRestrictedSettings(sdk = 34, installer = "org.fdroid.fdroid"))
    }
}
