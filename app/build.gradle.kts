// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

import java.util.Properties
import com.android.build.api.variant.FilterConfiguration
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Release signing. Values come from keystore.properties in the project root (local builds)
// or from FLINT_* environment variables (GitHub Actions). If neither is set up, the release
// build falls back to the debug key so it still builds, but that APK can't update a signed one.
val keystoreProps = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
fun signingValue(property: String, env: String): String? =
    (keystoreProps.getProperty(property) ?: System.getenv(env))?.takeIf { it.isNotBlank() }

val releaseStoreFile = signingValue("storeFile", "FLINT_KEYSTORE_FILE")
    ?.let { rootProject.file(it) }
    ?.takeIf { it.exists() }
val releaseStorePassword = signingValue("storePassword", "FLINT_KEYSTORE_PASSWORD")
val releaseKeyAlias = signingValue("keyAlias", "FLINT_KEY_ALIAS")
val releaseKeyPassword = signingValue("keyPassword", "FLINT_KEY_PASSWORD")
val hasReleaseSigning = releaseStoreFile != null && releaseStorePassword != null &&
    releaseKeyAlias != null && releaseKeyPassword != null

android {
    namespace = "com.flint.player"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.flint.player"
        minSdk = 24
        targetSdk = 37
        versionCode = 2
        versionName = "1.2"
    }

    // libVLC ships large native libraries (roughly 20+ MB per ABI). Instead of one fat APK, build
    // one APK per architecture. Flint ships 32-bit and 64-bit ARM only: that covers practically
    // every phone, and there is no universal or x86 build. (Do not combine this with
    // ndk.abiFilters.)
    splits {
        abi {
            isEnable = true
            reset()
            include("armeabi-v7a", "arm64-v8a")
            isUniversalApk = false
        }
    }

    // Keeps the extra dependency block out of the APK. It is encrypted so nobody can read it,
    // and F-Droid and IzzyOnDroid both flag builds that contain it.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    // Store the native libraries (libVLC is most of the size) compressed inside the APK.
    // With minSdk 24 they are stored raw by default, which makes the APK much bigger.
    packaging {
        jniLibs { useLegacyPackaging = true }
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = releaseStoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    // R8 on the debug build too, to keep test APKs small.
    // Not debuggable: a debuggable app runs without ahead-of-time compilation (the baseline
    // profile is ignored), which is a main cause of stutter in Compose lists and the player.
    buildTypes {
        debug {
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName(if (hasReleaseSigning) "release" else "debug")
        }
    }

    buildFeatures { compose = true }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint { checkReleaseBuilds = false }

    testOptions {
        // Lets plain JVM unit tests call code that touches Android stubs without crashing
        unitTests.isReturnDefaultValues = true
    }
}

// One version code per APK, the way F-Droid expects for split builds:
// versionCode * 10 + 1 for armeabi-v7a and + 2 for arm64-v8a (so 1.2 is 21 and 22).
val abiVersionOffsets = mapOf("armeabi-v7a" to 1, "arm64-v8a" to 2)

androidComponents {
    onVariants { variant ->
        variant.outputs.forEach { output ->
            val abi = output.filters
                .firstOrNull { it.filterType == FilterConfiguration.FilterType.ABI }
                ?.identifier
            val base = output.versionCode.orNull ?: return@forEach
            output.versionCode.set(base * 10 + (abiVersionOffsets[abi] ?: 0))
        }
    }
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    // Compose. No BOM: Material 3 1.5 is a release candidate and pulls its own matching
    // foundation / ui versions. These are only the minimums.
    implementation("androidx.compose.ui:ui:1.12.1")
    implementation("androidx.compose.foundation:foundation:1.12.1")
    implementation("androidx.compose.material3:material3:1.5.0-rc01")
    // Last published version of the extended icon set
    implementation("androidx.compose.material:material-icons-extended:1.7.8")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.navigation:navigation-compose:2.10.2")

    // HCT-based Material 3 color schemes from a single seed color
    implementation("com.materialkolor:material-kolor:5.0.0")

    implementation("org.videolan.android:libvlc-all:3.7.6")

    // WebDAV folder listing (PROPFIND). Playing the files is still done by libVLC.
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    // Installs the baseline profile on first launch, so the app starts fast right after install
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")

    testImplementation("junit:junit:4.13.2")
}
