// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

/**
 * The A–Z app list.
 *
 * Placeholder until milestone 1.
 *
 * @param homeSignal changes when home is pressed; clear search and scroll to top.
 * @param isVisible whether this page is the current pager page (e.g. to hide the keyboard).
 */
@Composable
fun AppListScreen(homeSignal: Int, isVisible: Boolean) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text("Apps", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}
