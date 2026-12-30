// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import me.ax4w.tessera.R
import me.ax4w.tessera.media.MediaCommand
import me.ax4w.tessera.tiles.Tile
import me.ax4w.tessera.widgets.GridDp

/**
 * The media buttons that fit a tile with [room] dp for its face: play and pause alone, with skip beside it,
 * or all three. None if the tile is barely bigger than an icon, where they would cover the picture.
 */
internal fun mediaCommands(room: Size): List<MediaCommand> {
    val fitting = ((room.width + BUTTON_GAP) / (BUTTON_SIDE + BUTTON_GAP)).toInt()
    return when {
        room.minDimension < MIN_ROOM || fitting < 1 -> emptyList()
        fitting == 1 -> listOf(MediaCommand.PlayPause)
        fitting == 2 -> listOf(MediaCommand.PlayPause, MediaCommand.Next)
        else -> MediaCommand.entries
    }
}

/** The room in dp for [tile]'s face on a [grid] with a shape framing it as [frame]. */
internal fun faceRoom(tile: Tile, grid: GridDp, frame: TileFaceFrame): Size {
    val size = Size(grid.extent(tile.columnsFor(grid.columns)), grid.extent(tile.rows))
    return faceContentBounds(size, frame, StartDimens.FacePadding.value).size
}

/** What this command does to a player that is [playing] or not. */
@StringRes
internal fun MediaCommand.labelRes(playing: Boolean): Int = when (this) {
    MediaCommand.Previous -> R.string.media_previous
    MediaCommand.PlayPause -> if (playing) R.string.media_pause else R.string.media_play
    MediaCommand.Next -> R.string.media_next
}

@DrawableRes
private fun MediaCommand.iconRes(playing: Boolean): Int = when (this) {
    MediaCommand.Previous -> R.drawable.ic_media_previous
    MediaCommand.PlayPause -> if (playing) R.drawable.ic_media_pause else R.drawable.ic_media_play
    MediaCommand.Next -> R.drawable.ic_media_next
}

/**
 * The player's buttons along the bottom of its cover. Like a tile's shortcut buttons they take quick taps
 * only, and screen readers find them as actions of the tile.
 */
@Composable
internal fun MediaButtonRow(
    commands: List<MediaCommand>,
    playing: Boolean,
    frame: () -> TileFaceFrame,
    onCommand: (MediaCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier.fillMaxSize().faceBounds(frame, StartDimens.FacePadding).clearAndSetSemantics {},
        contentAlignment = Alignment.BottomCenter,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(BUTTON_GAP.dp)) {
            for (command in commands) {
                // Keyed, as a resized tile has other buttons in the same places.
                key(command) {
                    val interactionSource = remember { MutableInteractionSource() }
                    Box(
                        Modifier
                            .size(BUTTON_SIDE.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = BUTTON_ALPHA))
                            .indication(interactionSource, ripple())
                            .quickTap(interactionSource) { onCommand(command) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painterResource(command.iconRes(playing)),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(StartDimens.ShortcutIconSize),
                        )
                    }
                }
            }
        }
    }
}

/** Side of a button and the space between two, in dp. */
private const val BUTTON_SIDE = 44f
private const val BUTTON_GAP = 6f

/** The least width and height of a face with buttons, in dp. */
private const val MIN_ROOM = 64f

private const val BUTTON_ALPHA = 0.55f
