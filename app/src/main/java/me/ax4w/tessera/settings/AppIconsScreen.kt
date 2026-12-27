// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import java.text.Collator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import me.ax4w.tessera.R
import me.ax4w.tessera.applist.AppSearchField
import me.ax4w.tessera.apps.AppRepository
import me.ax4w.tessera.iconpacks.IconPackInfo
import me.ax4w.tessera.tiles.TileRepository
import me.ax4w.tessera.tiles.lookUpShortcuts
import me.ax4w.tessera.ui.components.AppIcon
import me.ax4w.tessera.ui.tesseraViewModel

/** State holder of the "App icons" page: what can get an icon, the installed icon packs, and what icons a pack has. */
class AppIconsViewModel(private val repository: AppRepository, tiles: TileRepository) : ViewModel() {

    /** The pinned shortcuts that can be launched, with their current names. */
    private val shortcuts = tiles.tiles.lookUpShortcuts(repository.shortcutRevision) { repository.shortcuts.resolve(it) }

    /**
     * Every app of the app list, hidden ones included, and every pinned shortcut (web apps are often such
     * shortcuts, which the app list doesn't have), sorted together by name.
     */
    val targets: StateFlow<List<IconTarget>> = combine(repository.apps, shortcuts) { apps, shortcuts ->
        val appTargets = apps.map { app -> IconTarget(app.key, app.label, app.originalLabel.takeIf { app.isRenamed }) }
        IconTarget.listOf(appTargets, shortcuts, Collator.getInstance())
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    /** The installed icon packs, read again whenever an app is installed or removed; null while they are being read. */
    val packs: StateFlow<List<IconPackInfo>?> = repository.apps
        .map { repository.iconPacks.installed() }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** The names of all icons in the pack [packPackage]. */
    suspend fun iconNames(packPackage: String): List<String> =
        withContext(Dispatchers.IO) { repository.iconPacks.iconNames(packPackage) }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

/**
 * The page for giving single apps another icon: every app and pinned shortcut with the icon it shows now. Tapping one opens
 * [AppIconPicker] with the icons of the installed packs. Without any pack there is nothing to pick from, and
 * the page says so. A search field on top finds apps the way the app list does.
 *
 * @param onBack returns to the Icon pack page.
 */
@Composable
internal fun AppIconsScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val viewModel = tesseraViewModel { AppIconsViewModel(it.appRepository, it.tileRepository) }
    val settingsViewModel = settingsViewModel()
    val targets by viewModel.targets.collectAsStateWithLifecycle()
    val installedPacks by viewModel.packs.collectAsStateWithLifecycle()
    val settings by settingsViewModel.settings.collectAsStateWithLifecycle()
    var picking by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    BackHandler(enabled = query.isNotBlank()) { query = "" }
    val packs = installedPacks.orEmpty()
    val found = remember(targets, query) { IconTarget.search(targets, query) }
    val focusManager = LocalFocusManager.current

    /** Opens the icon picker for [target]; the keyboard must not come back once the picker closes. */
    fun pickFor(target: IconTarget) {
        focusManager.clearFocus()
        picking = target.id
    }

    LazySettingsScaffold(title = stringResource(R.string.settings_app_icons), onBack = onBack, modifier = modifier.imePadding()) {
        when {
            installedPacks == null -> item { CenteredMessage { CircularProgressIndicator() } }
            packs.isEmpty() -> item { CenteredMessage { MessageText(R.string.iconpack_empty) } }
            else -> {
                item(key = "search") {
                    AppSearchField(
                        query = query,
                        onQueryChange = { query = it },
                        onClear = { query = "" },
                        onGo = { if (query.isNotBlank()) found.firstOrNull()?.let(::pickFor) },
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
                if (found.isEmpty() && query.isNotBlank()) {
                    item(key = "empty") { CenteredMessage { MessageText(R.string.applist_no_results) } }
                }
                settingsRows(found, key = { it.id }) { target ->
                    val picked = settings.appIcons[target.key]?.packPackage
                    SettingsItem(
                        title = target.label,
                        // An icon from a pack that is gone isn't shown, so it isn't called picked either.
                        supportingText = if (packs.any { it.packageName == picked }) stringResource(R.string.app_icons_picked) else null,
                        onClick = { pickFor(target) },
                        leading = { AppIcon(target.key, tint = MaterialTheme.colorScheme.primary) },
                    )
                }
            }
        }
    }

    val target = targets.firstOrNull { it.id == picking }
    if (target != null && packs.isNotEmpty()) {
        AppIconPicker(
            appName = target.label,
            packs = packs,
            selectedPack = settings.iconPack,
            chosen = settings.appIcons[target.key],
            loadNames = viewModel::iconNames,
            onPick = { settingsViewModel.setAppIcon(target.key, it) },
            onDismiss = { picking = null },
        )
    }
}
