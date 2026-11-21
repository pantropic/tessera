// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableIntStateOf
import me.ax4w.tessera.home.HomeScreen
import me.ax4w.tessera.ui.theme.TesseraTheme

/**
 * The home screen activity.
 *
 * Android starts it for the HOME intent once Tessera is the default home app. Because it is
 * `singleTask`, pressing home while it is already open arrives in [onNewIntent], which bumps
 * [homeSignal] so the UI can return to its initial state.
 */
class MainActivity : ComponentActivity() {

    /** Incremented on every home press while Tessera is in front. */
    private val homeSignal = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TesseraTheme {
                HomeScreen(homeSignal = homeSignal.intValue)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // The user may have granted or revoked notification access while away.
        (application as TesseraApp).container.notificationAccess.refresh()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            homeSignal.intValue++
        }
    }
}
