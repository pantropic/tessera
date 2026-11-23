// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import java.net.URLEncoder

/**
 * Results page a web search from the app list opens in the default browser. Always this one, named
 * in the setting, rather than the browser's own search: Chrome, for one, answers Android's web
 * search request with its search box instead of results. DuckDuckGo needs no account or consent
 * page and doesn't profile its users, which fits Tessera's privacy stance.
 */
internal const val WEB_SEARCH_URL = "https://duckduckgo.com/?q="

/** The [WEB_SEARCH_URL] results page for [query], trimmed and encoded for a URL. */
internal fun webSearchUrl(query: String): String =
    // The charset-name overload: the Charset one needs API 33.
    WEB_SEARCH_URL + URLEncoder.encode(query.trim(), "UTF-8")
