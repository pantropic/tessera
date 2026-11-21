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
 * A separate activity (rather than a page of the home pager) so it gets its own task, back
 * stack and window background, and so the system "App info" page can link to it through the
 * `APPLICATION_PREFERENCES` intent.
 */
class SettingsActivity : ComponentActivity() {

    /** Enables edge-to-edge drawing and shows the settings UI. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TesseraTheme { SettingsApp(onExit = ::finish) }
        }
    }

    companion object {
        /** Intent that opens the settings screen from any context. */
        fun intent(context: Context): Intent = Intent(context, SettingsActivity::class.java)
    }
}
