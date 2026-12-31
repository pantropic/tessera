// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import me.ax4w.tessera.R
import me.ax4w.tessera.apps.AppEntry
import me.ax4w.tessera.apps.AppKey
import me.ax4w.tessera.home.APP_LIST_BLUR_SURFACE_ALPHA
import me.ax4w.tessera.home.HomeSignal
import me.ax4w.tessera.motion.ExpressiveEffect
import me.ax4w.tessera.motion.expressiveIntensity
import me.ax4w.tessera.motion.pop
import me.ax4w.tessera.motion.searchBarStretch
import me.ax4w.tessera.settings.SettingsActivity
import me.ax4w.tessera.ui.AppNameDialog
import me.ax4w.tessera.ui.HomeSignalEffect
import me.ax4w.tessera.ui.NameDialog
import me.ax4w.tessera.ui.components.ListIconStyle
import me.ax4w.tessera.ui.components.LocalListIconStyle
import me.ax4w.tessera.ui.startActivitySafely
import me.ax4w.tessera.ui.tesseraViewModel

/** Edges the search field respects; the list handles the bottom itself so it can scroll under bars. */
private val TOP_AND_SIDES = WindowInsetsSides.Top + WindowInsetsSides.Horizontal

/** Drops text focus and hides the keyboard. */
private fun dismissKeyboard(focusManager: FocusManager, keyboard: SoftwareKeyboardController?) {
    focusManager.clearFocus()
    keyboard?.hide()
}

/**
 * The A–Z app list: search field on top, sectioned list below (Tessera's own tiles first), jump
 * grid as an overlay.
 *
 * A long-pressed row opens in place as an options card. It closes on back, home, scrolling,
 * searching, leaving the page, a touch elsewhere in the list, its chevron, or any of its actions.
 *
 * The round button at the bottom-end starts choosing apps for a folder: rows get checkboxes, the top
 * bar counts the choice and the bottom bar creates a folder or adds the apps to one. Back, the close
 * button, home and leaving the page end the mode.
 *
 * @param homeSignal changes when home is pressed; clears search and scrolls to top. The value
 *   present when this screen first composes is ignored.
 * @param isVisible whether this page is the current pager page; the keyboard is dismissed
 *   when it stops being so.
 * @param focusSearch whether the search field should take focus and open the keyboard now; true
 *   after tapping Search or opening the list with "Open keyboard for search" turned on.
 * @param blurBehind whether the wallpaper shows blurred behind the list (the system is blurring
 *   the window's background); the surface then turns translucent so the blur can be seen.
 * @param webSearch whether search offers a web search ([webSearchUrl]) in the default browser: a
 *   row below the results, and the keyboard's "Go" when no app matches.
 * @param letterSlider whether the [LetterSlider] runs down the list's end edge (hidden while searching
 *   or choosing apps for a folder, when the list has no sections).
 */
@Composable
fun AppListScreen(
    homeSignal: HomeSignal,
    isVisible: Boolean,
    modifier: Modifier = Modifier,
    focusSearch: Boolean = false,
    blurBehind: Boolean = false,
    webSearch: Boolean = false,
    letterSlider: Boolean = true,
    grid: DrawerGrid? = null,
    hideFolderNames: Boolean = false,
    drawerFolders: List<DrawerFolder> = emptyList(),
    onDrawerFoldersChange: (List<DrawerFolder>) -> Unit = {},
    iconStyle: ListIconStyle = ListIconStyle(),
    searchAtBottom: Boolean = false,
    searchColors: SearchBarColors? = null,
    searchAlpha: () -> Float = { 1f },
) {
    val context = LocalContext.current
    val viewModel = tesseraViewModel {
        // The application context, so the long-lived view model never holds on to the activity.
        AppListViewModel(it.appRepository, it.tileRepository, it.settingsRepository, context.applicationContext::getString)
    }
    val resources = LocalResources.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Apps in a folder leave the list; search still finds them.
    val listed = remember(state, drawerFolders) { state.withoutApps(drawerFolders.flatMapTo(HashSet()) { it.apps }) }
    val shownList = remember(listed, hideFolderNames) { if (hideFolderNames) listed.withoutFolderNames() else listed }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    // Scrolling a list that isn't laid out would suspend.
    val scrollToTop: suspend () -> Unit = { if (grid != null) gridState.scrollToItem(0) else listState.scrollToItem(0) }
    var overlayOpen by rememberSaveable { mutableStateOf(false) }
    val searchFocus = remember { FocusRequester() }
    val snackbar = remember { SnackbarHostState() }
    var namingFolder by rememberSaveable { mutableStateOf(false) }
    var addingToFolder by rememberSaveable { mutableStateOf(false) }

    val actions = remember(viewModel, context) {
        EntryRowActions(
            onLaunch = { entry, source -> viewModel.launch(entry.key, source.bounds, source.options) },
            onExpand = viewModel::expand,
            onCollapse = viewModel::collapse,
            onTogglePin = viewModel::togglePin,
            onInfo = { entry, source -> viewModel.openAppInfo(entry.key, source.bounds) },
            onUninstall = { entry -> context.startUninstall(viewModel, entry) },
            onHide = viewModel::hide,
            onRename = viewModel::startRename,
            onLaunchShortcut = { entry, shortcut, source ->
                viewModel.launchShortcut(entry.key, shortcut.id, source.bounds, source.options)
            },
            onOpenSettings = { target ->
                viewModel.collapse()
                context.startActivitySafely(SettingsActivity.intent(context, target))
            },
            onRemoveFromFolder = viewModel::removeFromFolder,
            onToggleSelected = viewModel::toggleSelected,
        )
    }

    val searchWeb: () -> Unit = { context.startActivitySafely(webSearchIntent(state.query)) }

    HomeSignalEffect(homeSignal) { _ ->
        viewModel.clearQuery()
        viewModel.collapse()
        viewModel.stopSelection()
        viewModel.stopRename()
        overlayOpen = false
        dismissKeyboard(focusManager, keyboard)
        scrollToTop()
    }
    LaunchedEffect(isVisible) {
        if (!isVisible) {
            dismissKeyboard(focusManager, keyboard)
            viewModel.collapse()
            viewModel.stopSelection()
        }
    }
    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        val text = when (message) {
            is FolderMessage.Created -> resources.getString(R.string.folder_created, message.name)
            is FolderMessage.Added -> resources.getQuantityString(R.plurals.folder_apps_added, message.count, message.count, message.name)
        }
        // Shown from the screen's scope: forgetting the message changes this effect's key and would cancel the snackbar.
        scope.launch { snackbar.showSnackbar(text) }
        viewModel.messageShown(message)
    }
    LaunchedEffect(state.hideMessage) {
        val message = state.hideMessage ?: return@LaunchedEffect
        val text = resources.getString(R.string.applist_hidden, message.label)
        val undo = resources.getString(R.string.applist_undo)
        // Same as above: shown from the screen's scope so forgetting the message doesn't cancel it.
        scope.launch {
            if (snackbar.showSnackbar(text, actionLabel = undo, duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) {
                viewModel.unhide(message.key)
            }
        }
        viewModel.hideMessageShown(message)
    }
    val openSearch: () -> Unit = {
        searchFocus.requestFocus()
        keyboard?.show()
    }
    // Expressive motion: the list stretches under a pull, and search pops when the pull opens it.
    val pullBounce = expressiveIntensity(ExpressiveEffect.PullToSearch)
    val searchPop = remember { Animatable(1f) }
    val pullStretch = remember { PullStretch() }
    val openSearchByPull: () -> Unit = {
        openSearch()
        pullBounce?.let { scope.launch { searchPop.pop(it) } }
    }
    LaunchedEffect(focusSearch) {
        if (focusSearch) openSearch()
    }
    LaunchedEffect(state.query) { scrollToTop() }
    // Only the user's drags count, so the card's own scroll into view doesn't close it and the
    // scroll to top on a new query (a programmatic scroll) doesn't hide the keyboard. Dragging
    // the list also drops focus and hides the keyboard; the typed query is kept.
    LaunchedEffect(listState, gridState) {
        merge(listState.interactionSource.interactions, gridState.interactionSource.interactions).collect {
            if (it is DragInteraction.Start) {
                viewModel.collapse()
                dismissKeyboard(focusManager, keyboard)
            }
        }
    }
    BackHandler(enabled = overlayOpen) { overlayOpen = false }
    // Registered after the pager's handler, so back closes the card before leaving the page.
    BackHandler(enabled = state.expanded != null) { viewModel.collapse() }
    BackHandler(enabled = state.isSelecting) { viewModel.stopSelection() }

    // A Surface rather than a plain background, so icons and text inside default to the theme's
    // on-surface color instead of black. Over the blurred wallpaper it is a translucent tint,
    // dense enough to keep the list readable.
    val surfaceColor = MaterialTheme.colorScheme.surface
    val orderedIcons = remember(state.sections, iconStyle) {
        val apps = state.sections.flatMap { it.items }.filterIsInstance<ListEntry.App>()
        iconStyle.copy(order = apps.withIndex().associate { (index, entry) -> entry.app.key to index })
    }
    Surface(
        modifier.fillMaxSize(),
        color = if (blurBehind) surfaceColor.copy(alpha = APP_LIST_BLUR_SURFACE_ALPHA) else surfaceColor,
    ) {
        CompositionLocalProvider(LocalListIconStyle provides orderedIcons) {
            Box(Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(TOP_AND_SIDES))) {
                    state.selection?.let { SelectionTopBar(count = it.size, onClose = viewModel::stopSelection) }
                    val searchField: @Composable (Modifier) -> Unit = { place ->
                        AppSearchField(
                            query = state.query,
                            onQueryChange = viewModel::onQueryChange,
                            onClear = viewModel::clearQuery,
                            // With nothing to open, "Go" searches the web instead, if that is on.
                            onGo = { if (webSearch && state.results.isEmpty()) searchWeb() else viewModel.openTopResult() },
                            colors = searchColors,
                            modifier = place
                                .graphicsLayer { alpha = searchAlpha() }
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .graphicsLayer {
                                    scaleX = searchPop.value
                                    scaleY = searchPop.value
                                }
                                .focusRequester(searchFocus),
                            // Stretches down with a pull, into the room the list leaves as it moves away.
                            stretch = { height -> if (pullBounce == null) 0f else searchBarStretch(pullStretch.offset, height) },
                        )
                    }
                    if (!searchAtBottom) searchField(Modifier)
                    val allApps = remember(state.sections) {
                        state.sections.flatMap { it.items }.filterIsInstance<ListEntry.App>().map { it.app }
                    }
                    if (!state.isSearching && !state.isSelecting) {
                        DrawerFolderBar(drawerFolders, allApps, onDrawerFoldersChange, onLaunch = { app, source ->
                            actions.onLaunch(app, source)
                        })
                    }
                    // Room below the list's end for the navigation bar and the round folder button.
                    // With the search field below the list, the list ends above it and needs no room for the navigation bar.
                    val navigationInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom).asPaddingValues()
                    val navigationClearance = navigationInsets.calculateBottomPadding()
                    val bottomClearance = SELECTION_BOTTOM_CLEARANCE + if (searchAtBottom) 0.dp else navigationClearance
                    // Pulling down at the top opens search.
                    val pullable = Modifier.pullToSearch(openSearchByPull, bounce = pullBounce, stretch = pullStretch)
                    Row(Modifier.weight(1f)) {
                        if (grid != null) {
                            AppGrid(
                                state = listed,
                                gridState = gridState,
                                grid = grid,
                                actions = actions,
                                onSearchWeb = searchWeb.takeIf { webSearch },
                                contentPadding = PaddingValues(bottom = bottomClearance),
                                modifier = Modifier.weight(1f).then(pullable),
                            )
                        } else {
                            AppListContent(
                                state = shownList,
                                listState = listState,
                                actions = actions,
                                onHeaderClick = {
                                    dismissKeyboard(focusManager, keyboard)
                                    overlayOpen = true
                                },
                                onSearchWeb = searchWeb.takeIf { webSearch },
                                contentPadding = PaddingValues(bottom = bottomClearance),
                                headerBand = if (blurBehind) Color.Transparent else surfaceColor,
                                modifier = Modifier.weight(1f).then(pullable),
                            )
                        }
                        AnimatedVisibility(
                            visible = grid == null && letterSlider && !state.isSearching && !state.isSelecting,
                            // Unclipped: the letter bubble is drawn beside the slider, over the list.
                            enter = fadeIn() + expandHorizontally(clip = false),
                            exit = fadeOut() + shrinkHorizontally(clip = false),
                        ) {
                            val sliderSections = remember(listed.availableSections) { sliderSections(listed.availableSections) }
                            val currentSection by remember(listed.sections) {
                                derivedStateOf { sectionAtIndex(listed.sections, listState.firstVisibleItemIndex) }
                            }
                            LetterSlider(
                                sections = sliderSections,
                                current = currentSection,
                                onSection = { id -> headerIndexOf(listed.sections, id)?.let { listState.requestScrollToItem(it) } },
                                onSlideStart = {
                                    viewModel.collapse()
                                    dismissKeyboard(focusManager, keyboard)
                                },
                                // Ends above the round folder button in the bottom-end corner.
                                modifier = Modifier.padding(bottom = bottomClearance),
                            )
                        }
                    }
                    if (searchAtBottom && !state.isSelecting) {
                        val field = WindowInsets.ime.union(WindowInsets.navigationBars).only(WindowInsetsSides.Bottom)
                        searchField(Modifier.windowInsetsPadding(field))
                    }
                }
                val aboveSearch = if (searchAtBottom) SEARCH_BAR_HEIGHT + 16.dp else 0.dp
                if (state.isSelecting) {
                    SelectionActionBar(
                        count = state.selection.orEmpty().size,
                        hasFolders = state.folders.isNotEmpty(),
                        onNewFolder = { namingFolder = true },
                        onAddToFolder = { addingToFolder = true },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                } else if (grid == null && !isImeVisible()) {
                    CreateFolderButton(
                        onClick = viewModel::startSelection,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.End))
                            .padding(16.dp)
                            .padding(bottom = aboveSearch),
                    )
                }
                SnackbarHost(
                    hostState = snackbar,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                        .padding(bottom = SELECTION_BOTTOM_CLEARANCE - 8.dp + aboveSearch),
                )
                JumpGrid(
                    visible = overlayOpen,
                    availableSections = listed.availableSections,
                    onSection = { id ->
                        overlayOpen = false
                        headerIndexOf(listed.sections, id)?.let { scope.launch { listState.scrollToItem(it) } }
                    },
                    onDismiss = { overlayOpen = false },
                )
            }
        }
    }
    if (namingFolder) {
        NameDialog(
            title = R.string.folder_dialog_new_title,
            confirmLabel = R.string.folder_dialog_create,
            initialName = stringResource(R.string.folder_default_name),
            onConfirm = {
                viewModel.createFolder(it)
                namingFolder = false
            },
            onDismiss = { namingFolder = false },
        )
    }
    state.renaming?.let { app ->
        AppNameDialog(
            name = app.label,
            originalName = app.originalLabel,
            onConfirm = viewModel::rename,
            onDismiss = viewModel::stopRename,
        )
    }
    if (addingToFolder) {
        val count = state.selection?.size ?: 0
        AddToFolderSheet(
            folders = state.folders,
            supporting = pluralStringResource(R.plurals.folder_add_sheet_selected, count, count),
            onPick = viewModel::addToFolder,
            onNewFolder = { namingFolder = true },
            onDismiss = { addingToFolder = false },
        )
    }
}

/** This state without the [apps] in its sections. */
private fun AppListUiState.withoutApps(apps: Set<AppKey>): AppListUiState =
    if (apps.isEmpty()) {
        this
    } else {
        val left = sections
            .map { section -> section.copy(items = section.items.filterNot { it is ListEntry.App && it.app.key in apps }) }
            .filter { it.items.isNotEmpty() }
        copy(sections = left, availableSections = left.mapTo(HashSet()) { it.id })
    }

/** This state with folders left nameless, so the list names none. */
private fun AppListUiState.withoutFolderNames(): AppListUiState =
    copy(appFolders = appFolders.mapValues { (_, folder) -> folder.copy(name = "") })

/** Whether the on-screen keyboard is showing, so the create button can stay out of its way. */
@Composable
private fun isImeVisible(): Boolean = WindowInsets.ime.getBottom(LocalDensity.current) > 0

/** Starts the system uninstall dialog for [entry] from this (Activity) context, if possible. */
private fun Context.startUninstall(viewModel: AppListViewModel, entry: AppEntry) {
    viewModel.prepareUninstall(entry.key)?.let { startActivitySafely(it) }
}
