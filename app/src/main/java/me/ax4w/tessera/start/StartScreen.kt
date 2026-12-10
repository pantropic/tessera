// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import me.ax4w.tessera.R
import me.ax4w.tessera.apps.AppShortcut
import me.ax4w.tessera.apps.DefaultHandlers
import me.ax4w.tessera.apps.ShortcutKey
import me.ax4w.tessera.home.ClosingAppRelay
import me.ax4w.tessera.home.EnterAnimationSignal
import me.ax4w.tessera.home.HomeSignal
import me.ax4w.tessera.motion.GridArea
import me.ax4w.tessera.photos.rememberPhotoAccessRequest
import me.ax4w.tessera.settings.SettingsActivity
import me.ax4w.tessera.settings.SettingsTarget
import me.ax4w.tessera.tiles.START_GRID_COLUMNS
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.TilePane
import me.ax4w.tessera.ui.AppNameDialog
import me.ax4w.tessera.ui.HomeSignalEffect
import me.ax4w.tessera.ui.LaunchAnchor
import me.ax4w.tessera.ui.NameDialog
import me.ax4w.tessera.ui.appContainer
import me.ax4w.tessera.ui.rememberLaunchAnchor
import me.ax4w.tessera.ui.startActivitySafely
import me.ax4w.tessera.ui.tesseraViewModel
import me.ax4w.tessera.weather.WeatherActivity
import me.ax4w.tessera.widgets.GridDp
import me.ax4w.tessera.widgets.WidgetHost
import me.ax4w.tessera.widgets.WidgetRequest

/**
 * The start screen: the scrolling grid of tiles, with "Settings" and "All apps" buttons below it.
 *
 * Tap a tile to open it. Long-press a tile to enter edit mode with it selected, and keep the
 * finger down to drag it; the selected tile can also be dragged directly. In edit mode, tapping
 * another tile selects it instead, and tapping the selected tile, empty space, back or home
 * leaves edit mode. The selected tile's shape button opens the shape picker. Outside edit mode,
 * long-pressing empty space opens the settings.
 *
 * Tapping a folder opens its panel inline, below the folder's row (see [FolderPanel]). The panel
 * closes on a tap on empty space or another tile, on scrolling, on back, on the home signal and when
 * an app launches.
 *
 * On an unfolded screen there are two of these side by side, one per [TilePane], sharing [spread]:
 * tiles can be dragged from one grid to the other. The main one also owns what exists once (the
 * buttons below the grid, dialogs and pickers, back handling, widget binding).
 *
 * @param homeSignal changes when home is pressed; scroll to top and leave edit mode.
 * @param closingApps where the system asks where an app swiped away should go ("Close apps into their tiles").
 * @param enterAnimations when the system is done animating the launcher in, which the returning tiles wait for.
 * @param onOpenAppList switches the pager to the app list.
 * @param appListBeside whether the app list is open beside this grid (an unfolded screen, where the
 *   start screen stays in view). The "All apps" button then closes it again, its arrow turned back.
 * @param onCloseAppList switches the pager back from the app list.
 * @param onEditModeChange called with true when edit mode starts and false when it ends. The home
 *   pager stops swiping meanwhile, so dragging a tile sideways never flips the page.
 * @param pane which grid this screen shows.
 * @param spread what the two grids of an unfolded screen share; null on a single grid.
 * @param homePageLeft how far right of the window's left edge this grid will sit once the home reset
 *   has landed, for closing apps into its tiles: 0 on a single grid.
 */
@Composable
fun StartScreen(
    homeSignal: HomeSignal,
    closingApps: ClosingAppRelay,
    enterAnimations: EnterAnimationSignal,
    onOpenAppList: () -> Unit,
    modifier: Modifier = Modifier,
    onEditModeChange: (Boolean) -> Unit = {},
    appListBeside: Boolean = false,
    onCloseAppList: () -> Unit = {},
    pane: TilePane = TilePane.Main,
    spread: StartSpread? = null,
    homePageLeft: () -> Int = { 0 },
) {
    val context = LocalContext.current
    val packageManager = context.applicationContext.packageManager
    val viewModel = tesseraViewModel {
        StartViewModel(
            appRepository = it.appRepository,
            tileRepository = it.tileRepository,
            settingsRepository = it.settingsRepository,
            weatherRepository = it.weatherRepository,
            liveSource = it.liveSource,
            galleryApps = it.galleryApps,
            clockApps = it.clockApps,
            photoRepository = it.photoRepository,
            starterLayout = StarterLayout(DefaultHandlers(packageManager)),
            widgetHost = it.widgetHost,
        )
    }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()
    val ownDragState = rememberTileDragState()
    val dragState = spread?.dragState ?: ownDragState
    var renamingTileId by rememberSaveable { mutableStateOf<String?>(null) }
    var choosingShortcutsId by rememberSaveable { mutableStateOf<String?>(null) }
    val isMain = pane == TilePane.Main
    val tiles = state.tilesOf(pane)
    if (isMain) {
        WidgetRequestsEffect(viewModel)
        val currentOnEditModeChange by rememberUpdatedState(onEditModeChange)
        LaunchedEffect(state.inEditMode) { currentOnEditModeChange(state.inEditMode) }
        // Declared before the edit-mode handler, which wins: back leaves edit mode first, then closes the folder.
        BackHandler(enabled = state.openFolder != null) { viewModel.closeFolder() }
        BackHandler(enabled = state.inEditMode) { viewModel.exitEditMode() }
        LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onForeground() }
        // A drag carried by the parent of both grids ends here, where the view model is.
        if (spread != null) {
            SideEffect {
                spread.endHandedOffDrag = {
                    dragState.stop()
                    viewModel.endDrag()
                }
            }
        }
    } else {
        // Folding hides this grid: nothing on it may stay selected, open or dragged.
        DisposableEffect(viewModel, dragState) {
            onDispose {
                dragState.stop()
                viewModel.exitEditMode()
                viewModel.closeFolder()
            }
        }
    }
    if (spread != null) {
        DisposableEffect(spread, pane) {
            onDispose {
                spread.grids.remove(pane)
                spread.viewports.remove(pane)
                spread.motions.remove(pane)
            }
        }
    }
    CloseFolderOnScrollEffect(scrollState, viewModel::closeFolder)
    HomeSignalEffect(homeSignal) { animate ->
        viewModel.exitEditMode()
        viewModel.closeFolder()
        if (animate) scrollState.animateScrollTo(0) else scrollState.scrollTo(0)
    }
    val tileAnchors = remember { TileAnchors() }
    val motion = rememberHomeMotion(editing = state.inEditMode, enterAnimations = enterAnimations)
    // Unfolded, an app opening from or closing into one grid moves the other grid's tiles too, as one wave.
    SideEffect {
        if (spread != null) {
            spread.motions[pane] = GridMotion(motion) { motion.entrance.topRow() }
            motion.onLaunch = { area -> spread.echo(pane, area, HomeMotion::echoLaunch) }
            motion.onClosingInto = { area -> spread.echo(pane, area, HomeMotion::echoClosingInto) }
        } else {
            motion.onLaunch = {}
            motion.onClosingInto = {}
        }
    }
    CloseIntoTileHandler(
        closingApps = closingApps,
        enabled = state.closeAppsIntoTiles,
        tiles = tiles,
        mainGrid = isMain,
        folderOpen = state.openFolder != null,
        homePageLeft = homePageLeft,
        scroll = { scrollState.value },
        anchors = tileAnchors,
        onClosingInto = motion::closingInto,
    )

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .startBackground(state.backgroundMode, state.wallpaperDimPercent)
            .trackStartPage(tileAnchors)
            .then(if (spread != null) Modifier.onGloballyPositioned { spread.viewports[pane] = it.boundsInRoot() } else Modifier),
    ) {
        val density = LocalDensity.current
        val metrics = remember(maxWidth, density, state.tileSpacing) {
            with(density) {
                GridMetrics.forWidth(
                    width = (maxWidth - StartDimens.OuterPadding * 2).toPx(),
                    gap = state.tileSpacing.gapDp.dp.toPx(),
                )
            }
        }
        val gridDp = remember(metrics, density) {
            GridDp(cell = metrics.cellSize / density.density, gap = metrics.gap / density.density)
        }
        LaunchedEffect(gridDp) { viewModel.onGridMeasured(gridDp) }
        // As if the status bar were showing: it hides while a foldable opens (StatusBarHiddenEffect), and
        // the grid must not move meanwhile.
        @OptIn(ExperimentalLayoutApi::class)
        val statusBarTop = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
        val navigationBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val gridPadding = PaddingValues(
            start = StartDimens.OuterPadding,
            end = StartDimens.OuterPadding,
            top = statusBarTop + StartDimens.TopSpacing,
            bottom = StartDimens.ControlsOverflow,
        )
        val chrome = with(density) { (StartDimens.PanelHeaderHeight + StartDimens.PanelBottomPadding).toPx() }
        // Null unless the open folder is on this grid.
        val panelPlan = remember(tiles, state.openFolder?.tileId, state.openFolder?.rowCount, metrics, chrome) {
            state.openFolder?.let { open ->
                planPanel(tiles.map { it.placement }, open.tileId, metrics, open.rowCount, chrome)
            }
        }
        RevealOpenPanelEffect(
            plan = panelPlan,
            metrics = metrics,
            scrollState = scrollState,
            gridTop = with(density) { gridPadding.calculateTopPadding().toPx() },
            safeTop = with(density) { statusBarTop.toPx() },
            safeBottom = with(density) { navigationBarBottom.toPx() },
        )
        motion.entrance.topRow = { (scrollState.value / (metrics.cellSize + metrics.gap)).toInt() }
        val requestPhotoAccess = rememberPhotoAccessRequest()
        val currentPanelPlan by rememberUpdatedState(panelPlan)
        val actions = rememberStartTileActions(
            viewModel, dragState, metrics, scrollState, requestPhotoAccess, motion,
            panelShift = { tile -> currentPanelPlan?.shiftOf(tile.placement) ?: 0f },
            areaOf = { tile ->
                val inPanel = tile.parentFolderId != null
                tile.placement.area(rowOffset = if (inPanel) currentPanelPlan?.insertionRow ?: 0 else 0)
            },
            onRename = { tile -> renamingTileId = tile.tile.id },
            onChooseShortcuts = { tile -> choosingShortcutsId = tile.tile.id },
            pane = pane,
            canMoveToOtherSide = spread != null,
        )
        val haptics = LocalHapticFeedback.current
        val openSettings: () -> Unit = remember(viewModel, context) {
            {
                viewModel.exitEditMode()
                context.startActivitySafely(SettingsActivity.intent(context))
            }
        }
        val openSettingsByLongPress: () -> Unit = remember(openSettings, haptics) {
            {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                openSettings()
            }
        }

        if (isMain && spread != null) {
            val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
            SideEffect {
                spread.dragInHandler = { kind, finger -> startDragIn(viewModel, dragState, spread, metrics, kind, finger, rtl) }
            }
        }
        ReorderWhileDragging(viewModel, dragState, metrics, pane, spread)
        // A dragged panel app's coordinates start at the panel's children, below the panel's top and header.
        val draggingPanelApp = panelPlan != null && state.openFolder?.children?.any { it.tile.id == dragState.tileId } == true
        val dragOriginTop = with(density) { gridPadding.calculateTopPadding().toPx() } +
            if (draggingPanelApp && panelPlan != null) {
                metrics.cellOffset(panelPlan.insertionRow) + with(density) { StartDimens.PanelHeaderHeight.toPx() }
            } else {
                0f
            }
        AutoScrollWhileDragging(
            dragState = dragState,
            pane = pane,
            scrollState = scrollState,
            gridTop = dragOriginTop,
            safeTop = with(density) { statusBarTop.toPx() },
            safeBottom = with(density) { navigationBarBottom.toPx() },
        )

        Column(
            Modifier
                .fillMaxSize()
                .emptySpaceGestures(state.inEditMode, viewModel::exitEditMode, viewModel::closeFolder, openSettingsByLongPress)
                .verticalScroll(scrollState),
        ) {
            TileGrid(
                tiles = tiles,
                rowCount = state.rowCountOf(pane),
                metrics = metrics,
                selectedTileId = state.selectedTileId,
                dragState = dragState,
                contentPadding = gridPadding,
                slotOverflow = StartDimens.ControlsOverflow,
                modifier = if (spread != null) {
                    Modifier.onGloballyPositioned { coordinates ->
                        // The start and end paddings are equal, so the cells start one padding in from
                        // the left in either layout direction.
                        val origin = coordinates.positionInRoot() + with(density) {
                            Offset(StartDimens.OuterPadding.toPx(), gridPadding.calculateTopPadding().toPx())
                        }
                        spread.grids[pane] = Rect(
                            left = origin.x,
                            top = origin.y,
                            right = origin.x + metrics.spanExtent(START_GRID_COLUMNS),
                            bottom = origin.y + metrics.gridHeight(state.rowCountOf(pane)),
                        )
                    }
                } else {
                    Modifier
                },
                panel = panelPlan?.let { plan ->
                    state.openFolder?.let { open ->
                        PanelSlot(plan) {
                            FolderPanel(open, metrics, dragState, state.selectedTileId, glass = state.glassTiles) { child, slot ->
                                GridTile(
                                    viewModel, state, child, child.placement.area(plan.insertionRow), dragState, actions, gridDp, slot,
                                    tileAnchors, motion,
                                )
                            }
                        }
                    }
                },
            ) { tile, slot ->
                GridTile(viewModel, state, tile, tile.placement.area(), dragState, actions, gridDp, slot, tileAnchors, motion)
            }
            if (isMain) {
                Row(
                    modifier = Modifier
                        .align(Alignment.End)
                        .padding(horizontal = StartDimens.OuterPadding),
                    horizontalArrangement = Arrangement.spacedBy(StartDimens.BottomButtonSpacing),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (state.showSettingsButton) SettingsButton(onClick = openSettings)
                    // Beside the app list the button is the way back, so it stays even when hidden.
                    if (state.showAllAppsButton || appListBeside) {
                        AllAppsButton(
                            closes = appListBeside,
                            onClick = {
                                viewModel.exitEditMode()
                                if (appListBeside) onCloseAppList() else onOpenAppList()
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.navigationBarsPadding().height(StartDimens.BottomSpacing))
        }
    }

    renamingTileId?.let { id -> RenameDialog(viewModel, state, id, onDone = { renamingTileId = null }) }
    choosingShortcutsId?.let(state::tileOf)?.let { tile ->
        ChooseShortcuts(viewModel, tile, themed = state.themeTileShortcuts, onDone = { choosingShortcutsId = null })
    }
    if (!isMain) return
    state.selectedTile?.takeIf { state.isPickingShape }?.let { tile ->
        TileShapePicker(
            tile = tile,
            onPick = { shape -> viewModel.setShape(tile.tile.id, shape) },
            onDismiss = viewModel::closeShapePicker,
        )
    }
    if (state.isPickingWidget) {
        val providers by viewModel.widgetProviders.collectAsStateWithLifecycle()
        WidgetPicker(
            groups = providers,
            grid = state.grid,
            onPick = viewModel::pickWidget,
            onDismiss = viewModel::closeWidgetPicker,
        )
    }
}

/**
 * One tile of the start grid or of an open folder's panel: its live faces, collected for as long as
 * the screen is started, in a [StartTile]. Its position (and, while closing apps into tiles is on, its
 * picture) is kept in [anchors] for closing apps into it. It (and its badge) leaves and springs back in
 * with [motion], as the tile covering [area].
 */
@Composable
private fun GridTile(
    viewModel: StartViewModel,
    state: StartUiState,
    tile: StartTileUi,
    area: GridArea,
    dragState: TileDragState,
    actions: StartTileActions,
    grid: GridDp,
    slot: SlotModifiers,
    anchors: TileAnchors,
    motion: HomeMotion,
) {
    // Keyed on what the live sources read, so a change restarts them; the shape is left
    // out, as restarting would briefly drop the faces while the tile morphs.
    val faces by remember(viewModel, tile.tile.id, tile.tile.kind, tile.tile.size, tile.tile.photoSlideshow, tile.tile.clockFace) {
        viewModel.faces(tile.tile)
    }.collectAsStateWithLifecycle(emptyList())
    val emphasis = state.emphasisOf(tile, dragState)
    val showsShortcuts = tile.parentFolderId == null && tileShowsShortcuts(tile.tile, state.largeTileShortcuts)
    val allShortcuts by remember(viewModel, tile.tile.kind, showsShortcuts) {
        if (showsShortcuts) viewModel.shortcuts(tile.tile) else flowOf(emptyList())
    }.collectAsStateWithLifecycle(emptyList())
    val shortcuts = remember(allShortcuts, tile.tile) { shownShortcuts(allShortcuts, tile.tile) }
    val anchor = rememberLaunchAnchor()
    val enterLayer: GraphicsLayerScope.() -> Unit = remember(motion, area) { { with(motion) { applyTo(area) } } }
    // Only recorded while closing apps into tiles is on, as that's the only reader.
    val picture = if (state.closeAppsIntoTiles) rememberGraphicsLayer() else null
    RegisterTileAnchor(anchors, tile.tile.id, anchor, picture)
    // Hidden while the system flies the closing app into it as a picture of the tile.
    val hidden = anchors.hiddenTileId == tile.tile.id
    StartTile(
        tile = tile,
        emphasis = emphasis,
        showLabel = state.showTileLabels,
        faces = faces,
        actions = actions,
        grid = grid,
        glass = state.isGlass(tile),
        modifier = if (hidden) slot.body.alpha(0f) else slot.body,
        anchor = anchor,
        picture = picture,
        shortcuts = shortcuts,
        canChooseShortcuts = allShortcuts.isNotEmpty(),
        themedShortcuts = state.themeTileShortcuts,
        enterLayer = enterLayer,
    )
    TileBadge(tile, emphasis, faces, slot.overlay.graphicsLayer(enterLayer), hidden = hidden)
}

/**
 * Asks for a new name for the tile [id]: a folder's own name, or the name of an app tile's app (on the
 * grid or in the open folder), which then shows everywhere. Shows nothing, and the caller should forget
 * [id], once the tile is gone.
 *
 * @param onDone closes the dialog.
 */
@Composable
private fun RenameDialog(viewModel: StartViewModel, state: StartUiState, id: String, onDone: () -> Unit) {
    val tile = state.tileOf(id)
    val folder = tile?.folder
    val app = (tile?.tile?.kind as? TileKind.App)?.app?.let(viewModel::appEntry)
    when {
        tile != null && folder != null -> NameDialog(
            title = R.string.folder_dialog_rename_title,
            confirmLabel = R.string.folder_dialog_save,
            initialName = folder.name,
            onConfirm = {
                viewModel.renameFolder(tile.tile.id, it)
                onDone()
            },
            onDismiss = onDone,
        )
        app != null -> AppNameDialog(
            name = app.label,
            originalName = app.originalLabel,
            onConfirm = {
                viewModel.renameApp(app.key, it)
                onDone()
            },
            onDismiss = onDone,
        )
    }
}

/**
 * Calls [onScrollDrag] when the user starts dragging the start screen to scroll it. Scrolling the
 * screen by code (revealing a panel) is not a drag and does not count.
 */
@Composable
private fun CloseFolderOnScrollEffect(scrollState: ScrollState, onScrollDrag: () -> Unit) {
    val currentOnScrollDrag by rememberUpdatedState(onScrollDrag)
    LaunchedEffect(scrollState) {
        scrollState.interactionSource.interactions.collect { if (it is DragInteraction.Start) currentOnScrollDrag() }
    }
}

/**
 * Carries out the steps of the widget binding flow that need an activity: the system dialog that
 * asks whether Tessera may create a widget, and the widget's own configuration screen. Their
 * outcomes go back to [viewModel] (the configuration result arrives through the activity, see
 * [WidgetHost.onConfigureResult]).
 */
@Composable
private fun WidgetRequestsEffect(viewModel: StartViewModel) {
    val context = LocalContext.current
    val widgetHost = appContainer().widgetHost
    val bindLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        viewModel.onWidgetBindResult(allowed = result.resultCode == Activity.RESULT_OK)
    }
    LaunchedEffect(viewModel, bindLauncher, widgetHost) {
        viewModel.widgetRequests.collect { request ->
            when (request) {
                is WidgetRequest.AskBind -> bindLauncher.launch(request.intent)
                is WidgetRequest.Configure -> {
                    val activity = context.findActivity()
                    if (activity != null) {
                        widgetHost.startConfiguration(activity, request.appWidgetId)
                    } else {
                        widgetHost.onConfigureResult(Activity.RESULT_CANCELED)
                    }
                }
            }
        }
    }
}

/** The [Activity] this context belongs to, unwrapping themed wrappers; null if there is none. */
private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** How [tile] should be presented given the edit state and the drag in progress. */
private fun StartUiState.emphasisOf(tile: StartTileUi, dragState: TileDragState): TileEmphasis = when {
    dragState.tileId == tile.tile.id -> TileEmphasis.Dragged
    selectedTileId == tile.tile.id -> TileEmphasis.Selected
    inEditMode -> TileEmphasis.Dimmed
    else -> TileEmphasis.Normal
}

/**
 * Gestures on empty space, i.e. touches no tile, panel or button claims. A tap closes the open
 * folder ([onTap]) and, in edit mode, also calls [onExitEditMode]; outside edit mode a long press
 * calls [onLongPress].
 */
private fun Modifier.emptySpaceGestures(
    inEditMode: Boolean,
    onExitEditMode: () -> Unit,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
): Modifier = pointerInput(inEditMode, onExitEditMode, onTap, onLongPress) {
    if (inEditMode) {
        detectTapGestures {
            onTap()
            onExitEditMode()
        }
    } else {
        detectTapGestures(onTap = { onTap() }, onLongPress = { onLongPress() })
    }
}

/**
 * Starts dragging a tile for [kind] in from the app list beside the main grid (see
 * [StartSpread.dragIn]): centered under the [finger] (root pixels), in the main grid's coordinates,
 * and carried by the parent of both halves from the start.
 *
 * @return whether the drag started; not before the grid has been laid out and the layout loaded.
 */
private fun startDragIn(
    viewModel: StartViewModel,
    dragState: TileDragState,
    spread: StartSpread,
    metrics: GridMetrics,
    kind: TileKind,
    finger: Offset,
    rtl: Boolean,
): Boolean {
    val grid = spread.grids[TilePane.Main] ?: return false
    val tile = viewModel.startDragIn(kind) ?: return false
    val size = metrics.sizeOf(tile.size)
    val corner = rootToGrid(finger, grid, rtl) - size.center
    dragState.start(tile.id, corner, grabY = size.height / 2, pane = TilePane.Main)
    dragState.handOff(TilePane.Main, corner)
    return true
}

/**
 * Feeds the dragged tile's position into the reorder math and the result to [viewModel], while the
 * drag is over this screen's [pane]. On an unfolded screen ([spread]), a grid tile whose center
 * crosses into the other grid is handed over to it (see [StartSpread]), and a tile dragged in from
 * the app list only has a target while its center is over the grid.
 */
@Composable
private fun ReorderWhileDragging(
    viewModel: StartViewModel,
    dragState: TileDragState,
    metrics: GridMetrics,
    pane: TilePane,
    spread: StartSpread?,
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    LaunchedEffect(viewModel, dragState, metrics, pane, spread, rtl) {
        snapshotFlow { dragState.tileId?.takeIf { dragState.pane == pane }?.let { id -> id to dragState.position } }
            .filterNotNull()
            .collect { (id, position) ->
                val ui = viewModel.uiState.value
                // The dragged tile is ordered among the grid's tiles, or among its folder's apps.
                val panelApps = ui.openFolder?.children?.takeIf { children -> children.any { it.tile.id == id } }
                val tiles = panelApps ?: ui.tilesOf(pane)
                val incoming = ui.incoming?.takeIf { it.id == id }
                if (incoming != null && spread != null) {
                    val center = position + metrics.sizeOf(incoming.size).center
                    val grid = spread.grids[pane] ?: return@collect
                    if (paneAt(gridToRoot(center, grid, rtl), spread.viewports) != pane) {
                        viewModel.clearDragTarget()
                        return@collect
                    }
                    val onGrid = tiles.map { it.tile }
                    val withIncoming = if (onGrid.any { it.id == id }) onGrid else onGrid + incoming
                    viewModel.updateDragTarget(reorderTarget(withIncoming, id, center, metrics).coerceAtLeast(0), pane)
                    return@collect
                }
                val dragged = tiles.firstOrNull { it.tile.id == id } ?: return@collect
                val size = metrics.boundsOf(dragged.placement).size
                val center = position + size.center
                if (panelApps == null && spread != null) {
                    val grid = spread.grids[pane]
                    val over = grid?.let { paneAt(gridToRoot(center, it, rtl), spread.viewports) }
                    val overGrid = over?.takeIf { it != pane }?.let { spread.grids[it] }
                    if (grid != null && over != null && overGrid != null) {
                        val corner = rootToGrid(gridToRoot(position, grid, rtl), overGrid, rtl)
                        val others = ui.tilesOf(over).map { it.tile } + dragged.tile
                        val target = reorderTarget(others, id, corner + size.center, metrics)
                        dragState.handOff(over, corner)
                        viewModel.updateDragTarget(target.coerceAtLeast(0), over)
                        return@collect
                    }
                }
                val target = reorderTarget(tiles.map { it.tile }, id, center, metrics)
                if (target >= 0) viewModel.updateDragTarget(target, pane.takeIf { panelApps == null })
            }
    }
}

/**
 * Scrolls the grid while a tile is held near the top or bottom of the visible area, moving the
 * tile along so it stays under the finger.
 *
 * Only a drag over this screen's [pane] scrolls it.
 *
 * @param gridTop distance from the top of the scrolling content to the first row, in pixels.
 * @param safeTop height covered by the status bar, in pixels; the edge zone starts below it.
 * @param safeBottom height covered by the navigation bar, in pixels.
 */
@Composable
private fun AutoScrollWhileDragging(
    dragState: TileDragState,
    pane: TilePane,
    scrollState: ScrollState,
    gridTop: Float,
    safeTop: Float,
    safeBottom: Float,
) {
    val density = LocalDensity.current
    val dragging = dragState.tileId != null && dragState.pane == pane
    LaunchedEffect(dragging, gridTop, safeTop, safeBottom, density) {
        if (!dragging) return@LaunchedEffect
        val edge = with(density) { StartDimens.AutoScrollEdge.toPx() }
        val maxSpeed = with(density) { StartDimens.AutoScrollMaxSpeed.toPx() }
        var lastFrame = withFrameNanos { it }
        while (true) {
            val frame = withFrameNanos { it }
            val seconds = (frame - lastFrame) / 1_000_000_000f
            lastFrame = frame
            val fingerY = gridTop + dragState.position.y + dragState.grabY - scrollState.value
            val speed = autoScrollSpeed(
                pointerY = fingerY - safeTop,
                viewportHeight = scrollState.viewportSize - safeTop - safeBottom,
                edgeZone = edge,
                maxSpeed = maxSpeed,
            )
            if (speed != 0f) {
                val scrolled = scrollState.scrollBy(speed * seconds)
                dragState.moveBy(Offset(0f, scrolled))
            }
        }
    }
}

/**
 * Remembers the [StartTileActions] that connect the tiles to [viewModel] and [dragState];
 * [requestPhotoAccess] asks for the photo permission.
 */
// Not a UI layer: it only bundles the view model's operations for the tiles, so it takes the view model.
@Suppress("ktlint:compose:vm-forwarding-check")
@Composable
private fun rememberStartTileActions(
    viewModel: StartViewModel,
    dragState: TileDragState,
    metrics: GridMetrics,
    scrollState: ScrollState,
    requestPhotoAccess: () -> Unit,
    motion: HomeMotion,
    panelShift: (StartTileUi) -> Float,
    areaOf: (StartTileUi) -> GridArea,
    onRename: (StartTileUi) -> Unit,
    onChooseShortcuts: (StartTileUi) -> Unit,
    pane: TilePane,
    canMoveToOtherSide: Boolean,
): StartTileActions {
    val view = LocalView.current
    val haptics = LocalHapticFeedback.current
    val layoutDirection = LocalLayoutDirection.current
    val scope = rememberCoroutineScope()
    val flingBehavior = ScrollableDefaults.flingBehavior()
    return remember(
        viewModel, dragState, metrics, scrollState, view, haptics, layoutDirection, scope, flingBehavior,
        requestPhotoAccess, motion, panelShift,
        areaOf, onRename, onChooseShortcuts, pane, canMoveToOtherSide,
    ) {
        StartScreenActions(
            viewModel, dragState, metrics, scrollState, scope, flingBehavior, view, haptics, layoutDirection,
            requestPhotoAccess, motion, panelShift,
            areaOf, onRename, onChooseShortcuts, pane, canMoveToOtherSide,
        )
    }
}

/**
 * The start screen's [StartTileActions]: opens tiles, drives edit mode through the view model and
 * keeps the pixel drag state in sync.
 *
 * @param scrollState the grid's scroll state, driven by vertical drags that start on widgets.
 * @param flingBehavior how a drag on a widget keeps scrolling after the finger lifts.
 * @param view the hosting view, used for launch animations and starting activities.
 * @param layoutDirection drag deltas are mirrored in RTL so grid x always grows towards the end.
 * @param requestPhotoAccess asks for the photo permission; run when a tile shows its photo prompt is tapped.
 * @param motion lets the other tiles leave before an app opens from a tile.
 * @param panelShift how far an open folder's panel has pushed the grid tile down, so a drag starts where the tile is drawn.
 * @param areaOf the cells a tile covers, an open panel's apps counted below the folder's row.
 * @param onRename asks the user for a new name for a folder tile.
 * @param onChooseShortcuts asks the user which shortcuts a large app tile shows.
 * @param pane the grid these actions belong to; drags start in its coordinates.
 * @param canMoveToOtherSide whether a second grid is shown beside this one (an unfolded screen).
 */
private class StartScreenActions(
    private val viewModel: StartViewModel,
    private val dragState: TileDragState,
    private val metrics: GridMetrics,
    private val scrollState: ScrollState,
    private val scope: CoroutineScope,
    private val flingBehavior: FlingBehavior,
    private val view: View,
    private val haptics: HapticFeedback,
    private val layoutDirection: LayoutDirection,
    private val requestPhotoAccess: () -> Unit,
    private val motion: HomeMotion,
    private val panelShift: (StartTileUi) -> Float,
    private val areaOf: (StartTileUi) -> GridArea,
    private val onRename: (StartTileUi) -> Unit,
    private val onChooseShortcuts: (StartTileUi) -> Unit,
    private val pane: TilePane,
    override val canMoveToOtherSide: Boolean,
) : StartTileActions {

    override fun onTap(tile: StartTileUi, anchor: LaunchAnchor) {
        if (viewModel.uiState.value.inEditMode) viewModel.toggleSelection(tile.tile.id) else open(tile, anchor)
    }

    override fun onChooseShortcuts(tile: StartTileUi) = onChooseShortcuts.invoke(tile)

    override fun onShortcut(tile: StartTileUi, shortcut: AppShortcut, anchor: LaunchAnchor) {
        val app = (tile.tile.kind as? TileKind.App)?.app ?: return
        motion.launch(areaOf(tile)) {
            val source = anchor.launchSource(view)
            viewModel.launchShortcut(ShortcutKey(app.packageName, shortcut.id, app.userSerial), source.bounds, source.options)
        }
    }

    override fun onCustomize(tile: StartTileUi) = viewModel.select(tile.tile.id)

    override fun onDragStart(tile: StartTileUi, grabY: Float, byLongPress: Boolean) {
        if (byLongPress) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        val tileBounds = metrics.boundsOf(tile.placement)
        if (tile.parentFolderId != null) {
            // An app in an open panel reorders within it: its coordinates are the panel grid's, and
            // it cannot be dragged out of the panel.
            val rows = viewModel.uiState.value.openFolder?.rowCount ?: return
            dragState.start(tile.tile.id, tileBounds.topLeft, grabY, panelDragBounds(metrics, rows, tileBounds.size), pane)
        } else {
            dragState.start(tile.tile.id, tileBounds.topLeft + Offset(0f, panelShift(tile)), grabY, pane = pane)
        }
        viewModel.startDrag(tile.tile.id)
    }

    // Once the tile moved to the other grid, the parent of both grids carries the drag (see
    // StartSpread); the tile's own detector may still report until it is gone, and is ignored.
    override fun onDrag(delta: Offset) {
        if (dragState.tileId == null || dragState.handedOff) return
        dragState.moveBy(if (layoutDirection == LayoutDirection.Rtl) delta.copy(x = -delta.x) else delta)
    }

    override fun onDragEnd() {
        if (dragState.handedOff) return
        dragState.stop()
        viewModel.endDrag()
    }

    override fun onMoveToOtherSide(tile: StartTileUi) = viewModel.moveToOtherPane(tile.tile.id)

    override fun onUnpin(tile: StartTileUi) = viewModel.unpin(tile.tile.id)

    override fun onResize(tile: StartTileUi) = viewModel.cycleSize(tile.tile.id)

    override fun onChangeShape(tile: StartTileUi) = viewModel.openShapePicker(tile.tile.id)

    override fun onChooseWidget(tile: StartTileUi) = viewModel.openWidgetPicker(tile.tile.id)

    // A finger moving up (negative dy) scrolls the content down, hence the sign.
    override fun onScrollBy(dy: Float) {
        viewModel.closeFolder()
        scrollState.dispatchRawDelta(-dy)
    }

    override fun onFling(velocityY: Float) {
        scope.launch { scrollState.scroll { with(flingBehavior) { performFling(-velocityY) } } }
    }

    override fun onMove(tile: StartTileUi, delta: Int) = viewModel.moveBy(tile.tile.id, delta)

    override fun onRename(tile: StartTileUi) = onRename.invoke(tile)

    override fun onUngroup(tile: StartTileUi) = viewModel.ungroupFolder(tile.tile.id)

    override fun onRemoveFromFolder(tile: StartTileUi) = viewModel.removeFromFolder(tile.tile.id)

    override fun onTogglePhotos(tile: StartTileUi) =
        viewModel.setPhotoSlideshow(tile.tile.id, enabled = tile.slideshowChoice != true)

    override fun onToggleClock(tile: StartTileUi) =
        viewModel.setClockFace(tile.tile.id, enabled = tile.clockChoice != true)

    /** Opens the part of the launcher settings named by [target]. */
    private fun openSettings(target: SettingsTarget) {
        viewModel.exitEditMode()
        view.context.startActivitySafely(SettingsActivity.intent(view.context, target))
    }

    /**
     * Opens what [tile] stands for, animating out of the tile at [anchor]. Apps and shortcuts open through
     * [motion], so the other tiles can leave first; an open panel stays until then, and launching closes it.
     */
    private fun open(tile: StartTileUi, anchor: LaunchAnchor) {
        val kind = tile.tile.kind
        // A gallery tile waiting for photo access asks for it instead of opening the app.
        val asksForPhotos = kind is TileKind.App && tile.prompt == TilePrompt.ShowPhotos
        // Opening anything but the folder's own panel leaves the open panel behind.
        if (kind !is TileKind.Folder && (kind !is TileKind.App || asksForPhotos)) viewModel.closeFolder()
        when (kind) {
            is TileKind.App ->
                if (asksForPhotos) {
                    requestPhotoAccess()
                } else {
                    motion.launch(areaOf(tile)) {
                        val source = anchor.launchSource(view)
                        viewModel.launch(kind.app, source.bounds, source.options)
                    }
                }
            is TileKind.Shortcut -> motion.launch(areaOf(tile)) {
                val source = anchor.launchSource(view)
                viewModel.launchShortcut(kind.shortcut, source.bounds, source.options)
            }
            // The weather tile opens the weather screen, or, while it asks for a location or the
            // permission to read it, the settings page where that is given.
            TileKind.Weather ->
                if (tile.prompt != null) {
                    openSettings(SettingsTarget.Weather)
                } else {
                    motion.launch(areaOf(tile)) {
                        view.context.startActivitySafely(WeatherActivity.intent(view.context), anchor.launchSource(view))
                    }
                }
            // A widget slot only reacts to being held (edit mode); an empty one gives press feedback.
            is TileKind.Widget -> Unit
            is TileKind.Folder -> viewModel.toggleFolder(tile.tile.id)
        }
    }
}

/** The round settings button next to "All apps". */
@Composable
private fun SettingsButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    FilledTonalIconButton(onClick = onClick, modifier = modifier) {
        Icon(
            painter = painterResource(R.drawable.ic_tile_settings),
            contentDescription = stringResource(R.string.start_settings),
        )
    }
}

/**
 * The "All apps" button below the grid, with a trailing arrow towards the app list. With [closes]
 * (the app list open beside the grid) it closes the list instead, and the arrow turns to point back.
 */
@Composable
private fun AllAppsButton(closes: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val closeLabel = stringResource(R.string.start_close_app_list)
    val arrowTurn by animateFloatAsState(
        targetValue = if (closes) 180f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "allAppsArrow",
    )
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.semantics { if (closes) onClick(label = closeLabel, action = null) },
    ) {
        Text(stringResource(R.string.start_all_apps))
        Spacer(Modifier.size(ButtonDefaults.IconSpacing))
        Icon(
            painter = painterResource(R.drawable.ic_tile_arrow_forward),
            contentDescription = null,
            modifier = Modifier.size(ButtonDefaults.IconSize).rotate(arrowTurn),
        )
    }
}

/**
 * The "Choose shortcuts" dialog for the large app [tile], once its app's shortcuts are loaded; saves the
 * user's choice through [viewModel]. Icons are [themed] as on the tile. [onDone] closes it, saved or cancelled.
 */
@Composable
private fun ChooseShortcuts(viewModel: StartViewModel, tile: StartTileUi, themed: Boolean, onDone: () -> Unit) {
    val app = (tile.tile.kind as? TileKind.App)?.app ?: return
    val shortcuts by remember(viewModel, tile.tile.kind) { viewModel.shortcuts(tile.tile) }.collectAsStateWithLifecycle(null)
    TileShortcutsDialog(
        app = app,
        shortcuts = shortcuts ?: return,
        show = tile.tile.showShortcuts,
        hidden = tile.tile.hiddenShortcuts,
        themed = themed,
        onConfirm = { show, hidden ->
            viewModel.setTileShortcuts(tile.tile.id, show, hidden)
            onDone()
        },
        onDismiss = onDone,
    )
}
