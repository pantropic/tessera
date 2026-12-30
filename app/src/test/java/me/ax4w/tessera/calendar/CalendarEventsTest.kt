// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.calendar

import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CalendarEventsTest {

    private val zone = ZoneId.of("America/New_York")

    private fun at(day: Int, hour: Int) = LocalDateTime.of(2027, 3, day, hour, 0).atZone(zone).toInstant().toEpochMilli()

    private fun event(title: String, day: Int, from: Int, to: Int) = CalendarEvent(title, at(day, from), at(day, to), allDay = false)

    private fun allDay(title: String, day: Int) = CalendarEvent(title, at(day, 0), at(day + 1, 0), allDay = true)

    private fun nextAt(hour: Int, vararg events: CalendarEvent) = nextEvent(events.toList(), at(3, hour), zone)?.title

    @Test
    fun endedEventsAreLeftOut() {
        assertEquals("later", nextAt(12, event("over", 3, 8, 9), event("later", 3, 15, 16)))
        assertNull(nextAt(12, event("over", 3, 8, 9)))
    }

    @Test
    fun anAppointmentTodayComesBeforeAnAllDayEvent() {
        assertEquals("call", nextAt(8, allDay("holiday", 3), event("call", 3, 15, 16)))
        assertEquals("holiday", nextAt(17, allDay("holiday", 3), event("call", 3, 15, 16), event("tomorrow", 4, 9, 10)))
    }

    @Test
    fun anAllDayEventStartsAtLocalMidnight() {
        val stored = LocalDateTime.of(2027, 3, 3, 0, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        assertEquals(at(3, 0), allDayToLocal(stored, zone))
    }
}
