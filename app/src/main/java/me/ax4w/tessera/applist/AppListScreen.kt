// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import android.app.ActivityOptions
import android.content.Context
import android.graphics.Rect
import android.os.Bundle
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import me.ax4w.tessera.apps.AppEntry
import me.ax4w.tessera.apps.AppKey
import me.ax4w.tessera.ui.tesseraViewModel

/** Edges the search field respects; the list handles the bottom itself so it can scroll under bars. */
private val TOP_AND_SIDES = WindowInsetsSides.Top + WindowInsetsSides.Horizontal

/**
 * Builds a clip-reveal launch animation growing out of [bounds], given in window coordinates.
 */
private fun clipRevealOptions(view: View, bounds: Rect): Bundle {
    val windowOrigin = IntArray(2).also(view::getLocationInWindow)
    return ActivityOptions.makeClipRevealAnimation(
        view,
        bounds.left - windowOrigin[0],
        bounds.top - windowOrigin[1],
        bounds.width(),
        bounds.height(),
    ).toBundle()
}

/** Drops text focus and hides the keyboard. */
private fun dismissKeyboard(focusManager: FocusManager, keyboard: SoftwareKeyboardController?) {
    focusManager.clearFocus()
    keyboard?.hide()
}

/**
 * The A–Z app list: search field on top, sectioned list below, jump grid as an overlay.
 *
 * @param homeSignal changes when home is pressed; clears search and scrolls to top. The value
 *   present when this screen first composes is ignored.
 * @param isVisible whether this page is the current pager page; the keyboard is dismissed
 *   when it stops being so.
 */
@Composable
fun AppListScreen(homeSignal: Int, isVisible: Boolean) {
    val viewModel = tesseraViewModel { AppListViewModel(it.appRepository, it.tileRepository) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val view = LocalView.current
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var overlayOpen by rememberSaveable { mutableStateOf(false) }
    var menuKey by remember { mutableStateOf<AppKey?>(null) }

    val actions = remember(viewModel, view, context) {
        AppRowActions(
            onLaunch = { entry, bounds -> viewModel.launch(entry.key, bounds, clipRevealOptions(view, bounds)) },
            onShowMenu = { menuKey = it },
            onDismissMenu = { menuKey = null },
            onTogglePin = { viewModel.togglePin(it.key) },
            onInfo = { entry, bounds -> viewModel.openAppInfo(entry.key, bounds) },
            onUninstall = { entry -> context.startUninstall(viewModel, entry) },
        )
    }

    val initialSignal = remember { homeSignal }
    LaunchedEffect(homeSignal) {
        if (homeSignal == initialSignal) return@LaunchedEffect
        viewModel.clearQuery()
        overlayOpen = false
        menuKey = null
        dismissKeyboard(focusManager, keyboard)
        listState.scrollToItem(0)
    }
    LaunchedEffect(isVisible) {
        if (!isVisible) dismissKeyboard(focusManager, keyboard)
    }
    LaunchedEffect(state.query) { listState.scrollToItem(0) }
    BackHandler(enabled = overlayOpen) { overlayOpen = false }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(TOP_AND_SIDES))) {
            AppSearchField(
                query = state.query,
                onQueryChange = viewModel::onQueryChange,
                onClear = viewModel::clearQuery,
                onGo = viewModel::launchTopResult,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            AppListContent(
                state = state,
                listState = listState,
                menuKey = menuKey,
                actions = actions,
                onHeaderClick = {
                    dismissKeyboard(focusManager, keyboard)
                    overlayOpen = true
                },
                contentPadding = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom).asPaddingValues(),
            )
        }
        JumpGrid(
            visible = overlayOpen,
            availableLetters = state.availableLetters,
            onLetter = { letter ->
                overlayOpen = false
                headerIndexOf(state.sections, letter)?.let { scope.launch { listState.scrollToItem(it) } }
            },
            onDismiss = { overlayOpen = false },
        )
    }
}

/** Starts the system uninstall dialog for [entry] from this (Activity) context, if possible. */
private fun Context.startUninstall(viewModel: AppListViewModel, entry: AppEntry) {
    viewModel.uninstallIntent(entry.key)?.let(::startActivity)
}
