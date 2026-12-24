// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import me.ax4w.tessera.R
import me.ax4w.tessera.apps.AppEntry
import me.ax4w.tessera.apps.AppKey
import me.ax4w.tessera.apps.AppRepository
import me.ax4w.tessera.iconpacks.IconPackInfo
import me.ax4w.tessera.ui.components.AppIcon
import me.ax4w.tessera.ui.tesseraViewModel

/** Keeps the app whose icon is being picked across a rotation. */
private val AppKeySaver = listSaver<AppKey?, Any>(
    save = { key -> key?.let { listOf(it.packageName, it.className, it.userSerial) }.orEmpty() },
    restore = { saved ->
        saved.takeIf { it.size == 3 }?.let { (app, activity, user) -> AppKey(app as String, activity as String, user as Long) }
    },
)

/** State holder of the "App icons" page: the installed apps and icon packs, and what icons a pack has. */
class AppIconsViewModel(private val repository: AppRepository) : ViewModel() {

    /** Every app of the app list, hidden ones included. */
    val apps: StateFlow<List<AppEntry>> = repository.apps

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
 * The page for giving single apps another icon: every app with the icon it shows now. Tapping one opens
 * [AppIconPicker] with the icons of the installed packs. Without any pack there is nothing to pick from, and
 * the page says so.
 *
 * @param onBack returns to the Icon pack page.
 */
@Composable
internal fun AppIconsScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val viewModel = tesseraViewModel { AppIconsViewModel(it.appRepository) }
    val settingsViewModel = settingsViewModel()
    val apps by viewModel.apps.collectAsStateWithLifecycle()
    val installedPacks by viewModel.packs.collectAsStateWithLifecycle()
    val settings by settingsViewModel.settings.collectAsStateWithLifecycle()
    var picking by rememberSaveable(stateSaver = AppKeySaver) { mutableStateOf(null) }
    val packs = installedPacks.orEmpty()

    LazySettingsScaffold(title = stringResource(R.string.settings_app_icons), onBack = onBack, modifier = modifier) {
        when {
            installedPacks == null -> item { CenteredMessage { CircularProgressIndicator() } }
            packs.isEmpty() -> item { CenteredMessage { MessageText(R.string.iconpack_empty) } }
            else -> settingsRows(apps, key = { "${it.key.packageName}/${it.key.className}/${it.key.userSerial}" }) { app ->
                val picked = settings.appIcons[app.key]?.packPackage
                SettingsItem(
                    title = app.label,
                    // An icon from a pack that is gone isn't shown, so it isn't called picked either.
                    supportingText = if (packs.any { it.packageName == picked }) stringResource(R.string.app_icons_picked) else null,
                    onClick = { picking = app.key },
                    leading = { AppIcon(app.key, tint = MaterialTheme.colorScheme.primary) },
                )
            }
        }
    }

    val app = apps.firstOrNull { it.key == picking }
    if (app != null && packs.isNotEmpty()) {
        AppIconPicker(
            appName = app.label,
            packs = packs,
            selectedPack = settings.iconPack,
            chosen = settings.appIcons[app.key],
            loadNames = viewModel::iconNames,
            onPick = { settingsViewModel.setAppIcon(app.key, it) },
            onDismiss = { picking = null },
        )
    }
}
