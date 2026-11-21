// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

/**
 * A third-party library Tessera depends on.
 *
 * @property name display name of the library.
 * @property license name of the license it is distributed under.
 */
data class OpenSourceLibrary(val name: String, val license: String)

private const val APACHE_2 = "Apache License 2.0"

/**
 * Libraries shown on the "Open-source libraries" screen. Keep in sync with
 * `gradle/libs.versions.toml` when dependencies are added or removed.
 */
val openSourceLibraries: List<OpenSourceLibrary> = listOf(
    OpenSourceLibrary("AndroidX Core", APACHE_2),
    OpenSourceLibrary("AndroidX Activity", APACHE_2),
    OpenSourceLibrary("AndroidX Lifecycle", APACHE_2),
    OpenSourceLibrary("AndroidX Compose", APACHE_2),
    OpenSourceLibrary("Material 3 for Compose", APACHE_2),
    OpenSourceLibrary("AndroidX DataStore", APACHE_2),
    OpenSourceLibrary("AndroidX WorkManager", APACHE_2),
    OpenSourceLibrary("kotlinx.coroutines", APACHE_2),
    OpenSourceLibrary("kotlinx.serialization", APACHE_2),
    OpenSourceLibrary("Coil", APACHE_2),
    OpenSourceLibrary("OkHttp", APACHE_2),
    OpenSourceLibrary("Okio", APACHE_2),
)
