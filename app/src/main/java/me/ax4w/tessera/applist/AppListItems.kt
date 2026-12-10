// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.filter
import me.ax4w.tessera.R
import me.ax4w.tessera.apps.AppEntry
import me.ax4w.tessera.apps.AppShortcut
import me.ax4w.tessera.settings.SettingsTarget
import me.ax4w.tessera.ui.LaunchAnchor
import me.ax4w.tessera.ui.LaunchSource
import me.ax4w.tessera.ui.components.AppIcon
import me.ax4w.tessera.ui.launchAnchor
import me.ax4w.tessera.ui.rememberLaunchAnchor

/** Size of the app icon in a row; shortcut icons are centred in a column this wide. */
internal val APP_ICON_SIZE = 40.dp

/** Size of an own tile's glyph inside its [APP_ICON_SIZE] circle. */
private val TILE_GLYPH_SIZE = 24.dp

/** Gap between a row's icon column and its label; shortcut labels line up with app names. */
internal val ICON_LABEL_GAP = 16.dp

/** Least height of a list row, the Material list item height. */
internal val ROW_HEIGHT = 56.dp

/** Space between a row's content and the list's sides. */
internal val ROW_PADDING = 16.dp

/** How far the card reaches past the row's padding on each side; also its inner padding. */
private val CARD_INSET = 8.dp
private val CARD_CORNER = 28.dp
private val CARD_MARGIN_TOP = 4.dp
private val CARD_MARGIN_BOTTOM = 8.dp
private val CARD_PADDING_BOTTOM = 16.dp

/** Vertical gap between the parts of a card: header, shortcuts, action buttons. */
private val CARD_PART_GAP = 4.dp

/** The header's ripple corner inside the card, concentric with [CARD_CORNER]. */
private val HEADER_CORNER = CARD_CORNER - CARD_INSET

/**
 * Everything a list row can trigger, bundled so lists pass one object down. The app-only actions
 * take the [AppEntry]; the others work for every [ListEntry].
 *
 * Every action except [onExpand] also closes the open card.
 *
 * @property onLaunch starts the app, animating out of the row.
 * @property onExpand opens the given entry's row as an options card, closing any other.
 * @property onCollapse closes the open card.
 * @property onTogglePin pins or unpins the entry's start tile.
 * @property onInfo opens the app info page, animating out of the given source.
 * @property onUninstall starts the uninstall flow.
 * @property onHide hides the app from the list (the start screen is untouched).
 * @property onRename asks for a name of the user's own for the app, shown in the list and on its tiles.
 * @property onLaunchShortcut starts one of the app's shortcuts, animating out of its row.
 * @property onOpenSettings opens the given part of the settings, for own tiles that have settings.
 * @property onRemoveFromFolder takes an app out of its folder, back onto the start screen.
 * @property onToggleSelected toggles an entry while choosing apps for a folder.
 * @property onLongPress the entry's row was long-pressed (its card opens through [onExpand]); on an
 *   unfolded screen the row can then be dragged onto the start grid (see [ListDragOut]).
 */
@Stable
class EntryRowActions(
    val onLaunch: (AppEntry, LaunchSource) -> Unit,
    val onExpand: (ListEntry) -> Unit,
    val onCollapse: () -> Unit,
    val onTogglePin: (ListEntry) -> Unit,
    val onInfo: (AppEntry, LaunchSource) -> Unit,
    val onUninstall: (AppEntry) -> Unit,
    val onHide: (AppEntry) -> Unit,
    val onRename: (AppEntry) -> Unit,
    val onLaunchShortcut: (AppEntry, AppShortcut, LaunchSource) -> Unit,
    val onOpenSettings: (SettingsTarget) -> Unit,
    val onRemoveFromFolder: (ListEntry) -> Unit,
    val onToggleSelected: (ListEntry) -> Unit,
    val onLongPress: (ListEntry) -> Unit = {},
)

/**
 * Sticky section header: a section chip over a band, normally opaque so rows never show through it.
 *
 * @param id the section.
 * @param onClick opens the jump grid.
 * @param band the band behind the chip. Over the blurred wallpaper it is transparent: an opaque band
 *   would stand out as a stripe across the see-through list.
 */
@Composable
fun SectionHeader(
    id: SectionId,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    band: Color = MaterialTheme.colorScheme.surface,
) {
    Row(
        modifier
            .fillMaxWidth()
            .background(band)
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .semantics { heading() },
    ) {
        SectionChip(id = id, onClick = onClick)
    }
}

/**
 * One list entry: icon and label. For an app, tap launches and long press opens the row in place
 * as a card with the app's shortcuts and action buttons, pushing the rows below down. For one of
 * Tessera's own tiles, tap and long press both open the card, which holds only the pin button.
 *
 * Opening is one continuous motion: the row's background fades into the card colour while the
 * card's margins and padding grow (keeping the icon in place) and its content expands below, all
 * on Material motion scheme springs. Once open, and again when the shortcuts arrive, the card
 * scrolls itself fully into view.
 *
 * @param entry the app or own tile to show.
 * @param expanded whether this row is open as a card.
 * @param shortcuts an app's shortcuts while [expanded], else null.
 * @param pinned whether the entry already has a start tile.
 * @param folder the folder the app is inside, if any; its card then offers "Remove from folder" in place of pinning.
 * @param actions callbacks for everything the row can do.
 * @param revealPadding space below the card that must stay visible when it scrolls into view,
 *   such as the list's bottom inset.
 */
@Composable
fun EntryRow(
    entry: ListEntry,
    expanded: Boolean,
    shortcuts: List<AppShortcut>?,
    pinned: Boolean,
    actions: EntryRowActions,
    modifier: Modifier = Modifier,
    folder: FolderRef? = null,
    revealPadding: Dp = 0.dp,
) {
    val motion = MaterialTheme.motionScheme
    val expansion by animateFloatAsState(if (expanded) 1f else 0f, motion.defaultSpatialSpec(), label = "expansion")
    // Clamped, so a slightly bouncy spring never makes the content wobble.
    val open = expansion.coerceIn(0f, 1f)
    val cardColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val background by animateColorAsState(
        targetValue = if (expanded) cardColor else cardColor.copy(alpha = 0f),
        animationSpec = motion.defaultEffectsSpec(),
        label = "cardColor",
    )
    val content = remember { MutableTransitionState(expanded) }.apply { targetState = expanded }
    val requester = remember { BringIntoViewRequester() }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val revealPx = with(LocalDensity.current) { revealPadding.toPx() }

    Column(
        modifier
            .bringIntoViewRequester(requester)
            .onSizeChanged { size = it }
            .padding(
                start = CARD_INSET * open,
                end = CARD_INSET * open,
                top = CARD_MARGIN_TOP * open,
                bottom = CARD_MARGIN_BOTTOM * open,
            )
            .clip(RoundedCornerShape(CARD_CORNER * open))
            .background(background)
            .padding(start = CARD_INSET * open, end = CARD_INSET * open, top = CARD_INSET * open),
    ) {
        EntryRowHeader(entry, expanded, open, pinned, folder, actions)
        AnimatedVisibility(content, enter = motion.cardContentEnter(), exit = motion.cardContentExit()) {
            CardBody(
                entry = entry,
                shortcuts = shortcuts,
                pinned = pinned,
                folder = folder,
                actions = actions,
                isOpen = { content.isIdle && content.currentState },
                onSettle = { requester.bringIntoView(Rect(0f, 0f, size.width.toFloat(), size.height + revealPx)) },
            )
        }
    }
}

/**
 * The part of an open card below its header: shortcuts (appearing once loaded) and action
 * buttons. Own tiles have no shortcuts and only the pin button. It is composed afresh each time
 * the card opens.
 *
 * @param shortcuts an app's shortcuts; null while the card closes, which keeps the last ones.
 * @param isOpen whether the card has finished opening.
 * @param onSettle called whenever the card is open and its shortcuts have finished appearing.
 */
@Composable
private fun CardBody(
    entry: ListEntry,
    shortcuts: List<AppShortcut>?,
    pinned: Boolean,
    folder: FolderRef?,
    actions: EntryRowActions,
    isOpen: () -> Boolean,
    onSettle: suspend () -> Unit,
) {
    val app = (entry as? ListEntry.App)?.app
    val motion = MaterialTheme.motionScheme
    val shown = rememberLastNonNull(shortcuts, emptyList())
    val shortcutsShown = remember { MutableTransitionState(shown.isNotEmpty()) }
        .apply { targetState = shown.isNotEmpty() }
    // Both read through updated state: the effect runs once, but the caller may pass new lambdas.
    val currentOnSettle by rememberUpdatedState(onSettle)
    val currentIsOpen by rememberUpdatedState(isOpen)
    LaunchedEffect(Unit) {
        snapshotFlow { currentIsOpen() && shortcutsShown.isIdle }
            .filter { it }
            .collect { currentOnSettle() }
    }
    Column(Modifier.padding(top = CARD_PART_GAP, bottom = CARD_PADDING_BOTTOM)) {
        AnimatedVisibility(shortcutsShown, enter = motion.cardContentEnter(), exit = motion.cardContentExit()) {
            ShortcutList(
                shortcuts = shown,
                onShortcut = { shortcut, source -> app?.let { actions.onLaunchShortcut(it, shortcut, source) } },
                modifier = Modifier.padding(bottom = CARD_PART_GAP),
            )
        }
        CardActions(
            pinned = pinned,
            onTogglePin = { actions.onTogglePin(entry) },
            appActions = app?.let { appEntry ->
                AppCardActions(
                    onInfo = { source -> actions.onInfo(appEntry, source) },
                    onUninstall = { actions.onUninstall(appEntry) },
                    onHide = { actions.onHide(appEntry) },
                )
            },
            settingsAction = (entry as? ListEntry.OwnTile)?.tile?.settings?.let { settings ->
                TileSettingsAction(settings.label) { actions.onOpenSettings(settings.target) }
            },
            addToStart = entry.repeatable,
            folderAction = folder?.let { FolderCardAction(it.name) { actions.onRemoveFromFolder(entry) } },
        )
    }
}

/**
 * The always-visible part of [EntryRow]: icon and label, plus a close chevron while open.
 *
 * Closed, it is the plain list row, with "show options" as its long-press label and the card's
 * actions offered as accessibility actions, so TalkBack users never need the long press. An app's
 * header launches the app on tap; an own tile's header opens the card on tap and closes it again
 * while open. Open, an app's header has a rename button beside the close chevron, next to the name it
 * changes (a fifth card button would squeeze the labels at large font sizes).
 *
 * @param open how far the card has opened, 0 to 1; insets the header so the icon stays put.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EntryRowHeader(
    entry: ListEntry,
    expanded: Boolean,
    open: Float,
    pinned: Boolean,
    folder: FolderRef?,
    actions: EntryRowActions,
) {
    val haptics = LocalHapticFeedback.current
    val view = LocalView.current
    val motion = MaterialTheme.motionScheme
    val anchor = rememberLaunchAnchor()
    val accessibilityActions = rowAccessibilityActions(entry, pinned, folder, anchor, actions)
    val showOptionsLabel = stringResource(R.string.applist_show_options)
    val onLongClick = if (expanded) {
        null
    } else {
        {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            actions.onLongPress(entry)
            actions.onExpand(entry)
        }
    }
    val onClick: () -> Unit = when (entry) {
        is ListEntry.App -> ({ actions.onLaunch(entry.app, anchor.launchSource(view)) })
        is ListEntry.OwnTile -> if (expanded) actions.onCollapse else ({ actions.onExpand(entry) })
    }
    val onClickLabel = when {
        entry is ListEntry.App -> null
        expanded -> stringResource(R.string.applist_close_options)
        else -> showOptionsLabel
    }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = ROW_HEIGHT)
            .launchAnchor(anchor)
            .clip(RoundedCornerShape(HEADER_CORNER * open))
            .combinedClickable(
                onClickLabel = onClickLabel,
                onLongClickLabel = if (expanded) null else showOptionsLabel,
                onLongClick = onLongClick,
                onClick = onClick,
            )
            .semantics { if (!expanded) customActions = accessibilityActions }
            .padding(horizontal = ROW_PADDING * (1f - open)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconAndLabel(icon = { EntryIcon(entry) }, label = entry.label, fontWeight = if (expanded) FontWeight.Medium else null)
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(motion.defaultEffectsSpec()),
            exit = fadeOut(motion.fastEffectsSpec()),
        ) {
            Row {
                if (entry is ListEntry.App) {
                    IconButton(onClick = { actions.onRename(entry.app) }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_settings_edit),
                            contentDescription = stringResource(R.string.applist_rename),
                        )
                    }
                }
                IconButton(onClick = actions.onCollapse) {
                    Icon(
                        painter = painterResource(R.drawable.ic_applist_expand_less),
                        contentDescription = stringResource(R.string.applist_close_options),
                    )
                }
            }
        }
    }
}

/**
 * A row's leading [icon] and its [label], which takes the rest of the row: the same gap and text style
 * in every kind of row, so labels line up down the list.
 *
 * @param fontWeight the label's weight, null for the style's own.
 * @param maxLines lines the label may take before it is cut off with an ellipsis.
 */
@Composable
internal fun RowScope.IconAndLabel(icon: @Composable () -> Unit, label: String, fontWeight: FontWeight? = null, maxLines: Int = 1) {
    icon()
    Spacer(Modifier.width(ICON_LABEL_GAP))
    Text(
        text = label,
        modifier = Modifier.weight(1f),
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = fontWeight,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * The leading icon of a row: an app's icon, or an own tile's glyph on an [APP_ICON_SIZE] circle in
 * the primary container color.
 */
@Composable
internal fun EntryIcon(entry: ListEntry) {
    when (entry) {
        is ListEntry.App -> AppIcon(entry.app.key, tint = MaterialTheme.colorScheme.primary, size = APP_ICON_SIZE)
        is ListEntry.OwnTile -> GlyphCircle(entry.tile.icon)
    }
}

/** A [glyph] on an [APP_ICON_SIZE] circle in the primary container color, for rows that aren't apps. */
@Composable
private fun GlyphCircle(@DrawableRes glyph: Int) {
    Box(
        Modifier
            .size(APP_ICON_SIZE)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(glyph),
            contentDescription = null,
            modifier = Modifier.size(TILE_GLYPH_SIZE),
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

/**
 * The last row of the search results while web search is on: searches the web for [query] in the
 * default browser. Shaped like an own tile's row, with a search glyph; its text is its label.
 *
 * @param onClick starts the search.
 */
@Composable
fun WebSearchRow(query: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = ROW_HEIGHT)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = ROW_PADDING),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconAndLabel(
            icon = { GlyphCircle(R.drawable.ic_applist_search) },
            label = stringResource(R.string.applist_search_web, query.trim()),
            maxLines = 2,
        )
    }
}

/**
 * The card's actions as accessibility actions of the closed row: pin/unpin (or "Remove from folder"
 * for an app inside a folder), plus rename, app info, uninstall and hide for apps, or the settings action of an
 * own tile that has one.
 */
@Composable
private fun rowAccessibilityActions(
    entry: ListEntry,
    pinned: Boolean,
    folder: FolderRef?,
    anchor: LaunchAnchor,
    actions: EntryRowActions,
): List<CustomAccessibilityAction> {
    val view = LocalView.current
    val pinLabel = stringResource(
        when {
            pinned -> R.string.applist_unpin_from_start
            entry.repeatable -> R.string.applist_add_to_start
            else -> R.string.applist_pin_to_start
        },
    )
    val removeLabel = stringResource(R.string.folder_action_remove)
    val infoLabel = stringResource(R.string.applist_app_info)
    val uninstallLabel = stringResource(R.string.applist_uninstall)
    val hideLabel = stringResource(R.string.applist_hide)
    val renameLabel = stringResource(R.string.applist_rename)
    val settingsLabel = (entry as? ListEntry.OwnTile)?.tile?.settings?.let { stringResource(it.label) }
    return remember(
        entry, folder, actions, anchor, view,
        pinLabel, removeLabel, infoLabel, uninstallLabel, hideLabel, renameLabel, settingsLabel,
    ) {
        val pin = if (folder != null) {
            CustomAccessibilityAction(removeLabel) {
                actions.onRemoveFromFolder(entry)
                true
            }
        } else {
            CustomAccessibilityAction(pinLabel) {
                actions.onTogglePin(entry)
                true
            }
        }
        when (entry) {
            is ListEntry.OwnTile -> listOfNotNull(
                pin,
                entry.tile.settings?.let { settings ->
                    CustomAccessibilityAction(settingsLabel.orEmpty()) {
                        actions.onOpenSettings(settings.target)
                        true
                    }
                },
            )
            is ListEntry.App -> listOf(
                pin,
                CustomAccessibilityAction(renameLabel) {
                    actions.onRename(entry.app)
                    true
                },
                CustomAccessibilityAction(infoLabel) {
                    actions.onInfo(entry.app, anchor.launchSource(view))
                    true
                },
                CustomAccessibilityAction(uninstallLabel) {
                    actions.onUninstall(entry.app)
                    true
                },
                CustomAccessibilityAction(hideLabel) {
                    actions.onHide(entry.app)
                    true
                },
            )
        }
    }
}

/** Card content entering: grows downwards on the spatial spring while fading in. */
private fun MotionScheme.cardContentEnter(): EnterTransition =
    expandVertically(defaultSpatialSpec(), expandFrom = Alignment.Top) + fadeIn(defaultEffectsSpec())

/** Card content leaving: shrinks upwards on the spatial spring while fading out quickly. */
private fun MotionScheme.cardContentExit(): ExitTransition =
    shrinkVertically(defaultSpatialSpec(), shrinkTowards = Alignment.Top) + fadeOut(fastEffectsSpec())

/** Holder for [rememberLastNonNull]; deliberately not snapshot state, it only caches. */
private class Retained<T>(var value: T)

/**
 * Returns [value], or while it is null the last non-null value seen ([initial] before any), so
 * content keeps showing its data while it animates away.
 */
@Composable
private fun <T : Any> rememberLastNonNull(value: T?, initial: T): T {
    val retained = remember { Retained(initial) }
    if (value != null) retained.value = value
    return retained.value
}
