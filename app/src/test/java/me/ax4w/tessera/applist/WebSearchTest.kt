// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests the results page a web search from the app list opens. */
class WebSearchTest {

    /** The query is trimmed and encoded, so spaces, symbols and non-Latin text survive. */
    @Test
    fun theUrlEncodesTheQuery() {
        assertEquals("${WEB_SEARCH_URL}cats", webSearchUrl("cats"))
        assertEquals("${WEB_SEARCH_URL}a+%26+b%3F", webSearchUrl("  a & b?  "))
        assertEquals("${WEB_SEARCH_URL}%C3%BC%E6%97%A5", webSearchUrl("ü日"))
    }
}
