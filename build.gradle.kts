buildscript {
    dependencies {
        // AGP compiles Kotlin itself; this pins the Kotlin version it uses to match the Compose plugin.
        classpath(libs.kotlin.gradle.plugin)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
