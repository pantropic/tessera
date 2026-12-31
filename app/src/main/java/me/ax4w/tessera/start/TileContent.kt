// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import me.ax4w.tessera.R
import me.ax4w.tessera.live.CalendarFace
import me.ax4w.tessera.live.ClockFace
import me.ax4w.tessera.live.FaceStack
import me.ax4w.tessera.live.NotificationBadge
import me.ax4w.tessera.live.PhotoFace
import me.ax4w.tessera.live.ProgressFace
import me.ax4w.tessera.live.TileFace
import me.ax4w.tessera.live.WeatherFace
import me.ax4w.tessera.settings.BadgeCorner
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.TilePaint
import me.ax4w.tessera.tiles.TileSize
import me.ax4w.tessera.tiles.launchKey
import me.ax4w.tessera.tiles.ownTileInfo
import me.ax4w.tessera.ui.components.FittedAppIcon
import me.ax4w.tessera.ui.components.FittedShortcutIcon
import me.ax4w.tessera.ui.components.label
import me.ax4w.tessera.ui.components.profileMarkOf
import me.ax4w.tessera.weather.formatTemperature

/** The name of [tile]: the app's or shortcut's label, or the own tile's name. Empty while apps load. */
@Composable
@ReadOnlyComposable
internal fun tileLabel(tile: StartTileUi): String =
    tile.appLabel ?: tile.folder?.name ?: tile.tile.kind.ownTileInfo()?.let { stringResource(it.label) }.orEmpty()

/**
 * What a tile's screen reader announces: its name, then its prompt or, if it has weather, the
 * current conditions, e.g. "Weather, 12°, partly cloudy", or "Photos, photo slideshow", or the time
 * and date of a clock face, e.g. "Clock, 5:47 PM, Sat, Dec 5", and, if it
 * has notifications, their number, e.g. "WhatsApp, 3 notifications". A work or cloned app says so
 * after its name: "WhatsApp, Work app, 3 notifications". A folder adds its number of apps and the sum
 * of its apps' notifications: "Games, 3 apps, 5 notifications". A widget slot is "Widget slot, empty"
 * or "Widget, <its name>".
 *
 * @param faces the tile's live faces.
 */
@Composable
internal fun tileDescription(tile: StartTileUi, faces: List<TileFace>): String {
    tile.widgetSlot?.let { slot ->
        return if (slot.isEmpty) {
            stringResource(R.string.widget_slot_empty_description)
        } else {
            tile.widgetLabel?.let { stringResource(R.string.widget_slot_description, it) }
                ?: stringResource(R.string.start_tile_widget)
        }
    }
    val hasPhotos = faces.any { it is PhotoFace }
    val current = faces.filterIsInstance<WeatherFace.Current>().firstOrNull()?.weather
    val detail = tile.prompt?.let { stringResource(it.label) }
        ?: stringResource(R.string.photos_slideshow_description).takeIf { hasPhotos }
        ?: current?.let {
            stringResource(
                R.string.weather_summary,
                formatTemperature(it.temperature),
                stringResource(it.condition.label).lowercase(),
            )
        }
        ?: faces.firstNotNullOfOrNull { it as? ClockFace }?.let { spokenClock(it) }
        ?: faces.firstNotNullOfOrNull { it as? CalendarFace }?.event?.title
        ?: faces.firstNotNullOfOrNull { it as? ProgressFace }?.ongoing?.let { listOfNotNull(it.title, it.text).joinToString(", ") }
        ?: tile.folder?.apps?.size?.let { pluralStringResource(R.plurals.folder_app_count, it, it) }
    val profile = tile.tile.kind.launchKey?.let { profileMarkOf(it) }?.let { stringResource(it.label) }
    val notifications = faces.filterIsInstance<NotificationBadge>().firstOrNull()?.count
        ?.let { pluralStringResource(R.plurals.notification_count, it, it) }
    return listOfNotNull(tileLabel(tile), profile, detail, notifications).joinToString(", ")
}

/**
 * What a tile shows inside its surface: the front face (the tile's icon and label) and, when the
 * tile has live [faces], those faces in turn (see [CyclingFaces]). Each [TileKind] gets its own
 * front face; live content comes from the live sources and never touches the grid or gesture code.
 *
 * Colors come from `LocalContentColor`, which the tile surface sets to its role's on-color.
 *
 * @param showLabel whether the user wants names on tiles; small tiles never show one. A tile's
 *   prompt ("Set location") shows regardless, as it tells the user what to do.
 * @param badgeCorner which corner holds the notification count; at the bottom, the name moves beside it.
 * @param faces the tile's live faces, in order after the front face.
 * @param paused whether cycling is suspended (edit mode), which shows the front face.
 * @param frame where the tile's shape lets the face draw; read during layout so a morphing shape
 *   moves the face without recomposing it.
 * @param onFaceChanging told whether the tile's face is changing (see [CyclingFaces]).
 * @param bottomReserve height the face leaves free at its bottom, for the tile's shortcut or media buttons;
 *   photos and covers still fill the whole tile.
 */
@Composable
internal fun TileContent(
    tile: StartTileUi,
    showLabel: Boolean,
    badgeCorner: BadgeCorner,
    faces: List<TileFace>,
    paused: Boolean,
    frame: () -> TileFaceFrame,
    modifier: Modifier = Modifier,
    onFaceChanging: (Boolean) -> Unit = {},
    bottomReserve: Dp = 0.dp,
) {
    val size = tile.tile.size
    val prompt = tile.prompt?.let { stringResource(it.label) }
    val label = (prompt ?: tileLabel(tile).takeIf { showLabel }).takeIf { size != TileSize.Small }
    // Prompts are sentences ("Hold to choose a widget"), so they may wrap where names never do.
    val labelLines = if (prompt != null) PROMPT_MAX_LINES else 1
    // A tile may rest on a live face instead of its icon and name (the weather's current
    // temperature, the cover of what plays); see FaceStack.of for which faces do.
    val stack = remember(faces) { FaceStack.of(faces) }
    val badgeRoom = rememberBadgeRoom(tile, badgeCorner, stack.badgeCount)
    val photoCursor = remember(tile.tile.id) { PhotoCursor() }
    CyclingFaces(
        tileId = tile.tile.id,
        stack = stack,
        paused = paused,
        front = { FrontFace(tile, label, labelLines, frame, badgeRoom, bottomReserve) },
        modifier = modifier,
        onFaceChanging = onFaceChanging,
        face = { LiveFaceContent(it, tile, frame, photoCursor, bottomReserve) },
    )
}

/** Lines a tile's prompt may take; names always take one. */
private const val PROMPT_MAX_LINES = 2

/**
 * The front face of [tile]: the app's icon or the own tile's glyph, with [label] if there is one,
 * on at most [labelLines] lines, beside [badgeRoom] and above [bottomReserve].
 */
@Composable
private fun FrontFace(
    tile: StartTileUi,
    label: String?,
    labelLines: Int,
    frame: () -> TileFaceFrame,
    badgeRoom: BadgeRoom,
    bottomReserve: Dp,
) {
    val size = tile.tile.size
    when (val kind = tile.tile.kind) {
        is TileKind.Folder -> StaticFace(
            size, label, labelLines, frame, badgeRoom,
            iconFraction = StartDimens.FOLDER_ICON_FRACTION,
        ) { iconModifier ->
            FolderGlyph(kind.apps, size, iconModifier)
        }
        is TileKind.App -> StaticFace(size, label, labelLines, frame, badgeRoom, bottomReserve = bottomReserve) { iconModifier ->
            FittedAppIcon(
                key = kind.app,
                tint = LocalContentColor.current,
                modifier = iconModifier,
                glyph = tile.paint == TilePaint.AppColor,
            )
        }
        is TileKind.Shortcut -> StaticFace(size, label, labelLines, frame, badgeRoom) { iconModifier ->
            FittedShortcutIcon(
                key = kind.shortcut,
                tint = LocalContentColor.current,
                modifier = iconModifier,
            )
        }
        // ownTileInfo() covers every other kind.
        else -> kind.ownTileInfo()?.let { info ->
            StaticFace(size, label, labelLines, frame, badgeRoom) { iconModifier ->
                Icon(painterResource(info.icon), contentDescription = null, modifier = iconModifier)
            }
        }
    }
}

/** The parts of a [StaticFace], as layout ids. */
private enum class TileFacePart { Icon, Label }

/**
 * The front face: a glyph and an optional name, arranged by [placeTileFace] for the tile's
 * shape. Positions are computed at layout time so the face follows size and shape animations
 * smoothly.
 *
 * @param size the tile's size class; picks the icon proportion.
 * @param label the name to show, or null to show only the glyph (centered).
 * @param labelLines the most lines [label] may wrap to.
 * @param badgeRoom the room [label] leaves for the notification badge.
 * @param iconFraction the glyph's side as a fraction of the tile's shorter side; null for the usual
 *   proportion of the tile size. A folder's mini grid asks for more, as its icons are small.
 * @param bottomReserve height left free at the bottom; the face is arranged on the tile above it.
 * @param icon draws the glyph using the given modifier, which sizes and places it.
 */
@Composable
private fun StaticFace(
    size: TileSize,
    label: String?,
    labelLines: Int,
    frame: () -> TileFaceFrame,
    badgeRoom: BadgeRoom,
    modifier: Modifier = Modifier,
    iconFraction: Float? = null,
    bottomReserve: Dp = 0.dp,
    icon: @Composable (Modifier) -> Unit,
) {
    val density = LocalDensity.current
    val metrics = remember(size, density, iconFraction) {
        with(density) {
            TileFaceMetrics(
                iconFraction = iconFraction ?: when (size) {
                    TileSize.Small -> StartDimens.SMALL_ICON_FRACTION
                    else -> StartDimens.ICON_FRACTION
                },
                padding = StartDimens.LabelPadding.toPx(),
                gap = StartDimens.LabelGap.toPx(),
            )
        }
    }
    Layout(
        modifier = modifier.fillMaxSize(),
        content = {
            icon(Modifier.layoutId(TileFacePart.Icon))
            if (label != null) {
                Text(
                    text = label,
                    modifier = Modifier.layoutId(TileFacePart.Label),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = labelLines,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
    ) { measurables, constraints ->
        val tileSize = Size(constraints.maxWidth.toFloat(), (constraints.maxHeight - bottomReserve.toPx()).coerceAtLeast(0f))
        val currentFrame = frame()
        // Above the shortcut buttons, the name is out of the badge's reach already.
        val faceMetrics = if (bottomReserve > 0.dp) {
            metrics
        } else {
            badgeRoom.applyTo(
                metrics, tileSize,
                inset = StartDimens.BadgeInset.toPx(),
                gap = StartDimens.BadgeLabelGap.toPx(),
                overflow = StartDimens.SlotOverflow.roundToPx().toFloat(),
            )
        }
        val labelPlaceable = measurables.firstOrNull { it.layoutId == TileFacePart.Label }?.measure(
            Constraints(maxWidth = tileLabelMaxWidth(tileSize, currentFrame, faceMetrics).roundToInt()),
        )?.takeIf {
            labelFits(tileSize, currentFrame, faceMetrics, Size(it.width.toFloat(), it.height.toFloat()), mayCrowdIcon = labelLines > 1)
        }
        val labelSize = labelPlaceable?.let { Size(it.width.toFloat(), it.height.toFloat()) }
        val placement = placeTileFace(tileSize, currentFrame, faceMetrics, labelSize)
        val side = placement.icon.width.roundToInt()
        val iconPlaceable = measurables.first { it.layoutId == TileFacePart.Icon }
            .measure(Constraints.fixed(side, side))
        layout(constraints.maxWidth, constraints.maxHeight) {
            iconPlaceable.placeRelative(placement.icon.left.roundToInt(), placement.icon.top.roundToInt())
            labelPlaceable?.placeRelative(placement.label.x.roundToInt(), placement.label.y.roundToInt())
        }
    }
}
