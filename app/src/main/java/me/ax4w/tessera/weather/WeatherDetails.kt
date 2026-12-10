// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.weather

import androidx.annotation.StringRes
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import me.ax4w.tessera.R

/**
 * Where the wind comes from, to the nearest of eight points.
 *
 * @property windFrom the whole phrase for a wind from here, e.g. "From the northwest".
 */
enum class CompassPoint(@param:StringRes val windFrom: Int) {
    North(R.string.weather_wind_from_north),
    NorthEast(R.string.weather_wind_from_northeast),
    East(R.string.weather_wind_from_east),
    SouthEast(R.string.weather_wind_from_southeast),
    South(R.string.weather_wind_from_south),
    SouthWest(R.string.weather_wind_from_southwest),
    West(R.string.weather_wind_from_west),
    NorthWest(R.string.weather_wind_from_northwest),
    ;

    companion object {
        /** The point nearest to [degrees] clockwise from north; any whole number of turns is ignored. */
        fun of(degrees: Int): CompassPoint {
            val sector = FULL_TURN_DEGREES / entries.size
            val normalized = degrees.mod(FULL_TURN_DEGREES)
            return entries[(normalized + sector / 2) / sector % entries.size]
        }

        /**
         * Where a wind of [speed] (as shown, rounded) comes from, for [degrees] clockwise from north: null
         * if the direction is unknown, or for a calm, whose direction means nothing.
         */
        fun ofWind(speed: Int, degrees: Int?): CompassPoint? = degrees?.takeIf { speed > 0 }?.let(::of)
    }
}

/**
 * How strong the sun's UV is, in the WHO's bands of the UV index.
 *
 * @property label the band's name, e.g. "Moderate".
 * @property highestIndex the highest whole UV index in the band.
 */
enum class UvLevel(@param:StringRes val label: Int, private val highestIndex: Int) {
    Low(R.string.weather_uv_low, 2),
    Moderate(R.string.weather_uv_moderate, 5),
    High(R.string.weather_uv_high, 7),
    VeryHigh(R.string.weather_uv_very_high, 10),
    Extreme(R.string.weather_uv_extreme, Int.MAX_VALUE),
    ;

    companion object {
        /** The band of [index], rounded to a whole number first as the UV index is published. */
        fun of(index: Double): UvLevel = index.roundToInt().let { rounded -> entries.first { rounded <= it.highestIndex } }
    }
}

/** Degrees in a full turn of the compass. */
private const val FULL_TURN_DEGREES = 360

/** Below this chance of rain or snow, in percent, the weather screen shows none: it is noise. */
internal const val MIN_SHOWN_PRECIPITATION_CHANCE = 10

/** [chance] if it is worth showing, else null (none known, or below [MIN_SHOWN_PRECIPITATION_CHANCE]). */
fun shownPrecipitationChance(chance: Int?): Int? = chance?.takeIf { it >= MIN_SHOWN_PRECIPITATION_CHANCE }

/**
 * A time of day given as [minuteOfDay] (minutes after midnight): "07:58" on a 24-hour clock, "7:58 AM"
 * on a 12-hour one (localized by [locale]).
 */
fun formatClockTime(minuteOfDay: Int, is24Hour: Boolean, locale: Locale = Locale.getDefault()): String =
    LocalTime.MIDNIGHT.plusMinutes(minuteOfDay.toLong())
        .format(DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm a", locale))
