// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.detekt)
}

kotlin {
    jvmToolchain(21)

    androidLibrary {
        namespace = "io.github.bombaclath97.ethically.shared"
        compileSdk =
            libs.versions.android.compileSdk
                .get()
                .toInt()
        minSdk =
            libs.versions.android.minSdk
                .get()
                .toInt()
        // Compose Multiplatform resources (strings, translations) need Android resources enabled.
        androidResources { enable = true }
        // Run the common tests on the Android host too (`./gradlew :shared:testAndroidHostTest`).
        withHostTest {}
    }

    // Built only on macOS; declared here so shared code stays multiplatform from day one.
    // No iosX64 (Intel Mac simulators): Compose Multiplatform no longer publishes it.
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "Shared"
            isStatic = true
            // The system SQLite, used by NativeSQLiteDriver.
            linkerOpts("-lsqlite3")
        }
    }

    // Plain JVM target: runs the common tests on any machine (`./gradlew :shared:jvmTest`).
    jvm()

    sourceSets {
        commonMain.dependencies {
            api(libs.compose.runtime)
            api(libs.compose.foundation)
            api(libs.compose.ui)
            api(libs.compose.material3)
            api(libs.compose.resources)
            api(project(":core"))
            implementation(libs.androidx.sqlite)
            implementation(libs.kotlinx.io)
            implementation(libs.coroutines.core)
            implementation(libs.navigationevent.compose)
            implementation(libs.ktor.client.core)
        }
        // The platform's own SQLite: no native library to ship.
        // HTTP (Open Food Facts): the platform's usual engine.
        androidMain.dependencies {
            implementation(libs.androidx.sqlite.framework)
            implementation(libs.ktor.client.okhttp)
        }
        iosMain.dependencies {
            implementation(libs.androidx.sqlite.framework)
            implementation(libs.ktor.client.darwin)
        }
        // The JVM has no SQLite: tests use one bundled as a native library.
        jvmMain.dependencies {
            implementation(libs.androidx.sqlite.bundled)
            implementation(libs.ktor.client.java)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.coroutines.test)
            implementation(libs.ktor.client.mock)
        }
    }
}

compose.resources {
    packageOfResClass = "io.github.bombaclath97.ethically.shared.resources"
    // The platform shells (e.g. the Android scanner) use the shared strings too.
    publicResClass = true
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom(rootProject.files("config/detekt.yml"))
    source.setFrom(
        "src/commonMain/kotlin",
        "src/commonTest/kotlin",
        "src/androidMain/kotlin",
        "src/iosMain/kotlin",
        "src/jvmMain/kotlin",
    )
}
