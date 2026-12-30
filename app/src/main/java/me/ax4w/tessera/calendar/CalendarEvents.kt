// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.calendar

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * An event of the user's calendars.
 *
 * @property start when it begins, in epoch milliseconds; for an [allDay] event the start of its day here.
 * @property end when it ends, likewise.
 */
data class CalendarEvent(val title: String, val start: Long, val end: Long, val allDay: Boolean)

/** The start of the day in [zone] that an all-day event stores as [utcMillis], midnight in UTC. */
fun allDayToLocal(utcMillis: Long, zone: ZoneId): Long =
    Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()

/** The day of [millis] in [zone]. */
fun dayOf(millis: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

/**
 * The event to show at [now]: today's next or running one, else an all-day one today, else the next on
 * a later day. An all-day event never hides an appointment of the same day.
 */
fun nextEvent(events: List<CalendarEvent>, now: Long, zone: ZoneId): CalendarEvent? {
    val today = dayOf(now, zone)
    return events
        .filter { it.end > now }
        .minWithOrNull(compareBy({ maxOf(dayOf(it.start, zone), today) }, { it.allDay }, { it.start }))
}
