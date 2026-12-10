// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.clock

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.DateFormat
import androidx.core.content.ContextCompat
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.shareIn

/** How long the system broadcasts stay registered after the last clock tile stops listening (a rotation, say). */
private const val STOP_TIMEOUT_MILLIS = 5_000L

/**
 * The time, time zone, 12/24-hour choice and next alarm, for clock faces.
 *
 * Nothing ticks on its own: the system's minute tick, time and zone changes and next-alarm changes are
 * broadcasts, received only while a clock face listens. Faces listen while the launcher is visible, so
 * in the background nothing runs at all; coming back reads the clock afresh.
 *
 * @param context the application context.
 * @param scope long-lived scope that shares one set of receivers among all clock tiles.
 */
class ClockRepository(private val context: Context, scope: CoroutineScope) {

    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    /** The current reading; emits on every new minute and whenever the clock, zone, format or alarm changes. */
    val reading: Flow<ClockReading> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                trySend(read())
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED)
        }
        // System broadcasts reach a receiver that is not exported; no other app can send it anything.
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        send(read())
        awaitClose { context.unregisterReceiver(receiver) }
    }
        .distinctUntilChanged()
        // A stale reading must never show when the launcher comes back, so the last one expires at once.
        .shareIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS, replayExpirationMillis = 0), replay = 1)

    /** Reads the clock now. */
    private fun read() = ClockReading(
        minuteMillis = minuteStart(System.currentTimeMillis()),
        zoneId = ZoneId.systemDefault().id,
        is24Hour = DateFormat.is24HourFormat(context),
        nextAlarmMillis = alarmManager.nextAlarmClock?.triggerTime,
    )
}
