// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.baselineprofile

import android.app.UiAutomation
import android.graphics.PointF
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Records the code paths of a typical Tessera session so they are compiled ahead of time: cold
 * start, scrolling the start grid, swiping to the app list and scrolling it, opening the
 * settings, and dragging a tile through the grid. Run it with `./gradlew :app:generateBaselineProfile` (see RELEASING.md) on a device or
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

        // Drag the top-start tile through the grid and drop it back where it was, then leave edit mode.
        // On an empty spot the hold opens the settings instead, which the last back press closes.
        device.wait(Until.hasObject(By.desc(SETTINGS_BUTTON)), UI_TIMEOUT_MS)
        dragThroughGrid(device)
        device.waitForIdle()
        device.pressBack()
        device.waitForIdle()
    }

    /**
     * Holds the top-start tile past the long-press timeout (edit mode and drag start in one gesture), moves it
     * through [DRAG_PATH] at about 60 Hz so the preview reflows around other tiles, and lifts where it started.
     */
    private fun dragThroughGrid(device: UiDevice) {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val w = device.displayWidth.toFloat()
        val h = device.displayHeight.toFloat()
        val start = PointF(DRAG_START.first * w, DRAG_START.second * h)
        val down = SystemClock.uptimeMillis()
        automation.inject(MotionEvent.ACTION_DOWN, down, start)
        SystemClock.sleep(ViewConfiguration.getLongPressTimeout() + HOLD_EXTRA_MS)
        var from = start
        for (to in DRAG_PATH.map { (x, y) -> PointF(x * w, y * h) } + start) {
            for (i in 1..DRAG_STEPS) {
                SystemClock.sleep(FRAME_MS)
                val t = i / DRAG_STEPS.toFloat()
                automation.inject(MotionEvent.ACTION_MOVE, down, PointF(from.x + (to.x - from.x) * t, from.y + (to.y - from.y) * t))
            }
            from = to
        }
        automation.inject(MotionEvent.ACTION_UP, down, from)
    }

    /** Injects one touchscreen event at [at] and waits until the system has taken it. */
    private fun UiAutomation.inject(action: Int, downTime: Long, at: PointF) {
        val event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, at.x, at.y, 0)
        event.source = InputDevice.SOURCE_TOUCHSCREEN
        injectInputEvent(event, true)
        event.recycle()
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

        /** The drag: where the held tile starts and the points it passes, as fractions of the screen. */
        val DRAG_START = 0.2f to 0.18f
        val DRAG_PATH = listOf(0.5f to 0.2f, 0.8f to 0.35f, 0.5f to 0.5f, 0.2f to 0.4f)
        const val DRAG_STEPS = 15
        const val HOLD_EXTRA_MS = 300L
        const val FRAME_MS = 16L
    }
}
