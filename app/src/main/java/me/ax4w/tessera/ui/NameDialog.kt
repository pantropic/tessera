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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import me.ax4w.tessera.R
import me.ax4w.tessera.apps.APP_NAME_MAX_LENGTH
import me.ax4w.tessera.tiles.FOLDER_NAME_MAX_LENGTH

/**
 * A dialog asking for a name: a folder's, when creating one (app list) or renaming it (start screen),
 * and an app's, when renaming it (app list card or tile options). The text starts as [initialName],
 * fully selected so typing replaces it, and the keyboard opens right away. The name is handed on as
 * typed; the callers' repository functions trim it and decide what a blank one means.
 *
 * @param title the dialog's headline.
 * @param confirmLabel text of the confirming button.
 * @param fieldLabel the text field's label.
 * @param hint a line below the field, such as what an empty name does; none if null.
 * @param maxLength the most characters the field takes.
 * @param onConfirm called with the typed name; the dialog does not close itself, so the caller can
 *   keep it open or not as it sees fit (callers dismiss).
 * @param onDismiss called when the dialog is cancelled or after the caller is done.
 */
@Composable
fun NameDialog(
    @StringRes title: Int,
    @StringRes confirmLabel: Int,
    initialName: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    @StringRes fieldLabel: Int = R.string.folder_dialog_name_label,
    hint: String? = null,
    maxLength: Int = FOLDER_NAME_MAX_LENGTH,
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
                onValueChange = { if (it.text.length <= maxLength) text = it },
                modifier = Modifier.focusRequester(focus),
                label = { Text(stringResource(fieldLabel)) },
                supportingText = hint?.let { { Text(it) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onConfirm(text.text) }),
            )
        },
        confirmButton = { TextButton(onClick = { onConfirm(text.text) }) { Text(stringResource(confirmLabel)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.folder_dialog_cancel)) } },
    )
}

/**
 * The [NameDialog] for naming an app, shared by the app list's card and the start screen's tile options.
 * It starts with the app's current [name] and says that an empty name brings back its own [originalName].
 *
 * @param onConfirm called with the typed name; see [me.ax4w.tessera.apps.AppNames.withName] for what a
 *   blank one does.
 */
@Composable
fun AppNameDialog(name: String, originalName: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    NameDialog(
        title = R.string.app_rename_title,
        confirmLabel = R.string.folder_dialog_save,
        initialName = name,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        fieldLabel = R.string.app_rename_field,
        hint = stringResource(R.string.app_rename_hint, originalName),
        maxLength = APP_NAME_MAX_LENGTH,
    )
}
