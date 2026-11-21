// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.notifications

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Whether the user has given Tessera notification access, which notification counts and previews
 * and the now-playing cover all need. The system gives no callback for it, so call [refresh]
 * whenever the launcher or the settings come to the foreground.
 *
 * @param context the application context.
 */
class NotificationAccess(private val context: Context) {

    /** The listener service; the media session manager also needs it to know who is asking. */
    val listener: ComponentName = ComponentName(context, TesseraNotificationListener::class.java)

    private val state = MutableStateFlow(isGranted())

    /** Whether notification access is granted as of the last [refresh]. */
    val granted: StateFlow<Boolean> = state.asStateFlow()

    /** Asks the system again. */
    fun refresh() {
        state.value = isGranted()
    }

    /**
     * The system screen where the user grants Tessera access: the detail page of Tessera's listener
     * (Android 11 and later, which the minimum SDK covers), as a new task so it works from any context.
     */
    fun settingsIntent(): Intent =
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
            .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, listener.flattenToString())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun isGranted(): Boolean =
        context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)
}
