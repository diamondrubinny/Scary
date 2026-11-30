// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "io.github.diamondrubinny.scary"
    compileSdk = 37

    defaultConfig {
        applicationId = "io.github.diamondrubinny.scary"
        // Android 8.0+. Covers Xiaomi Mi Box S / Mi TV Stick (Android TV 9+) and Google TV models.
        minSdk = 26
        targetSdk = 37
        // CI run number, so every build installs over the previous one.
        versionCode = providers.environmentVariable("GITHUB_RUN_NUMBER").orNull?.toIntOrNull() ?: 1
        versionName = "0.6.2"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // The sources feature (docs/TORRENT_SCRAPER_PLAN.md) is on since 0.6.2; -Pscary.sources=false builds without it.
        resValue("bool", "rd_sources_enabled", (providers.gradleProperty("scary.sources").orNull != "false").toString())
    }

    // A dedicated release key, when one is provided (CI secret or local environment). Without it the release build
    // is signed with the debug key, so it installs over the builds already on the TV. Never committed to the repo.
    val releaseKeystore = providers.environmentVariable("SCARY_KEYSTORE_FILE").orNull?.takeIf { file(it).exists() }
    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = file(releaseKeystore)
                storePassword = providers.environmentVariable("SCARY_KEYSTORE_PASSWORD").orNull
                keyAlias = providers.environmentVariable("SCARY_KEY_ALIAS").orNull
                keyPassword = providers.environmentVariable("SCARY_KEY_PASSWORD").orNull
            }
        }
    }

    buildTypes {
        // With the key from the environment, debug builds are signed with it too: one key for every APK.
        debug {
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = false
        resValues = true
    }

    // SCARY switches its language inside the app (LocaleOverride), so an app bundle must ship every language:
    // split by language, Google Play would install only the TV's own and the in-app choice would break.
    bundle {
        language {
            enableSplit = false
        }
    }

    packaging {
        jniLibs {
            // The tunnel library also carries WireGuard's command-line tools, for rooted devices with the kernel
            // module. SCARY uses only the userspace tunnel (libwg-go), so the tools are left out of the APK.
            excludes += listOf("**/libwg.so", "**/libwg-quick.so")
            // The tunnel is 3 MB for each kind of processor. TVs and phones are ARM, so the x86 copies are left out:
            // on an x86 device the VPN says it could not start, and the rest of SCARY works as before.
            excludes += listOf("lib/x86/libwg-go.so", "lib/x86_64/libwg-go.so")
            // Compressed in the APK (about half the download), and unpacked by Android when the app is installed.
            useLegacyPackaging = true
        }
    }

    lint {
        abortOnError = true
        warningsAsErrors = false
        checkDependencies = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

composeCompiler {
    // :core's model classes and the Kotlin collections count as stable: see the file for why.
    stabilityConfigurationFiles.add(rootProject.layout.projectDirectory.file("compose-stability.conf"))
}

dependencies {
    implementation(project(":core"))

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.foundation)
    implementation(libs.compose.animation)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.okhttp)
    // WebMessageListener: the trailer page reports playing, ended and error from one fixed origin only.
    implementation(libs.androidx.webkit)
    // The internal player for the viewer's own Real-Debrid files (docs/INTERNAL_PLAYER_PLAN.md). Apache 2.0.
    // The VPN in Settings: WireGuard's own tunnel library (Apache 2.0), see docs/VPN_PLAN.md.
    implementation(libs.wireguard.tunnel)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.exoplayer.hls)
    implementation(libs.media3.ui.compose)

    // UI tests, run on the TV emulator in CI (.github/scripts/screenshots.sh).
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
}
