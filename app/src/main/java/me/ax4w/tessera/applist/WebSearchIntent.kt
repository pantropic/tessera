// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import android.app.SearchManager
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.net.toUri
import me.ax4w.tessera.apps.DefaultHandlers

/**
 * The intent that searches the web for [query] in the default browser, as [webSearchRoute] decides.
 * Resolves the browser through the package manager, so call it off the main thread.
 */
internal fun webSearchIntent(packageManager: PackageManager, query: String): Intent {
    val handlers = DefaultHandlers(packageManager)
    val route = webSearchRoute(
        query = query,
        defaultBrowser = handlers.defaultPackage(DefaultHandlers.browserIntent()),
        webSearchHandlers = handlers.handlerPackages(Intent(Intent.ACTION_WEB_SEARCH)),
    )
    val intent = when (route) {
        is WebSearchRoute.Browser ->
            Intent(Intent.ACTION_WEB_SEARCH).setPackage(route.packageName).putExtra(SearchManager.QUERY, query.trim())
        is WebSearchRoute.Link -> Intent(Intent.ACTION_VIEW, route.url.toUri()).addCategory(Intent.CATEGORY_BROWSABLE)
    }
    return intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
