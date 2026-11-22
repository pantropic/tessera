// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import me.ax4w.tessera.ui.theme.TesseraTheme

/**
 * The launcher's settings screen.
 *
 * A separate activity (rather than a page of the home pager) so it gets its own task (see
 * [intent]), back stack and window background, and so the system "App info" page can link to it through the
 * `APPLICATION_PREFERENCES` intent.
 */
class SettingsActivity : ComponentActivity() {

    /** Enables edge-to-edge drawing and shows the settings UI. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val target = SettingsTarget.fromName(intent.getStringExtra(EXTRA_TARGET))
        setContent {
            TesseraTheme { SettingsApp(onExit = ::finish, initialTarget = target) }
        }
    }

    companion object {
        /** Extra holding the [SettingsTarget] to scroll to, by name. */
        private const val EXTRA_TARGET = "me.ax4w.tessera.extra.SETTINGS_TARGET"

        /**
         * Intent that opens the settings screen from any context, scrolled to [target] if given.
         *
         * Settings runs in its own task (empty `taskAffinity` in the manifest) so the home
         * gesture is an ordinary app-to-home transition instead of the launcher's task finishing
         * activities under the system animation. `CLEAR_TASK` makes a still-backgrounded instance
         * restart, so the [target] is always honored and instances never stack.
         */
        fun intent(context: Context, target: SettingsTarget? = null): Intent =
            Intent(context, SettingsActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                target?.let { putExtra(EXTRA_TARGET, it.name) }
            }
    }
}
