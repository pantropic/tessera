// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import me.ax4w.tessera.R
import me.ax4w.tessera.apps.AppShortcut
import me.ax4w.tessera.ui.LaunchSource
import me.ax4w.tessera.ui.launchAnchor
import me.ax4w.tessera.ui.rememberLaunchAnchor

private val SHORTCUT_ROW_HEIGHT = 56.dp
private val BUTTON_HEIGHT = 40.dp
private val BUTTON_ICON_SIZE = 18.dp
private val BUTTON_GAP = 8.dp

/**
 * The shortcuts of an open app card, one row each.
 *
 * @param shortcuts the shortcuts to list.
 * @param onShortcut launches the chosen shortcut, animating out of its row.
 */
@Composable
fun ShortcutList(
    shortcuts: List<AppShortcut>,
    onShortcut: (AppShortcut, LaunchSource) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth()) {
        shortcuts.forEach { shortcut -> ShortcutRow(shortcut, onShortcut) }
    }
}

/**
 * One shortcut: its icon at app-icon size in the app icon's column and its label aligned with
 * the app name above it, like an app row.
 */
@Composable
private fun ShortcutRow(shortcut: AppShortcut, onShortcut: (AppShortcut, LaunchSource) -> Unit) {
    val view = LocalView.current
    val anchor = rememberLaunchAnchor()
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = SHORTCUT_ROW_HEIGHT)
            .launchAnchor(anchor)
            .clip(RoundedCornerShape(16.dp))
            .clickable { onShortcut(shortcut, anchor.launchSource(view)) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(APP_ICON_SIZE), contentAlignment = Alignment.Center) {
            shortcut.icon?.let { icon ->
                Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(APP_ICON_SIZE))
            }
        }
        Spacer(Modifier.width(ICON_LABEL_GAP))
        Text(
            text = shortcut.label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * The buttons only an app's card has.
 *
 * @property onInfo opens the app info page, animating out of the given source.
 * @property onUninstall starts the uninstall flow.
 * @property onHide hides the app from the list.
 */
class AppCardActions(
    val onInfo: (LaunchSource) -> Unit,
    val onUninstall: () -> Unit,
    val onHide: () -> Unit,
)

/**
 * What an app inside a folder offers in place of pinning.
 *
 * @property folderName the folder's name, shown as "In folder X".
 * @property onRemove takes the app out of the folder, back onto the start screen.
 */
class FolderCardAction(val folderName: String, val onRemove: () -> Unit)

/**
 * The settings button of one of Tessera's own tiles.
 *
 * @property label the button's text.
 * @property onClick opens the tile's part of the settings.
 */
class TileSettingsAction(@param:StringRes val label: Int, val onClick: () -> Unit)

/**
 * The action buttons of an open card: pin/unpin (emphasised), then for apps app info,
 * uninstall and hide, or for an own tile its settings button. Four buttons wrap into two rows
 * ([cardButtonsPerRow]). These stay neutral: uninstall because Android
 * asks for confirmation itself, settings because it only navigates.
 *
 * @param pinned whether the entry already has a start tile, which flips the first button.
 * @param addToStart whether the first button reads "Add to start" instead of "Pin": for entries that
 *   can be added any number of times, which are never shown as pinned.
 * @param onTogglePin pins or unpins the entry.
 * @param appActions the app-only buttons; null for Tessera's own tiles.
 * @param settingsAction the own tile's settings button; null for apps and tiles without settings.
 * @param folderAction set for an app inside a folder: a caption names the folder and "Remove from
 *   folder" takes the place of the pin button, as the app has no tile of its own to pin or unpin.
 */
@Composable
fun CardActions(
    pinned: Boolean,
    onTogglePin: () -> Unit,
    appActions: AppCardActions?,
    modifier: Modifier = Modifier,
    settingsAction: TileSettingsAction? = null,
    addToStart: Boolean = false,
    folderAction: FolderCardAction? = null,
) {
    val view = LocalView.current
    val infoAnchor = rememberLaunchAnchor()
    val colors = MaterialTheme.colorScheme
    val emphasised = ButtonDefaults.filledTonalButtonColors(
        containerColor = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer,
    )
    val neutral = ButtonDefaults.filledTonalButtonColors(
        containerColor = colors.surfaceContainerHighest,
        contentColor = colors.onSurface,
    )
    Column(modifier.fillMaxWidth()) {
        if (folderAction != null) {
            Text(
                text = stringResource(R.string.folder_in_folder, folderAction.folderName),
                modifier = Modifier.padding(horizontal = BUTTON_GAP + 8.dp, vertical = BUTTON_GAP),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val buttons = buildList<@Composable RowScope.() -> Unit> {
            if (folderAction != null) {
                add { CardButton(R.string.folder_action_remove, R.drawable.ic_tile_folder_remove, emphasised, folderAction.onRemove) }
            } else {
                add {
                    CardButton(
                        label = when {
                            pinned -> R.string.applist_unpin
                            addToStart -> R.string.applist_add_to_start
                            else -> R.string.applist_pin
                        },
                        icon = if (pinned) R.drawable.ic_applist_pin_off else R.drawable.ic_applist_pin,
                        colors = emphasised,
                        onClick = onTogglePin,
                    )
                }
            }
            if (appActions != null) {
                add {
                    CardButton(
                        label = R.string.applist_app_info,
                        icon = R.drawable.ic_applist_info,
                        colors = neutral,
                        onClick = { appActions.onInfo(infoAnchor.launchSource(view)) },
                        modifier = Modifier.launchAnchor(infoAnchor),
                    )
                }
                add { CardButton(R.string.applist_uninstall, R.drawable.ic_applist_delete, neutral, appActions.onUninstall) }
                add { CardButton(R.string.applist_hide, R.drawable.ic_applist_hide, neutral, appActions.onHide) }
            }
            if (settingsAction != null) {
                add { CardButton(settingsAction.label, R.drawable.ic_tile_settings, neutral, settingsAction.onClick) }
            }
        }
        Column(Modifier.padding(horizontal = BUTTON_GAP), verticalArrangement = Arrangement.spacedBy(BUTTON_GAP)) {
            for (row in buttons.chunked(cardButtonsPerRow(buttons.size))) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(BUTTON_GAP)) {
                    row.forEach { button -> button() }
                }
            }
        }
    }
}

/** Most buttons that share one row of a card; more would squeeze labels like "Uninstall" mid-word. */
private const val MAX_CARD_BUTTONS_PER_ROW = 3

/**
 * How many of a card's [count] buttons go in each row: all in one row up to
 * [MAX_CARD_BUTTONS_PER_ROW], else rows of two (four buttons make a 2×2 block).
 */
internal fun cardButtonsPerRow(count: Int): Int = if (count > MAX_CARD_BUTTONS_PER_ROW) 2 else count.coerceAtLeast(1)

/** One equally wide, icon-led tonal button of [CardActions]. */
@Composable
private fun RowScope.CardButton(
    @StringRes label: Int,
    @DrawableRes icon: Int,
    colors: ButtonColors,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.weight(1f).heightIn(min = BUTTON_HEIGHT),
        colors = colors,
        contentPadding = PaddingValues(horizontal = BUTTON_GAP),
    ) {
        Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(BUTTON_ICON_SIZE))
        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
        Text(stringResource(label), maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
