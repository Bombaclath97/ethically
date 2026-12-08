// SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
// SPDX-License-Identifier: AGPL-3.0-or-later

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.detekt)
    application
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(project(":core"))
    implementation(libs.serialization.json)
    implementation(libs.kaml)
    implementation(libs.sqlite.jdbc)
    implementation(libs.clikt)
    testImplementation(kotlin("test"))
}

application {
    mainClass.set("io.github.bombaclath97.ethically.importer.MainKt")
}

tasks.named<JavaExec>("run") {
    workingDir = rootProject.projectDir
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom(rootProject.files("config/detekt.yml"))
}

tasks.test {
    useJUnitPlatform()
}
