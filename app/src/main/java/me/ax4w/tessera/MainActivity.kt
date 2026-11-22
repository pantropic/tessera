// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableIntStateOf
import me.ax4w.tessera.home.HomeScreen
import me.ax4w.tessera.onboarding.OnboardingGate
import me.ax4w.tessera.ui.theme.TesseraTheme
import me.ax4w.tessera.widgets.WidgetHost

/**
 * The home screen activity.
 *
 * Android starts it for the HOME intent once Tessera is the default home app. Because it is
 * `singleTask`, pressing home while it is already open arrives in [onNewIntent], which bumps
 * [homeSignal] so the UI can return to its initial state. On first run the setup
 * ([OnboardingGate]) comes before the home screen.
 */
class MainActivity : ComponentActivity() {

    /** Incremented on every home press while Tessera is in front. */
    private val homeSignal = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TesseraTheme {
                OnboardingGate { HomeScreen(homeSignal = homeSignal.intValue) }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // Widgets only need updates while the launcher is visible.
        (application as TesseraApp).container.widgetHost.startListening()
    }

    override fun onStop() {
        super.onStop()
        (application as TesseraApp).container.widgetHost.stopListening()
    }

    /**
     * Receives the result of a widget's configuration screen, which the platform only reports
     * through this callback (`AppWidgetHost.startAppWidgetConfigureActivityForResult` has no
     * Activity Result API variant). Everything else goes to the Activity Result registry as usual.
     */
    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == WidgetHost.REQUEST_CONFIGURE) {
            (application as TesseraApp).container.widgetHost.onConfigureResult(resultCode)
        } else {
            super.onActivityResult(requestCode, resultCode, data)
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
