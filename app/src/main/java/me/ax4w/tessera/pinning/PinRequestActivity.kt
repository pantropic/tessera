// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.pinning

import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.LauncherApps.PinItemRequest
import android.graphics.drawable.Drawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.ax4w.tessera.R
import me.ax4w.tessera.TesseraApp
import me.ax4w.tessera.ui.theme.TesseraTheme
import me.ax4w.tessera.widgets.WidgetHost

/**
 * Answers the system's "Add to home screen" requests: a pinned shortcut
 * ([LauncherApps.ACTION_CONFIRM_PIN_SHORTCUT]) or widget ([LauncherApps.ACTION_CONFIRM_PIN_APPWIDGET]).
 *
 * It shows a short confirmation in a dialog over a translucent window and, on "Add", hands the
 * request to the [PinRequestHandler]. It finishes without doing anything if the request is gone
 * (no longer valid) or Tessera is not the default home app, which the platform requires before it
 * lets a launcher accept anything. A widget with a configuration screen keeps the activity alive
 * until the screen returns.
 */
class PinRequestActivity : ComponentActivity() {

    private val container get() = (application as TesseraApp).container

    private lateinit var handler: PinRequestHandler

    /** A widget that was added and now waits for its configuration screen, or null. */
    private var configuring: PinnedWidget? = null

    /** Reads the request and shows the confirmation, or finishes if there is nothing to confirm. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val launcherApps = getSystemService(LauncherApps::class.java)
        val request = launcherApps.getPinItemRequest(intent)
        if (request == null || !request.isValid || !launcherApps.hasShortcutHostPermission()) {
            finish()
            return
        }
        handler = PinRequestHandler(applicationContext, container.tileRepository, container.widgetHost)
        lifecycleScope.launch {
            val item = withContext(Dispatchers.IO) { describe(launcherApps, request) }
            if (item == null) {
                finish()
            } else {
                setContent { TesseraTheme { Confirmation(item, request) } }
            }
        }
    }

    /** What the confirmation shows for [request]; null if the platform gave neither a shortcut nor a widget. */
    private fun describe(launcherApps: LauncherApps, request: PinItemRequest): PinItem? = when {
        request.requestType == PinItemRequest.REQUEST_TYPE_SHORTCUT -> request.shortcutInfo?.let { info ->
            PinItem(
                label = (info.shortLabel ?: info.longLabel ?: info.id).toString(),
                icon = launcherApps.getShortcutIconDrawable(info, resources.displayMetrics.densityDpi)?.toDialogIcon(),
                isWidget = false,
            )
        }
        else -> request.getAppWidgetProviderInfo(this)?.let { info ->
            PinItem(
                label = info.loadLabel(packageManager),
                icon = (info.loadPreviewImage(this, 0) ?: info.loadIcon(this, 0))?.toDialogIcon(),
                isWidget = true,
            )
        }
    }

    /** Renders this drawable small enough for the dialog, keeping its proportions. */
    private fun Drawable.toDialogIcon(): ImageBitmap {
        val (width, height) = fitWithin(intrinsicWidth, intrinsicHeight, maxSide = MAX_ICON_PX)
        return toBitmap(width, height).asImageBitmap()
    }

    /** The confirmation dialog for [item]; "Add" accepts [request], everything else finishes. */
    @Composable
    private fun Confirmation(item: PinItem, request: PinItemRequest) {
        var adding by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = ::finish,
            icon = item.icon?.let { icon ->
                {
                    // The title names the item, so the picture adds nothing for a screen reader.
                    Image(icon, contentDescription = null, modifier = Modifier.size(ICON_DP.dp), contentScale = ContentScale.Fit)
                }
            },
            title = {
                Text(
                    stringResource(if (item.isWidget) R.string.pin_widget_title else R.string.pin_shortcut_title, item.label),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !adding,
                    onClick = {
                        adding = true
                        accept(request, item.isWidget)
                    },
                ) {
                    Text(stringResource(R.string.pin_add))
                }
            },
            dismissButton = { TextButton(onClick = ::finish) { Text(stringResource(R.string.pin_cancel)) } },
        )
    }

    /** Accepts [request]; a widget with a configuration screen finishes only after the screen did. */
    private fun accept(request: PinItemRequest, isWidget: Boolean) {
        lifecycleScope.launch {
            if (!isWidget) {
                handler.addShortcut(request)
            } else {
                val widget = handler.addWidget(request)
                if (widget != null && handler.needsConfiguration(widget)) {
                    configuring = widget
                    if (handler.configure(this@PinRequestActivity, widget)) return@launch
                    handler.onConfigured(widget, RESULT_CANCELED)
                }
            }
            finish()
        }
    }

    /** Receives the result of the widget's configuration screen (see [WidgetHost.startConfiguration]). */
    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        val widget = configuring
        if (requestCode == WidgetHost.REQUEST_CONFIGURE && widget != null) {
            configuring = null
            lifecycleScope.launch {
                handler.onConfigured(widget, resultCode)
                finish()
            }
        } else {
            super.onActivityResult(requestCode, resultCode, data)
        }
    }

    private companion object {
        /** Side of the icon in the dialog. */
        const val ICON_DP = 56

        /** Largest side of the rendered icon; widget previews can be far bigger than the dialog shows. */
        const val MAX_ICON_PX = 384
    }
}

/**
 * What a pin confirmation shows.
 *
 * @property label the shortcut's or widget's name.
 * @property icon its icon or widget preview, or null if there is none.
 * @property isWidget whether the request is for a widget (else a shortcut), which picks the wording.
 */
private class PinItem(val label: String, val icon: ImageBitmap?, val isWidget: Boolean)
