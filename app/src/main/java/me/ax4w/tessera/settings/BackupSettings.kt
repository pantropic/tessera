// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import me.ax4w.tessera.R
import me.ax4w.tessera.backup.BackupOutcome
import me.ax4w.tessera.backup.BackupRepository
import me.ax4w.tessera.backup.backupFileName
import me.ax4w.tessera.ui.tesseraViewModel

/**
 * State holder of the Backup page: runs a save or restore in the view model's scope, so it
 * finishes even if the screen is rotated meanwhile, and holds its outcome until it was shown.
 */
class BackupViewModel(private val repository: BackupRepository) : ViewModel() {

    private val _outcome = MutableStateFlow<BackupOutcome?>(null)

    /** How the last save or restore ended, until [outcomeShown] is called; null if nothing is waiting. */
    val outcome: StateFlow<BackupOutcome?> = _outcome

    /** Saves the layout and settings to [uri], recording [appVersion] in the file. */
    fun save(uri: Uri, appVersion: String) {
        viewModelScope.launch { _outcome.value = repository.save(uri, appVersion) }
    }

    /** Replaces the layout and settings with the backup at [uri]. */
    fun restore(uri: Uri) {
        viewModelScope.launch { _outcome.value = repository.restore(uri) }
    }

    /** Clears the outcome once the user has been told. */
    fun outcomeShown() {
        _outcome.value = null
    }
}

/**
 * The Backup page: save the layout and settings to a file and restore them from one. Both go
 * through the system file picker, so Tessera needs no storage permission and the user decides
 * where the file lives. Restoring asks first, since it replaces everything.
 *
 * @param onBack called when the back arrow is tapped.
 */
@Composable
internal fun BackupSettingsScreen(onBack: () -> Unit) {
    val viewModel = tesseraViewModel { BackupViewModel(it.backupRepository) }
    val context = LocalContext.current
    val versionName = remember(context) { context.versionName() }
    val snackbar = remember { SnackbarHostState() }
    val outcome by viewModel.outcome.collectAsStateWithLifecycle()
    var pendingRestore by rememberSaveable { mutableStateOf<Uri?>(null) }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BACKUP_MIME_TYPE)) { uri ->
        uri?.let { viewModel.save(it, versionName) }
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        pendingRestore = uri
    }

    outcome?.let { result ->
        val message = stringResource(result.messageRes())
        LaunchedEffect(result) {
            snackbar.showSnackbar(message)
            viewModel.outcomeShown()
        }
    }

    SettingsScaffold(
        title = stringResource(SettingsPage.Backup.titleRes()),
        onBack = onBack,
        snackbarHost = { SnackbarHost(snackbar) },
    ) {
        SettingsSection(title = null) {
            SettingsItem(
                title = stringResource(R.string.backup_save),
                supportingText = stringResource(R.string.backup_save_summary),
                onClick = { saveLauncher.launch(backupFileName(LocalDate.now())) },
            )
            SettingsItem(
                title = stringResource(R.string.backup_restore),
                supportingText = stringResource(R.string.backup_restore_summary),
                onClick = { restoreLauncher.launch(RESTORE_MIME_TYPES) },
            )
        }
    }

    pendingRestore?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text(stringResource(R.string.backup_restore_confirm_title)) },
            text = { Text(stringResource(R.string.backup_restore_confirm_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingRestore = null
                        viewModel.restore(uri)
                    },
                ) { Text(stringResource(R.string.backup_restore_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestore = null }) { Text(stringResource(R.string.backup_cancel)) }
            },
        )
    }
}

/** The text shown for how a save or restore ended. */
@StringRes
private fun BackupOutcome.messageRes(): Int = when (this) {
    BackupOutcome.Saved -> R.string.backup_saved
    BackupOutcome.SaveFailed -> R.string.backup_save_failed
    BackupOutcome.Restored -> R.string.backup_restored
    BackupOutcome.NotABackup -> R.string.backup_not_a_backup
    BackupOutcome.TooNew -> R.string.backup_too_new
    BackupOutcome.RestoreFailed -> R.string.backup_restore_failed
}

/** The type of the backup file when saving. */
private const val BACKUP_MIME_TYPE = "application/json"

/**
 * The types offered when restoring. Some file managers label a `.json` file as plain text or a
 * generic binary, so those are accepted too; a file that is not a backup is rejected after reading.
 */
private val RESTORE_MIME_TYPES = arrayOf(BACKUP_MIME_TYPE, "text/plain", "application/octet-stream")
