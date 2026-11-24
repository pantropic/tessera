// SPDX-License-Identifier: Apache-2.0
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.androidx.baselineprofile)
}

android {
    namespace = "me.ax4w.tessera"
    compileSdk {
        // Minor SDK 37.2 (Android 17 QPR); current Compose releases require at least 37.1.
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "me.ax4w.tessera"
        minSdk = 31 // Android 12: first version with Material You dynamic color.
        targetSdk = 37
        versionCode = 11
        versionName = "0.7.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        // The release key lives outside the repository; its location and passwords come from
        // ~/.gradle/gradle.properties (TESSERA_STORE_FILE, TESSERA_STORE_PASSWORD, TESSERA_KEY_ALIAS,
        // TESSERA_KEY_PASSWORD). Without them, e.g. on F-Droid's build server, release builds stay
        // unsigned instead of failing.
        val storeFile = providers.gradleProperty("TESSERA_STORE_FILE").orNull
        if (storeFile != null) {
            create("release") {
                this.storeFile = file(storeFile)
                storePassword = providers.gradleProperty("TESSERA_STORE_PASSWORD").get()
                keyAlias = providers.gradleProperty("TESSERA_KEY_ALIAS").get()
                keyPassword = providers.gradleProperty("TESSERA_KEY_PASSWORD").get()
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
}

// The baseline profile plugin derives "nonMinifiedRelease" (what the profile is recorded against)
// from release and switches off the legacy isMinifyEnabled flag, but release turns R8 on through
// the new optimization { } block, which that flag no longer overrides. The recorded profile then
// carried R8's obfuscated names, which the real release build cannot match. Switch R8 off for the
// derived variants once the DSL is final, so the profile is recorded with Tessera's real names.
androidComponents {
    finalizeDsl { extension ->
        extension.buildTypes
            .filter { it.name.startsWith("nonMinified") || it.name.startsWith("benchmark") }
            .forEach { it.optimization.enable = false }
    }
}

baselineProfile {
    // Write the profile to src/main/generated/baselineProfiles, which every variant packages,
    // instead of one variant's source set (src/release).
    mergeIntoMain = true
}

dependencies {
    // AndroidX core & lifecycle
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.android)

    // Compose UI
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    // Where a foldable's crease is, for the two grids of an unfolded inner screen.
    implementation(libs.androidx.window)

    // Persistence, background work, images
    implementation(libs.androidx.datastore)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.work.runtime)
    implementation(libs.coil.compose)
    // Loads http(s) images, such as media covers some players only give as links.
    implementation(libs.coil.network.okhttp)

    // Installs the baseline profile (app/src/main/generated/baselineProfiles) on first run, so
    // startup and scrolling are precompiled. See RELEASING.md for how to regenerate it.
    implementation(libs.androidx.profileinstaller)
    baselineProfile(project(":baselineprofile"))

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
