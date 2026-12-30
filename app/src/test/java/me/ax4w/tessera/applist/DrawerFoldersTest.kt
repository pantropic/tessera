// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import me.ax4w.tessera.apps.AppKey
import org.junit.Assert.assertEquals
import org.junit.Test

class DrawerFoldersTest {
    private val mail = AppKey("mail", "Main", 0)
    private val chat = AppKey("chat", "Main", 0)

    @Test
    fun `folders survive being stored`() {
        val folders = listOf(DrawerFolder("Work", listOf(mail, chat)))
        assertEquals(folders, decodeDrawerFolders(encodeDrawerFolders(folders)))
    }

    @Test
    fun `unreadable folders read as none`() {
        assertEquals(emptyList<DrawerFolder>(), decodeDrawerFolders("{broken"))
        assertEquals(emptyList<DrawerFolder>(), decodeDrawerFolders(null))
    }

    @Test
    fun `an app lives in one folder only`() {
        val folders = listOf(DrawerFolder("Work", listOf(mail, chat))).withFolder(1, DrawerFolder("Play", listOf(chat)))
        assertEquals(listOf(DrawerFolder("Work", listOf(mail)), DrawerFolder("Play", listOf(chat))), folders)
    }
}
