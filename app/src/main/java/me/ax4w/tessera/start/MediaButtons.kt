// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import android.graphics.drawable.Icon as AndroidIcon
import androidx.compose.foundation.background
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import me.ax4w.tessera.R
import me.ax4w.tessera.media.MediaCommand
import me.ax4w.tessera.media.MediaControls
import me.ax4w.tessera.tiles.Tile
import me.ax4w.tessera.widgets.GridDp

/**
 * The media buttons of a tile, in rows from the top; the last row sits at the bottom of the tile.
 *
 * Play and pause come first, then skip ahead, then skip back, where a player that can't skip to another item
 * winds within it instead. A bigger tile adds the rest ([MediaControls.custom], winding, the output chooser)
 * beside them, then in a second row above. No buttons if the tile is barely bigger than an icon, where they
 * would cover the picture.
 */
internal fun mediaButtonRows(room: Size, controls: MediaControls): List<List<MediaCommand>> {
    val fitting = ((room.width + BUTTON_GAP) / (BUTTON_SIDE + BUTTON_GAP)).toInt()
    if (room.minDimension < MIN_ROOM || fitting < 1) return emptyList()
    val back = when {
        controls.canPrevious -> MediaCommand.Previous
        controls.canRewind -> MediaCommand.Rewind
        else -> null
    }
    val ahead = when {
        controls.canNext -> MediaCommand.Next
        controls.canFastForward -> MediaCommand.FastForward
        else -> null
    }
    val transport = listOfNotNull(back.takeIf { fitting >= TRANSPORT }, MediaCommand.PlayPause, ahead.takeIf { fitting >= 2 })
    val extras = buildList {
        if (controls.canRewind && back != MediaCommand.Rewind) add(MediaCommand.Rewind)
        if (controls.canFastForward && ahead != MediaCommand.FastForward) add(MediaCommand.FastForward)
        controls.custom.forEach { add(MediaCommand.Custom(it)) }
        add(MediaCommand.Output)
    }
    val beside = if (fitting >= TRANSPORT) extras.take(fitting - transport.size) else emptyList()
    // Half before the transport buttons and half after, so play stays near the middle.
    val row = beside.take(beside.size / 2) + transport + beside.drop(beside.size / 2)
    val above = if (room.height >= TWO_ROW_ROOM) extras.drop(beside.size).take(fitting) else emptyList()
    return listOf(above, row).filter { it.isNotEmpty() }
}

/** The height [rows] of buttons take from the bottom of a face, with a gap above them. */
internal fun mediaButtonsReserve(rows: Int): Dp = (rows * (BUTTON_SIDE + BUTTON_GAP)).dp

/** The room in dp for [tile]'s face on a [grid] with a shape framing it as [frame]. */
internal fun faceRoom(tile: Tile, grid: GridDp, frame: TileFaceFrame): Size {
    val size = Size(grid.extent(tile.columnsFor(grid.columns)), grid.extent(tile.rows))
    return faceContentBounds(size, frame, StartDimens.FacePadding.value).size
}

/** What this command does to a player that is [playing] or not. */
@Composable
internal fun MediaCommand.label(playing: Boolean): String = when (this) {
    MediaCommand.Previous -> stringResource(R.string.media_previous)
    MediaCommand.PlayPause -> stringResource(if (playing) R.string.media_pause else R.string.media_play)
    MediaCommand.Next -> stringResource(R.string.media_next)
    MediaCommand.Rewind -> stringResource(R.string.media_rewind)
    MediaCommand.FastForward -> stringResource(R.string.media_fast_forward)
    MediaCommand.Output -> stringResource(R.string.media_output)
    is MediaCommand.Custom -> control.label
}

/** The command's icon; an app's own button uses the app's, or null if it can't be loaded. */
@Composable
private fun MediaCommand.painter(playing: Boolean, packageName: String): Painter? {
    if (this !is MediaCommand.Custom) {
        val icon = when (this) {
            MediaCommand.Previous -> R.drawable.ic_media_previous
            MediaCommand.PlayPause -> if (playing) R.drawable.ic_media_pause else R.drawable.ic_media_play
            MediaCommand.Next -> R.drawable.ic_media_next
            MediaCommand.Rewind -> R.drawable.ic_media_rewind
            MediaCommand.FastForward -> R.drawable.ic_media_fast_forward
            else -> R.drawable.ic_media_output
        }
        return painterResource(icon)
    }
    val context = LocalContext.current
    val side = with(LocalDensity.current) { StartDimens.ShortcutIconSize.roundToPx() }
    return remember(context, packageName, control.icon, side) {
        runCatching {
            AndroidIcon.createWithResource(packageName, control.icon).loadDrawable(context)
                ?.let { BitmapPainter(it.toBitmap(side, side).asImageBitmap()) }
        }.getOrNull()
    }
}

/**
 * The player's buttons along the bottom of its tile, in the theme's colors. Like a tile's shortcut buttons they
 * take quick taps only, and screen readers find them as actions of the tile.
 */
@Composable
internal fun MediaButtonRows(
    rows: List<List<MediaCommand>>,
    controls: MediaControls,
    frame: () -> TileFaceFrame,
    onCommand: (MediaCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier.fillMaxSize().faceBounds(frame, StartDimens.FacePadding).clearAndSetSemantics {},
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(BUTTON_GAP.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            for (row in rows) {
                Row(horizontalArrangement = Arrangement.spacedBy(BUTTON_GAP.dp)) {
                    for (command in row) {
                        // Keyed, as a resized tile has other buttons in the same places.
                        key(command) {
                            val painter = command.painter(controls.playing, controls.packageName)
                            val main = command == MediaCommand.PlayPause
                            val interactionSource = remember { MutableInteractionSource() }
                            Box(
                                Modifier
                                    .size(BUTTON_SIDE.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (main) scheme.primaryContainer else scheme.surfaceContainerHigh.copy(alpha = BUTTON_ALPHA),
                                    )
                                    .indication(interactionSource, ripple())
                                    .quickTap(interactionSource) { onCommand(command) },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (painter != null) {
                                    Icon(
                                        painter,
                                        contentDescription = null,
                                        tint = if (main) scheme.onPrimaryContainer else scheme.onSurface,
                                        modifier = Modifier.size(StartDimens.ShortcutIconSize),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Side of a button and the space between two, in dp. */
private const val BUTTON_SIDE = 44f
private const val BUTTON_GAP = 6f

/** The least width and height of a face with buttons, and the least height for two rows of them, in dp. */
private const val MIN_ROOM = 64f
private const val TWO_ROW_ROOM = 150f

/** Buttons a row needs for all of back, play and ahead. */
private const val TRANSPORT = 3

private const val BUTTON_ALPHA = 0.85f
