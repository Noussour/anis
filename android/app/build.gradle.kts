plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.roborazzi)
}

val shared = rootDir.resolve("../shared").canonicalFile

android {
    namespace = "io.github.noussour.anis"
    compileSdk = 37
    buildToolsVersion = "37.0.0"
    enableKotlin = false // The course asks for Java.

    defaultConfig {
        applicationId = "io.github.noussour.anis"
        minSdk = 26 // PBKDF2WithHmacSHA256 and java.time
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    // The person can change the language in the app, so both must always be there.
    bundle { language { enableSplit = false } }

    buildFeatures { viewBinding = true }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions.unitTests {
        isIncludeAndroidResources = true
        all { test ->
            test.maxHeapSize = "2g"
            test.maxParallelForks = 2
            test.systemProperty("anis.shared", shared.path)
            // Listed in Robolectric's setup guide for JDK 17 and later.
            test.jvmArgs(
                listOf("lang", "util", "io", "net", "security", "text").map { "--add-opens=java.base/java.$it=ALL-UNNAMED" } +
                    listOf(
                        "--add-opens=java.base/jdk.internal.access=ALL-UNNAMED",
                        "--add-opens=java.desktop/java.awt.font=ALL-UNNAMED",
                    ),
            )
        }
    }

    lint {
        abortOnError = true
        warningsAsErrors = true
        // Versions are updated on purpose, not when a new one appears.
        disable += listOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion")
        disable += "UnusedResources" // The design build writes every token and icon.
        disable += "VectorRaster" // Illustrations are drawn once per screen, not in lists.
    }
}

// The toolchain also runs the tests, and Robolectric needs JDK 21 for API 37.
java { toolchain { languageVersion = JavaLanguageVersion.of(21) } }

/** Copies the files both apps share into the APK. They stay in shared/ and are never edited here. */
abstract class SharedAssets : Sync() {
    @get:OutputDirectory abstract val output: DirectoryProperty
}

val sharedAssets = tasks.register<SharedAssets>("sharedAssets") {
    val quran = shared.resolve("build/quran.db")
    doFirst { check(quran.exists()) { "shared/build/quran.db is missing. Run `make quran` in the repository root." } }
    output = layout.buildDirectory.dir("sharedAssets")
    into(output)
    from(shared.resolve("build")) { include("quran.db", "warsh.ttf") }
    from(shared.resolve("quran/manifest.json"))
    from(shared.resolve("spec")) { include("prayer.json", "cities.json") }
    from(shared.resolve("db/user")) { into("user") }
}

androidComponents.onVariants { variant ->
    variant.sources.assets?.addGeneratedSourceDirectory(sharedAssets, SharedAssets::output)
}

dependencies {
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.core)
    implementation(libs.material)
    implementation(libs.window) // Where a folding phone is folded.

    testImplementation(libs.junit)
    testImplementation(libs.json)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.test.core)
    testImplementation(libs.test.espresso) // Roborazzi brings 3.5, which fails on API 37.
    testImplementation(libs.test.ext.junit)
    testImplementation(libs.window.testing)
}
