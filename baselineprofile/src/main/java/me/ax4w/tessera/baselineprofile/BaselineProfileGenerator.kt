// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Records the code paths of a typical Tessera session so they are compiled ahead of time: cold
 * start, scrolling the start grid, swiping to the app list and scrolling it, and opening the
 * settings. Run it with `./gradlew :app:generateBaselineProfile` (see RELEASING.md) on a device or
 * emulator where Tessera has been opened before, so onboarding does not take the place of the
 * start screen.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {

    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect(packageName = TARGET_PACKAGE, includeInStartupProfile = true) {
        pressHome()
        startActivityAndWait()

        // Start grid: wait for the first screen, then scroll down and back.
        device.wait(Until.hasObject(By.desc(SETTINGS_BUTTON)), UI_TIMEOUT_MS)
        scrollThrough(device)

        // App list: one swipe left from the start screen, then scroll it.
        device.swipe(Swipe.Left)
        device.wait(Until.hasObject(By.text(SEARCH_HINT)), UI_TIMEOUT_MS)
        scrollThrough(device)

        // Back to the start screen, then open the settings from its button.
        device.swipe(Swipe.Right)
        device.wait(Until.findObject(By.desc(SETTINGS_BUTTON)), UI_TIMEOUT_MS)?.click()
        device.wait(Until.hasObject(By.text(SETTINGS_TITLE)), UI_TIMEOUT_MS)
        scrollThrough(device)
        device.pressBack()
    }

    /** Flings down the screen's middle and back up, which covers a list or grid of any length. */
    private fun scrollThrough(device: UiDevice) {
        repeat(SCROLL_ROUNDS) {
            device.swipe(Swipe.Up)
            device.waitForIdle()
            device.swipe(Swipe.Down)
            device.waitForIdle()
        }
    }

    /** The four swipes the script needs, as fractions of the screen: start x, start y, end x, end y. */
    private enum class Swipe(val x0: Float, val y0: Float, val x1: Float, val y1: Float) {
        Left(0.85f, 0.5f, 0.15f, 0.5f),
        Right(0.15f, 0.5f, 0.85f, 0.5f),
        Up(0.5f, 0.75f, 0.5f, 0.25f),
        Down(0.5f, 0.25f, 0.5f, 0.75f),
    }

    /** Performs [swipe] across the screen. */
    private fun UiDevice.swipe(swipe: Swipe) {
        val w = displayWidth
        val h = displayHeight
        swipe((w * swipe.x0).toInt(), (h * swipe.y0).toInt(), (w * swipe.x1).toInt(), (h * swipe.y1).toInt(), SWIPE_STEPS)
    }

    private companion object {
        const val TARGET_PACKAGE = "me.ax4w.tessera"

        // Strings the app shows (strings_start.xml, strings_applist.xml, strings_settings.xml).
        const val SETTINGS_BUTTON = "Launcher settings"
        const val SEARCH_HINT = "Search apps"
        const val SETTINGS_TITLE = "Settings"

        const val UI_TIMEOUT_MS = 5_000L
        const val SCROLL_ROUNDS = 3
        const val SWIPE_STEPS = 20
    }
}
