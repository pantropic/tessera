// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import android.graphics.Rect
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect as ComposeRect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import me.ax4w.tessera.R
import me.ax4w.tessera.apps.AppEntry
import me.ax4w.tessera.apps.AppKey
import me.ax4w.tessera.ui.components.AppIcon

private val ICON_SIZE = 40.dp

/** Rounds these float bounds to the integer [Rect] the launcher APIs expect. */
private fun ComposeRect.toWindowRect(): Rect = Rect(left.roundToInt(), top.roundToInt(), right.roundToInt(), bottom.roundToInt())

/**
 * Everything an app row can trigger, bundled so lists pass one object down.
 *
 * @property onLaunch starts the app; receives the row bounds in window coordinates.
 * @property onShowMenu opens the context menu of the given app.
 * @property onDismissMenu closes the open context menu.
 * @property onTogglePin pins or unpins the app.
 * @property onInfo opens the app info page; receives the row bounds.
 * @property onUninstall starts the uninstall flow.
 */
@Stable
class AppRowActions(
    val onLaunch: (AppEntry, Rect) -> Unit,
    val onShowMenu: (AppKey) -> Unit,
    val onDismissMenu: () -> Unit,
    val onTogglePin: (AppEntry) -> Unit,
    val onInfo: (AppEntry, Rect) -> Unit,
    val onUninstall: (AppEntry) -> Unit,
)

/**
 * Sticky section header: a letter chip over an opaque band so rows never show through it.
 *
 * @param letter the section letter.
 * @param onClick opens the jump grid.
 */
@Composable
fun SectionHeader(letter: Char, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .semantics { heading() },
    ) {
        LetterChip(letter = letter, onClick = onClick)
    }
}

/**
 * One app: icon and label. Tap launches, long press shows the context menu.
 *
 * @param entry the app to show.
 * @param menuOpen whether this row's context menu is showing.
 * @param pinned whether the app already has a start tile.
 * @param actions callbacks for everything the row can do.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppRow(
    entry: AppEntry,
    menuOpen: Boolean,
    pinned: Boolean,
    actions: AppRowActions,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    var bounds by remember { mutableStateOf(ComposeRect.Zero) }
    Box(modifier.onGloballyPositioned { bounds = it.boundsInWindow() }) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .combinedClickable(
                    onClickLabel = null,
                    onLongClickLabel = stringResource(R.string.applist_show_options),
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        actions.onShowMenu(entry.key)
                    },
                    onClick = { actions.onLaunch(entry, bounds.toWindowRect()) },
                )
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(entry.key, size = ICON_SIZE)
            Spacer(Modifier.width(16.dp))
            Text(
                text = entry.label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        AppContextMenu(
            expanded = menuOpen,
            pinned = pinned,
            onDismiss = actions.onDismissMenu,
            onTogglePin = { actions.onTogglePin(entry) },
            onInfo = { actions.onInfo(entry, bounds.toWindowRect()) },
            onUninstall = { actions.onUninstall(entry) },
        )
    }
}
