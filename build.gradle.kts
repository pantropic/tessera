// SPDX-License-Identifier: Apache-2.0
// Top-level build file. Plugins are declared here and applied in the modules that need them;
// Spotless (code style checks) runs from here over the whole repository.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.test) apply false
    alias(libs.plugins.androidx.baselineprofile) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.spotless)
}

/**
 * The settings in the Kotlin section of .editorconfig. Spotless stops reading .editorconfig for ktlint
 * once a custom rule set is added, so they are passed on as overrides; .editorconfig stays their one source.
 */
val kotlinEditorConfig: Map<String, String> = file(".editorconfig").readLines()
    .dropWhile { it.trim() != "[*.{kt,kts}]" }
    .drop(1)
    .takeWhile { !it.trimStart().startsWith("[") }
    .map { it.substringBefore('#').trim() }
    .filter { '=' in it }
    .associate { it.substringBefore('=').trim() to it.substringAfter('=').trim() }

spotless {
    kotlin {
        target("app/src/**/*.kt", "baselineprofile/src/**/*.kt")
        ktlint(libs.versions.ktlint.get())
            .customRuleSets(listOf("io.nlopez.compose.rules:ktlint:${libs.versions.composeRules.get()}"))
            .setEditorConfigPath(file(".editorconfig"))
            .editorConfigOverride(kotlinEditorConfig)
        licenseHeader("// SPDX-License-Identifier: Apache-2.0")
    }
    kotlinGradle {
        target("*.gradle.kts", "app/*.gradle.kts", "baselineprofile/*.gradle.kts")
        ktlint(libs.versions.ktlint.get()).setEditorConfigPath(file(".editorconfig"))
    }
    // Everything else that is text: no trailing whitespace, a newline at the end.
    format("misc") {
        target(".editorconfig", ".gitignore", ".gitlab-ci.yml", "*.md", "gradle/*.toml", "app/src/**/*.xml", "baselineprofile/src/**/*.xml")
        trimTrailingWhitespace()
        endWithNewline()
    }
}
