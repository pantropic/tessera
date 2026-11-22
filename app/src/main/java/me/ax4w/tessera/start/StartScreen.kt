// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import android.content.Intent
import android.view.View
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.center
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
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.filterNotNull
import me.ax4w.tessera.R
import me.ax4w.tessera.apps.DefaultHandlers
import me.ax4w.tessera.photos.photoPermissions
import me.ax4w.tessera.settings.SettingsActivity
import me.ax4w.tessera.settings.SettingsTarget
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.ui.HomeSignalEffect
import me.ax4w.tessera.ui.LaunchAnchor
import me.ax4w.tessera.ui.startActivitySafely
import me.ax4w.tessera.ui.tesseraViewModel

/**
 * The start screen: the scrolling grid of tiles, with "Settings" and "All apps" buttons below it.
 *
 * Tap a tile to open it. Long-press a tile to enter edit mode with it selected, and keep the
 * finger down to drag it; the selected tile can also be dragged directly. In edit mode, tapping
 * another tile selects it instead, and tapping the selected tile, empty space, back or home
 * leaves edit mode. The selected tile's shape button opens the shape picker. Outside edit mode,
 * long-pressing empty space opens the settings.
 *
 * @param homeSignal changes when home is pressed; scroll to top and leave edit mode.
 * @param onOpenAppList switches the pager to the app list.
 * @param onEditModeChange called with true when edit mode starts and false when it ends. The home
 *   pager stops swiping meanwhile, so dragging a tile sideways never flips the page.
 */
@Composable
fun StartScreen(
    homeSignal: Int,
    onOpenAppList: () -> Unit,
    onEditModeChange: (Boolean) -> Unit = {},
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
            photoRepository = it.photoRepository,
            starterLayout = StarterLayout(DefaultHandlers(packageManager)),
        )
    }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()
    val dragState = rememberTileDragState()

    val currentOnEditModeChange by rememberUpdatedState(onEditModeChange)
    LaunchedEffect(state.inEditMode) { currentOnEditModeChange(state.inEditMode) }
    BackHandler(enabled = state.inEditMode) { viewModel.exitEditMode() }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onForeground() }
    HomeSignalEffect(homeSignal) {
        viewModel.exitEditMode()
        scrollState.animateScrollTo(0)
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val metrics = remember(maxWidth, density) {
            with(density) {
                GridMetrics.forWidth(
                    width = (maxWidth - StartDimens.OuterPadding * 2).toPx(),
                    gap = StartDimens.Gap.toPx(),
                )
            }
        }
        val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val navigationBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val gridPadding = PaddingValues(
            start = StartDimens.OuterPadding,
            end = StartDimens.OuterPadding,
            top = statusBarTop + StartDimens.TopSpacing,
            bottom = StartDimens.ControlsOverflow,
        )
        val photoPermissionLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions(),
        ) { viewModel.onPhotoPermissionResult() }
        val requestPhotoAccess: () -> Unit = remember(photoPermissionLauncher) {
            { photoPermissionLauncher.launch(photoPermissions(Build.VERSION.SDK_INT)) }
        }
        val actions = rememberStartTileActions(viewModel, dragState, metrics, requestPhotoAccess)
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

        ReorderWhileDragging(viewModel, dragState, metrics)
        AutoScrollWhileDragging(
            dragState = dragState,
            scrollState = scrollState,
            gridTop = with(density) { gridPadding.calculateTopPadding().toPx() },
            safeTop = with(density) { statusBarTop.toPx() },
            safeBottom = with(density) { navigationBarBottom.toPx() },
        )

        Column(
            Modifier
                .fillMaxSize()
                .emptySpaceGestures(state.inEditMode, viewModel::exitEditMode, openSettingsByLongPress)
                .verticalScroll(scrollState),
        ) {
            TileGrid(
                tiles = state.tiles,
                rowCount = state.rowCount,
                metrics = metrics,
                selectedTileId = state.selectedTileId,
                dragState = dragState,
                contentPadding = gridPadding,
                slotOverflow = StartDimens.ControlsOverflow,
            ) { tile ->
                // Keyed on what the live sources read, so a change restarts them; the shape is left
                // out, as restarting would briefly drop the faces while the tile morphs.
                val faces by remember(viewModel, tile.tile.id, tile.tile.kind, tile.tile.size, tile.tile.photoSlideshow) {
                    viewModel.faces(tile.tile)
                }.collectAsStateWithLifecycle(emptyList())
                StartTile(
                    tile = tile,
                    emphasis = state.emphasisOf(tile, dragState),
                    showLabel = state.showTileLabels,
                    themeAllAppIcons = state.themeAllAppIcons,
                    faces = faces,
                    actions = actions,
                )
            }
            Row(
                modifier = Modifier
                    .align(Alignment.End)
                    .padding(horizontal = StartDimens.OuterPadding),
                horizontalArrangement = Arrangement.spacedBy(StartDimens.BottomButtonSpacing),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SettingsButton(onClick = openSettings)
                AllAppsButton(
                    onClick = {
                        viewModel.exitEditMode()
                        onOpenAppList()
                    },
                )
            }
            Spacer(Modifier.navigationBarsPadding().height(StartDimens.BottomSpacing))
        }
    }

    state.selectedTile?.takeIf { state.isPickingShape }?.let { tile ->
        TileShapePicker(
            tile = tile,
            onPick = { shape -> viewModel.setShape(tile.tile.id, shape) },
            onDismiss = viewModel::closeShapePicker,
        )
    }
}

/** How [tile] should be presented given the edit state and the drag in progress. */
private fun StartUiState.emphasisOf(tile: StartTileUi, dragState: TileDragState): TileEmphasis = when {
    dragState.tileId == tile.tile.id -> TileEmphasis.Dragged
    selectedTileId == tile.tile.id -> TileEmphasis.Selected
    inEditMode -> TileEmphasis.Dimmed
    else -> TileEmphasis.Normal
}

/**
 * Gestures on empty space, i.e. touches no tile or button claims. In edit mode a tap calls
 * [onExitEditMode]; otherwise a long press calls [onLongPress].
 */
private fun Modifier.emptySpaceGestures(
    inEditMode: Boolean,
    onExitEditMode: () -> Unit,
    onLongPress: () -> Unit,
): Modifier = pointerInput(inEditMode, onExitEditMode, onLongPress) {
    if (inEditMode) {
        detectTapGestures { onExitEditMode() }
    } else {
        detectTapGestures(onLongPress = { onLongPress() })
    }
}

/** Feeds the dragged tile's position into the reorder math and the result to [viewModel]. */
@Composable
private fun ReorderWhileDragging(viewModel: StartViewModel, dragState: TileDragState, metrics: GridMetrics) {
    LaunchedEffect(viewModel, dragState, metrics) {
        snapshotFlow { dragState.tileId?.let { id -> id to dragState.position } }
            .filterNotNull()
            .collect { (id, position) ->
                val tiles = viewModel.uiState.value.tiles
                val dragged = tiles.firstOrNull { it.tile.id == id } ?: return@collect
                val center = position + metrics.boundsOf(dragged.placement).size.center
                val target = reorderTarget(tiles.map { it.tile }, id, center, metrics)
                if (target >= 0) viewModel.updateDragTarget(target)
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
@Composable
private fun rememberStartTileActions(
    viewModel: StartViewModel,
    dragState: TileDragState,
    metrics: GridMetrics,
    requestPhotoAccess: () -> Unit,
): StartTileActions {
    val view = LocalView.current
    val haptics = LocalHapticFeedback.current
    val layoutDirection = LocalLayoutDirection.current
    return remember(viewModel, dragState, metrics, view, haptics, layoutDirection, requestPhotoAccess) {
        StartScreenActions(viewModel, dragState, metrics, view, haptics, layoutDirection, requestPhotoAccess)
    }
}

/**
 * The start screen's [StartTileActions]: opens tiles, drives edit mode through the view model and
 * keeps the pixel drag state in sync.
 *
 * @param view the hosting view, used for launch animations and starting activities.
 * @param layoutDirection drag deltas are mirrored in RTL so grid x always grows towards the end.
 * @param requestPhotoAccess asks for the photo permission; run when a tile shows its photo prompt is tapped.
 */
private class StartScreenActions(
    private val viewModel: StartViewModel,
    private val dragState: TileDragState,
    private val metrics: GridMetrics,
    private val view: View,
    private val haptics: HapticFeedback,
    private val layoutDirection: LayoutDirection,
    private val requestPhotoAccess: () -> Unit,
) : StartTileActions {

    override fun onTap(tile: StartTileUi, anchor: LaunchAnchor) {
        if (viewModel.uiState.value.inEditMode) viewModel.toggleSelection(tile.tile.id) else open(tile, anchor)
    }

    override fun onCustomize(tile: StartTileUi) = viewModel.select(tile.tile.id)

    override fun onDragStart(tile: StartTileUi, grabY: Float, byLongPress: Boolean) {
        if (byLongPress) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        dragState.start(tile.tile.id, metrics.boundsOf(tile.placement).topLeft, grabY)
        viewModel.startDrag(tile.tile.id)
    }

    override fun onDrag(delta: Offset) =
        dragState.moveBy(if (layoutDirection == LayoutDirection.Rtl) delta.copy(x = -delta.x) else delta)

    override fun onDragEnd() {
        dragState.stop()
        viewModel.endDrag()
    }

    override fun onUnpin(tile: StartTileUi) = viewModel.unpin(tile.tile.id)

    override fun onResize(tile: StartTileUi) = viewModel.cycleSize(tile.tile.id)

    override fun onChangeShape(tile: StartTileUi) = viewModel.openShapePicker(tile.tile.id)

    override fun onMove(tile: StartTileUi, delta: Int) = viewModel.moveBy(tile.tile.id, delta)

    override fun onTogglePhotos(tile: StartTileUi) =
        viewModel.setPhotoSlideshow(tile.tile.id, enabled = tile.slideshowChoice != true)

    /** Opens the part of the launcher settings named by [target]. */
    private fun openSettings(target: SettingsTarget) {
        viewModel.exitEditMode()
        view.context.startActivitySafely(SettingsActivity.intent(view.context, target))
    }

    /** Opens what [tile] stands for, animating out of the tile at [anchor]. */
    private fun open(tile: StartTileUi, anchor: LaunchAnchor) {
        val source = anchor.launchSource(view)
        when (val kind = tile.tile.kind) {
            // A gallery tile waiting for photo access asks for it instead of opening the app.
            is TileKind.App ->
                if (tile.prompt == TilePrompt.ShowPhotos) requestPhotoAccess() else viewModel.launch(kind.app, source.bounds, source.options)
            // The weather tile is a widget: tapping it opens nothing, unless it is waiting for a
            // location, which the weather settings provide.
            TileKind.Weather -> if (tile.prompt != null) openSettings(SettingsTarget.Weather)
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

/** The "All apps" button below the grid, with a trailing arrow towards the app list. */
@Composable
private fun AllAppsButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    FilledTonalButton(onClick = onClick, modifier = modifier) {
        Text(stringResource(R.string.start_all_apps))
        Spacer(Modifier.size(ButtonDefaults.IconSpacing))
        Icon(
            painter = painterResource(R.drawable.ic_tile_arrow_forward),
            contentDescription = null,
            modifier = Modifier.size(ButtonDefaults.IconSize),
        )
    }
}
