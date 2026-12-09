// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

plugins {
    // AGP 9 has Kotlin built in: no separate kotlin-android plugin.
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.detekt)
}

android {
    namespace = "io.github.bombaclath97.ethically.android"
    compileSdk =
        libs.versions.android.compileSdk
            .get()
            .toInt()

    defaultConfig {
        // The app's identity on devices and stores: never change it after the first release. Under the
        // owner's GitHub namespace (io.github.<user>): no domain to register.
        applicationId = "io.github.bombaclath97.ethically"
        minSdk =
            libs.versions.android.minSdk
                .get()
                .toInt()
        targetSdk =
            libs.versions.android.targetSdk
                .get()
                .toInt()
        // Set by the release workflow from the tag (v1.2.3 -> 1.2.3, code 10203); defaults for local builds.
        versionCode = (findProperty("versionCode") as String?)?.toInt() ?: 1
        versionName = (findProperty("versionName") as String?) ?: "0.1.0-dev"
    }

    // Release signing from the environment (the release workflow decodes the keystore from a GitHub secret).
    // Without it, assembleRelease builds an unsigned APK.
    val keystore = System.getenv("ETHICALLY_KEYSTORE")
    signingConfigs {
        if (keystore != null) {
            create("release") {
                storeFile = file(keystore)
                storePassword = System.getenv("ETHICALLY_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("ETHICALLY_KEY_ALIAS")
                keyPassword = System.getenv("ETHICALLY_KEY_PASSWORD")
            }
        }
    }

    buildFeatures { compose = true }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (keystore != null) signingConfig = signingConfigs.getByName("release")
        }
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.androidx.activity.compose)
    // Camera and barcode decoding: both Apache 2.0, no Google Play services (F-Droid friendly).
    implementation(libs.camerax.camera2)
    implementation(libs.camerax.lifecycle)
    implementation(libs.camerax.view)
    implementation(libs.zxing.core)
    testImplementation(kotlin("test-junit"))
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom(rootProject.files("config/detekt.yml"))
}

// detekt reads the JVM target from the Kotlin compilation; AGP 9's built-in Kotlin reports one newer than
// detekt 1.23 knows. Pin it to what the app compiles for.
tasks.withType<io.gitlab.arturbosch.detekt.Detekt>().configureEach { jvmTarget = "21" }
