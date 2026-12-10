// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.weather

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import me.ax4w.tessera.settings.SettingsActivity
import me.ax4w.tessera.settings.SettingsTarget
import me.ax4w.tessera.ui.startActivitySafely
import me.ax4w.tessera.ui.theme.TesseraTheme

/**
 * The weather screen, opened by tapping the Weather tile: current conditions, today's high and low,
 * the next hours and the coming days.
 *
 * Its own activity and task, like [SettingsActivity], so going home from it is an ordinary
 * app-to-home transition and the launcher's pager is left alone.
 */
class WeatherActivity : ComponentActivity() {

    /** Enables edge-to-edge drawing and shows the weather. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TesseraTheme {
                WeatherRoute(
                    onBack = ::finish,
                    onOpenSettings = { startActivitySafely(SettingsActivity.intent(this, SettingsTarget.Weather)) },
                )
            }
        }
    }

    companion object {
        /**
         * Intent that opens the weather screen from any context, in its own task (empty
         * `taskAffinity` in the manifest). `CLEAR_TASK` keeps instances from stacking.
         */
        fun intent(context: Context): Intent = Intent(context, WeatherActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    }
}
