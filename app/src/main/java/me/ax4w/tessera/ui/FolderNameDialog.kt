// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import me.ax4w.tessera.R
import me.ax4w.tessera.tiles.FOLDER_NAME_MAX_LENGTH

/**
 * A dialog asking for a folder's name, shared by creating a folder (app list) and renaming one
 * (start screen). The text starts as [initialName], fully selected so typing replaces it, and the
 * keyboard opens right away. The name is handed on as typed; the callers' repository functions trim
 * it and fall back to a sensible name when it is blank (see `sanitizeFolderName`).
 *
 * @param title the dialog's headline.
 * @param confirmLabel text of the confirming button.
 * @param onConfirm called with the typed name; the dialog does not close itself, so the caller can
 *   keep it open or not as it sees fit (callers dismiss).
 * @param onDismiss called when the dialog is cancelled or after the caller is done.
 */
@Composable
fun FolderNameDialog(
    @StringRes title: Int,
    @StringRes confirmLabel: Int,
    initialName: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf(TextFieldValue(initialName, selection = TextRange(0, initialName.length))) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { if (it.text.length <= FOLDER_NAME_MAX_LENGTH) text = it },
                modifier = Modifier.focusRequester(focus),
                label = { Text(stringResource(R.string.folder_dialog_name_label)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onConfirm(text.text) }),
            )
        },
        confirmButton = { TextButton(onClick = { onConfirm(text.text) }) { Text(stringResource(confirmLabel)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.folder_dialog_cancel)) } },
    )
}
