// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.clock

import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import me.ax4w.tessera.apps.HandlerInfo
import me.ax4w.tessera.tiles.Tile
import me.ax4w.tessera.tiles.TileSize

/*
 * The rules of the clock face, free of Android so they can be unit-tested: which tiles show the time,
 * what a face of each size shows, and when the next alarm is worth showing.
 */

/** How far ahead the next alarm may be and still show: a weekday names it without doubt within a week. */
private val ALARM_HORIZON_MILLIS = TimeUnit.DAYS.toMillis(7) - TimeUnit.MINUTES.toMillis(1)

/**
 * What the clock face shows, as read from the system. It changes once a minute, so equal readings
 * within a minute never reach the screen twice.
 *
 * @property minuteMillis the current time, cut down to the start of its minute (see [minuteStart]).
 * @property zoneId the device's time zone, in which the time is shown.
 * @property is24Hour whether the user wants a 24-hour clock.
 * @property nextAlarmMillis when the next alarm rings, or null if none is set.
 */
data class ClockReading(
    val minuteMillis: Long,
    val zoneId: String,
    val is24Hour: Boolean,
    val nextAlarmMillis: Long?,
)

/** [millis] cut down to the start of its minute. */
fun minuteStart(millis: Long): Long = millis - Math.floorMod(millis, TimeUnit.MINUTES.toMillis(1))

/**
 * What the clock switch of [tile] shows, for these clock apps: whether the tile shows the time, or null
 * if it cannot (not a clock app). An unset choice follows the default: on for the default clock app,
 * off for other clock apps.
 */
fun HandlerInfo.tileClockChoice(tile: Tile): Boolean? = tileChoice(tile, tile.clockFace)

/** Whether [tile] shows the time in place of its icon. */
fun HandlerInfo.showsClock(tile: Tile): Boolean = tileClockChoice(tile) == true

/**
 * The lines a clock face has besides the time, which every size shows.
 *
 * @property date whether the date shows ("Sat, Dec 5").
 * @property alarm whether the next alarm shows, when there is one ([alarmToShow]).
 */
data class ClockLines(val date: Boolean, val alarm: Boolean)

/** The lines of a clock face on a tile of [size]: the time alone on small, the date from medium, the alarm from wide. */
fun clockLines(size: TileSize): ClockLines = when (size) {
    TileSize.Small -> ClockLines(date = false, alarm = false)
    TileSize.Medium -> ClockLines(date = true, alarm = false)
    else -> ClockLines(date = true, alarm = true)
}

/**
 * The alarm [reading] should show, or null: none is set, or it is a week or more away, where a weekday
 * would no longer say which day is meant.
 */
fun alarmToShow(reading: ClockReading): Long? =
    reading.nextAlarmMillis?.takeIf { it - reading.minuteMillis in 0..ALARM_HORIZON_MILLIS }

/** Whether [alarmMillis] rings on another day than [reading]'s, so it is shown with its weekday. */
fun alarmIsAnotherDay(alarmMillis: Long, reading: ClockReading): Boolean {
    val zone = runCatching { ZoneId.of(reading.zoneId) }.getOrDefault(ZoneId.systemDefault())
    return Instant.ofEpochMilli(alarmMillis).atZone(zone).toLocalDate() !=
        Instant.ofEpochMilli(reading.minuteMillis).atZone(zone).toLocalDate()
}

/** Day-period fields of a date pattern ("a" for AM/PM, "b" and "B" for noon and "in the morning"), with the spaces around them. */
private val DAY_PERIOD = Regex("\\s*[abB]+\\s*")

/**
 * The locale's time [pattern] ("h:mm a", "a h:mm", "HH:mm") without its AM/PM marker, as big clock
 * digits show it ("h:mm"); the date line and the hour make the half of the day clear. Quoted literal
 * text is left alone.
 */
fun withoutDayPeriod(pattern: String): String =
    pattern.split('\'').mapIndexed { index, part -> if (index % 2 == 0) part.replace(DAY_PERIOD, " ") else part }
        .joinToString("'")
        .trim()
