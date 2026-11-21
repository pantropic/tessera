// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import android.text.format.DateFormat
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import me.ax4w.tessera.R
import me.ax4w.tessera.live.WeatherFace
import me.ax4w.tessera.tiles.TileSize
import me.ax4w.tessera.weather.HourForecast
import me.ax4w.tessera.weather.Weather
import me.ax4w.tessera.weather.formatHour
import me.ax4w.tessera.weather.formatTemperature

/**
 * Sizes derived from the room a face has, so the same face fits every tile size and shape.
 *
 * @property unit the face's reference length, normally the shorter side of its area.
 */
private class Proportions(private val unit: Dp, private val density: Density) {

    /** [fraction] of the reference length. */
    fun length(fraction: Float): Dp = unit * fraction

    /** A font size of [fraction] of the reference length, but at least [min]. */
    fun text(fraction: Float, min: Dp = 0.dp): TextUnit =
        with(density) { (unit * fraction).coerceAtLeast(min).toSp() }
}

/**
 * Draws one weather face, arranged for the tile's [size]. Fills the area it is given, which the
 * caller has already fitted to the tile's shape; text and icons use the content color.
 */
@Composable
internal fun WeatherFaceContent(face: WeatherFace, size: TileSize, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val density = LocalDensity.current
        val wide = size == TileSize.Wide
        when (face) {
            is WeatherFace.Current -> CurrentFace(face.weather, size, Proportions(minOf(maxWidth, maxHeight), density))
            is WeatherFace.HighLow -> HighLowFace(face.weather, wide, Proportions(minOf(maxWidth, maxHeight), density))
            is WeatherFace.Hourly -> {
                // Large tiles are tall enough for two rows, which makes every column bigger.
                val rows = if (size == TileSize.Large) LARGE_HOURLY_ROWS else 1
                val columns = (face.hours.size + rows - 1) / rows
                val columnUnit = minOf(maxWidth / columns, maxHeight / (HOURLY_STACK_HEIGHT * rows + HOURLY_ROW_GAP * (rows - 1)))
                HourlyFace(face.hours.chunked(columns), Proportions(columnUnit, density))
            }
        }
    }
}

/**
 * The current temperature and condition: a stack of icon, temperature and condition name; on small
 * tiles just icon and temperature, on wide tiles icon beside the temperature and name.
 */
@Composable
private fun CurrentFace(weather: Weather, size: TileSize, p: Proportions) {
    val icon = weather.condition.icon(weather.isDay)
    val temperature = formatTemperature(weather.temperature)
    val condition = stringResource(weather.condition.label)
    when (size) {
        TileSize.Small -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
            FaceIcon(icon, p.length(SMALL_ICON))
            FaceText(temperature, p.text(SMALL_TEMPERATURE), FontWeight.Medium)
        }
        TileSize.Wide -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(p.length(WIDE_GAP))) {
            FaceIcon(icon, p.length(WIDE_ICON))
            Column {
                FaceText(temperature, p.text(WIDE_TEMPERATURE), FontWeight.Medium)
                FaceText(condition, p.text(CONDITION_TEXT, min = MIN_CONDITION_TEXT), maxLines = 2)
            }
        }
        else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
            FaceIcon(icon, p.length(STACK_ICON))
            FaceText(temperature, p.text(STACK_TEMPERATURE), FontWeight.Medium)
            FaceText(condition, p.text(CONDITION_TEXT, min = MIN_CONDITION_TEXT))
        }
    }
}

/** Today's high and low, each with an arrow; side by side on wide tiles, stacked otherwise. */
@Composable
private fun HighLowFace(weather: Weather, wide: Boolean, p: Proportions) {
    val high = formatTemperature(weather.high)
    val low = formatTemperature(weather.low)
    val textSize = p.text(if (wide) WIDE_HIGH_LOW else STACK_HIGH_LOW)
    val iconSize = p.length(if (wide) WIDE_HIGH_LOW else STACK_HIGH_LOW)
    if (wide) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(p.length(WIDE_GAP))) {
            ArrowTemperature(R.drawable.ic_weather_arrow_upward, high, textSize, iconSize)
            ArrowTemperature(R.drawable.ic_weather_arrow_downward, low, textSize, iconSize)
        }
    } else {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            ArrowTemperature(R.drawable.ic_weather_arrow_upward, high, textSize, iconSize)
            ArrowTemperature(R.drawable.ic_weather_arrow_downward, low, textSize, iconSize)
        }
    }
}

/** One temperature led by an arrow glyph. */
@Composable
private fun ArrowTemperature(@DrawableRes icon: Int, text: String, textSize: TextUnit, iconSize: Dp) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        FaceIcon(icon, iconSize)
        FaceText(text, textSize, FontWeight.Medium)
    }
}

/** The next hours in [rows], side by side: hour, condition icon and temperature in each column. */
@Composable
private fun HourlyFace(rows: List<List<HourForecast>>, p: Proportions) {
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    val columns = rows.maxOf { it.size }
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(p.length(HOURLY_ROW_GAP), Alignment.CenterVertically),
    ) {
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { hour ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        FaceText(formatHour(hour.hour, is24Hour), p.text(HOUR_TEXT, min = MIN_HOUR_TEXT))
                        FaceIcon(hour.condition.icon(hour.isDay), p.length(HOUR_ICON))
                        FaceText(formatTemperature(hour.temperature), p.text(HOUR_TEMPERATURE, min = MIN_HOUR_TEXT), FontWeight.Medium)
                    }
                }
                // A short last row keeps its columns the same width as the rows above it.
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** A glyph in the content color. */
@Composable
private fun FaceIcon(@DrawableRes icon: Int, size: Dp) {
    Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(size))
}

/** One line of face text in the content color; its line height hugs the font size so stacks stay tight. */
@Composable
private fun FaceText(text: String, size: TextUnit, weight: FontWeight? = null, maxLines: Int = 1) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        fontSize = size,
        lineHeight = size * LINE_HEIGHT_FACTOR,
        fontWeight = weight,
        textAlign = TextAlign.Center,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

// Proportions of the face's reference length (its area's shorter side, or one hourly column).
private const val LINE_HEIGHT_FACTOR = 1.15f
private const val SMALL_ICON = 0.5f
private const val SMALL_TEMPERATURE = 0.34f
private const val STACK_ICON = 0.36f
private const val STACK_TEMPERATURE = 0.3f
private const val WIDE_ICON = 0.7f
private const val WIDE_TEMPERATURE = 0.42f
private const val WIDE_GAP = 0.1f
private const val CONDITION_TEXT = 0.1f
private const val STACK_HIGH_LOW = 0.26f
private const val WIDE_HIGH_LOW = 0.34f
private const val HOUR_TEXT = 0.26f
private const val HOUR_ICON = 0.72f
private const val HOUR_TEMPERATURE = 0.32f

/** Rows of hours on a large tile. */
private const val LARGE_HOURLY_ROWS = 2

/** Space between rows of hours, in column widths. */
private const val HOURLY_ROW_GAP = 0.25f

/**
 * Height of an hourly column (hour, icon, temperature) in column widths, so the column can grow
 * until either its width or the tile's height runs out.
 */
private const val HOURLY_STACK_HEIGHT = (HOUR_TEXT + HOUR_TEMPERATURE) * LINE_HEIGHT_FACTOR + HOUR_ICON

// Smallest font sizes, so text stays legible on small tiles.
private val MIN_CONDITION_TEXT = 11.dp
private val MIN_HOUR_TEXT = 12.dp
