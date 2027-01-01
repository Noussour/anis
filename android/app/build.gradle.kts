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
        // The speech library. No phone with Android 8 needs plain x86.
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        // The release build, small enough to send to a phone. Signed with the debug key, so never for a store.
        create("light") {
            initWith(getByName("release"))
            matchingFallbacks += "release"
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    // The person can change the language in the app, so both must always be there.
    bundle { language { enableSplit = false } }

    buildFeatures { viewBinding = true }

    // The speech model is read directly from the APK.
    androidResources { noCompress += "onnx" }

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
    val needed = listOf("quran.db", "warsh.ttf", "qaloon.ttf", "voice.onnx", "voice-tokens.txt")
    val files = needed.map { shared.resolve("build/$it") }
    doFirst {
        files.forEach { check(it.exists()) { "$it is missing. Run `make quran voice` in the repository root." } }
    }
    output = layout.buildDirectory.dir("sharedAssets")
    into(output)
    from(shared.resolve("build")) { include(needed) }
    from(shared.resolve("quran/manifest.json"))
    from(shared.resolve("adhan/manifest.json")) { rename { "adhan.json" } }
    from(shared.resolve("spec")) { include("prayer.json", "cities.json", "world.tsv") }
    from(shared.resolve("db/user")) { into("user") }
}

/** The recordings of the adhan. They are resources, because the system plays them, not the app. */
val adhanSounds = tasks.register<SharedAssets>("adhanSounds") {
    val made = shared.resolve("adhan/build/android")
    doFirst { check(made.resolve("raw").exists()) { "$made is missing. Run `make adhan` in the repository root." } }
    output = layout.buildDirectory.dir("adhanSounds")
    into(output)
    from(made)
}

androidComponents.onVariants { variant ->
    variant.sources.res?.addGeneratedSourceDirectory(adhanSounds, SharedAssets::output)
    variant.sources.assets?.addGeneratedSourceDirectory(sharedAssets, SharedAssets::output)
    if (variant.buildType == "light") { // 64-bit phones only, and the speech library is compressed.
        variant.packaging.jniLibs.excludes.addAll("lib/armeabi-v7a/**", "lib/x86_64/**")
        variant.packaging.jniLibs.useLegacyPackaging = true
    }
}

dependencies {
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.core)
    implementation(libs.material)
    implementation(files(shared.resolve("build/sherpa-onnx.aar"))) // Runs the speech model. See scripts/fetch_voice.py.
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
