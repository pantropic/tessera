// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.RadioButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import me.ax4w.tessera.R
import me.ax4w.tessera.apps.AppEntry
import me.ax4w.tessera.apps.AppRepository
import me.ax4w.tessera.iconpacks.IconPackInfo
import me.ax4w.tessera.ui.tesseraViewModel

/** Side of the pack's own icon and of each sample icon, in dp (also the size they are decoded at). */
private val PACK_ICON_SIZE = 40.dp
private val SAMPLE_ICON_SIZE = 36.dp

/** Number of sample icons shown under a pack's name. */
private const val SAMPLE_COUNT = 4

/**
 * An icon pack in the picker.
 *
 * @property info the pack.
 * @property icon the pack app's own icon, if it could be loaded.
 * @property samples the pack's icons for a few of the installed apps, in the pack's own colors.
 */
data class IconPackChoice(val info: IconPackInfo, val icon: ImageBitmap?, val samples: List<ImageBitmap>)

/**
 * State holder of the icon pack picker: lists the installed packs with previews, and again
 * whenever the app catalog changes (a pack was installed, updated or removed).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class IconPackViewModel(private val apps: AppRepository) : ViewModel() {

    /** The installed packs; null while they are being read. */
    val packs: StateFlow<List<IconPackChoice>?> = apps.apps
        .mapLatest { load(it) }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** Reads every pack's icon and sample icons for the first of [installed] apps it covers. */
    private fun load(installed: List<AppEntry>): List<IconPackChoice> {
        val packs = apps.iconPacks
        return packs.installed().map { info ->
            val samples = installed.asSequence()
                .mapNotNull { packs.drawable(info.packageName, it.key.component) }
                .take(SAMPLE_COUNT)
                .map { it.toBitmap(PREVIEW_PX, PREVIEW_PX).asImageBitmap() }
                .toList()
            IconPackChoice(info, packs.appIcon(info.packageName)?.toBitmap(PREVIEW_PX, PREVIEW_PX)?.asImageBitmap(), samples)
        }
    }

    private companion object {
        const val PREVIEW_PX = 96
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

/**
 * The page for choosing the icon pack: "None" and every installed pack with its name, its own icon
 * and a few of its icons for apps on this device. Below them, once there is a pack, the way to icons for
 * single apps.
 *
 * @param onBack returns to the Icons page.
 * @param onChooseAppIcons opens the list of apps to pick single icons for.
 */
@Composable
fun IconPackScreen(onBack: () -> Unit, onChooseAppIcons: () -> Unit, modifier: Modifier = Modifier) {
    val picker = tesseraViewModel { IconPackViewModel(it.appRepository) }
    val settings = settingsViewModel()
    val packs by picker.packs.collectAsStateWithLifecycle()
    val selected by settings.settings.collectAsStateWithLifecycle()

    SettingsScaffold(title = stringResource(R.string.iconpack_title), onBack = onBack, modifier = modifier) {
        SettingsSection(null) {
            IconPackRow(
                title = stringResource(R.string.iconpack_none),
                supportingText = stringResource(R.string.iconpack_none_summary),
                selected = selected.iconPack == null,
                onSelect = { settings.setIconPack(null) },
            )
            packs?.forEach { pack ->
                IconPackRow(
                    title = pack.info.label,
                    selected = selected.iconPack == pack.info.packageName,
                    onSelect = { settings.setIconPack(pack.info.packageName) },
                    icon = pack.icon,
                    samples = pack.samples,
                )
            }
        }
        when {
            packs == null -> CenteredMessage { CircularProgressIndicator() }
            packs.isNullOrEmpty() -> CenteredMessage { MessageText(R.string.iconpack_empty) }
            else -> SettingsSection(title = null, modifier = Modifier.padding(top = 16.dp)) {
                NavigationSettingItem(
                    title = stringResource(R.string.settings_app_icons),
                    supportingText = stringResource(R.string.settings_app_icons_summary),
                    onClick = onChooseAppIcons,
                )
            }
        }
    }
}

/** A selectable row of the picker; a pack shows its [icon] and, below its name, its [samples]. */
@Composable
private fun IconPackRow(
    title: String,
    selected: Boolean,
    onSelect: () -> Unit,
    supportingText: String? = null,
    icon: ImageBitmap? = null,
    samples: List<ImageBitmap> = emptyList(),
) {
    SettingsItem(
        title = title,
        supportingText = supportingText,
        modifier = Modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onSelect),
        leading = icon?.let { { Image(it, contentDescription = null, modifier = Modifier.size(PACK_ICON_SIZE)) } },
        trailing = { RadioButton(selected = selected, onClick = null) },
        belowContent = samples.takeIf { it.isNotEmpty() }?.let {
            {
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    it.forEach { sample -> Image(sample, contentDescription = null, modifier = Modifier.size(SAMPLE_ICON_SIZE)) }
                }
            }
        },
    )
}
