// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import me.ax4w.tessera.R
import me.ax4w.tessera.applist.AddToFolderSheet
import me.ax4w.tessera.applist.FolderRef
import me.ax4w.tessera.applist.folderRefs
import me.ax4w.tessera.apps.AppShortcut
import me.ax4w.tessera.apps.DefaultHandlers
import me.ax4w.tessera.apps.ShortcutKey
import me.ax4w.tessera.home.ClosingAppRelay
import me.ax4w.tessera.home.EnterAnimationSignal
import me.ax4w.tessera.home.HomeSignal
import me.ax4w.tessera.media.MediaCommand
import me.ax4w.tessera.media.MediaControls
import me.ax4w.tessera.motion.GridArea
import me.ax4w.tessera.photos.rememberPhotoAccessRequest
import me.ax4w.tessera.settings.BadgeCorner
import me.ax4w.tessera.settings.SettingsActivity
import me.ax4w.tessera.settings.SettingsTarget
import me.ax4w.tessera.tiles.FolderableKind
import me.ax4w.tessera.tiles.TileCell
import me.ax4w.tessera.tiles.TileColorChoice
import me.ax4w.tessera.tiles.TileColors
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.TileSpan
import me.ax4w.tessera.tiles.cell
import me.ax4w.tessera.tiles.colors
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
 * The start screen: the scrolling grid of tiles, with start buttons beside or below it.
 *
 * Tap a tile to open it. Long-press a tile to enter edit mode with it selected, and keep the
 * finger down to drag it; the selected tile can also be dragged directly. In edit mode, tapping
 * another tile selects it instead, and tapping the selected tile, empty space, back or home
 * leaves edit mode. A toolbar beside it ([TileToolbar]) acts on the selected tile. Outside edit mode,
 * long-pressing empty space opens the settings.
 *
 * Tapping a folder opens its panel inline, below the folder's row (see [FolderPanel]). The panel
 * closes on a tap on empty space or another tile, on scrolling, on back, on the home signal and when
 * an app launches.
 *
 * @param homeSignal changes when home is pressed; scroll to top and leave edit mode.
 * @param closingApps where the system asks where an app swiped away should go ("Close apps into their tiles").
 * @param enterAnimations when the system is done animating the launcher in, which the returning tiles wait for.
 * @param pageProgress how far the pager has moved to the app list, from 0 (start screen) to 1; snapshot state.
 * @param onOpenAppList switches to the app list and optionally focuses search once the pager settles.
 * @param onEditModeChange called with true when edit mode starts and false when it ends. The home
 *   pager stops swiping meanwhile, so dragging a tile sideways never flips the page.
 */
@Composable
fun StartScreen(
    homeSignal: HomeSignal,
    closingApps: ClosingAppRelay,
    enterAnimations: EnterAnimationSignal,
    pageProgress: () -> Float,
    onOpenAppList: (focusSearch: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onEditModeChange: (Boolean) -> Unit = {},
    bottomBarRoom: Dp = 0.dp,
    onScrollDown: (Boolean) -> Unit = {},
    wallpaperBlurred: Boolean = false,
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
            otherLiveApps = listOf(it.calendarApps, it.settingsApps),
            mediaSessions = it.mediaSessionRepository,
            photoRepository = it.photoRepository,
            starterLayout = StarterLayout(DefaultHandlers(packageManager)),
            widgetHost = it.widgetHost,
        )
    }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()
    val dragState = rememberTileDragState()
    var renamingTileId by rememberSaveable { mutableStateOf<String?>(null) }
    var addingToFolderId by remember { mutableStateOf<String?>(null) }
    var choosingShortcutsId by rememberSaveable { mutableStateOf<String?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var resizingId by remember { mutableStateOf<String?>(null) }
    HomeSignalEffect(homeSignal) { _ -> menuOpen = false }
    WidgetRequestsEffect(viewModel)

    val currentOnEditModeChange by rememberUpdatedState(onEditModeChange)
    LaunchedEffect(state.inEditMode) { currentOnEditModeChange(state.inEditMode) }
    // Declared before the edit-mode handler, which wins: back leaves edit mode first, then closes the folder.
    BackHandler(enabled = state.openFolder != null) { viewModel.closeFolder() }
    BackHandler(enabled = state.inEditMode) { viewModel.exitEditMode() }
    CloseFolderOnScrollEffect(scrollState, viewModel::closeFolder)
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onForeground() }
    HomeSignalEffect(homeSignal) { animate ->
        viewModel.exitEditMode()
        viewModel.closeFolder()
        if (animate) scrollState.animateScrollTo(0) else scrollState.scrollTo(0)
    }
    val tileAnchors = remember { TileAnchors() }
    val scrolledDown by rememberUpdatedState(onScrollDown)
    LaunchedEffect(scrollState) {
        var last = scrollState.value
        snapshotFlow { scrollState.value }.collect { value ->
            if (value == 0 || abs(value - last) > SCROLL_SLACK_PX) {
                scrolledDown(value > last && value > 0)
                last = value
            }
        }
    }
    val motion = rememberHomeMotion(editing = state.inEditMode, enterAnimations = enterAnimations)
    CloseIntoTileHandler(
        closingApps = closingApps,
        enabled = state.closeAppsIntoTiles,
        tiles = state.tiles,
        folderOpen = state.openFolder != null,
        scroll = { scrollState.value },
        pageProgress = pageProgress,
        anchors = tileAnchors,
        onClosingInto = motion::closingInto,
    )

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .startBackground(state.backgroundMode, state.wallpaperDimPercent, wallpaperBlurred)
            .trackStartPage(tileAnchors),
    ) {
        val density = LocalDensity.current
        val gridWidth = maxWidth - if (state.buttonsBesideTiles) SIDE_BUTTON_SPACE_DP.dp else 0.dp
        val metrics = remember(gridWidth, density, state.tileSpacing, state.grid.columns) {
            with(density) {
                GridMetrics.forWidth(
                    width = (gridWidth - StartDimens.OuterPadding * 2).toPx(),
                    columns = state.grid.columns,
                    gap = state.tileSpacing.gapDp.dp.toPx(),
                )
            }
        }
        val gridDp = remember(metrics, density) {
            GridDp(cell = metrics.cellSize / density.density, gap = metrics.gap / density.density, columns = metrics.columns)
        }
        LaunchedEffect(gridDp) { viewModel.onGridMeasured(gridDp) }
        val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val navigationBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val gridPadding = PaddingValues(
            start = StartDimens.OuterPadding,
            end = StartDimens.OuterPadding,
            top = statusBarTop + state.topSpacingDp.dp,
            bottom = StartDimens.SlotOverflow,
        )
        val chrome = with(density) { (StartDimens.PanelHeaderHeight + StartDimens.PanelBottomPadding).toPx() }
        val panelPlan = remember(state.tiles, state.openFolder?.tileId, state.openFolder?.rowCount, metrics, chrome) {
            state.openFolder?.let { open ->
                planPanel(state.tiles.map { it.placement }, open.tileId, metrics, open.rowCount, chrome)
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
            onAddToFolder = { tile -> addingToFolderId = tile.tile.id },
            onChooseShortcuts = { tile -> choosingShortcutsId = tile.tile.id },
        )
        val haptics = LocalHapticFeedback.current
        val openSettings: () -> Unit = remember(viewModel, context) {
            {
                viewModel.exitEditMode()
                context.startActivitySafely(SettingsActivity.intent(context))
            }
        }
        val openMenu: (Offset) -> Unit = remember(haptics) {
            {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                menuOpen = true
            }
        }

        ReorderWhileDragging(viewModel, dragState, metrics)
        val gridTop = with(density) { gridPadding.calculateTopPadding().toPx() }
        // A panel app's coordinates start at the panel's children, below the panel's top and header.
        val panelAppsTop = panelPlan?.let {
            gridTop + metrics.cellOffset(it.insertionRow) + with(density) { StartDimens.PanelHeaderHeight.toPx() }
        } ?: gridTop
        val draggingPanelApp = state.openFolder?.children?.any { it.tile.id == dragState.tileId } == true
        AutoScrollWhileDragging(
            dragState = dragState,
            scrollState = scrollState,
            gridTop = if (draggingPanelApp) panelAppsTop else gridTop,
            safeTop = with(density) { statusBarTop.toPx() },
            safeBottom = with(density) { navigationBarBottom.toPx() },
        )

        val selected = state.selectedTile
        val gridStart = with(density) { StartDimens.OuterPadding.toPx() }
        val selectedBounds = selected?.let { tile ->
            val top = if (tile.parentFolderId != null) panelAppsTop else gridTop + (panelPlan?.shiftOf(tile.placement) ?: 0f)
            metrics.boundsOf(tile.placement).translate(gridStart, top)
        }
        RevealSelectedTileEffect(
            bounds = selectedBounds?.takeIf { dragState.tileId == null && resizingId == null }?.let { it.top..it.bottom },
            scrollState = scrollState,
            safeTop = with(density) { statusBarTop.toPx() },
            coveredBottom = with(density) { (navigationBarBottom + StartDimens.SlotOverflow).toPx() },
        )

        Column(
            Modifier
                .fillMaxSize()
                .emptySpaceGestures(state.inEditMode, viewModel::exitEditMode, viewModel::closeFolder, openMenu)
                .verticalScroll(scrollState),
        ) {
            val openApps = { focusSearch: Boolean ->
                viewModel.exitEditMode()
                onOpenAppList(focusSearch)
            }
            Row {
                TileGrid(
                    tiles = state.tiles,
                    rowCount = state.rowCount,
                    metrics = metrics,
                    selectedTileId = state.selectedTileId,
                    dragState = dragState,
                    contentPadding = gridPadding,
                    slotOverflow = StartDimens.SlotOverflow,
                    instant = resizingId != null,
                    modifier = Modifier.weight(1f),
                    footer = if (state.buttonsBesideTiles) {
                        null
                    } else {
                        { StartButtons(state, openSettings, openApps) }
                    },
                    panel = panelPlan?.let { plan ->
                        state.openFolder?.let { open ->
                            PanelSlot(plan) {
                                FolderPanel(
                                    open, metrics, dragState, state.selectedTileId,
                                    glass = state.glassTiles, showName = !state.hideFolderNames,
                                ) { child, slot ->
                                    GridTile(
                                        viewModel, child, child.placement.area(plan.insertionRow), state.presentationOf(child, dragState),
                                        actions, gridDp, slot, tileAnchors, motion,
                                    )
                                }
                            }
                        }
                    },
                ) { tile, slot ->
                    GridTile(
                        viewModel, tile, tile.placement.area(), state.presentationOf(tile, dragState),
                        actions, gridDp, slot, tileAnchors, motion,
                    )
                    if (tile.tile.id == state.selectedTileId && dragState.tileId == null) {
                        ResizeFrame(
                            span = TileSpan(tile.tile.columnsFor(metrics.columns), tile.tile.rows),
                            gridColumns = metrics.columns,
                            cellStep = metrics.cellSize + metrics.gap,
                            overflow = StartDimens.SlotOverflow,
                            onResize = { viewModel.setSpan(tile.tile.id, it) },
                            onActiveChange = { active -> resizingId = tile.tile.id.takeIf { active } },
                            modifier = slot.overlay,
                        )
                    }
                }
                if (state.buttonsBesideTiles) {
                    StartButtons(state, openSettings, openApps, Modifier.padding(top = gridPadding.calculateTopPadding()))
                }
            }
            Spacer(Modifier.navigationBarsPadding().height(StartDimens.BottomSpacing + bottomBarRoom))
        }
        val toolbarShortcuts = rememberShortcuts(viewModel, selected, shown = selected?.let(state::showsShortcuts) == true)
        TileToolbar(
            tile = selected,
            visible = dragState.tileId == null && resizingId == null,
            canChooseShortcuts = toolbarShortcuts.isNotEmpty(),
            ownColors = state.ownTileColors,
            actions = actions,
            bounds = selectedBounds,
            scroll = { scrollState.value },
            safeTop = statusBarTop,
            safeBottom = navigationBarBottom + bottomBarRoom,
        )
        if (menuOpen) {
            HomeMenu(
                onDismiss = { menuOpen = false },
                onWallpaper = {
                    val pick = Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), null)
                    context.startActivitySafely(pick)
                },
                onWidgets = viewModel::addWidgetFromMenu,
                onSettings = openSettings,
            )
        }
    }

    renamingTileId?.let { id -> RenameDialog(viewModel, state, id, onDone = { renamingTileId = null }) }
    addingToFolderId?.let { id ->
        AddToFolderDialog(
            folders = state.tiles.map { it.tile }.folderRefs(),
            tileName = state.tileOf(id)?.appLabel.orEmpty(),
            onPick = { folder -> viewModel.moveToFolder(id, folder.tileId) },
            onCreate = { name, fallbackName -> viewModel.turnIntoFolder(id, name, fallbackName) },
            onFinish = { addingToFolderId = null },
        )
    }
    state.tiles.firstOrNull { it.tile.id == choosingShortcutsId }?.let { tile ->
        ChooseShortcuts(viewModel, tile, themed = state.themeTileShortcuts, onDone = { choosingShortcutsId = null })
    }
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
            onDismiss = viewModel::dismissWidgetPicker,
        )
    }
}

/** Scroll distance below which the direction isn't taken to have changed. */
private const val SCROLL_SLACK_PX = 8

/**
 * One tile of the start grid or of an open folder's panel: its live faces, collected for as long as
 * the screen is started, in a [StartTile]. Its position (and, while closing apps into tiles is on, its
 * picture) is kept in [anchors] for closing apps into it. It (and its badge) leaves and springs back in
 * with [motion], as the tile covering [area].
 */
@Composable
private fun GridTile(
    viewModel: StartViewModel,
    tile: StartTileUi,
    area: GridArea,
    presentation: GridTilePresentation,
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
    val emphasis = presentation.emphasis
    val allShortcuts = rememberShortcuts(viewModel, tile, presentation.showShortcuts)
    val shortcuts = remember(allShortcuts, tile.tile) { shownShortcuts(allShortcuts, tile.tile) }
    val anchor = rememberLaunchAnchor()
    val enterLayer: GraphicsLayerScope.() -> Unit = remember(motion, area) { { with(motion) { applyTo(area) } } }
    // Only recorded while closing apps into tiles is on, as that's the only reader.
    val picture = if (presentation.recordPicture) rememberGraphicsLayer() else null
    RegisterTileAnchor(anchors, tile.tile.id, anchor, picture)
    // Hidden while the system flies the closing app into it as a picture of the tile.
    val hidden = anchors.hiddenTileId == tile.tile.id
    StartTile(
        tile = tile,
        emphasis = emphasis,
        showLabel = presentation.showLabel,
        badgeCorner = presentation.badgeCorner,
        faces = faces,
        actions = actions,
        grid = grid,
        glass = presentation.glass,
        modifier = if (hidden) slot.body.alpha(0f) else slot.body,
        anchor = anchor,
        picture = picture,
        shortcuts = shortcuts,
        canChooseShortcuts = allShortcuts.isNotEmpty(),
        themedShortcuts = presentation.themeShortcuts,
        enterLayer = enterLayer,
    )
    TileBadge(tile, emphasis, faces, presentation.badgeCorner, slot.overlay.graphicsLayer(enterLayer), hidden = hidden)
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
 * Asks which folder the tile called [tileName] goes into: one of [folders], or a new one the
 * user names, which takes the tile's place. Without any folder it asks for the name right away.
 *
 * @param onCreate called with the new folder's typed name and the default one for a blank name.
 * @param onFinish called once the user has chosen or cancelled; stop showing this then.
 */
@Composable
private fun AddToFolderDialog(
    folders: List<FolderRef>,
    tileName: String,
    onPick: (FolderRef) -> Unit,
    onCreate: (name: String, fallbackName: String) -> Unit,
    onFinish: () -> Unit,
) {
    var choosing by remember { mutableStateOf(folders.isNotEmpty()) }
    var naming by remember { mutableStateOf(folders.isEmpty()) }
    if (choosing) {
        AddToFolderSheet(
            folders = folders,
            supporting = tileName,
            onPick = onPick,
            onNewFolder = { naming = true },
            onDismiss = {
                choosing = false
                if (!naming) onFinish()
            },
        )
    }
    if (naming) {
        val defaultName = stringResource(R.string.folder_default_name)
        NameDialog(
            title = R.string.folder_dialog_new_title,
            confirmLabel = R.string.folder_dialog_create,
            initialName = defaultName,
            onConfirm = {
                onCreate(it, defaultName)
                onFinish()
            },
            onDismiss = onFinish,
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

/**
 * The drawing options for one tile, so a change to a neighbor can leave this tile alone.
 *
 * @property emphasis whether the tile is dragged, selected, dimmed or normal.
 * @property showLabel whether to draw the app's name.
 * @property showShortcuts whether the tile can show app shortcuts.
 * @property badgeCorner which corner holds the notification count.
 * @property themeShortcuts whether to use themed shortcut icons.
 * @property glass whether to show the wallpaper through this tile.
 * @property recordPicture whether to record for the close-into-tile animation.
 */
@Immutable
private data class GridTilePresentation(
    val emphasis: TileEmphasis,
    val showLabel: Boolean,
    val showShortcuts: Boolean,
    val badgeCorner: BadgeCorner,
    val themeShortcuts: Boolean,
    val glass: Boolean,
    val recordPicture: Boolean,
)

/** Every shortcut of [tile]'s app while it is [shown] on the tile, else none. */
@Composable
private fun rememberShortcuts(viewModel: StartViewModel, tile: StartTileUi?, shown: Boolean): List<AppShortcut> {
    val shortcuts by remember(viewModel, tile?.tile?.kind, shown) {
        if (tile != null && shown) viewModel.shortcuts(tile.tile) else flowOf(emptyList())
    }.collectAsStateWithLifecycle(emptyList())
    return shortcuts
}

/** Whether [tile] shows its app's shortcuts as buttons: a large app tile on the grid, while the setting is on. */
private fun StartUiState.showsShortcuts(tile: StartTileUi): Boolean =
    tile.parentFolderId == null && tileShowsShortcuts(tile.tile, largeTileShortcuts)

/** Derives the drawing options for [tile] from the current launcher settings and edit state. */
private fun StartUiState.presentationOf(tile: StartTileUi, dragState: TileDragState): GridTilePresentation =
    GridTilePresentation(
        emphasis = when {
            dragState.tileId == tile.tile.id -> TileEmphasis.Dragged
            selectedTileId == tile.tile.id -> TileEmphasis.Selected
            inEditMode -> TileEmphasis.Dimmed
            else -> TileEmphasis.Normal
        },
        showLabel = showTileLabels && !(hideFolderNames && tile.folder != null),
        showShortcuts = showsShortcuts(tile),
        badgeCorner = badgeCorner,
        themeShortcuts = themeTileShortcuts,
        glass = isGlass(tile),
        recordPicture = closeAppsIntoTiles,
    )

/**
 * Gestures on empty space, i.e. touches no tile, panel or button claims. A tap closes the open
 * folder ([onTap]) and, in edit mode, also calls [onExitEditMode]; outside edit mode a long press
 * calls [onLongPress].
 */
private fun Modifier.emptySpaceGestures(
    inEditMode: Boolean,
    onExitEditMode: () -> Unit,
    onTap: () -> Unit,
    onLongPress: (Offset) -> Unit,
): Modifier = pointerInput(inEditMode, onExitEditMode, onTap, onLongPress) {
    if (inEditMode) {
        detectTapGestures {
            onTap()
            onExitEditMode()
        }
    } else {
        detectTapGestures(onTap = { onTap() }, onLongPress = onLongPress)
    }
}

/**
 * Feeds the dragged tile's position into the drop target and the result to [viewModel]: a cell on
 * the grid (with or without gaps), or a position in the order of the open folder's apps.
 * Both depend on the finger alone, never on the preview, so the target cannot oscillate.
 */
@Composable
private fun ReorderWhileDragging(viewModel: StartViewModel, dragState: TileDragState, metrics: GridMetrics) {
    LaunchedEffect(viewModel, dragState, metrics) {
        var lastId: String? = null
        var lastCell: TileCell? = null
        snapshotFlow { dragState.tileId?.let { id -> id to dragState.dropPosition } }
            .filterNotNull()
            .collect { (id, position) ->
                val ui = viewModel.uiState.value
                val inPanel = ui.openFolder?.children?.takeIf { children -> children.any { it.tile.id == id } }
                val tiles = inPanel ?: ui.tiles
                val dragged = tiles.firstOrNull { it.tile.id == id } ?: return@collect
                if (inPanel == null) {
                    // Starts from the tile's own cell, then keeps a target until the finger is clearly past it.
                    val previous = if (id == lastId) lastCell else dragged.placement.cell
                    val cell = metrics.dropCell(position, previous)
                    lastId = id
                    lastCell = cell
                    viewModel.updateDragTarget(DragTarget.Cell(cell))
                } else {
                    val center = position + metrics.boundsOf(dragged.placement).size.center
                    val target = reorderTarget(tiles.map { it.tile }, id, center, metrics)
                    if (target >= 0) viewModel.updateDragTarget(DragTarget.Index(target))
                }
            }
    }
}

/**
 * Scrolls the grid while a tile is held near the top or bottom of the visible area, moving the
 * tile along so it stays under the finger.
 *
 * @param gridTop distance from the top of the scrolling content to the first row, in pixels.
 * @param safeTop height covered by the status bar, in pixels; the edge zone starts below it.
 * @param safeBottom height covered by the navigation bar, in pixels.
 */
@Composable
private fun AutoScrollWhileDragging(
    dragState: TileDragState,
    scrollState: ScrollState,
    gridTop: Float,
    safeTop: Float,
    safeBottom: Float,
) {
    val density = LocalDensity.current
    val dragging = dragState.tileId != null
    LaunchedEffect(dragging, gridTop, safeTop, safeBottom, density) {
        if (!dragging) return@LaunchedEffect
        val edge = with(density) { StartDimens.AutoScrollEdge.toPx() }
        val maxSpeed = with(density) { StartDimens.AutoScrollMaxSpeed.toPx() }
        fun speedAtPointer(): Float {
            if (dragState.waitingForGridMove) return 0f
            val fingerY = gridTop + dragState.position.y + dragState.grabY - scrollState.value
            return autoScrollSpeed(
                pointerY = fingerY - safeTop,
                viewportHeight = scrollState.viewportSize - safeTop - safeBottom,
                edgeZone = edge,
                maxSpeed = maxSpeed,
            )
        }
        snapshotFlow { speedAtPointer() != 0f }.collectLatest { nearEdge ->
            if (!nearEdge) return@collectLatest
            var lastFrame = withFrameNanos { it }
            while (true) {
                val frame = withFrameNanos { it }
                val seconds = (frame - lastFrame) / 1_000_000_000f
                lastFrame = frame
                val scrolled = scrollState.scrollBy(speedAtPointer() * seconds)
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
    onAddToFolder: (StartTileUi) -> Unit,
    onChooseShortcuts: (StartTileUi) -> Unit,
): StartTileActions {
    val view = LocalView.current
    val haptics = LocalHapticFeedback.current
    val layoutDirection = LocalLayoutDirection.current
    val scope = rememberCoroutineScope()
    val flingBehavior = ScrollableDefaults.flingBehavior()
    return remember(
        viewModel, dragState, metrics, scrollState, view, haptics, layoutDirection, scope, flingBehavior,
        requestPhotoAccess, motion,
        panelShift, areaOf, onRename, onAddToFolder, onChooseShortcuts,
    ) {
        StartScreenActions(
            viewModel, dragState, metrics, scrollState, scope, flingBehavior, view, haptics, layoutDirection,
            requestPhotoAccess, motion,
            panelShift, areaOf, onRename, onAddToFolder, onChooseShortcuts,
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
 * @param panelShift how far the open folder has pushed a Start tile down.
 * @param areaOf the cells a tile covers, an open panel's apps counted below the folder's row.
 * @param onRename asks the user for a new name for a folder tile.
 * @param onAddToFolder asks the user which folder an app or shortcut tile goes into.
 * @param onChooseShortcuts asks the user which shortcuts a large app tile shows.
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
    private val onAddToFolder: (StartTileUi) -> Unit,
    private val onChooseShortcuts: (StartTileUi) -> Unit,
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

    override fun onChooseColor(tile: StartTileUi, color: TileColorChoice?) = viewModel.setTileColor(tile.tile.id, color)

    override fun onMedia(controls: MediaControls, command: MediaCommand) = viewModel.controlMedia(controls.packageName, command)

    override fun onCustomize(tile: StartTileUi) = viewModel.select(tile.tile.id)

    override fun onDragStart(tile: StartTileUi, grabY: Float, byLongPress: Boolean) {
        if (byLongPress) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        val tileBounds = metrics.boundsOf(tile.placement)
        if (tile.parentFolderId != null) {
            // An app in an open panel reorders within it: its coordinates are the panel grid's, and
            // it cannot be dragged out of the panel.
            val rows = viewModel.uiState.value.openFolder?.rowCount ?: return
            dragState.start(tile.tile.id, tileBounds.topLeft, grabY, panelDragBounds(metrics, rows, tileBounds.size))
        } else {
            dragState.startOnGrid(tile.tile.id, tileBounds.topLeft, grabY, panelShift(tile), metrics)
        }
        viewModel.startDrag(tile.tile.id)
    }

    override fun onDrag(delta: Offset) {
        if (dragState.tileId == null) return
        dragState.moveBy(if (layoutDirection == LayoutDirection.Rtl) delta.copy(x = -delta.x) else delta)
    }

    override fun onDragEnd() {
        viewModel.endDrag()
        dragState.stop()
    }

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

    override fun onAddToFolder(tile: StartTileUi) = onAddToFolder.invoke(tile)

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
        // Opening anything but the folder's own panel leaves the open panel behind; apps and shortcuts may be in it.
        if (asksForPhotos || (kind !is TileKind.Folder && kind !is FolderableKind)) viewModel.closeFolder()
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

/** Start actions share the grid's scroll position in both layouts. */
@Composable
private fun StartButtons(
    state: StartUiState,
    onOpenSettings: () -> Unit,
    onOpenApps: (focusSearch: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = state.buttonColorRole.colors()
    val settingsButton: @Composable () -> Unit = {
        if (state.showSettingsButton) {
            StartIconButton(colors, R.drawable.ic_tile_settings, R.string.start_settings, onOpenSettings)
        }
    }
    val searchButton: @Composable () -> Unit = {
        if (state.showSearchButton) {
            StartIconButton(colors, R.drawable.ic_applist_search, R.string.applist_search_hint, onClick = { onOpenApps(true) })
        }
    }
    val onAllApps = { onOpenApps(false) }
    if (state.buttonsBesideTiles) {
        Column(
            modifier = modifier.padding(end = StartDimens.OuterPadding).width(StartDimens.SIDE_BUTTON_SIZE),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(StartDimens.ButtonSpacing),
        ) {
            if (state.showAllAppsButton) {
                StartIconButton(colors, R.drawable.ic_tile_arrow_forward, R.string.start_all_apps, onAllApps)
            }
            searchButton()
            settingsButton()
        }
    } else {
        Row(
            modifier = modifier.padding(horizontal = StartDimens.OuterPadding),
            horizontalArrangement = Arrangement.spacedBy(StartDimens.ButtonSpacing),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            settingsButton()
            searchButton()
            if (state.showAllAppsButton) {
                // Each round button has an inset inside its touch target. Match it on the pill's leading edge.
                val inset = if (state.showSettingsButton && state.showSearchButton) {
                    val target = LocalMinimumInteractiveComponentSize.current
                    ((target - IconButtonDefaults.smallContainerSize().width) / 2).coerceAtLeast(0.dp)
                } else {
                    0.dp
                }
                AllAppsButton(colors, onClick = onAllApps, modifier = Modifier.padding(start = inset))
            }
        }
    }
}

/** A round start button with a spoken name. */
@Composable
private fun StartIconButton(
    colors: TileColors,
    @DrawableRes icon: Int,
    @StringRes label: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilledTonalIconButton(
        onClick = onClick,
        modifier = modifier,
        colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = colors.container, contentColor = colors.content),
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = stringResource(label),
        )
    }
}

/** The "All apps" button below the grid, with a trailing arrow towards the app list. */
@Composable
private fun AllAppsButton(colors: TileColors, onClick: () -> Unit, modifier: Modifier = Modifier) {
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier,
        colors = ButtonDefaults.filledTonalButtonColors(containerColor = colors.container, contentColor = colors.content),
    ) {
        Text(stringResource(R.string.start_all_apps))
        Spacer(Modifier.size(ButtonDefaults.IconSpacing))
        Icon(
            painter = painterResource(R.drawable.ic_tile_arrow_forward),
            contentDescription = null,
            modifier = Modifier.size(ButtonDefaults.IconSize),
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
