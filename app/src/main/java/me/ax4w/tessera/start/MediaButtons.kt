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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import me.ax4w.tessera.R
import me.ax4w.tessera.media.MediaCommand
import me.ax4w.tessera.media.MediaControls
import me.ax4w.tessera.tiles.TileSize

/** The media buttons a tile of [size] has room for. */
internal fun mediaCommands(size: TileSize): List<MediaCommand> = when (size) {
    TileSize.Small -> emptyList()
    TileSize.Medium -> listOf(MediaCommand.PlayPause, MediaCommand.Next)
    else -> MediaCommand.entries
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
    controls: MediaControls,
    size: TileSize,
    frame: () -> TileFaceFrame,
    onCommand: (MediaCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier.fillMaxSize().faceBounds(frame, StartDimens.FacePadding).clearAndSetSemantics {},
        contentAlignment = Alignment.BottomCenter,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(StartDimens.ShortcutGap)) {
            for (command in mediaCommands(size)) {
                val interactionSource = remember { MutableInteractionSource() }
                Box(
                    Modifier
                        .size(if (size == TileSize.Medium) StartDimens.MediaButtonSmall else StartDimens.ShortcutButtonSize)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = BUTTON_ALPHA))
                        .indication(interactionSource, ripple())
                        .quickTap(interactionSource) { onCommand(command) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painterResource(command.iconRes(controls.playing)),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(StartDimens.ShortcutIconSize),
                    )
                }
            }
        }
    }
}

private const val BUTTON_ALPHA = 0.55f
