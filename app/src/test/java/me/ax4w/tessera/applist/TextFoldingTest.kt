// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests the accent folding that search and the list's sections share. */
class TextFoldingTest {

    /** Accented letters lose their marks, in either case, so "Éclair" files under E and matches "eclair". */
    @Test
    fun accentsAreStripped() {
        assertEquals("Eclair", foldAccents("Éclair"))
        assertEquals("Uber Ondo", foldAccents("Über Öndo"))
        assertEquals("cafe creme", foldAccents("café crème"))
        assertEquals("Senor", foldAccents("Señor"))
    }

    /** Text without marks, letters that aren't a base letter plus a mark, and other scripts stay as they are. */
    @Test
    fun otherTextIsKept() {
        assertEquals("Tessera 2", foldAccents("Tessera 2"))
        assertEquals("", foldAccents(""))
        assertEquals("ßø", foldAccents("ßø"))
        assertEquals("日本", foldAccents("日本"))
    }
}
