// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import me.ax4w.tessera.applist.AppListScreen
import me.ax4w.tessera.motion.LocalExpressiveMotion
import me.ax4w.tessera.settings.BackgroundMode
import me.ax4w.tessera.settings.settingsViewModel
import me.ax4w.tessera.settings.startScreenUsesDarkIcons
import me.ax4w.tessera.start.StartScreen
import me.ax4w.tessera.start.rememberStartSpread
import me.ax4w.tessera.start.startSpreadDrag
import me.ax4w.tessera.tiles.TilePane
import me.ax4w.tessera.ui.HomeSignalEffect
import me.ax4w.tessera.ui.LocalPageSwipeRelay
import me.ax4w.tessera.ui.PageSwipeRelay
import me.ax4w.tessera.ui.StatusBarHiddenEffect
import me.ax4w.tessera.ui.StatusBarScrim
import me.ax4w.tessera.ui.SystemBarIconsEffect
import me.ax4w.tessera.ui.WindowBlurBehindEffect
import me.ax4w.tessera.ui.rememberCrossWindowBlurEnabled
import me.ax4w.tessera.ui.rememberWallpaperSupportsDarkText

/** Pages of the home pager. */
internal enum class HomePage {
    /** The extra grid of an unfolded screen, left of the start screen. */
    ExtraStart,

    /** The start screen's main grid. */
    Start,

    /** The A–Z app list. */
    AppList,
}

/**
 * The pager position (first fully visible page) of the start screen, the launcher's home position.
 * Unfolded, two half-width pages are visible at once, so position 0 shows the extra grid and the
 * main grid, and position 1 the main grid and the app list; folded, the pages are the start
 * screen and the app list. Either way these two positions mean the same, which keeps the page when
 * the phone folds or unfolds.
 */
private const val HOME_POSITION = 0

/** The pager position that shows the app list; see [HOME_POSITION]. */
private const val APP_LIST_POSITION = 1

/**
 * Root of the launcher UI: the start screen with the app list one swipe to the right.
 *
 * On an unfolded foldable the pages are half as wide, two at a time: the extra grid and the start
 * screen side by side, and one swipe moves both over by half, so the start screen sits beside the
 * app list. A tile can be dragged from one grid to the other across the crease.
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
    val spreadGap = rememberSpreadGap()
    val pages = if (spreadGap != null) HomePage.entries else listOf(HomePage.Start, HomePage.AppList)
    val currentPages by rememberUpdatedState(pages)
    val currentHomeSignal by rememberUpdatedState(homeSignal)
    val currentSpreadGap by rememberUpdatedState(spreadGap)
    val pagerState = rememberPagerState { currentPages.size }
    val scope = rememberCoroutineScope()
    val onAppList = pagerState.currentPage >= APP_LIST_POSITION
    val startSpread = rememberStartSpread()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    // While a foldable opens, the cover screen blurs away and the extra grid comes into focus with
    // the hinge (see HingeSweep.kt). The two are never on screen together, so one blur serves both.
    val hingeAngle = rememberHingeAngle()
    val statusBarHidden by remember { derivedStateOf { hingeAngle.value?.let(::hidesStatusBar) == true } }
    StatusBarHiddenEffect(statusBarHidden)
    val hingeBlur = rememberHingeBlur()
    // While tiles are being edited (and possibly dragged), swiping must not flip the page.
    var startEditing by remember { mutableStateOf(false) }

    // Over the wallpaper the bar icons follow the wallpaper's brightness (less so when it is
    // dimmed); over a solid start background or the app list's opaque surface they follow the
    // light/dark theme.
    val settings by settingsViewModel().settings.collectAsStateWithLifecycle()
    val darkTheme = isSystemInDarkTheme()
    val startDarkIcons = startScreenUsesDarkIcons(
        mode = settings.backgroundMode,
        wallpaperSupportsDarkText = rememberWallpaperSupportsDarkText(),
        dimPercent = settings.wallpaperDimPercent,
        darkTheme = darkTheme,
    )
    SystemBarIconsEffect(darkIcons = if (onAppList) !darkTheme else startDarkIcons)

    // The start screen and the app list can show the wallpaper blurred by the system. The blur
    // covers the whole window, so with only the app list blurred its radius follows the pager.
    val blur = homeBlur(
        startBlur = settings.startBlur,
        appListBlur = settings.appListBlur,
        backgroundMode = settings.backgroundMode,
        crossWindowBlurEnabled = rememberCrossWindowBlurEnabled(),
    )
    val blurMaxRadiusPx = with(LocalDensity.current) { HOME_BLUR_RADIUS.toPx().roundToInt() }
    WindowBlurBehindEffect(radiusPx = { homeBlurRadius(blur, pagerProgress(pagerState), blurMaxRadiusPx) })

    HomeSignalEffect(homeSignal) { animate ->
        if (animate) {
            pagerState.animateScrollToPage(HOME_POSITION)
        } else {
            pagerState.scrollToPage(HOME_POSITION)
        }
    }

    // Back from the app list returns to the start screen. On the start screen, back is
    // consumed so the home activity never finishes.
    BackHandler {
        if (onAppList) scope.launch { pagerState.animateScrollToPage(HOME_POSITION) }
    }

    val pageSwipeRelay = rememberPageSwipeRelay(pagerState)

    CompositionLocalProvider(
        LocalPageSwipeRelay provides pageSwipeRelay,
        LocalExpressiveMotion provides settings.expressiveMotion,
    ) {
        Box(
            modifier
                .fillMaxSize()
                .then(if (spreadGap != null) Modifier.startSpreadDrag(startSpread, rtl) else Modifier)
                .graphicsLayer {
                    // The cover screen's outer edge is on the right as you look at it (left in RTL,
                    // where the extra grid is on the right, too).
                    val front = hingeAngle.value?.takeIf { spreadGap == null }?.let(::coverBlurFront)
                    hingeBlur.applyTo(this, front, fromRight = !rtl)
                },
        ) {
            // Where a page will sit once the home reset has landed, for closing apps into its tiles.
            val homeLeftOf = { page: HomePage ->
                val layout = pagerState.layoutInfo
                pageLeftAtHome(
                    index = currentPages.indexOf(page),
                    pageSize = layout.pageSize,
                    pageSpacing = layout.pageSpacing,
                    viewportWidth = layout.viewportSize.width,
                    rtl = rtl,
                )
            }
            // The main grid is the first page folded and the second unfolded. As movable content it
            // moves to its new page when the phone folds or unfolds instead of being built anew, so
            // its state and its widgets' views stay (a fresh widget view can pick up the other
            // screen's layout values while the configuration catches up).
            val mainStart = remember(pagerState, scope, startSpread) {
                movableContentOf {
                    val spread = currentSpreadGap != null
                    StartScreen(
                        homeSignal = currentHomeSignal,
                        closingApps = closingApps,
                        enterAnimations = enterAnimations,
                        onOpenAppList = { scope.launch { pagerState.animateScrollToPage(APP_LIST_POSITION) } },
                        onEditModeChange = { startEditing = it },
                        appListBeside = spread && pagerState.currentPage >= APP_LIST_POSITION,
                        onCloseAppList = { scope.launch { pagerState.animateScrollToPage(HOME_POSITION) } },
                        spread = startSpread.takeIf { spread },
                        homePageLeft = { homeLeftOf(HomePage.Start) },
                    )
                }
            }
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                pageSize = if (spreadGap != null) HalfPageSize else PageSize.Fill,
                pageSpacing = spreadGap ?: 0.dp,
                beyondViewportPageCount = 1,
                // Not keyed: the pager keeps its position by index, which means the same in both
                // layouts (see HOME_POSITION). Keys would keep the start screen first in view instead.
                userScrollEnabled = !startEditing,
            ) { index ->
                val page = pages[index]
                Box(
                    if (page == HomePage.ExtraStart) {
                        // Strongest at the extra grid's outer edge, fading towards the crease.
                        Modifier.graphicsLayer { hingeBlur.applyTo(this, hingeAngle.value?.let(::innerBlurFront), fromRight = rtl) }
                    } else {
                        Modifier
                    },
                ) {
                    when (page) {
                        HomePage.ExtraStart -> StartScreen(
                            homeSignal = homeSignal,
                            closingApps = closingApps,
                            enterAnimations = enterAnimations,
                            onOpenAppList = {},
                            pane = TilePane.Extra,
                            spread = startSpread,
                            homePageLeft = { homeLeftOf(HomePage.ExtraStart) },
                        )
                        HomePage.Start -> mainStart()
                        HomePage.AppList -> AppListScreen(
                            homeSignal = homeSignal,
                            isVisible = onAppList,
                            // Settled, so the keyboard doesn't push the list around mid-swipe.
                            focusSearch = settings.searchOnOpen && pagerState.settledPage >= APP_LIST_POSITION,
                            blurBehind = blur.appList,
                            webSearch = settings.webSearch,
                            letterSlider = settings.letterSlider,
                            onDragToStart = if (spreadGap != null) startSpread::dragIn else null,
                        )
                    }
                }
            }
            // White icons over the wallpaper get a soft shadow behind them; it fades out as the
            // opaque app list slides in. A solid background needs none: the icons follow the theme.
            if (settings.backgroundMode == BackgroundMode.Wallpaper && !startDarkIcons) {
                StatusBarScrim(alpha = { 1f - pagerProgress(pagerState) })
            }
        }
    }
}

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
