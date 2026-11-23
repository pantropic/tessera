// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import java.net.URLEncoder

/**
 * Results page for a web search the default browser can't take itself. DuckDuckGo needs no account
 * or consent page and doesn't profile its users, which fits Tessera's privacy stance.
 */
internal const val FALLBACK_SEARCH_URL = "https://duckduckgo.com/?q="

/** How a web search from the app list reaches the browser. */
internal sealed interface WebSearchRoute {

    /** The default browser takes the query itself and searches with its own engine. */
    data class Browser(val packageName: String) : WebSearchRoute

    /** The default browser can't take a query, so it opens [url], a results page, as a link. */
    data class Link(val url: String) : WebSearchRoute
}

/**
 * Picks how to search the web for [query] in the default browser.
 *
 * The browser's own search, if it has one, honors the engine the user chose in it. Not every
 * browser offers it, so the others get a [FALLBACK_SEARCH_URL] results page.
 *
 * @param defaultBrowser package of the app that opens web links without asking, or null if none.
 * @param webSearchHandlers packages that take a web search query.
 */
internal fun webSearchRoute(query: String, defaultBrowser: String?, webSearchHandlers: Set<String>): WebSearchRoute =
    if (defaultBrowser != null && defaultBrowser in webSearchHandlers) {
        WebSearchRoute.Browser(defaultBrowser)
    } else {
        WebSearchRoute.Link(fallbackSearchUrl(query))
    }

/** The [FALLBACK_SEARCH_URL] results page for [query], trimmed and encoded for a URL. */
internal fun fallbackSearchUrl(query: String): String =
    // The charset-name overload: the Charset one needs API 33.
    FALLBACK_SEARCH_URL + URLEncoder.encode(query.trim(), "UTF-8")
