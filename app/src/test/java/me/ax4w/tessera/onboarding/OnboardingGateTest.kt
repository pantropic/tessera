// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.onboarding

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for [shouldShowOnboarding]. */
class OnboardingGateTest {

    /** A fresh install has neither a finished setup nor a start screen. */
    @Test
    fun `fresh install shows onboarding`() {
        assertTrue(shouldShowOnboarding(completed = false, layoutSeeded = false))
    }

    /** An install that already has a start screen (an update) skips the setup. */
    @Test
    fun `existing layout skips onboarding`() {
        assertFalse(shouldShowOnboarding(completed = false, layoutSeeded = true))
    }

    /** A finished setup is never shown again, even if the layout is gone. */
    @Test
    fun `completed onboarding is not shown again`() {
        assertFalse(shouldShowOnboarding(completed = true, layoutSeeded = false))
        assertFalse(shouldShowOnboarding(completed = true, layoutSeeded = true))
    }
}
