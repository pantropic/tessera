// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import android.icu.text.DateTimePatternGenerator
import android.icu.text.SimpleDateFormat
import android.icu.util.TimeZone
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import java.util.Date
import java.util.Locale
import me.ax4w.tessera.R
import me.ax4w.tessera.clock.ClockReading
import me.ax4w.tessera.clock.alarmIsAnotherDay
import me.ax4w.tessera.clock.alarmToShow
import me.ax4w.tessera.clock.clockLines
import me.ax4w.tessera.clock.withoutDayPeriod
import me.ax4w.tessera.live.ClockFace
import me.ax4w.tessera.tiles.TileSize

/**
 * The words of a clock face, formatted for the locale.
 *
 * @property time the time as big digits show it, without AM/PM ("5:47", "17:47").
 * @property spokenTime the full time, for screen readers ("5:47 PM").
 * @property date the day ("Sat, Dec 5").
 * @property alarm the next alarm, with its weekday when it is not today ("7:00 AM", "Mon 7:00 AM"), or
 *   null if none is worth showing ([alarmToShow]).
 */
internal class ClockText(val time: String, val spokenTime: String, val date: String, val alarm: String?)

/** Formats [reading] for [locale]. Cheap enough to run once a minute; the face remembers it per reading. */
internal fun clockText(reading: ClockReading, locale: Locale): ClockText {
    val generator = DateTimePatternGenerator.getInstance(locale)
    val zone = TimeZone.getTimeZone(reading.zoneId)
    fun format(pattern: String, millis: Long) = SimpleDateFormat(pattern, locale).apply { timeZone = zone }.format(Date(millis))
    fun formatSkeleton(skeleton: String, millis: Long) = format(generator.getBestPattern(skeleton), millis)
    val hours = if (reading.is24Hour) "Hm" else "hm"
    val now = reading.minuteMillis
    return ClockText(
        time = format(withoutDayPeriod(generator.getBestPattern(hours)), now),
        spokenTime = formatSkeleton(hours, now),
        date = formatSkeleton("EEEMMMd", now),
        alarm = alarmToShow(reading)?.let { alarm ->
            formatSkeleton(if (alarmIsAnotherDay(alarm, reading)) "EEE$hours" else hours, alarm)
        },
    )
}

/** [clockText] in the current locale, for the screen reader's description of a tile. */
@Composable
@ReadOnlyComposable
internal fun spokenClock(face: ClockFace): String {
    val text = clockText(face.reading, LocalConfiguration.current.locales[0])
    return listOfNotNull(text.spokenTime, text.date).joinToString(", ")
}

/**
 * Draws a clock face, arranged for the tile's [size]: the time alone on small tiles; time and date on
 * medium ones; on wide tiles the time beside the date and next alarm; on large ones all three stacked.
 * Fills the area it is given, which the caller has already fitted to the tile's shape. The time
 * shrinks rather than being cut off where a narrow shape leaves too little width.
 * [contentScale] adjusts both the text proportions and the maximum width of the centered row.
 */
@Composable
internal fun ClockFaceContent(face: ClockFace, size: TileSize, modifier: Modifier = Modifier, contentScale: Float = 1f) {
    val locale = LocalConfiguration.current.locales[0]
    val text = remember(face.reading, locale) { clockText(face.reading, locale) }
    val lines = clockLines(size)
    val alarm = text.alarm?.takeIf { lines.alarm }
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val p = Proportions(minOf(maxWidth, maxHeight) * contentScale, LocalDensity.current)
        when (size) {
            TileSize.Small -> FaceText(text.time, p.text(SMALL_TIME), weight = FontWeight.Medium, shrinkToFit = true)
            TileSize.Wide -> Row(
                modifier = Modifier.widthIn(max = maxWidth * contentScale),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(p.length(WIDE_GAP)),
            ) {
                FaceText(
                    text.time,
                    p.text(WIDE_TIME),
                    weight = FontWeight.Medium,
                    shrinkToFit = true,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    FaceText(text.date, p.text(WIDE_LINE, min = MIN_LINE_TEXT))
                    alarm?.let { AlarmLine(it, p.text(WIDE_LINE, min = MIN_LINE_TEXT), p.length(WIDE_LINE)) }
                }
            }
            else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                FaceText(text.time, p.text(STACK_TIME), weight = FontWeight.Medium, shrinkToFit = true)
                FaceText(text.date, p.text(STACK_LINE, min = MIN_LINE_TEXT))
                alarm?.let { AlarmLine(it, p.text(STACK_LINE, min = MIN_LINE_TEXT), p.length(STACK_LINE)) }
            }
        }
    }
}

/** The next alarm: an alarm glyph of [iconSize] before its time. */
@Composable
private fun AlarmLine(alarm: String, textSize: TextUnit, iconSize: Dp) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(iconSize * ALARM_GAP)) {
        FaceIcon(R.drawable.ic_clock_alarm, iconSize)
        FaceText(alarm, textSize)
    }
}

// Proportions of the face's reference length (its area's shorter side).
private const val SMALL_TIME = 0.42f
private const val STACK_TIME = 0.34f
private const val STACK_LINE = 0.11f
private const val WIDE_TIME = 0.48f
private const val WIDE_LINE = 0.15f
private const val WIDE_GAP = 0.12f

/** Gap between the alarm glyph and the alarm's time, as a fraction of the glyph's size. */
private const val ALARM_GAP = 0.2f
private val MIN_LINE_TEXT = 11.dp
