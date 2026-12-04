// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

/*
 * The "What's new" page shows the same release notes as the store: the fastlane changelogs
 * (fastlane/metadata/android/en-US/changelogs/<versionCode>.txt), bundled as assets by the build
 * (see bundleChangelogs in app/build.gradle.kts) next to fastlane/changelog-versions.properties, which
 * names each version. Pure, so the parsing is unit-tested; ChangelogScreen.kt reads and draws them.
 */

/**
 * The notes of one release.
 *
 * @property versionCode the release's version code, which orders the releases.
 * @property versionName the version users see, e.g. "0.9.0".
 * @property notes the changes, one per line of the changelog, without list dashes.
 */
data class ChangelogEntry(val versionCode: Int, val versionName: String, val notes: List<String>)

/**
 * Reads the version names file: `versionCode=versionName` per line. Blank lines, `#` comments and
 * lines that don't fit are skipped.
 */
fun parseVersionNames(text: String): Map<Int, String> = text.lineSequence()
    .map(String::trim)
    .filter { it.isNotEmpty() && !it.startsWith("#") }
    .mapNotNull { line ->
        val code = line.substringBefore('=', "").trim().toIntOrNull() ?: return@mapNotNull null
        val name = line.substringAfter('=').trim().takeIf(String::isNotEmpty) ?: return@mapNotNull null
        code to name
    }
    .toMap()

/** The notes of one changelog [text]: its non-blank lines, without the leading "- " of list items. */
fun changelogNotes(text: String): List<String> = text.lineSequence()
    .map { it.trim().removePrefix("- ").trim() }
    .filter(String::isNotEmpty)
    .toList()

/**
 * The releases, newest first, from the changelog [texts] by version code and their version [names].
 * A changelog without a name is headed by its version code rather than left out.
 */
fun changelogEntries(texts: Map<Int, String>, names: Map<Int, String>): List<ChangelogEntry> =
    texts.entries
        .sortedByDescending { it.key }
        .map { (code, text) -> ChangelogEntry(code, names[code] ?: code.toString(), changelogNotes(text)) }
        .filter { it.notes.isNotEmpty() }

/** The version code a bundled changelog file is named after (`15.txt`), or null for any other file. */
fun changelogVersionCode(fileName: String): Int? =
    fileName.takeIf { it.endsWith(".txt") }?.removeSuffix(".txt")?.toIntOrNull()
