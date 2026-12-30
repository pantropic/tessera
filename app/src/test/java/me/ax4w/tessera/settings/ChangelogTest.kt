// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests reading the release notes for "What's new", and that the repository's notes are complete. */
class ChangelogTest {

    @Test
    fun `version names are read per line`() {
        val names = parseVersionNames("# comment\n1=0.1.0\n\n 2 = 0.2.0 \nbroken\nx=1.0\n3=\n")
        assertEquals(mapOf(1 to "0.1.0", 2 to "0.2.0"), names)
    }

    @Test
    fun `notes drop list dashes and blank lines`() {
        assertEquals(listOf("First release.", "Tiles", "Live tiles"), changelogNotes("First release.\n\n- Tiles\n-  Live tiles\n"))
    }

    @Test
    fun `entries are newest first and named`() {
        val entries = changelogEntries(
            texts = mapOf(1 to "- One", 10 to "- Ten", 2 to "- Two", 3 to "  \n"),
            names = mapOf(1 to "0.1.0", 2 to "0.2.0"),
        )
        assertEquals(listOf(10, 2, 1), entries.map { it.versionCode })
        // A changelog without a name falls back to its code; an empty one is left out.
        assertEquals(listOf("10", "0.2.0", "0.1.0"), entries.map { it.versionName })
    }

    @Test
    fun `only numbered text files are changelogs`() {
        assertEquals(15, changelogVersionCode("15.txt"))
        assertNull(changelogVersionCode("versions.properties"))
        assertNull(changelogVersionCode("default.txt"))
    }

    /**
     * Every store changelog has a version name and the reverse, the current version is among them, and
     * each fits the stores' 500 characters. Fails a release that forgot a step (see RELEASING.md).
     */
    @Test
    fun `repository changelogs are complete`() {
        // Unit tests run in the app module's directory.
        val changelogs = File("../fastlane/metadata/android/en-US/changelogs")
        val texts = changelogs.listFiles().orEmpty()
            // Windows checkouts have longer line ends than the stores count.
            .mapNotNull { file -> changelogVersionCode(file.name)?.let { it to file.readText().replace("\r\n", "\n") } }
            .toMap()
        val names = parseVersionNames(File("../fastlane/changelog-versions.properties").readText())
        assertEquals(texts.keys, names.keys)
        texts.forEach { (code, text) -> assertTrue("$code.txt is too long", text.length <= 500) }

        val build = File("build.gradle.kts").readText()
        val code = Regex("""versionCode = (\d+)""").find(build)!!.groupValues[1].toInt()
        val name = Regex("""versionName = "([^"]+)"""").find(build)!!.groupValues[1]
        assertEquals(name, names[code])
    }
}
