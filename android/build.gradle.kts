plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.roborazzi) apply false
    alias(libs.plugins.spotless)
}

spotless {
    java {
        target("app/src/*/java/**/*.java")
        googleJavaFormat(libs.versions.googleJavaFormat.get()).aosp()
    }
}
