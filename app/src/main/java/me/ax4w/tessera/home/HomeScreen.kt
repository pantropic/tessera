// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import me.ax4w.tessera.applist.AppListScreen
import me.ax4w.tessera.applist.DrawerGrid
import me.ax4w.tessera.applist.HomeSearchBar
import me.ax4w.tessera.applist.SearchBarColors
import me.ax4w.tessera.applist.searchBarColors
import me.ax4w.tessera.motion.LocalExpressiveMotion
import me.ax4w.tessera.settings.BackgroundMode
import me.ax4w.tessera.settings.DEFAULT_SEARCH_BUTTON_DP
import me.ax4w.tessera.settings.HomeSearch
import me.ax4w.tessera.settings.settingsViewModel
import me.ax4w.tessera.settings.startScreenUsesDarkIcons
import me.ax4w.tessera.start.StartScreen
import me.ax4w.tessera.ui.HomeSignalEffect
import me.ax4w.tessera.ui.LocalPageSwipeRelay
import me.ax4w.tessera.ui.PageSwipeRelay
import me.ax4w.tessera.ui.StatusBarScrim
import me.ax4w.tessera.ui.SystemBarIconsEffect
import me.ax4w.tessera.ui.WindowBlurBehindEffect
import me.ax4w.tessera.ui.appContainer
import me.ax4w.tessera.ui.components.ListIconStyle
import me.ax4w.tessera.ui.rememberCrossWindowBlurEnabled
import me.ax4w.tessera.ui.rememberWallpaperSupportsDarkText

/** Pages of the home pager, left to right. */
private enum class HomePage { Start, AppList }

/**
 * Root of the launcher UI: the start screen with the app list one swipe to the right.
 *
 * @param homeSignal changes every time the user goes home (button or gesture), whether Tessera
 *   was showing or not; [HomeSignal.animate] says if the reset may animate. Each change returns to
 *   the top of the start screen; the child screens
 *   receive it too so they can reset their own state (scroll position, search text, edit mode).
 * @param closingApps where the system asks where an app swiped away should go; the start screen answers.
 * @param enterAnimations when the system is done animating the launcher's window in; the start screen's tiles enter then.
 */
@Composable
fun HomeScreen(
    homeSignal: HomeSignal,
    closingApps: ClosingAppRelay,
    enterAnimations: EnterAnimationSignal,
    modifier: Modifier = Modifier,
) {
    val pagerState = rememberPagerState { HomePage.entries.size }
    val scope = rememberCoroutineScope()
    val settingsRepository = appContainer().settingsRepository
    val onAppList = pagerState.currentPage == HomePage.AppList.ordinal
    val listSettled = pagerState.settledPage == HomePage.AppList.ordinal
    var searchRequested by remember { mutableStateOf(false) }
    var searchFromBar by remember { mutableStateOf(false) }
    var searchBarHidden by remember { mutableStateOf(false) }
    LaunchedEffect(listSettled) {
        if (!listSettled) {
            searchRequested = false
            searchFromBar = false
        }
    }
    // While tiles are being edited (and possibly dragged), swiping must not flip the page.
    var startEditing by remember { mutableStateOf(false) }

    // Over the wallpaper the bar icons follow the wallpaper's brightness (less so when it is
    // dimmed); over a solid start background or the app list's opaque surface they follow the
    // light/dark theme.
    val settings by settingsViewModel().settings.collectAsStateWithLifecycle()
    val backgroundMode = settings.backgroundMode
    val darkTheme = isSystemInDarkTheme()
    val startDarkIcons = startScreenUsesDarkIcons(
        mode = backgroundMode,
        wallpaperSupportsDarkText = rememberWallpaperSupportsDarkText(),
        dimPercent = settings.wallpaperDimPercent,
        darkTheme = darkTheme,
    )

    // The start screen and the app list can show the wallpaper blurred by the system. The blur
    // covers the whole window, so with only the app list blurred its radius follows the pager.
    val blur = homeBlur(
        startBlur = settings.startBlur,
        appListBlur = settings.appListBlur,
        backgroundMode = backgroundMode,
        crossWindowBlurEnabled = rememberCrossWindowBlurEnabled(),
    )
    // A blurred start screen is tinted like the app list, so its icons follow the theme too.
    val statusDarkIcons = if (blur.start) !darkTheme else startDarkIcons
    SystemBarIconsEffect(darkIcons = if (onAppList) !darkTheme else statusDarkIcons)
    val blurMaxRadiusPx = with(LocalDensity.current) { (HOME_BLUR_RADIUS * (settings.blurStrengthPercent / 100f)).toPx().roundToInt() }
    WindowBlurBehindEffect(radiusPx = { homeBlurRadius(blur, pagerProgress(pagerState), blurMaxRadiusPx) })

    HomeSignalEffect(homeSignal) { animate ->
        if (animate) {
            pagerState.animateScrollToPage(HomePage.Start.ordinal)
        } else {
            pagerState.scrollToPage(HomePage.Start.ordinal)
        }
    }

    // Back from the app list returns to the start screen. On the start screen, back is
    // consumed so the home activity never finishes.
    BackHandler {
        if (onAppList) scope.launch { pagerState.animateScrollToPage(HomePage.Start.ordinal) }
    }

    val pageSwipeRelay = rememberPageSwipeRelay(pagerState)

    val floatingSearch = settings.homeSearch != HomeSearch.Off
    val homeBar = floatingSearch && !startEditing
    val iconStyle = remember(settings.listColorSource, settings.listColors, settings.solidColors) {
        ListIconStyle(settings.listColorSource, settings.listColors, settings.solidColors)
    }
    val barColors = searchBarColors(settings.searchBarStyle, settings.searchBarColor)

    CompositionLocalProvider(
        LocalPageSwipeRelay provides pageSwipeRelay,
        LocalExpressiveMotion provides settings.expressiveMotion,
    ) {
        Box(modifier.fillMaxSize()) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                beyondViewportPageCount = 1,
                userScrollEnabled = !startEditing,
            ) { page ->
                when (HomePage.entries[page]) {
                    HomePage.Start -> StartScreen(
                        homeSignal = homeSignal,
                        closingApps = closingApps,
                        enterAnimations = enterAnimations,
                        pageProgress = { pagerProgress(pagerState) },
                        onOpenAppList = { focusSearch ->
                            scope.launch {
                                pagerState.animateScrollToPage(HomePage.AppList.ordinal)
                                searchRequested = focusSearch
                            }
                        },
                        onEditModeChange = { startEditing = it },
                        bottomBarRoom = if (floatingSearch) searchBarRoom(settings.homeSearch, settings.searchButtonSizeDp) else 0.dp,
                        wallpaperBlurred = blur.start,
                        onScrollDown = { searchBarHidden = it },
                    )
                    HomePage.AppList -> AppListScreen(
                        homeSignal = homeSignal,
                        isVisible = onAppList,
                        // Settled, so the keyboard doesn't push the list around mid-swipe.
                        focusSearch = listSettled && (settings.searchOnOpen || searchRequested),
                        blurBehind = blur.appList,
                        // The home screen's bar searches apps and nothing else.
                        webSearch = settings.webSearch && !searchFromBar,
                        iconStyle = iconStyle,
                        searchAtBottom = floatingSearch,
                        searchColors = barColors.takeIf { floatingSearch },
                        searchAlpha = { if (homeBar && pagerProgress(pagerState) < 1f) 0f else 1f },
                        letterSlider = settings.letterSlider,
                        grid = DrawerGrid(settings.drawerColumns, settings.drawerIconSizeDp, settings.drawerLabels)
                            .takeIf { settings.appDrawerGrid },
                        hideFolderNames = settings.hideFolderNames,
                        drawerFolders = settings.drawerFolders,
                        onDrawerFoldersChange = { folders -> scope.launch { settingsRepository.setDrawerFolders(folders) } },
                        // With a keyboard, focus must not slip into the page beside the screen: the pager would follow it.
                        modifier = Modifier.focusProperties { onEnter = { if (!onAppList) cancelFocusChange() } }.focusGroup(),
                    )
                }
            }
            if (homeBar) {
                FloatingSearch(
                    kind = settings.homeSearch,
                    pagerState = pagerState,
                    hidden = { searchBarHidden },
                    colors = barColors,
                    buttonSize = settings.searchButtonSizeDp.dp,
                    onClick = {
                        scope.launch {
                            pagerState.animateScrollToPage(HomePage.AppList.ordinal)
                            searchFromBar = true
                            searchRequested = true
                        }
                    },
                )
            }
            // White icons over the wallpaper get a soft shadow behind them; it fades out as the
            // opaque app list slides in. A solid background needs none: the icons follow the theme.
            if (backgroundMode == BackgroundMode.Wallpaper && !statusDarkIcons) {
                StatusBarScrim(alpha = { 1f - pagerProgress(pagerState) })
            }
        }
    }
}

/**
 * The home screen's [HomeSearchBar], until the app list has arrived. On its own so that hiding it while scrolling
 * and swiping between the pages never recomposes the pages.
 */
@Composable
private fun FloatingSearch(
    kind: HomeSearch,
    pagerState: PagerState,
    hidden: () -> Boolean,
    colors: SearchBarColors,
    onClick: () -> Unit,
    buttonSize: Dp,
    modifier: Modifier = Modifier,
) {
    val underway by remember(pagerState) { derivedStateOf { pagerProgress(pagerState) < 1f } }
    if (underway) HomeSearchBar(kind, { pagerProgress(pagerState) }, hidden(), colors, onClick, modifier, buttonSize)
}

/** Room the start screen leaves below its tiles for the floating search bar, or a button of [buttonDp]. */
private fun searchBarRoom(kind: HomeSearch, buttonDp: Int) =
    (if (kind == HomeSearch.Bar) DEFAULT_SEARCH_BUTTON_DP else buttonDp).dp + 16.dp

/**
 * How far the pager has moved towards the app list, from 0 (start screen) to 1 (app list), kept
 * within that range so overshoot from a fling never asks for more.
 */
private fun pagerProgress(pagerState: PagerState): Float =
    (pagerState.currentPage + pagerState.currentPageOffsetFraction).coerceIn(0f, 1f)

/**
 * The radius of the wallpaper blur at full strength: soft enough to keep the wallpaper
 * recognizable, like Pixel's app drawer.
 */
private val HOME_BLUR_RADIUS = 40.dp

/**
 * Remembers the [PageSwipeRelay] that moves [pagerState] for swipes that began on a widget: dragging
 * scrolls the pager by the same distance and lifting settles on a page the way a normal swipe does.
 */
@Composable
private fun rememberPageSwipeRelay(pagerState: PagerState): PageSwipeRelay {
    val scope = rememberCoroutineScope()
    val flingBehavior = PagerDefaults.flingBehavior(pagerState)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    return remember(pagerState, scope, flingBehavior, rtl) {
        // A finger moving left (negative dx) scrolls towards the next page, which in a
        // right-to-left layout is to the right; hence the flipped sign.
        val sign = if (rtl) 1f else -1f
        object : PageSwipeRelay {
            override fun swipeBy(dx: Float) {
                pagerState.dispatchRawDelta(sign * dx)
            }

            override fun fling(velocityX: Float) {
                scope.launch { pagerState.scroll { with(flingBehavior) { performFling(sign * velocityX) } } }
            }
        }
    }
}
