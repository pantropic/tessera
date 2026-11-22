// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import me.ax4w.tessera.applist.AppListScreen
import me.ax4w.tessera.settings.BackgroundMode
import me.ax4w.tessera.settings.settingsViewModel
import me.ax4w.tessera.settings.startScreenUsesDarkIcons
import me.ax4w.tessera.start.StartScreen
import me.ax4w.tessera.ui.HomeSignalEffect
import me.ax4w.tessera.ui.StatusBarScrim
import me.ax4w.tessera.ui.SystemBarIconsEffect
import me.ax4w.tessera.ui.rememberWallpaperSupportsDarkText

/** Pages of the home pager, left to right. */
private enum class HomePage { Start, AppList }

/**
 * Root of the launcher UI: the start screen with the app list one swipe to the right.
 *
 * @param homeSignal increases every time the user presses the home button while Tessera is
 *   already showing. Each change returns to the top of the start screen; the child screens
 *   receive it too so they can reset their own state (scroll position, search text, edit mode).
 */
@Composable
fun HomeScreen(homeSignal: Int) {
    val pagerState = rememberPagerState { HomePage.entries.size }
    val scope = rememberCoroutineScope()
    val onAppList = pagerState.currentPage == HomePage.AppList.ordinal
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

    HomeSignalEffect(homeSignal) { pagerState.animateScrollToPage(HomePage.Start.ordinal) }

    // Back from the app list returns to the start screen. On the start screen, back is
    // consumed so the home activity never finishes.
    BackHandler {
        if (onAppList) scope.launch { pagerState.animateScrollToPage(HomePage.Start.ordinal) }
    }

    Box(Modifier.fillMaxSize()) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = 1,
            userScrollEnabled = !startEditing,
        ) { page ->
            when (HomePage.entries[page]) {
                HomePage.Start -> StartScreen(
                    homeSignal = homeSignal,
                    onOpenAppList = { scope.launch { pagerState.animateScrollToPage(HomePage.AppList.ordinal) } },
                    onEditModeChange = { startEditing = it },
                )
                HomePage.AppList -> AppListScreen(
                    homeSignal = homeSignal,
                    isVisible = onAppList,
                )
            }
        }
        // White icons over the wallpaper get a soft shadow behind them; it fades out as the
        // opaque app list slides in. A solid background needs none: the icons follow the theme.
        if (settings.backgroundMode == BackgroundMode.Wallpaper && !startDarkIcons) {
            StatusBarScrim(alpha = { 1f - (pagerState.currentPage + pagerState.currentPageOffsetFraction).coerceIn(0f, 1f) })
        }
    }
}
