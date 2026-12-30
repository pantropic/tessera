// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.stats

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.health.connect.AggregateRecordsRequest
import android.health.connect.AggregateRecordsResponse
import android.health.connect.HealthConnectException
import android.health.connect.HealthConnectManager
import android.health.connect.TimeInstantRangeFilter
import android.health.connect.datatypes.StepsRecord
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.OutcomeReceiver
import android.os.Process
import android.os.StatFs
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.suspendCancellableCoroutine
import me.ax4w.tessera.clock.ClockReading
import me.ax4w.tessera.live.DeviceFace

/** How often usage and steps are read again while they are on screen. */
private val REFRESH_MILLIS = TimeUnit.MINUTES.toMillis(5)

private const val STOP_TIMEOUT_MILLIS = 5_000L

/** The permission to read steps from Health Connect. */
const val READ_STEPS = "android.permission.health.READ_STEPS"

/** Whether this Android has Health Connect built in. */
val stepsSupported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE

/** Whether Tessera may read today's steps. */
fun Context.hasStepsPermission(): Boolean = checkSelfPermission(READ_STEPS) == PackageManager.PERMISSION_GRANTED

/** Whether the user has given Tessera usage access. */
fun Context.hasUsageAccess(): Boolean =
    getSystemService(AppOpsManager::class.java)
        .unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName) == AppOpsManager.MODE_ALLOWED

/**
 * Numbers about the phone for tiles: battery and storage, app usage, steps. Read only while a tile
 * listens, which is while the launcher is visible.
 *
 * @param clock its minutes set the pace of reading again.
 * @param scope shares one reading among all tiles.
 */
class StatsRepository(private val context: Context, clock: Flow<ClockReading>, scope: CoroutineScope) {

    private val ticks = clock.map { it.minuteMillis / REFRESH_MILLIS }.distinctUntilChanged()

    /** Battery level, charging and free storage; again whenever the battery changes. */
    val device: Flow<DeviceFace> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                trySend(intent.toDeviceFace())
            }
        }
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        awaitClose { context.unregisterReceiver(receiver) }
    }.distinctUntilChanged()

    /** Today's minutes in front by package; empty without usage access. */
    val usage: Flow<Map<String, Long>> = ticks.map { readUsage() }
        .flowOn(Dispatchers.IO)
        .shareIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS, replayExpirationMillis = 0), replay = 1)

    /** Today's steps, or null if unknown. */
    val steps: Flow<Long?> = ticks.map { if (stepsSupported && context.hasStepsPermission()) readSteps() else null }
        .flowOn(Dispatchers.IO)
        .shareIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS, replayExpirationMillis = 0), replay = 1)

    private fun Intent.toDeviceFace(): DeviceFace {
        val scale = getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        return DeviceFace(
            batteryPercent = getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 / scale,
            charging = getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0,
            freeBytes = runCatching { StatFs(Environment.getDataDirectory().path).availableBytes }.getOrDefault(0L),
        )
    }

    private fun readUsage(): Map<String, Long> {
        if (!context.hasUsageAccess()) return emptyMap()
        val midnight = startOfToday().toEpochMilli()
        val now = System.currentTimeMillis()
        val log = context.getSystemService(UsageStatsManager::class.java).queryEvents(midnight, now) ?: return emptyMap()
        val event = UsageEvents.Event()
        val events = buildList {
            while (log.getNextEvent(event)) {
                val resumed = event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
                if (resumed || event.eventType == UsageEvents.Event.ACTIVITY_PAUSED) {
                    add(UsageEvent(event.packageName, event.className.orEmpty(), resumed, event.timeStamp))
                }
            }
        }
        return minutesInFront(events, midnight, now)
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private suspend fun readSteps(): Long? = suspendCancellableCoroutine { continuation ->
        val range = TimeInstantRangeFilter.Builder().setStartTime(startOfToday()).setEndTime(Instant.now()).build()
        val request = AggregateRecordsRequest.Builder<Long>(range).addAggregationType(StepsRecord.STEPS_COUNT_TOTAL).build()
        val receiver = object : OutcomeReceiver<AggregateRecordsResponse<Long>, HealthConnectException> {
            override fun onResult(result: AggregateRecordsResponse<Long>) {
                if (continuation.isActive) continuation.resume(result.get(StepsRecord.STEPS_COUNT_TOTAL))
            }

            override fun onError(error: HealthConnectException) {
                Log.w("StatsRepository", "Could not read the steps", error)
                if (continuation.isActive) continuation.resume(null)
            }
        }
        val manager = context.getSystemService(HealthConnectManager::class.java)
        runCatching { manager.aggregate(request, Dispatchers.IO.asExecutor(), receiver) }
            .onFailure { if (continuation.isActive) continuation.resume(null) }
    }

    private fun startOfToday(): Instant = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant()
}
