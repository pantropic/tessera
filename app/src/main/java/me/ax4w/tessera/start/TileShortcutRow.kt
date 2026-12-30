// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt
import me.ax4w.tessera.apps.AppKey
import me.ax4w.tessera.apps.AppShortcut
import me.ax4w.tessera.apps.ShortcutKey
import me.ax4w.tessera.ui.LaunchAnchor
import me.ax4w.tessera.ui.components.FittedShortcutIcon
import me.ax4w.tessera.ui.launchAnchor
import me.ax4w.tessera.ui.rememberLaunchAnchor

/**
 * The shortcut buttons of a large app tile: one round button per shortcut of [app], along the bottom of
 * the tile's face ([tileShortcutRow]), as many as fit, in the app's order. Fills the tile; the face above
 * leaves [StartDimens.ShortcutReserve] free for it. Screen readers reach the shortcuts as actions of the
 * tile instead, so the buttons themselves are hidden from them.
 *
 * @param frame where the tile's shape lets the face draw; read during layout, like the face itself.
 * @param visible false in edit mode, where the buttons fade out of the way of the tile's controls.
 * @param buttonColor the buttons' fill, opaque so they stay legible over photos and covers.
 * @param iconTint the tile's content color, for themed shortcut icons.
 * @param themedIcons whether the icons follow the icon theme; off keeps them in their own colors.
 * @param onShortcut launches a shortcut, animating out of its button.
 */
@Composable
internal fun TileShortcutRow(
    app: AppKey,
    shortcuts: List<AppShortcut>,
    frame: () -> TileFaceFrame,
    visible: Boolean,
    buttonColor: Color,
    iconTint: Color,
    themedIcons: Boolean,
    onShortcut: (AppShortcut, LaunchAnchor) -> Unit,
    modifier: Modifier = Modifier,
) {
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "shortcuts",
    )
    Layout(
        modifier = modifier
            .graphicsLayer { this.alpha = alpha }
            .clearAndSetSemantics {},
        content = {
            shortcuts.forEach { shortcut ->
                ShortcutButton(app, shortcut, visible, buttonColor, iconTint, themedIcons, onShortcut)
            }
        },
    ) { measurables, constraints ->
        val button = StartDimens.ShortcutButtonSize.roundToPx()
        val gap = StartDimens.ShortcutGap.toPx()
        val tile = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        val currentFrame = frame()
        val row = tileShortcutRow(tile, currentFrame, StartDimens.LabelPadding.toPx(), button.toFloat())
        val count = shortcutsThatFit(measurables.size, row.width, button.toFloat(), gap)
        val placeables = measurables.take(count).map { it.measure(Constraints.fixed(button, button)) }
        val groupWidth = count * button + (count - 1).coerceAtLeast(0) * gap
        val left = shortcutGroupLeft(row, groupWidth, currentFrame)
        layout(constraints.maxWidth, constraints.maxHeight) {
            placeables.forEachIndexed { index, placeable ->
                placeable.placeRelative((left + index * (button + gap)).roundToInt(), row.top.roundToInt())
            }
        }
    }
}

/**
 * One shortcut: its icon on a round button, themed (when [themed]) like app icons or in its own colors,
 * which then fills more of the button as such icons bring their own round background.
 */
@Composable
private fun ShortcutButton(
    app: AppKey,
    shortcut: AppShortcut,
    enabled: Boolean,
    color: Color,
    tint: Color,
    themed: Boolean,
    onShortcut: (AppShortcut, LaunchAnchor) -> Unit,
) {
    val anchor = rememberLaunchAnchor()
    val interactionSource = remember { MutableInteractionSource() }
    val currentEnabled by rememberUpdatedState(enabled)
    Box(
        modifier = Modifier
            .launchAnchor(anchor)
            .clip(CircleShape)
            .background(color)
            .indication(interactionSource, ripple())
            .quickTap(interactionSource) { if (currentEnabled) onShortcut(shortcut, anchor) },
        contentAlignment = Alignment.Center,
    ) {
        FittedShortcutIcon(
            key = ShortcutKey(app.packageName, shortcut.id, app.userSerial),
            tint = tint,
            modifier = Modifier.size(if (themed) StartDimens.ShortcutIconSize else StartDimens.ShortcutColorIconSize),
            followTheme = themed,
            showMark = false,
        )
    }
}

/**
 * Calls [onTap] for a quick tap, and leaves every other gesture to the tile underneath: the down is
 * not consumed, and a press held for the long-press timeout (or moved off the button) is given up, so
 * touching and holding a shortcut button customizes and drags the tile like anywhere else on it. The
 * tapping release is consumed, which keeps the tile from opening the app as well.
 */
internal fun Modifier.quickTap(interactionSource: MutableInteractionSource, onTap: () -> Unit): Modifier =
    pointerInput(interactionSource) {
        awaitEachGesture {
            val down = awaitFirstDown()
            val press = PressInteraction.Press(down.position)
            interactionSource.tryEmit(press)
            val up = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { waitForUpOrCancellation() }
            if (up != null) {
                up.consume()
                interactionSource.tryEmit(PressInteraction.Release(press))
                onTap()
            } else {
                interactionSource.tryEmit(PressInteraction.Cancel(press))
            }
        }
    }
