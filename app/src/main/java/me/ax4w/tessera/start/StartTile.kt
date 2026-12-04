// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.TwoWayConverter
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateValueAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import me.ax4w.tessera.apps.AppShortcut
import me.ax4w.tessera.R
import me.ax4w.tessera.live.TileFace
import me.ax4w.tessera.motion.ExpressiveEffect
import me.ax4w.tessera.motion.expressiveIntensity
import me.ax4w.tessera.motion.liveTileScale
import me.ax4w.tessera.motion.pressedTileScale
import me.ax4w.tessera.motion.springOr
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.TileSize
import me.ax4w.tessera.tiles.colors
import me.ax4w.tessera.ui.LaunchAnchor
import me.ax4w.tessera.ui.components.LocalGlassBackdrop
import me.ax4w.tessera.ui.launchAnchor
import me.ax4w.tessera.ui.rememberLaunchAnchor
import me.ax4w.tessera.widgets.GridDp

/** How a tile is presented in the current mode. */
internal enum class TileEmphasis {
    /** Not in edit mode. */
    Normal,

    /** In edit mode, but another tile is selected. */
    Dimmed,

    /** The tile being edited; shows the edit buttons. */
    Selected,

    /** The tile under the finger while reordering. */
    Dragged,
}

/** Everything a tile can ask of the start screen. Implemented by the screen, shared by all tiles. */
internal interface StartTileActions {

    /** The tile was tapped; [anchor] locates it for launch animations. */
    fun onTap(tile: StartTileUi, anchor: LaunchAnchor)

    /** One of the app [tile]'s shortcut buttons was tapped; [anchor] locates it for the launch animation. */
    fun onShortcut(tile: StartTileUi, shortcut: AppShortcut, anchor: LaunchAnchor)

    /** Enter edit mode with [tile] selected (the accessibility long-press action). */
    fun onCustomize(tile: StartTileUi)

    /** A drag of [tile] began, held [grabY] pixels below the tile's top. */
    fun onDragStart(tile: StartTileUi, grabY: Float, byLongPress: Boolean)

    /** The finger moved by [delta] pixels (x grows to the right). */
    fun onDrag(delta: Offset)

    /** The finger lifted or the drag was cancelled. */
    fun onDragEnd()

    /** Remove [tile] from the start screen. */
    fun onUnpin(tile: StartTileUi)

    /** Switch [tile] to its next size. */
    fun onResize(tile: StartTileUi)

    /** Open the shape picker for [tile]. */
    fun onChangeShape(tile: StartTileUi)

    /** Open the widget picker for the widget slot [tile]. */
    fun onChooseWidget(tile: StartTileUi)

    /** A finger on a widget dragged vertically by [dy] pixels: scroll the grid. */
    fun onScrollBy(dy: Float)

    /** A vertical drag that began on a widget ended with [velocityY] pixels per second. */
    fun onFling(velocityY: Float)

    /** Switch the photo slideshow of [tile] on or off. */
    fun onTogglePhotos(tile: StartTileUi)

    /** Move [tile] [delta] positions earlier (negative) or later (positive) in the order. */
    fun onMove(tile: StartTileUi, delta: Int)

    /** Ask for a new name for the folder [tile]. */
    fun onRename(tile: StartTileUi)

    /** Dissolve the folder [tile]; its apps return to the grid. */
    fun onUngroup(tile: StartTileUi)

    /** Take the app [tile] out of the open folder, back onto the grid. */
    fun onRemoveFromFolder(tile: StartTileUi)

    /** Let the user choose which of the app [tile]'s shortcuts its buttons show. */
    fun onChooseShortcuts(tile: StartTileUi)
}

/**
 * One start tile: a tonal surface clipped to the tile's shape, with the tile's content, gestures,
 * press feedback, edit-mode styling and, when selected, the unpin, resize and shape buttons on its
 * corners (and, on an app that can show photos, the photo slideshow switch). Shape changes morph with a spring (see [TileShapeMorph]).
 *
 * Fills its grid slot, which is [StartDimens.ControlsOverflow] larger than the tile on every side
 * so the corner buttons can overhang the tile. The buttons sit outside the clipped surface, so on
 * round shapes they float just off the outline and stay fully visible and tappable.
 *
 * @param showLabel whether the user wants names on tiles.
 * @param faces the tile's live faces; they cycle outside edit mode.
 * @param grid the grid's cell size in dp, from which a widget gets its real size.
 * @param glass whether the tile's color is see-through ([StartDimens.GLASS_TILE_ALPHA]) over the
 *   wallpaper. Text stays solid, icons draw as over the solid tile ([LocalGlassBackdrop]), photos,
 *   covers and widgets draw over it unchanged, and a lifted tile casts no shadow,
 *   which would show through as a dark smudge.
 * @param anchor tracks where the tile is, for launching out of it and closing apps into it.
 * @param picture if set, keeps a copy of the tile's every frame, for closing apps into it ([recordInto]).
 * @param shortcuts the app's shortcuts, shown as buttons along the bottom of a large app tile
 *   ([TileShortcutRow]) and offered to screen readers as actions; empty for every other tile.
 * @param canChooseShortcuts whether the tile offers "Choose shortcuts" in edit mode: a large app tile
 *   whose app has shortcuts, even if the user hid all of them.
 * @param themedShortcuts whether the shortcut buttons' icons follow the icon theme ("Theme shortcut icons").
 *
 * A slot with a widget has no tile surface: the widget is clipped to the system widget corner
 * radius and shows no name, and in edit mode the Shape button gives way to "Choose widget".
 *
 * A folder tile has no photo switch, so its top-start corner holds an overflow menu with Rename and
 * Ungroup. A tile that can choose its shortcuts has a menu there too, with "Choose shortcuts" and,
 * for a gallery app, the photo switch. An app inside an open folder's panel has no shape of its own: its Shape button gives way
 * to "Remove from folder" (Unpin and Resize, which toggles small and medium, stay).
 */
@Composable
internal fun StartTile(
    tile: StartTileUi,
    emphasis: TileEmphasis,
    showLabel: Boolean,
    faces: List<TileFace>,
    actions: StartTileActions,
    grid: GridDp,
    modifier: Modifier = Modifier,
    glass: Boolean = false,
    anchor: LaunchAnchor = rememberLaunchAnchor(),
    picture: GraphicsLayer? = null,
    shortcuts: List<AppShortcut> = emptyList(),
    canChooseShortcuts: Boolean = false,
    themedShortcuts: Boolean = true,
) {
    val widget = tile.widgetSlot?.takeIf { !it.isEmpty }
    val widgetShape = RoundedCornerShape(dimensionResource(android.R.dimen.system_app_widget_background_radius))
    val motion = MaterialTheme.motionScheme
    val colors = tile.colorRole.colors()
    val containerColor by animateColorAsState(
        targetValue = if (glass) colors.container.copy(alpha = StartDimens.GLASS_TILE_ALPHA) else colors.container,
        animationSpec = motion.defaultEffectsSpec(),
        label = "container",
    )
    val contentColor by animateColorAsState(colors.content, motion.defaultEffectsSpec(), label = "content")
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    // Expressive motion squishes a pressed tile deeper and lets it bounce back.
    val tileBounce = expressiveIntensity(ExpressiveEffect.Tiles)
    val pressedScale = tileBounce?.let(::pressedTileScale) ?: StartDimens.PRESSED_SCALE
    val scale = animateFloatAsState(
        targetValue = emphasis.scale * if (pressed) pressedScale else 1f,
        animationSpec = tileBounce.springOr(motion.fastSpatialSpec(), Spring.StiffnessMedium),
        label = "scale",
    )
    // While a live face shows, expressive live tiles grow a little (see liveTileScale): 0 rests, 1 grown.
    var showingLiveFace by remember { mutableStateOf(false) }
    val liveBounce = expressiveIntensity(ExpressiveEffect.LiveTiles)
    val liveGrowth = animateFloatAsState(
        targetValue = if (showingLiveFace && liveBounce != null) 1f else 0f,
        animationSpec = liveBounce.springOr(motion.defaultSpatialSpec(), Spring.StiffnessLow),
        label = "liveGrowth",
    )
    val tileAlpha = animateFloatAsState(
        targetValue = emphasis.alpha,
        animationSpec = motion.defaultEffectsSpec(),
        label = "alpha",
    )
    val elevation = animateDpAsState(emphasis.elevation, motion.defaultEffectsSpec(), label = "elevation")
    val geometry = TileShapeGeometry.of(tile.shape, tile.tile.size)
    val outline = rememberTileShapeMorph(geometry, tileBounce)
    // Widgets are never shaped: a plain rounded rectangle with the system widget radius.
    val surfaceShape: Shape = if (widget != null) widgetShape else outline.shape
    val faceFrame = animateValueAsState(
        targetValue = geometry.faceFrame,
        typeConverter = TileFaceFrameConverter,
        animationSpec = tileBounce.springOr(motion.defaultSpatialSpec()),
        label = "faceFrame",
    )
    // The gesture detector is installed once; these keep its callbacks pointing at current values.
    val currentTile by rememberUpdatedState(tile)
    val currentEmphasis by rememberUpdatedState(emphasis)
    val currentActions by rememberUpdatedState(actions)

    Box(modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .padding(StartDimens.ControlsOverflow)
                .fillMaxSize()
                .launchAnchor(anchor)
                .then(if (picture != null) Modifier.recordInto(picture) else Modifier)
                .tileGestures(
                    interactionSource = interactionSource,
                    isSelected = { currentEmphasis.isSelected },
                    onTap = { currentActions.onTap(currentTile, anchor) },
                    onDragStart = { grab, byLongPress -> currentActions.onDragStart(currentTile, grab.y, byLongPress) },
                    onDrag = { currentActions.onDrag(it) },
                    onDragEnd = { currentActions.onDragEnd() },
                )
                .then(
                    if (widget == null) {
                        Modifier
                    } else {
                        // A widget's views swallow the touch, so tileGestures never sees it: the long
                        // press (and the drag that continues it) is watched above the widget instead.
                        Modifier.widgetLongPressDrag(
                            enabled = { currentEmphasis == TileEmphasis.Normal },
                            onDragStart = { grab -> currentActions.onDragStart(currentTile, grab.y, byLongPress = true) },
                            onDrag = { currentActions.onDrag(it) },
                            onDragEnd = { currentActions.onDragEnd() },
                        )
                    },
                )
                .tileSemantics(tileSemanticsText(tile, emphasis, faces), tile, emphasis, actions, anchor, shortcuts, canChooseShortcuts)
                .graphicsLayer {
                    val grown = liveBounce?.let {
                        val full = liveTileScale(it, size.minDimension, grid.gap.dp.toPx() / 2f)
                        1f + (full - 1f) * liveGrowth.value
                    } ?: 1f
                    scaleX = scale.value * grown
                    scaleY = scale.value * grown
                    alpha = tileAlpha.value
                }
                // A blurred drop shadow rather than layer elevation: the platform's elevation
                // shadow tessellates the outline, which can hang the render thread on concave
                // shapes (cookies, flowers) and while one shape morphs into another.
                .dropShadow(surfaceShape) {
                    val lift = elevation.value.toPx()
                    radius = lift * SHADOW_RADIUS_PER_ELEVATION
                    offset = Offset(0f, lift * SHADOW_OFFSET_PER_ELEVATION)
                    alpha = if (lift > 0f && !glass) SHADOW_ALPHA else 0f
                }
                .graphicsLayer {
                    shape = surfaceShape
                    clip = true
                }
                // A widget brings its own background, so no tile color behind it.
                .then(if (widget != null) Modifier else Modifier.background(containerColor))
                .indication(interactionSource, ripple()),
        ) {
            if (widget != null) {
                WidgetContent(
                    widget = widget,
                    tile = tile,
                    grid = grid,
                    editing = emphasis != TileEmphasis.Normal,
                    dragging = emphasis == TileEmphasis.Dragged,
                    actions = actions,
                )
            } else {
                CompositionLocalProvider(
                    LocalContentColor provides contentColor,
                    // On glass, icons draw their tones as over the solid tile (see LocalGlassBackdrop).
                    LocalGlassBackdrop provides if (glass) containerColor.copy(alpha = 1f) else null,
                ) {
                    // The tile's own semantics describe it; its visible text must not be read twice.
                    val app = (tile.tile.kind as? TileKind.App)?.app?.takeIf { shortcuts.isNotEmpty() }
                    TileContent(
                        tile = tile,
                        showLabel = showLabel,
                        faces = faces,
                        paused = emphasis != TileEmphasis.Normal,
                        frame = { faceFrame.value },
                        onShowingLiveFace = { showingLiveFace = it },
                        modifier = Modifier.clearAndSetSemantics {},
                        bottomReserve = if (app != null) StartDimens.ShortcutReserve else 0.dp,
                    )
                    if (app != null) {
                        TileShortcutRow(
                            app = app,
                            shortcuts = shortcuts,
                            frame = { faceFrame.value },
                            visible = emphasis == TileEmphasis.Normal,
                            buttonColor = lerp(colors.container, colors.content, StartDimens.SHORTCUT_BUTTON_TONE),
                            iconTint = contentColor,
                            themedIcons = themedShortcuts,
                            onShortcut = { shortcut, buttonAnchor -> actions.onShortcut(tile, shortcut, buttonAnchor) },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
        val showControls = emphasis == TileEmphasis.Selected
        val controlStyle = tile.tile.size.controlStyle
        TileCornerButton(
            visible = showControls,
            corner = Corner.TopEnd,
            style = controlStyle,
            icon = R.drawable.ic_tile_close,
            label = stringResource(R.string.start_action_unpin),
            onClick = { actions.onUnpin(tile) },
        )
        TileCornerButton(
            visible = showControls && tile.slideshowChoice != null && !canChooseShortcuts,
            corner = Corner.TopStart,
            style = controlStyle,
            icon = R.drawable.ic_tile_photos,
            label = stringResource(R.string.photos_action_slideshow),
            onClick = { actions.onTogglePhotos(tile) },
            checked = tile.slideshowChoice,
        )
        TileCornerButton(
            visible = showControls && tile.canResize,
            corner = Corner.BottomEnd,
            style = controlStyle,
            icon = R.drawable.ic_tile_resize,
            label = stringResource(R.string.start_action_resize),
            onClick = { actions.onResize(tile) },
        )
        val menuItems = tileMenuItems(tile, canChooseShortcuts, actions)
        var menuOpen by remember(showControls) { mutableStateOf(false) }
        TileCornerButton(
            visible = showControls && menuItems.isNotEmpty(),
            corner = Corner.TopStart,
            style = controlStyle,
            icon = R.drawable.ic_tile_more,
            label = stringResource(if (tile.folder != null) R.string.folder_action_more else R.string.start_action_tile_options),
            onClick = { menuOpen = true },
        )
        if (menuItems.isNotEmpty()) {
            TileMenu(expanded = menuOpen, onDismiss = { menuOpen = false }, items = menuItems)
        }
        // Widgets and apps in a folder are never shaped: a widget slot gets the widget picker and a
        // folder's app "Remove from folder" in the Shape button's place.
        if (tile.widgetSlot != null) {
            TileCornerButton(
                visible = showControls,
                corner = Corner.BottomStart,
                style = controlStyle,
                icon = R.drawable.ic_tile_widget,
                label = stringResource(R.string.widget_action_choose),
                onClick = { actions.onChooseWidget(tile) },
            )
        } else if (tile.parentFolderId != null) {
            TileCornerButton(
                visible = showControls,
                corner = Corner.BottomStart,
                style = controlStyle,
                icon = R.drawable.ic_tile_folder_remove,
                label = stringResource(R.string.folder_action_remove),
                onClick = { actions.onRemoveFromFolder(tile) },
            )
        } else {
            TileCornerButton(
                visible = showControls,
                corner = Corner.BottomStart,
                style = controlStyle,
                icon = R.drawable.ic_tile_shape,
                label = stringResource(R.string.start_action_change_shape),
                onClick = { actions.onChangeShape(tile) },
            )
        }
    }
}

/** One entry of a tile's overflow menu ([TileMenu]). */
private class TileMenuItem(val label: String, val onClick: () -> Unit)

/**
 * What the selected [tile]'s overflow menu offers, or nothing if it has no menu: Rename and Ungroup for
 * a folder; "Choose shortcuts" (and the photo switch of a gallery app) for a tile with shortcuts.
 */
@Composable
private fun tileMenuItems(tile: StartTileUi, canChooseShortcuts: Boolean, actions: StartTileActions): List<TileMenuItem> =
    when {
        tile.folder != null -> listOf(
            TileMenuItem(stringResource(R.string.folder_action_rename)) { actions.onRename(tile) },
            TileMenuItem(stringResource(R.string.folder_action_ungroup)) { actions.onUngroup(tile) },
        )
        canChooseShortcuts -> listOfNotNull(
            TileMenuItem(stringResource(R.string.start_action_choose_shortcuts)) { actions.onChooseShortcuts(tile) },
            tile.slideshowChoice?.let { on ->
                TileMenuItem(stringResource(if (on) R.string.photos_action_turn_off else R.string.photos_action_turn_on)) {
                    actions.onTogglePhotos(tile)
                }
            },
        )
        else -> emptyList()
    }

/**
 * The overflow menu of a selected tile, anchored at its top-start corner button. Every item closes the
 * menu first.
 */
@Composable
private fun BoxScope.TileMenu(expanded: Boolean, onDismiss: () -> Unit, items: List<TileMenuItem>) {
    Box(Modifier.align(Alignment.TopStart).size(StartDimens.ControlTouchSize)) {
        DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
            items.forEach { item ->
                DropdownMenuItem(
                    text = { Text(item.label) },
                    onClick = {
                        onDismiss()
                        item.onClick()
                    },
                )
            }
        }
    }
}

/** Animates a [TileFaceFrame] as two floats. */
private val TileFaceFrameConverter = TwoWayConverter<TileFaceFrame, AnimationVector2D>(
    convertToVector = { AnimationVector2D(it.centered, it.safeScale) },
    convertFromVector = { TileFaceFrame(centered = it.v1, safeScale = it.v2) },
)

/** Whether the tile is the selected one (dragging keeps it selected). */
internal val TileEmphasis.isSelected: Boolean
    get() = this == TileEmphasis.Selected || this == TileEmphasis.Dragged

/** Target scale of a tile with this emphasis. */
internal val TileEmphasis.scale: Float
    get() = when (this) {
        TileEmphasis.Normal, TileEmphasis.Selected -> 1f
        TileEmphasis.Dimmed -> StartDimens.DIMMED_SCALE
        TileEmphasis.Dragged -> StartDimens.DRAGGED_SCALE
    }

/** Target opacity of a tile with this emphasis. */
internal val TileEmphasis.alpha: Float
    get() = if (this == TileEmphasis.Dimmed) StartDimens.DIMMED_ALPHA else 1f

/** Blur radius of the tile shadow, per pixel of elevation. */
private const val SHADOW_RADIUS_PER_ELEVATION = 2f

/** Downward offset of the tile shadow, per pixel of elevation. */
private const val SHADOW_OFFSET_PER_ELEVATION = 0.5f

/** Opacity of the tile shadow while the tile is lifted. */
private const val SHADOW_ALPHA = 0.35f

/** Target shadow elevation of a tile with this emphasis. */
private val TileEmphasis.elevation: Dp
    get() = when (this) {
        TileEmphasis.Normal, TileEmphasis.Dimmed -> 0.dp
        TileEmphasis.Selected -> StartDimens.SelectedElevation
        TileEmphasis.Dragged -> StartDimens.DraggedElevation
    }

/**
 * Localized strings for a tile's accessibility semantics.
 *
 * @property label the tile's name.
 * @property clickLabel what a tap does in the current mode.
 * @property customizeLabel the long-press action outside edit mode.
 * @property state the tile's current size and shape, announced while editing.
 * @property unpin label of the unpin action.
 * @property resize label of the resize action.
 * @property changeShape label of the change-shape action.
 * @property chooseWidget label of the choose-widget action of a widget slot.
 * @property photoSlideshow label of the photo slideshow switch action; includes its new state.
 * @property moveEarlier label of the move-earlier action.
 * @property moveLater label of the move-later action.
 * @property rename label of a folder's rename action.
 * @property ungroup label of a folder's ungroup action.
 * @property removeFromFolder label of the action that takes an app out of its open folder.
 * @property chooseShortcuts label of the action that chooses a large app tile's shortcut buttons.
 */
private class TileSemanticsText(
    val label: String,
    val clickLabel: String,
    val customizeLabel: String,
    val state: String,
    val unpin: String,
    val resize: String,
    val changeShape: String,
    val chooseWidget: String,
    val photoSlideshow: String,
    val moveEarlier: String,
    val moveLater: String,
    val rename: String,
    val ungroup: String,
    val removeFromFolder: String,
    val chooseShortcuts: String,
)

/** Resolves the [TileSemanticsText] for [tile] shown with [emphasis] and showing [faces]. */
@Composable
private fun tileSemanticsText(tile: StartTileUi, emphasis: TileEmphasis, faces: List<TileFace>) = TileSemanticsText(
    label = tileDescription(tile, faces),
    clickLabel = stringResource(
        when (emphasis) {
            TileEmphasis.Normal -> when {
                tile.tile.kind == TileKind.Weather -> R.string.weather_settings_button
                tile.folder == null -> R.string.start_action_open
                tile.isOpen -> R.string.folder_action_close
                else -> R.string.folder_action_open
            }
            TileEmphasis.Dimmed -> R.string.start_action_select
            TileEmphasis.Selected, TileEmphasis.Dragged -> R.string.start_action_done
        },
    ),
    customizeLabel = stringResource(R.string.start_action_customize),
    // Widgets are not shaped, so only their size is announced.
    state = if (tile.widgetSlot != null) {
        stringResource(tile.tile.size.labelRes)
    } else {
        stringResource(
            R.string.start_tile_state,
            stringResource(tile.tile.size.labelRes),
            stringResource(tile.shape.labelRes),
        )
    },
    unpin = stringResource(R.string.start_action_unpin),
    resize = stringResource(R.string.start_action_resize),
    changeShape = stringResource(R.string.start_action_change_shape),
    chooseWidget = stringResource(R.string.widget_action_choose),
    photoSlideshow = stringResource(
        if (tile.slideshowChoice == true) R.string.photos_action_turn_off else R.string.photos_action_turn_on,
    ),
    moveEarlier = stringResource(R.string.start_action_move_earlier),
    moveLater = stringResource(R.string.start_action_move_later),
    rename = stringResource(R.string.folder_action_rename),
    ungroup = stringResource(R.string.folder_action_ungroup),
    removeFromFolder = stringResource(R.string.folder_action_remove),
    chooseShortcuts = stringResource(R.string.start_action_choose_shortcuts),
)

/**
 * Accessibility for a tile: its name, a click action matching what a tap does, a "customize"
 * long-press action outside edit mode, and unpin/resize/change-shape/move actions on the selected
 * tile. A folder offers rename and ungroup all the time (open and close is its click action); an
 * app in an open folder swaps change-shape for "remove from folder" (it reorders within its folder).
 * Outside edit mode, each of the app's [shortcuts] is an action named after it; while selected, a tile
 * that [canChooseShortcuts] offers "Choose shortcuts".
 */
private fun Modifier.tileSemantics(
    text: TileSemanticsText,
    tile: StartTileUi,
    emphasis: TileEmphasis,
    actions: StartTileActions,
    anchor: LaunchAnchor,
    shortcuts: List<AppShortcut>,
    canChooseShortcuts: Boolean,
): Modifier = semantics(mergeDescendants = !(tile.widgetSlot?.isEmpty == false && emphasis == TileEmphasis.Normal)) {
    contentDescription = text.label
    // A widget outside edit mode is not one big button: its own views must stay reachable.
    val liveWidget = tile.widgetSlot?.isEmpty == false && emphasis == TileEmphasis.Normal
    if (!liveWidget) role = Role.Button
    if (!liveWidget) onClick(text.clickLabel) {
        actions.onTap(tile, anchor)
        true
    }
    val folderActions = listOfNotNull(
        accessibilityAction(text.rename) { actions.onRename(tile) }.takeIf { tile.folder != null },
        accessibilityAction(text.ungroup) { actions.onUngroup(tile) }.takeIf { tile.folder != null },
    )
    if (emphasis == TileEmphasis.Normal) {
        onLongClick(text.customizeLabel) {
            actions.onCustomize(tile)
            true
        }
        val shortcutActions = shortcuts.map { shortcut -> accessibilityAction(shortcut.label) { actions.onShortcut(tile, shortcut, anchor) } }
        if (folderActions.isNotEmpty() || shortcutActions.isNotEmpty()) customActions = folderActions + shortcutActions
    }
    if (emphasis == TileEmphasis.Selected) {
        selected = true
        stateDescription = text.state
        val inFolder = tile.parentFolderId != null
        customActions = listOfNotNull(
            accessibilityAction(text.unpin) { actions.onUnpin(tile) },
            accessibilityAction(text.resize) { actions.onResize(tile) }.takeIf { tile.canResize },
            when {
                tile.widgetSlot != null -> accessibilityAction(text.chooseWidget) { actions.onChooseWidget(tile) }
                inFolder -> accessibilityAction(text.removeFromFolder) { actions.onRemoveFromFolder(tile) }
                else -> accessibilityAction(text.changeShape) { actions.onChangeShape(tile) }
            },
            accessibilityAction(text.moveEarlier) { actions.onMove(tile, -1) },
            accessibilityAction(text.moveLater) { actions.onMove(tile, 1) },
        ) + listOfNotNull(
            accessibilityAction(text.photoSlideshow) { actions.onTogglePhotos(tile) }.takeIf { tile.slideshowChoice != null },
            accessibilityAction(text.chooseShortcuts) { actions.onChooseShortcuts(tile) }.takeIf { canChooseShortcuts },
        ) + folderActions
    }
}

/** A custom accessibility action that runs [action] and reports success. */
private fun accessibilityAction(label: String, action: () -> Unit) = CustomAccessibilityAction(label) {
    action()
    true
}

/** Name of this size, announced while customizing a tile. */
private val TileSize.labelRes: Int
    get() = when (this) {
        TileSize.Small -> R.string.start_tile_size_small
        TileSize.Medium -> R.string.start_tile_size_medium
        TileSize.Wide -> R.string.start_tile_size_wide
        TileSize.Large -> R.string.start_tile_size_large
        TileSize.FullWidth -> R.string.start_tile_size_full_width
        TileSize.FullWidthTall -> R.string.start_tile_size_full_width_tall
    }

/**
 * The corners of a tile's slot that hold edit buttons.
 *
 * @property alignment where the button's touch target sits in the slot.
 * @property outwardX which way is out of the tile along x: -1 towards the start edge, 1 towards the end edge.
 * @property outwardY which way is out of the tile along y: -1 up, 1 down.
 */
private enum class Corner(val alignment: Alignment, val outwardX: Int, val outwardY: Int) {
    TopStart(Alignment.TopStart, -1, -1),
    TopEnd(Alignment.TopEnd, 1, -1),
    BottomStart(Alignment.BottomStart, -1, 1),
    BottomEnd(Alignment.BottomEnd, 1, 1),
}

/**
 * A small circular edit button that pops in on a selected tile's [corner]. Its 48dp touch target
 * is centered [StartDimens.ControlInset] inside the tile corner (the slot's corner); the circle
 * itself is drawn per [style], on small tiles smaller and shifted outwards.
 *
 * @param checked null for a plain button; otherwise the button is a switch in this state. On it
 *   is the filled primary color; off it is a quiet surface button whose icon is struck through,
 *   so the two states differ in shape as well as color. Screen readers get the switch state from
 *   the toggle semantics.
 */
@Composable
private fun BoxScope.TileCornerButton(
    visible: Boolean,
    corner: Corner,
    style: ControlStyle,
    @DrawableRes icon: Int,
    label: String,
    onClick: () -> Unit,
    checked: Boolean? = null,
) {
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible = visible,
        modifier = Modifier.align(corner.alignment),
        enter = scaleIn(motion.fastSpatialSpec()) + fadeIn(motion.fastEffectsSpec()),
        exit = scaleOut(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
    ) {
        Box(Modifier.size(StartDimens.ControlTouchSize), contentAlignment = Alignment.Center) {
            val buttonModifier = Modifier
                .offset(style.outwardShift * corner.outwardX, style.outwardShift * corner.outwardY)
                .size(style.buttonSize)
            val glyph: @Composable () -> Unit = {
                val slashColor = LocalContentColor.current
                val struckThrough = checked == false
                Icon(
                    painter = painterResource(icon),
                    contentDescription = label,
                    modifier = Modifier
                        .size(style.iconSize)
                        .drawWithContent {
                            drawContent()
                            if (struckThrough) drawSlash(slashColor)
                        },
                )
            }
            if (checked == null) {
                FilledTonalIconButton(onClick = onClick, modifier = buttonModifier, content = glyph)
            } else {
                FilledTonalIconToggleButton(
                    checked = checked,
                    onCheckedChange = { onClick() },
                    modifier = buttonModifier,
                    colors = IconButtonDefaults.filledTonalIconToggleButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        checkedContainerColor = MaterialTheme.colorScheme.primary,
                        checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    content = glyph,
                )
            }
        }
    }
}

/**
 * Strikes the icon through with a diagonal line in [color], the "off" marker of toggle buttons.
 *
 */
private fun DrawScope.drawSlash(color: Color) {
    val inset = size.minDimension * SLASH_INSET
    val start = Offset(inset, inset)
    val end = Offset(size.width - inset, size.height - inset)
    drawLine(color, start, end, strokeWidth = SLASH_WIDTH.toPx(), cap = StrokeCap.Round)
}

/** Distance of the slash's ends from the icon's edges, as a fraction of its side. */
private const val SLASH_INSET = 0.1f

/** Thickness of the slash on a toggle button's icon. */
private val SLASH_WIDTH = 2.dp
