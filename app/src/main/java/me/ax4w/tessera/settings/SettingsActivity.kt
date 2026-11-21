// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import me.ax4w.tessera.ui.theme.TesseraTheme

/**
 * The launcher's settings screen.
 *
 * A separate activity (rather than a page of the home pager) so it gets its own task, back
 * stack and window background, and so the system "App info" page can link to it through the
 * `APPLICATION_PREFERENCES` intent.
 */
class SettingsActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TesseraTheme {
                Surface(Modifier.fillMaxSize()) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("Settings", style = MaterialTheme.typography.headlineMedium)
                    }
                }
            }
        }
    }

    companion object {
        /** Intent that opens the settings screen from any context. */
        fun intent(context: Context): Intent = Intent(context, SettingsActivity::class.java)
    }
}
