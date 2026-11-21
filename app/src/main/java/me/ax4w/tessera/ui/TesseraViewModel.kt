// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import me.ax4w.tessera.AppContainer
import me.ax4w.tessera.TesseraApp

/**
 * Returns the [AppContainer] of the running app from any composable.
 */
@Composable
fun appContainer(): AppContainer = (LocalContext.current.applicationContext as TesseraApp).container

/**
 * Creates or retrieves a [ViewModel] whose dependencies come from the [AppContainer].
 *
 * Usage: `val vm = tesseraViewModel { AppListViewModel(it.appRepository, it.tileRepository, ...) }`
 *
 * @param create builds the ViewModel from the container; called only once per ViewModel scope.
 */
@Composable
inline fun <reified VM : ViewModel> tesseraViewModel(crossinline create: (AppContainer) -> VM): VM {
    val container = appContainer()
    return viewModel { create(container) }
}
