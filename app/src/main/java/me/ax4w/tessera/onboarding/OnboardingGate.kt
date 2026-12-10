// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.onboarding

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import me.ax4w.tessera.settings.SettingsRepository
import me.ax4w.tessera.tiles.TileRepository
import me.ax4w.tessera.ui.tesseraViewModel

/**
 * Whether the first-run setup should be shown.
 *
 * It is shown once. An install that already has a start screen (the starter layout was created,
 * which every build since the first one does at its first run) skips it, so updating never
 * greets existing users with a setup.
 *
 * @param completed whether the setup was finished before.
 * @param layoutSeeded whether the start screen's starter layout already exists.
 */
fun shouldShowOnboarding(completed: Boolean, layoutSeeded: Boolean): Boolean = !completed && !layoutSeeded

/**
 * State holder of the [OnboardingGate]: decides whether to show the setup and records its end.
 *
 * @param settings where the "finished" flag lives.
 * @param tiles whether the start screen already exists.
 */
class OnboardingViewModel(
    private val settings: SettingsRepository,
    tiles: TileRepository,
) : ViewModel() {

    /** Whether to show the setup; null until both stores have been read. */
    val showOnboarding: StateFlow<Boolean?> = combine(
        settings.settings.map { it.onboardingCompleted },
        tiles.layout.map { it.seeded },
        ::shouldShowOnboarding,
    ).stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Records that the setup is over. */
    fun finish() {
        viewModelScope.launch { settings.setOnboardingCompleted() }
    }
}

/**
 * Shows the [OnboardingScreen] on first run and [content] (the home screen) otherwise. The start
 * screen is not composed during the setup, so its starter layout is created only afterwards.
 */
@Suppress("ktlint:compose:modifier-missing-check") // Wraps the whole app; content brings its own layout.
@Composable
fun OnboardingGate(content: @Composable () -> Unit) {
    val viewModel = tesseraViewModel { OnboardingViewModel(it.settingsRepository, it.tileRepository) }
    val show by viewModel.showOnboarding.collectAsStateWithLifecycle()
    when (show) {
        // Both stores are read within a moment; the wallpaper shows until then.
        null -> Box(Modifier.fillMaxSize())
        true -> OnboardingScreen(onFinish = viewModel::finish)
        false -> content()
    }
}
