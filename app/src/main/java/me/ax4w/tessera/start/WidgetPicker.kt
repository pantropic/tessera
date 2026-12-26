// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.view.View
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.ax4w.tessera.R
import me.ax4w.tessera.widgets.GridDp
import me.ax4w.tessera.widgets.WidgetAppGroup
import me.ax4w.tessera.widgets.WidgetProviderEntry
import me.ax4w.tessera.widgets.defaultWidgetSize

/** Size of the box a widget preview is drawn in. */
private val PREVIEW_WIDTH = 112.dp
private val PREVIEW_HEIGHT = 72.dp

/** Size of an app's icon in its header. */
private val GROUP_ICON_SIZE = 28.dp

/** Space around and between the parts of the picker. */
private val PICKER_PADDING = 16.dp

/**
 * A modal bottom sheet listing every widget that can be put into a slot, grouped under the app
 * that offers it (app icon and name as header). Each widget shows a preview, its name and its
 * default size on the grid (columns by rows). Picking one calls [onPick]; the sheet closes through
 * [onDismiss].
 *
 * @param groups the widgets by app; null while they are loading.
 * @param grid the grid's cell size, from which each widget's default size is worked out.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WidgetPicker(
    groups: List<WidgetAppGroup>?,
    grid: GridDp,
    onPick: (WidgetProviderEntry) -> Unit,
    onDismiss: () -> Unit,
) {
    // The list is long: fully open or closed, no half-open state that would hide most of it.
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Text(
            text = stringResource(R.string.widget_picker_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = PICKER_PADDING).semantics { heading() },
        )
        when {
            groups == null -> PickerMessage(R.string.widget_picker_loading)
            groups.isEmpty() -> PickerMessage(R.string.widget_picker_empty)
            else -> LazyColumn(contentPadding = PaddingValues(vertical = PICKER_PADDING)) {
                for (group in groups) {
                    item(key = "app-${group.widgets.first().provider.packageName}-${group.widgets.first().provider.userSerial}") {
                        GroupHeader(group)
                    }
                    items(group.widgets, key = { it.provider.toString() }) { entry ->
                        WidgetEntryRow(entry, group.icon, grid, onClick = { onPick(entry) })
                    }
                }
            }
        }
    }
}

/** A line of secondary text standing in for the list while it loads or when it is empty. */
@Composable
private fun PickerMessage(text: Int) {
    Text(
        text = stringResource(text),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(PICKER_PADDING),
    )
}

/** The header of one app's widgets: its icon and name. */
@Composable
private fun GroupHeader(group: WidgetAppGroup) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = PICKER_PADDING, vertical = 8.dp)
            .semantics { heading() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        group.icon?.let { Image(it, contentDescription = null, modifier = Modifier.size(GROUP_ICON_SIZE)) }
        Text(
            text = group.appLabel,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** One widget: preview on the left, name and default size beside it. */
@Composable
private fun WidgetEntryRow(entry: WidgetProviderEntry, appIcon: ImageBitmap?, grid: GridDp, onClick: () -> Unit) {
    val size = defaultWidgetSize(entry.limits, grid)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = PICKER_PADDING, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PICKER_PADDING),
    ) {
        WidgetPreview(entry, appIcon)
        Column {
            Text(text = entry.label, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                text = stringResource(R.string.widget_default_size, size.columnsFor(grid.columns), size.rows),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * The preview of [entry] in a fixed box: the provider's preview layout (Android 12) when it can be
 * inflated, else its preview image, else [appIcon]. The image loads off the main thread.
 */
@Composable
private fun WidgetPreview(entry: WidgetProviderEntry, appIcon: ImageBitmap?) {
    val context = LocalContext.current
    val layoutPreview = remember(entry.provider) { inflatePreviewLayout(context, entry.info) }
    val image by produceState<ImageBitmap?>(null, entry.provider) {
        if (layoutPreview == null) {
            value = withContext(Dispatchers.IO) {
                runCatching { entry.info.loadPreviewImage(context, 0)?.toBitmap()?.asImageBitmap() }.getOrNull()
            }
        }
    }
    Box(
        modifier = Modifier
            .size(PREVIEW_WIDTH, PREVIEW_HEIGHT)
            .clearAndSetSemantics {}
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        if (layoutPreview != null) {
            AndroidView(factory = { layoutPreview }, modifier = Modifier.fillMaxSize())
        } else {
            val shown = image ?: appIcon
            if (shown != null) {
                val isIcon = image == null
                Image(
                    bitmap = shown,
                    contentDescription = null,
                    modifier = if (isIcon) Modifier.size(GROUP_ICON_SIZE * 1.5f) else Modifier.fillMaxSize().padding(4.dp),
                    contentScale = ContentScale.Fit,
                )
            }
        }
    }
}

/**
 * Inflates the provider's `previewLayout` the way the widget host would, or
 * returns null if it has none or cannot be inflated here (e.g. for another profile).
 */
private fun inflatePreviewLayout(context: Context, info: AppWidgetProviderInfo): View? {
    if (info.previewLayout == 0) return null
    return runCatching {
        RemoteViews(info.provider.packageName, info.previewLayout).apply(context, FrameLayout(context))
    }.getOrNull()
}
