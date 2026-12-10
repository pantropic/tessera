// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.clock

import java.time.ZoneId
import java.time.ZonedDateTime
import me.ax4w.tessera.apps.HandlerInfo
import me.ax4w.tessera.tiles.Tile
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.TileSize
import me.ax4w.tessera.tiles.appKey
import me.ax4w.tessera.tiles.tile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests which tiles show the time, what each size shows, and when the next alarm shows. */
class ClockFaceRulesTest {

    private val clock = tile("clock")
    private val otherClock = tile("alarms")
    private val other = tile("other")
    private val info = HandlerInfo(
        defaultPackage = appKey("clock").packageName,
        packages = setOf(appKey("clock").packageName, appKey("alarms").packageName),
    )

    private val zone = "Europe/Madrid"

    /** A reading at [hour]:[minute] on 5 Dec 2026 in [zone], with the next alarm at [alarm] millis. */
    private fun reading(hour: Int, minute: Int = 0, alarm: Long? = null) = ClockReading(
        minuteMillis = at(5, hour, minute),
        zoneId = zone,
        is24Hour = true,
        nextAlarmMillis = alarm,
    )

    /** Millis of [day] Dec 2026, [hour]:[minute] in [zone]. */
    private fun at(day: Int, hour: Int, minute: Int = 0) =
        ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, ZoneId.of(zone)).toInstant().toEpochMilli()

    @Test
    fun theDefaultClockAppShowsTheTimeAutomatically() {
        assertEquals(true, info.tileClockChoice(clock))
        assertTrue(info.showsClock(clock))
    }

    @Test
    fun otherClockAppsAreOffUntilSwitchedOn() {
        assertEquals(false, info.tileClockChoice(otherClock))
        assertTrue(info.showsClock(otherClock.copy(clockFace = true)))
    }

    @Test
    fun theTilesOwnChoiceOverridesTheAutomaticOne() {
        assertFalse(info.showsClock(clock.copy(clockFace = false)))
    }

    @Test
    fun appsThatAreNoClockHaveNoSwitchAndNoTime() {
        assertNull(info.tileClockChoice(other))
        assertFalse(info.showsClock(other.copy(clockFace = true)))
        assertNull(info.tileClockChoice(Tile("weather", TileKind.Weather)))
    }

    @Test
    fun withoutADefaultClockNothingIsAutomatic() {
        assertFalse(info.copy(defaultPackage = null).showsClock(clock))
    }

    @Test
    fun eachSizeAddsLines() {
        assertEquals(ClockLines(date = false, alarm = false), clockLines(TileSize.Small))
        assertEquals(ClockLines(date = true, alarm = false), clockLines(TileSize.Medium))
        assertEquals(ClockLines(date = true, alarm = true), clockLines(TileSize.Wide))
        assertEquals(ClockLines(date = true, alarm = true), clockLines(TileSize.Large))
    }

    @Test
    fun minuteStartCutsSecondsAway() {
        assertEquals(120_000L, minuteStart(179_999L))
        assertEquals(120_000L, minuteStart(120_000L))
        assertEquals(-60_000L, minuteStart(-1L))
    }

    @Test
    fun alarmsShowWithinAWeek() {
        assertNull(alarmToShow(reading(9)))
        val tomorrow = at(6, 7)
        assertEquals(tomorrow, alarmToShow(reading(9, alarm = tomorrow)))
        // From midnight, the last minute six days later still shows; a week ahead no longer does.
        assertEquals(at(11, 23, 59), alarmToShow(reading(0, alarm = at(11, 23, 59))))
        assertNull(alarmToShow(reading(0, alarm = at(12, 0))))
        // An alarm that already rang (the system has not moved on yet) is not shown.
        assertNull(alarmToShow(reading(9, alarm = at(5, 8))))
    }

    @Test
    fun alarmsOnAnotherDayGetTheirWeekday() {
        assertFalse(alarmIsAnotherDay(at(5, 23, 30), reading(9)))
        assertTrue(alarmIsAnotherDay(at(6, 0, 30), reading(23)))
    }

    @Test
    fun bigDigitsDropTheDayPeriod() {
        assertEquals("h:mm", withoutDayPeriod("h:mm a"))
        assertEquals("h:mm", withoutDayPeriod("a h:mm"))
        assertEquals("h:mm", withoutDayPeriod("ah:mm"))
        assertEquals("h:mm", withoutDayPeriod("Bh:mm"))
        assertEquals("HH:mm", withoutDayPeriod("HH:mm"))
        assertEquals("H 'a' mm", withoutDayPeriod("H 'a' mm a"))
    }
}
