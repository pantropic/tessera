// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.ax4w.tessera.home.ClosingAppRelay
import me.ax4w.tessera.home.EnterAnimationSignal
import me.ax4w.tessera.home.GestureNavContract
import me.ax4w.tessera.home.HomeScreen
import me.ax4w.tessera.home.HomeSignal
import me.ax4w.tessera.home.isAlreadyOnHome
import me.ax4w.tessera.onboarding.OnboardingGate
import me.ax4w.tessera.ui.theme.TesseraTheme
import me.ax4w.tessera.widgets.WidgetHost

/**
 * The home screen activity.
 *
 * Android starts it for the HOME intent once Tessera is the default home app. Because it is
 * `singleTask`, pressing home while it is already open arrives in [onNewIntent], which updates
 * [homeSignal] so the UI can return to its initial state (animated only if already on home); the system's
 * [GestureNavContract], when the user swiped home from an app, goes to [closingApps]. On first run the setup
 * ([OnboardingGate]) comes before the home screen. While music plays with colors from music on, the theme
 * and the start screen's background follow its cover ([me.ax4w.tessera.musiccolors.MusicColorsRepository]).
 */
class MainActivity : ComponentActivity() {

    /** Updated on every home intent; see [HomeSignal] for animate versus snap. */
    private val homeSignal = mutableStateOf(HomeSignal())

    /** Passes the system's "where does this app go?" from a home intent to the start screen. */
    private val closingApps = ClosingAppRelay()

    /** Tells the start screen when the system is done animating this window in, so its tiles enter then. */
    private val enterAnimations = EnterAnimationSignal()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val musicColorsRepository = (application as TesseraApp).container.musicColorsRepository
        setContent {
            // Collected only while the launcher is visible: music playing elsewhere costs nothing.
            val music by musicColorsRepository.colors.collectAsStateWithLifecycle(initialValue = null)
            TesseraTheme(musicColors = music?.themeColors) {
                OnboardingGate {
                    HomeScreen(
                        homeSignal = homeSignal.value,
                        closingApps = closingApps,
                        enterAnimations = enterAnimations,
                        musicBackdrop = music?.backdrop,
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // Widgets only need updates while the launcher is visible.
        (application as TesseraApp).container.widgetHost.startListening()
    }

    override fun onEnterAnimationComplete() {
        super.onEnterAnimationComplete()
        enterAnimations.complete()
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
    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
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
            val alreadyOnHome = isAlreadyOnHome(
                hasWindowFocus = hasWindowFocus(),
                started = lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED),
                intentFlags = intent.flags,
            )
            // Answered right here: the system picks its animation's target moments after asking, and an
            // answer that arrives later is not used. Read (and removed) even while the setting is off.
            GestureNavContract.fromIntent(intent)?.let(closingApps::answer)
            homeSignal.value = homeSignal.value.next(animate = alreadyOnHome)
        }
    }
}
