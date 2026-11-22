// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.photos

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.withContext
import me.ax4w.tessera.settings.LauncherSettings

/** How long photos are kept without a tile watching, so a tile re-appearing does not re-query. */
private const val STOP_TIMEOUT_MS = 5_000L

/** MediaStore changes within this window are handled by one re-query. */
private val CHANGE_DEBOUNCE = 2.seconds

/**
 * The device's photos for the slideshow: which permission is held, the folders to choose from, and
 * the shuffled photos of the chosen [PhotoSource].
 *
 * Everything is event-driven. [photos] queries the MediaStore only while a tile watches it, and
 * again only when the source, the permission or the MediaStore changes; nothing polls.
 *
 * @param context application context.
 * @param settings the launcher settings, for [LauncherSettings.photoSource].
 * @param scope scope in which the shared [photos] flow runs.
 * @param useRecentPhotos switches the saved source back to [PhotoSource.Recent]; called when the
 *   chosen folder is gone or empty.
 */
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class PhotoRepository(
    private val context: Context,
    settings: Flow<LauncherSettings>,
    scope: CoroutineScope,
    private val useRecentPhotos: suspend () -> Unit,
) {

    private val mediaStore = MediaStorePhotos(context)

    private val _access = MutableStateFlow(currentAccess())
    private val _promptSuppressed = MutableStateFlow(false)
    private val _permanentlyDenied = MutableStateFlow(false)

    /** How much of the photos may be read; call [refreshAccess] after the user may have changed it. */
    val access: StateFlow<PhotoAccess> = _access

    /**
     * Whether tiles should stop asking for photo access in this session, because the user was
     * asked and refused. Reset on the next process start.
     */
    val promptSuppressed: StateFlow<Boolean> = _promptSuppressed

    /**
     * Whether the system refused to show the permission prompt again in this session. Tiles keep
     * their prompt then, and tapping it explains how to grant access in the system settings
     * instead of asking again. Reset on the next process start, and when access is granted.
     */
    val permanentlyDenied: StateFlow<Boolean> = _permanentlyDenied

    /**
     * The slideshow's photo addresses for the chosen source, shuffled, at most [PHOTO_LIMIT]; empty
     * without access or photos. Shared by all tiles.
     */
    val photos: Flow<List<String>> = combine(
        settings.map { it.photoSource }.distinctUntilChanged(),
        access,
    ) { source, access -> source to access }
        .flatMapLatest { (source, access) ->
            if (access == PhotoAccess.None) {
                flowOf(emptyList())
            } else {
                mediaStore.changes()
                    .debounce(CHANGE_DEBOUNCE)
                    .onStart { emit(Unit) }
                    .map {
                        // The photos already fall back to the recent ones; the setting follows on the next emission.
                        forgetMissingFolder(source)
                        withContext(Dispatchers.IO) { selectPhotos(mediaStore, source) }
                    }
            }
        }
        .shareIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), replay = 1)

    /** Re-reads the granted permissions. A grant also lifts the suppression of the tile prompt. */
    fun refreshAccess() {
        val access = currentAccess()
        if (access != PhotoAccess.None) {
            _promptSuppressed.value = false
            _permanentlyDenied.value = false
        }
        _access.value = access
    }

    /**
     * Records the answer to a permission request. A plain refusal stops tiles from asking again this
     * session; a [permanentlyDenied] one keeps the tile prompt, which then leads to the settings.
     */
    fun onPermissionResult(permanentlyDenied: Boolean) {
        refreshAccess()
        if (_access.value != PhotoAccess.None) return
        if (permanentlyDenied) _permanentlyDenied.value = true else _promptSuppressed.value = true
    }

    /**
     * Switches the setting back to the recent photos if [source] is a folder that is gone or empty.
     * Does nothing without access, as the folder can't be seen then.
     */
    suspend fun forgetMissingFolder(source: PhotoSource) {
        if (source !is PhotoSource.Folder || access.value == PhotoAccess.None) return
        if (withContext(Dispatchers.IO) { chosenFolderIsGone(mediaStore, source) }) useRecentPhotos()
    }

    /** The device's photo folders with cover and count, newest first; empty without access. */
    suspend fun folders(): List<PhotoFolder> = withContext(Dispatchers.IO) {
        if (access.value == PhotoAccess.None) emptyList() else mediaStore.folders()
    }

    private fun currentAccess(): PhotoAccess = photoAccess(Build.VERSION.SDK_INT) {
        context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED
    }
}
