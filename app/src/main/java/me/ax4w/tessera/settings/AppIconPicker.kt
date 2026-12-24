// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import me.ax4w.tessera.R
import me.ax4w.tessera.applist.AppSearchField
import me.ax4w.tessera.iconpacks.IconPackInfo
import me.ax4w.tessera.iconpacks.PackIcon
import me.ax4w.tessera.iconpacks.PackIconNames
import me.ax4w.tessera.ui.components.FittedPackIcon

/** Space between the sheet's edges and its content. */
private val SHEET_PADDING = 24.dp

/** Space between the sheet's parts, and between the icons. */
private val SHEET_GAP = 8.dp

/** Smallest side of an icon's cell; as many as fit share a row. */
private val CELL_MIN_SIZE = 64.dp
private val CELL_PADDING = 10.dp
private val CELL_SHAPE = RoundedCornerShape(16.dp)
private val SELECTION_RING = 2.dp
private val CHECK_SIZE = 18.dp

/**
 * A bottom sheet for picking the icon of one app: all icons of an installed pack, drawn the way the app
 * would show them, with a search over their names. With several packs a chip for each switches between them;
 * it opens on the pack of the [chosen] icon, else the pack in use, else the first.
 *
 * Picking an icon, or going back to the default one, calls [onPick] and slides the sheet away, then [onDismiss].
 *
 * @param appName the app, for the title.
 * @param packs the installed packs, at least one.
 * @param selectedPack the pack chosen for all apps, if any.
 * @param chosen the icon picked for the app before, if any.
 * @param loadNames reads the names of a pack's icons.
 * @param onPick called with the picked icon; null goes back to the icon the app has without a choice.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppIconPicker(
    appName: String,
    packs: List<IconPackInfo>,
    selectedPack: String?,
    chosen: PackIcon?,
    loadNames: suspend (packPackage: String) -> List<String>,
    onPick: (PackIcon?) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    var pickedPack by rememberSaveable { mutableStateOf<String?>(null) }
    // Looked up among the installed ones each time, as a pack can be removed while the sheet is open.
    val pack = listOf(pickedPack, chosen?.packPackage, selectedPack)
        .firstNotNullOfOrNull { wanted -> packs.firstOrNull { it.packageName == wanted } } ?: packs.first()

    /** Hands [icon] on, then slides the sheet away and reports the dismissal. */
    fun pickAndClose(icon: PackIcon?) {
        onPick(icon)
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            if (!sheetState.isVisible) onDismiss()
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        // As tall as the screen allows whatever the search finds, so the sheet doesn't jump while typing.
        Column(Modifier.fillMaxHeight().imePadding()) {
            Text(
                text = stringResource(R.string.app_icons_picker_title, appName),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = SHEET_PADDING).semantics { heading() },
            )
            if (chosen != null) {
                TextButton(onClick = { pickAndClose(null) }, modifier = Modifier.padding(horizontal = SHEET_PADDING / 2)) {
                    Text(stringResource(R.string.app_icons_reset))
                }
            }
            if (packs.size > 1) PackChips(packs, selected = pack, onSelect = { pickedPack = it.packageName })
            val focusManager = LocalFocusManager.current
            AppSearchField(
                query = query,
                onQueryChange = { query = it },
                onClear = { query = "" },
                onGo = { focusManager.clearFocus() },
                modifier = Modifier.padding(horizontal = SHEET_PADDING, vertical = SHEET_GAP),
                hint = stringResource(R.string.app_icons_search_hint),
            )
            PackIconGrid(pack.packageName, query, chosen, loadNames, onPick = ::pickAndClose, modifier = Modifier.weight(1f))
        }
    }
}

/** One chip per pack in a row that scrolls sideways, the [selected] one checked. */
@Composable
private fun PackChips(packs: List<IconPackInfo>, selected: IconPackInfo, onSelect: (IconPackInfo) -> Unit) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()).selectableGroup().padding(horizontal = SHEET_PADDING),
        horizontalArrangement = Arrangement.spacedBy(SHEET_GAP),
    ) {
        for (pack in packs) {
            val isSelected = pack.packageName == selected.packageName
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(pack) },
                label = { Text(pack.label) },
                leadingIcon = if (isSelected) {
                    { Icon(painterResource(R.drawable.ic_tile_check), contentDescription = null, modifier = Modifier.size(CHECK_SIZE)) }
                } else {
                    null
                },
            )
        }
    }
}

/** The icons of the pack [packPackage] whose names match [query]; see [AppIconPicker] for the parameters. */
@Composable
private fun PackIconGrid(
    packPackage: String,
    query: String,
    chosen: PackIcon?,
    loadNames: suspend (String) -> List<String>,
    onPick: (PackIcon) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentLoadNames by rememberUpdatedState(loadNames)
    val names by produceState<List<String>?>(initialValue = null, packPackage) {
        value = null // The last pack's names would show this pack's icons under the wrong names.
        value = currentLoadNames(packPackage)
    }
    val found = remember(names, query) { names?.let { PackIconNames.search(it, query) } }
    when {
        found == null -> CenteredMessage(modifier) { CircularProgressIndicator() }
        found.isEmpty() -> CenteredMessage(modifier) { MessageText(R.string.app_icons_none_found) }
        else -> LazyVerticalGrid(
            columns = GridCells.Adaptive(CELL_MIN_SIZE),
            modifier = modifier.selectableGroup(),
            contentPadding = PaddingValues(horizontal = SHEET_PADDING, vertical = SHEET_GAP),
            horizontalArrangement = Arrangement.spacedBy(SHEET_GAP),
            verticalArrangement = Arrangement.spacedBy(SHEET_GAP),
        ) {
            items(found, key = { "$packPackage/$it" }) { name ->
                val icon = PackIcon(packPackage, name)
                IconOption(icon, selected = icon == chosen, onClick = { onPick(icon) })
            }
            // Keeps the last row clear of the navigation bar.
            item(key = "insets", span = { GridItemSpan(maxLineSpan) }) {
                Spacer(Modifier.windowInsetsPadding(WindowInsets.navigationBars))
            }
        }
    }
}

/** One [icon] to pick, with a ring and a check mark when [selected]. Announced by its name as a radio button. */
@Composable
private fun IconOption(icon: PackIcon, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val label = PackIconNames.spoken(icon.drawable)
    Box(
        Modifier
            .aspectRatio(1f)
            .clip(CELL_SHAPE)
            .background(colors.surfaceContainerHighest)
            .then(if (selected) Modifier.border(SELECTION_RING, colors.primary, CELL_SHAPE) else Modifier)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = label },
    ) {
        FittedPackIcon(icon, tint = colors.primary, modifier = Modifier.fillMaxSize().padding(CELL_PADDING))
        if (selected) {
            Icon(
                painter = painterResource(R.drawable.ic_tile_check),
                contentDescription = null,
                tint = colors.onPrimary,
                modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp).size(CHECK_SIZE).background(colors.primary, CircleShape),
            )
        }
    }
}
