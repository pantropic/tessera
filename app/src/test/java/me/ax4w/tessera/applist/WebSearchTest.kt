// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests how a web search from the app list reaches the browser. */
class WebSearchTest {

    /** A default browser that takes search queries gets the query directly. */
    @Test
    fun aBrowserThatSearchesGetsTheQuery() {
        assertEquals(
            WebSearchRoute.Browser("org.browser"),
            webSearchRoute("cats", defaultBrowser = "org.browser", webSearchHandlers = setOf("org.browser", "org.other")),
        )
    }

    /** Another app taking search queries doesn't count; the default browser opens a results link. */
    @Test
    fun otherwiseTheBrowserOpensAResultsLink() {
        val link = WebSearchRoute.Link("${FALLBACK_SEARCH_URL}cats")
        assertEquals(link, webSearchRoute("cats", defaultBrowser = "org.browser", webSearchHandlers = setOf("org.other")))
        assertEquals(link, webSearchRoute("cats", defaultBrowser = null, webSearchHandlers = setOf("org.other")))
    }

    /** The query is trimmed and encoded, so spaces, symbols and non-Latin text survive. */
    @Test
    fun theLinkEncodesTheQuery() {
        assertEquals("${FALLBACK_SEARCH_URL}a+%26+b%3F", fallbackSearchUrl("  a & b?  "))
        assertEquals("${FALLBACK_SEARCH_URL}%C3%BC%E6%97%A5", fallbackSearchUrl("ü日"))
    }
}
