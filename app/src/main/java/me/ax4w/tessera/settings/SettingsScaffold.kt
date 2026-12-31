// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MediumTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.ax4w.tessera.R

/** Space beside and below a page's content. */
private val PAGE_PADDING = 16.dp

/**
 * Frame shared by every settings page: an edge-to-edge scaffold with a large, collapsing top
 * bar and a scrollable column of content that respects the system bar insets.
 *
 * @param title text of the top bar.
 * @param onBack called when the back arrow is tapped.
 * @param scrollState the body's scroll position; pass one to scroll it from outside.
 * @param snackbarHost where messages appear, for pages that report the result of an action.
 * @param actions icon buttons at the end of the top bar, such as an info button.
 * @param content the page body, usually a few [SettingsSection]s.
 */
@Composable
fun SettingsScaffold(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
    snackbarHost: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current
    SettingsFrame(title, onBack, modifier, snackbarHost, actions) { innerPadding ->
        // The bottom inset is applied inside the scroll area so content scrolls behind the
        // navigation bar instead of being clipped above it.
        Column(
            modifier = Modifier
                .padding(
                    start = innerPadding.calculateStartPadding(layoutDirection),
                    top = innerPadding.calculateTopPadding(),
                    end = innerPadding.calculateEndPadding(layoutDirection),
                )
                .verticalScroll(scrollState)
                .padding(horizontal = PAGE_PADDING),
        ) {
            content()
            Spacer(Modifier.height(innerPadding.calculateBottomPadding() + PAGE_PADDING))
        }
    }
}

/**
 * A settings page like [SettingsScaffold] whose body is a lazy list, for pages with a row per app.
 *
 * @param title text of the top bar.
 * @param onBack called when the back arrow is tapped.
 * @param content the list's items.
 */
@Composable
fun LazySettingsScaffold(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    content: LazyListScope.() -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current
    SettingsFrame(title, onBack, modifier) { innerPadding ->
        LazyColumn(
            modifier = Modifier.padding(top = innerPadding.calculateTopPadding()),
            contentPadding = PaddingValues(
                start = innerPadding.calculateStartPadding(layoutDirection) + PAGE_PADDING,
                end = innerPadding.calculateEndPadding(layoutDirection) + PAGE_PADDING,
                bottom = innerPadding.calculateBottomPadding() + PAGE_PADDING,
            ),
            content = content,
        )
    }
}

/** The scaffold and top bar of [SettingsScaffold] and [LazySettingsScaffold], around a scrolling [body]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsFrame(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHost: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    body: @Composable (PaddingValues) -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        snackbarHost = snackbarHost,
        topBar = {
            MediumTopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_settings_arrow_back), stringResource(R.string.settings_back))
                    }
                },
                actions = actions,
                scrollBehavior = scrollBehavior,
            )
        },
        content = body,
    )
}
