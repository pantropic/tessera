// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.calendar

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.CalendarContract
import android.provider.CalendarContract.Attendees
import android.provider.CalendarContract.Instances
import android.util.Log
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import me.ax4w.tessera.clock.ClockReading

/** How far ahead events are looked up: within a week a weekday names the day. */
private val HORIZON_MILLIS = TimeUnit.DAYS.toMillis(6)

/** Whether Tessera may read the user's calendars. */
fun Context.hasCalendarPermission(): Boolean =
    checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

/**
 * The date and the user's next event. Reads the calendars once a day and when they change, only while
 * something listens; without the permission there is only the date.
 *
 * @param clock the time, from [me.ax4w.tessera.clock.ClockRepository].
 */
class CalendarRepository(private val context: Context, clock: Flow<ClockReading>) {

    @OptIn(ExperimentalCoroutinesApi::class)
    private val events: Flow<List<CalendarEvent>> = clock
        .map { reading -> ZoneId.of(reading.zoneId).let { it to dayOf(reading.minuteMillis, it) } }
        .distinctUntilChanged()
        .flatMapLatest { (zone, _) -> changes().map { read(zone) } }
        .flowOn(Dispatchers.IO)

    /** The time and the event to show with it, if any. */
    val reading: Flow<Pair<ClockReading, CalendarEvent?>> = combine(clock, events) { now, events ->
        now to nextEvent(events, now.minuteMillis, ZoneId.of(now.zoneId))
    }

    /** Emits at once, then whenever a calendar changes. */
    private fun changes(): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        if (context.hasCalendarPermission()) {
            context.contentResolver.registerContentObserver(CalendarContract.CONTENT_URI, true, observer)
        }
        send(Unit)
        awaitClose { context.contentResolver.unregisterContentObserver(observer) }
    }.conflate()

    /** The events from now to [HORIZON_MILLIS] ahead in the calendars the user shows, without declined ones. */
    private fun read(zone: ZoneId): List<CalendarEvent> {
        if (!context.hasCalendarPermission()) return emptyList()
        val now = System.currentTimeMillis()
        // All-day events are stored in UTC, so today's may lie up to a day before.
        val from = now - TimeUnit.DAYS.toMillis(1)
        val uri = Instances.CONTENT_URI.buildUpon()
            .also { ContentUris.appendId(it, from) }
            .also { ContentUris.appendId(it, now + HORIZON_MILLIS) }
            .build()
        val columns = arrayOf(Instances.TITLE, Instances.BEGIN, Instances.END, Instances.ALL_DAY)
        val shown = "${Instances.VISIBLE} = 1 AND ${Instances.SELF_ATTENDEE_STATUS} != ${Attendees.ATTENDEE_STATUS_DECLINED}"
        return runCatching {
            context.contentResolver.query(uri, columns, shown, null, "${Instances.BEGIN} ASC")?.use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        val allDay = cursor.getInt(3) != 0
                        val local = { millis: Long -> if (allDay) allDayToLocal(millis, zone) else millis }
                        add(CalendarEvent(cursor.getString(0).orEmpty(), local(cursor.getLong(1)), local(cursor.getLong(2)), allDay))
                    }
                }
            }
        }.onFailure { Log.w("CalendarRepository", "Could not read the calendars", it) }.getOrNull().orEmpty()
    }
}
