// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.home

import android.content.Intent

/**
 * One "go home" event delivered to the UI by `MainActivity.onNewIntent`.
 *
 * @property count increases with every event, so equal [animate] values still count as new.
 * @property animate true when the user was already looking at the launcher (reset animated, after
 *   the system's own gesture feedback); false when returning from settings or another app, where
 *   the UI must already be in its home state when the window becomes visible.
 */
data class HomeSignal(val count: Int = 0, val animate: Boolean = false) {
    /** The next event, animated or snapped. */
    fun next(animate: Boolean) = HomeSignal(count + 1, animate)
}

/**
 * Whether a home intent arrived while the launcher was already on screen (Launcher3's
 * `alreadyOnHome`). Only then is an animated return to the start page wanted. Coming back from
 * another task the system brings the launcher to the front ([Intent.FLAG_ACTIVITY_BROUGHT_TO_FRONT])
 * and animates the window itself, so the content must snap instead of moving under that transition.
 *
 * @param hasWindowFocus the activity's window has input focus (false while stopped or covered)
 * @param started the activity is at least STARTED
 * @param intentFlags `Intent.flags` of the home intent
 */
fun isAlreadyOnHome(hasWindowFocus: Boolean, started: Boolean, intentFlags: Int): Boolean =
    hasWindowFocus && started && (intentFlags and Intent.FLAG_ACTIVITY_BROUGHT_TO_FRONT) == 0
