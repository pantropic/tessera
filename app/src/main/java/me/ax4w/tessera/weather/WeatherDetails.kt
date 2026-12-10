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
            val sector = 360 / entries.size
            val normalized = (degrees % 360 + 360) % 360
            return entries[(normalized + sector / 2) / sector % entries.size]
        }
    }
}

/**
 * How strong the sun's UV is, in the WHO's bands of the UV index.
 *
 * @property label the band's name, e.g. "Moderate".
 */
enum class UvLevel(@param:StringRes val label: Int) {
    Low(R.string.weather_uv_low),
    Moderate(R.string.weather_uv_moderate),
    High(R.string.weather_uv_high),
    VeryHigh(R.string.weather_uv_very_high),
    Extreme(R.string.weather_uv_extreme),
    ;

    companion object {
        /** The band of [index], rounded to a whole number first as the UV index is published. */
        fun of(index: Double): UvLevel = when (index.roundToInt()) {
            in Int.MIN_VALUE..2 -> Low
            in 3..5 -> Moderate
            in 6..7 -> High
            in 8..10 -> VeryHigh
            else -> Extreme
        }
    }
}

/** Below this chance of rain or snow, in percent, the weather screen shows none: it is noise. */
const val MIN_SHOWN_PRECIPITATION_CHANCE = 10

/** [chance] if it is worth showing, else null (none known, or below [MIN_SHOWN_PRECIPITATION_CHANCE]). */
fun shownPrecipitationChance(chance: Int?): Int? = chance?.takeIf { it >= MIN_SHOWN_PRECIPITATION_CHANCE }

/**
 * A time of day given as [minuteOfDay] (minutes after midnight): "07:58" on a 24-hour clock, "7:58 AM"
 * on a 12-hour one (localized by [locale]).
 */
fun formatClockTime(minuteOfDay: Int, is24Hour: Boolean, locale: Locale = Locale.getDefault()): String =
    LocalTime.of(minuteOfDay / 60 % 24, minuteOfDay % 60)
        .format(DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm a", locale))
