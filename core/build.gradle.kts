plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.detekt)
}

/**
 * Pure Kotlin shared by the importer (which writes the app database) and the app (which reads it):
 * name normalization and the database schema, so the two can never disagree.
 */
kotlin {
    jvmToolchain(21)
    jvm()
    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom(rootProject.files("config/detekt.yml"))
    source.setFrom("src/commonMain/kotlin", "src/commonTest/kotlin", "src/jvmTest/kotlin")
}
