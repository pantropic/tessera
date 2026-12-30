// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import android.graphics.drawable.Icon
import android.icu.text.DateFormat
import android.icu.text.NumberFormat
import android.icu.text.SimpleDateFormat
import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import java.time.ZoneId
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import me.ax4w.tessera.R
import me.ax4w.tessera.calendar.CalendarEvent
import me.ax4w.tessera.calendar.dayOf
import me.ax4w.tessera.clock.ClockReading
import me.ax4w.tessera.live.CalendarFace
import me.ax4w.tessera.live.DeviceFace
import me.ax4w.tessera.live.ProgressFace
import me.ax4w.tessera.pinning.fitWithin
import me.ax4w.tessera.tiles.TileSize

/** Loads [icon], another app's picture, with its longer side at most [maxPx]; null until then or if it can't be read. */
@Composable
internal fun rememberIconBitmap(icon: Icon?, maxPx: Int): ImageBitmap? {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(null, icon, maxPx) {
        value = icon?.let {
            withContext(Dispatchers.IO) {
                runCatching {
                    it.loadDrawable(context)?.let { drawable ->
                        val (width, height) = fitWithin(drawable.intrinsicWidth, drawable.intrinsicHeight, maxPx)
                        drawable.toBitmap(width, height).asImageBitmap()
                    }
                }.getOrNull()
            }
        }
    }
    return bitmap
}

/** One big value over smaller lines, sized to the tile. */
@Composable
internal fun ValueFaceContent(value: String, lines: List<String>, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val p = Proportions(minOf(maxWidth, maxHeight), LocalDensity.current)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            FaceText(value, p.text(VALUE_TEXT), weight = FontWeight.Medium, shrinkToFit = true)
            lines.forEach { FaceText(it, p.text(LINE_TEXT, min = MIN_VALUE_LINE)) }
        }
    }
}

/** Today's date, with the next event from medium tiles on. */
@Composable
internal fun CalendarFaceContent(face: CalendarFace, size: TileSize, modifier: Modifier = Modifier) {
    val locale = LocalConfiguration.current.locales[0]
    val day = remember(face, locale) { formatTime("d", face.reading.minuteMillis, face.reading, locale) }
    if (size == TileSize.Small) {
        ValueFaceContent(day, emptyList(), modifier)
        return
    }
    val month = formatTime("EEEMMM", face.reading.minuteMillis, face.reading, locale)
    val event = face.event?.let { event ->
        val title = event.title.ifBlank { stringResource(R.string.calendar_untitled) }
        listOfNotNull(title, eventTime(event, face.reading, locale))
    }
    ValueFaceContent(day, listOf(month) + event.orEmpty(), modifier)
}

/** When [event] is, with its weekday if not today; null for an all-day event today. */
internal fun eventTime(event: CalendarEvent, reading: ClockReading, locale: Locale): String? {
    val zone = ZoneId.of(reading.zoneId)
    val later = dayOf(event.start, zone) > dayOf(reading.minuteMillis, zone)
    val hours = if (reading.is24Hour) "Hm" else "hm"
    val pattern = (if (later) "EEE" else "") + (if (event.allDay) "" else hours)
    return if (pattern.isEmpty()) null else formatTime(pattern, event.start, reading, locale)
}

private fun formatTime(skeleton: String, millis: Long, reading: ClockReading, locale: Locale): String =
    SimpleDateFormat(DateFormat.getPatternInstance(skeleton, locale).let { (it as SimpleDateFormat).toPattern() }, locale)
        .apply { timeZone = android.icu.util.TimeZone.getTimeZone(reading.zoneId) }
        .format(Date(millis))

/** Battery level, and the free storage below it. */
@Composable
internal fun DeviceFaceContent(face: DeviceFace, modifier: Modifier = Modifier) {
    val percent = stringResource(R.string.settings_percent, face.batteryPercent)
    val state = stringResource(if (face.charging) R.string.device_charging else R.string.device_battery)
    val free = stringResource(R.string.device_free, Formatter.formatShortFileSize(LocalContext.current, face.freeBytes))
    ValueFaceContent(percent, listOf(state, free), modifier)
}

/** Time in the app today. */
@Composable
internal fun ScreenTimeFaceContent(minutes: Long, modifier: Modifier = Modifier) {
    val value = if (minutes < MINUTES_PER_HOUR) {
        stringResource(R.string.screen_time_minutes, minutes)
    } else {
        stringResource(R.string.screen_time_hours, minutes / MINUTES_PER_HOUR, minutes % MINUTES_PER_HOUR)
    }
    ValueFaceContent(value, listOf(stringResource(R.string.screen_time_today)), modifier)
}

/** Steps walked today. */
@Composable
internal fun StepsFaceContent(count: Long, modifier: Modifier = Modifier) {
    val locale = LocalConfiguration.current.locales[0]
    val value = remember(count, locale) { NumberFormat.getIntegerInstance(locale).format(count) }
    ValueFaceContent(value, listOf(stringResource(R.string.steps_today)), modifier)
}

/** What is going on in the app: its title, text or running timer, and a bar if it says how far it is. */
@Composable
internal fun ProgressFaceContent(face: ProgressFace, size: TileSize, modifier: Modifier = Modifier) {
    val (title, text, progress) = face.ongoing
    val typography = MaterialTheme.typography
    val timer = progress.timeBase?.let { rememberTimer(it) }
    Column(modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
        title?.let {
            Text(
                it,
                style = if (size == TileSize.Medium) typography.titleSmall else typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        (timer ?: text)?.let {
            Text(it, style = typography.bodySmall, maxLines = notificationTextLines(size), overflow = TextOverflow.Ellipsis)
        }
        progress.fraction?.let { fraction ->
            val color = LocalContentColor.current
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                color = color,
                trackColor = color.copy(alpha = TRACK_ALPHA),
            )
        }
    }
}

/** The time between now and [base] as a running clock; it ticks only while the launcher is visible. */
@Composable
private fun rememberTimer(base: Long): String {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val seconds by produceState(secondsBetween(base), base, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = secondsBetween(base)
                delay(TICK_MILLIS)
            }
        }
    }
    return DateUtils.formatElapsedTime(seconds)
}

private fun secondsBetween(base: Long): Long = abs(System.currentTimeMillis() - base) / TICK_MILLIS

private const val TICK_MILLIS = 1_000L
private const val MINUTES_PER_HOUR = 60L
private const val TRACK_ALPHA = 0.25f
private const val VALUE_TEXT = 0.32f
private const val LINE_TEXT = 0.12f
private val MIN_VALUE_LINE = 11.dp
