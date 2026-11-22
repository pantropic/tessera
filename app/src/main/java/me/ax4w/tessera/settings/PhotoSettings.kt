// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil3.compose.AsyncImage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import me.ax4w.tessera.R
import me.ax4w.tessera.photos.PhotoAccess
import me.ax4w.tessera.photos.PhotoFolder
import me.ax4w.tessera.photos.PhotoRepository
import me.ax4w.tessera.photos.PhotoSource
import me.ax4w.tessera.photos.photoPermissions
import me.ax4w.tessera.ui.appContainer
import me.ax4w.tessera.ui.tesseraViewModel

/** The two kinds of [PhotoSource], as the segments of the "Photo source" choice. */
private enum class PhotoSourceKind { Recent, Folder }

/** The kind of this source. */
private val PhotoSource.kind: PhotoSourceKind
    get() = if (this is PhotoSource.Folder) PhotoSourceKind.Folder else PhotoSourceKind.Recent

/** Side of a folder's cover thumbnail in the picker. */
private val CoverSize = 56.dp

/**
 * The "Photo source" row under the Photo slideshow switch: a choice between the recent photos and a
 * folder, with the chosen folder's name in the summary. Picking "Choose a folder" first asks for
 * photo access if it is missing, and opens the folder picker once it is there.
 *
 * @param source the saved choice.
 * @param onUseRecent saves "Recent photos".
 * @param onChooseFolder opens the folder picker page.
 */
@Composable
fun PhotoSourceSettingItem(
    source: PhotoSource,
    onUseRecent: () -> Unit,
    onChooseFolder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val photos = appContainer().photoRepository
    val access by photos.access.collectAsStateWithLifecycle()
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        photos.onPermissionResult()
        if (photos.access.value != PhotoAccess.None) onChooseFolder()
    }
    SingleChoiceSettingItem(
        title = stringResource(R.string.photos_source_title),
        options = PhotoSourceKind.entries,
        selected = source.kind,
        onSelect = { kind ->
            when {
                kind == PhotoSourceKind.Recent -> onUseRecent()
                access != PhotoAccess.None -> onChooseFolder()
                else -> permissionLauncher.launch(photoPermissions(Build.VERSION.SDK_INT))
            }
        },
        label = { stringResource(if (it == PhotoSourceKind.Recent) R.string.photos_source_recent else R.string.photos_source_folder) },
        modifier = modifier,
        supportingText = when (source) {
            PhotoSource.Recent -> stringResource(R.string.photos_source_summary_recent)
            is PhotoSource.Folder -> stringResource(R.string.photos_source_summary_folder, source.name)
        },
    )
}

/** What the folder picker shows. */
sealed interface PhotoFolderState {

    /** Folders are being read. */
    data object Loading : PhotoFolderState

    /** Photo access is missing, so no folders can be listed. */
    data object NeedsAccess : PhotoFolderState

    /** Access is there but the device has no photos. */
    data object Empty : PhotoFolderState

    /** The device's photo folders, newest first. */
    data class Folders(val folders: List<PhotoFolder>) : PhotoFolderState
}

/**
 * State holder of the folder picker: lists the folders again whenever the photo access changes.
 *
 * @param photos where the folders come from.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PhotoFolderViewModel(private val photos: PhotoRepository) : ViewModel() {

    /** The picker's content. */
    val state: StateFlow<PhotoFolderState> = photos.access
        .flatMapLatest { access ->
            if (access == PhotoAccess.None) {
                flowOf<PhotoFolderState>(PhotoFolderState.NeedsAccess)
            } else {
                flow<PhotoFolderState> {
                    emit(PhotoFolderState.Loading)
                    val folders = photos.folders()
                    emit(if (folders.isEmpty()) PhotoFolderState.Empty else PhotoFolderState.Folders(folders))
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), PhotoFolderState.Loading)

    /** Asks the repository to re-read the permissions after a request. */
    fun onPermissionResult() = photos.onPermissionResult()

    private companion object {
        /** Keeps the listing across configuration changes. */
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

/**
 * The page for choosing the slideshow's folder: every photo folder of the device with its newest
 * photo as a thumbnail and its photo count. Tapping a folder saves it as the photo source and
 * returns to the main settings. Without photo access it offers to ask for it.
 *
 * @param onBack called when the back arrow is tapped.
 * @param onPicked called after a folder was saved.
 */
@Composable
fun PhotoFolderScreen(onBack: () -> Unit, onPicked: () -> Unit) {
    val picker = tesseraViewModel { PhotoFolderViewModel(it.photoRepository) }
    val settings = tesseraViewModel { SettingsViewModel(it.settingsRepository, it.weatherRepository) }
    val state by picker.state.collectAsStateWithLifecycle()
    val current by settings.settings.collectAsStateWithLifecycle()
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        picker.onPermissionResult()
    }

    SettingsScaffold(title = stringResource(R.string.photos_folders_title), onBack = onBack) {
        when (val shown = state) {
            PhotoFolderState.Loading -> CenteredMessage { CircularProgressIndicator() }
            PhotoFolderState.Empty -> CenteredMessage { MessageText(R.string.photos_folders_empty) }
            PhotoFolderState.NeedsAccess -> CenteredMessage {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    MessageText(R.string.photos_folders_needs_access)
                    Button(
                        onClick = { permissionLauncher.launch(photoPermissions(Build.VERSION.SDK_INT)) },
                        modifier = Modifier.padding(top = 16.dp),
                    ) { Text(stringResource(R.string.photos_folders_allow)) }
                }
            }
            is PhotoFolderState.Folders -> SettingsSection(title = null, modifier = Modifier.padding(top = 8.dp)) {
                shown.folders.forEach { folder ->
                    PhotoFolderItem(
                        folder = folder,
                        selected = (current.photoSource as? PhotoSource.Folder)?.bucketId == folder.bucketId,
                        onClick = {
                            settings.setPhotoSource(folder.toSource())
                            onPicked()
                        },
                    )
                }
            }
        }
    }
}

/** One folder of the picker: cover thumbnail, name, photo count, and a check if it is the chosen one. */
@Composable
private fun PhotoFolderItem(folder: PhotoFolder, selected: Boolean, onClick: () -> Unit) {
    SettingsItem(
        title = folder.name,
        supportingText = pluralStringResource(R.plurals.photos_folder_count, folder.count, folder.count),
        onClick = onClick,
        leading = {
            AsyncImage(
                model = folder.cover,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(CoverSize).clip(RoundedCornerShape(12.dp)),
            )
        },
        trailing = if (selected) {
            { Icon(painterResource(R.drawable.ic_tile_check), contentDescription = null) }
        } else {
            null
        },
    )
}
