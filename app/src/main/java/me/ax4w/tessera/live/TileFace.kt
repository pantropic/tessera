// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.live

import android.graphics.Bitmap
import android.graphics.drawable.Icon
import me.ax4w.tessera.calendar.CalendarEvent
import me.ax4w.tessera.clock.ClockReading
import me.ax4w.tessera.media.Artwork
import me.ax4w.tessera.media.MediaControls
import me.ax4w.tessera.notifications.ChatLine
import me.ax4w.tessera.notifications.OngoingNotification
import me.ax4w.tessera.tiles.TileSize
import me.ax4w.tessera.weather.HourForecast
import me.ax4w.tessera.weather.Weather

/**
 * One live face of a tile: content that takes turns with the tile's normal icon and label.
 *
 * Faces are plain data so sources and tests need no UI; the start screen decides how to draw each
 * kind.
 */
sealed interface TileFace {

    /**
     * Identifies this face's kind on its tile. The tile treats a change of data under an unchanged
     * key (new temperatures after a refresh) as an update in place, not as a new face to animate to.
     */
    val key: String

    /**
     * Whether a tile that has this face shows it in place of its icon and name, rather than taking
     * turns with them. Only a tile's first live face can rest (see [FaceStack]).
     */
    val restsOnTile: Boolean get() = false
}

/**
 * One notification shown on an app tile, as a face.
 *
 * @property title the sender or conversation; null if the notification has none.
 * @property text the message; null if it has none or is sensitive.
 * @property photo the sender's or caller's picture, beside the title.
 * @property picture the picture it brought, behind the text.
 * @property postTime when it was posted, in epoch milliseconds, so a new one can show at once.
 */
data class NotificationFace(
    val title: String?,
    val text: String?,
    val photo: Icon? = null,
    val picture: Icon? = null,
    val postTime: Long = 0,
) : TileFace {
    override val key: String get() = "notification"
}

/** Several messages at once, newest first, on a tile with the room for them. */
data class NotificationListFace(val lines: List<ChatLine>, val postTime: Long = 0) : TileFace {
    override val key: String get() = "notification.list"
}

/** Something ongoing in the tile's app, which stays up in place of the icon until it ends. */
data class ProgressFace(val ongoing: OngoingNotification) : TileFace {
    override val key: String get() = "progress"
    override val restsOnTile: Boolean get() = true
}

/** Today's date and the next [event] on a calendar app's tile. */
data class CalendarFace(val reading: ClockReading, val event: CalendarEvent?) : TileFace {
    override val key: String get() = "calendar"
    override val restsOnTile: Boolean get() = true
}

/** The phone's battery and free storage, on the settings app's tile. */
data class DeviceFace(val batteryPercent: Int, val charging: Boolean, val freeBytes: Long) : TileFace {
    override val key: String get() = "device"
}

/** How many [minutes] the tile's app was used today. */
data class ScreenTimeFace(val minutes: Long) : TileFace {
    override val key: String get() = "screen-time"
}

/**
 * How many notifications an app tile has, drawn as a badge on its front face. Not a face of its
 * own: [FaceStack] takes it out of the faces that cycle.
 *
 * @property count the number of notifications; positive.
 */
data class NotificationBadge(val count: Int) : TileFace {
    override val key: String get() = "notification.badge"
}

/**
 * What an app tile's app is playing: its cover, or its title where it has none. It fills the whole tile and rests there: while it
 * is shown the tile neither cycles nor shows a badge (see [FaceStack]).
 *
 * @property artwork the cover; null if the app gives none.
 * @property controls the player to put buttons for on the cover; null for none.
 * @property title what plays, shown where there is no cover.
 * @property artist who it is by.
 */
data class MediaFace(
    val artwork: Artwork<Bitmap>?,
    val controls: MediaControls? = null,
    val title: String? = null,
    val artist: String? = null,
) : TileFace {
    override val key: String get() = "media.cover"
    override val restsOnTile: Boolean get() = true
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

/**
 * The time on a clock app's tile, with the date and next alarm where the tile has room. It rests on
 * the tile in place of the icon; a new minute updates it in place (same [key]), with no animation.
 *
 * @property reading the time and what goes with it.
 */
data class ClockFace(val reading: ClockReading) : TileFace {
    override val key: String get() = "clock"
    override val restsOnTile: Boolean get() = true
}

/** A face showing part of a [Weather] forecast. */
sealed interface WeatherFace : TileFace {

    /** The weather the face is drawn from. */
    val weather: Weather

    /** Current temperature and condition. */
    data class Current(override val weather: Weather) : WeatherFace {
        override val key: String get() = "weather.current"
        override val restsOnTile: Boolean get() = true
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

/** Hours shown on wide tiles. */
private const val WIDE_HOURS = 4

/** Hours shown on large tiles, in two rows. */
private const val LARGE_HOURS = 6

/**
 * The live faces of a weather tile of [size], in the order they are shown after the front face.
 *
 * - Small: only the current temperature and condition.
 * - Medium: current, today's high and low, and the next two hours.
 * - Wide: the same with the next four hours; Large with the next six, in two rows.
 */
fun weatherFaces(weather: Weather, size: TileSize): List<TileFace> {
    val current = WeatherFace.Current(weather)
    if (size == TileSize.Small) return listOf(current)
    val count = when (size) {
        TileSize.Medium -> MEDIUM_HOURS
        TileSize.Large -> LARGE_HOURS
        else -> WIDE_HOURS
    }
    val hours = weather.nextHours.take(count)
    return listOfNotNull(
        current,
        WeatherFace.HighLow(weather),
        WeatherFace.Hourly(weather, hours).takeIf { hours.isNotEmpty() },
    )
}
