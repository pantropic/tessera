// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.live

import me.ax4w.tessera.tiles.TileSize
import me.ax4w.tessera.weather.HourForecast
import me.ax4w.tessera.weather.Weather

/**
 * One live face of a tile: content that takes turns with the tile's normal icon and label.
 *
 * Faces are plain data so sources and tests need no UI; the start screen decides how to draw each
 * kind. Notification and media faces will join [WeatherFace] and [PhotoFace] as further subtypes.
 */
sealed interface TileFace {

    /**
     * Identifies this face's kind on its tile. The tile treats a change of data under an unchanged
     * key (new temperatures after a refresh) as an update in place, not as a new face to animate to.
     */
    val key: String
}

/**
 * The photo slideshow of a gallery tile: one face, however many photos. Its picture advances each
 * time the tile cycles round to it (see `PhotoFaceContent`), which keeps the face stack short and
 * lets the slideshow alternate with the tile's other faces.
 *
 * @property photos addresses of the shuffled photos to cycle through; never empty.
 */
data class PhotoFace(val photos: List<String>) : TileFace {
    override val key: String get() = "photos"
}

/** A face showing part of a [Weather] forecast. */
sealed interface WeatherFace : TileFace {

    /** The weather the face is drawn from. */
    val weather: Weather

    /** Current temperature and condition. */
    data class Current(override val weather: Weather) : WeatherFace {
        override val key: String get() = "weather.current"
    }

    /** Today's highest and lowest temperature. */
    data class HighLow(override val weather: Weather) : WeatherFace {
        override val key: String get() = "weather.high-low"
    }

    /**
     * The next hours, soonest first.
     *
     * @property hours the hours to show; as many as fit a tile of the face's size.
     */
    data class Hourly(override val weather: Weather, val hours: List<HourForecast>) : WeatherFace {
        override val key: String get() = "weather.hourly"
    }
}

/** Hours shown on a medium tile, which is too narrow for [WIDE_HOURS]. */
private const val MEDIUM_HOURS = 2

/** Hours shown on wide and large tiles. */
private const val WIDE_HOURS = 4

/**
 * The live faces of a weather tile of [size], in the order they are shown after the front face.
 *
 * - Small: only the current temperature and condition.
 * - Medium: current, today's high and low, and the next three hours.
 * - Wide and Large: the same with the next four hours.
 */
fun weatherFaces(weather: Weather, size: TileSize): List<TileFace> {
    val current = WeatherFace.Current(weather)
    if (size == TileSize.Small) return listOf(current)
    val hours = weather.nextHours.take(if (size == TileSize.Medium) MEDIUM_HOURS else WIDE_HOURS)
    return listOfNotNull(
        current,
        WeatherFace.HighLow(weather),
        WeatherFace.Hourly(weather, hours).takeIf { hours.isNotEmpty() },
    )
}
