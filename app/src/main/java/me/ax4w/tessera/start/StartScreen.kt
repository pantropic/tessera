// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

/**
 * The start screen: the tile grid.
 *
 * Placeholder until milestone 2.
 *
 * @param homeSignal changes when home is pressed; scroll to top and leave edit mode.
 * @param onOpenAppList switches the pager to the app list (e.g. from an "all apps" button).
 */
@Composable
fun StartScreen(homeSignal: Int, onOpenAppList: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text("Start", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}
