import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// The release signing key lives outside git: keystore.properties (storeFile, storePassword,
// keyAlias, keyPassword). Without that file, release builds come out unsigned.
val keystore = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

android {
    namespace = "io.github.parthkinkar.openink"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.parthkinkar.inkpad"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Android 10+: needed for the front-buffer (low-latency) ink renderer.
        minSdk = 29
        targetSdk = 35
        versionCode = 62
        versionName = "2.24.0"
        // ARM only: the handwriting recognizer's native library is large, and Android tablets are ARM.
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }

    signingConfigs {
        if (!keystore.isEmpty) create("release") {
            storeFile = file(keystore.getProperty("storeFile"))
            storePassword = keystore.getProperty("storePassword")
            keyAlias = keystore.getProperty("keyAlias")
            keyPassword = keystore.getProperty("keyPassword")
        }
    }

    buildTypes {
        debug {
            // Run device tests beside a notebook library without replacing its installation.
            if (providers.gradleProperty("isolatedCanvasTests").isPresent) applicationIdSuffix = ".canvastest"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }
        // Smaller local upgrades for tablets running the debug-signed app.
        // Keep the same application ID, signing key and both supported ARM ABIs.
        create("compact") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
        // The release build under another app ID and the debug key: installs beside the real
        // app, to check that code shrinking broke nothing. Drive sync can't connect in it.
        create("releaseTest") {
            initWith(getByName("release"))
            applicationIdSuffix = ".releasetest"
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

dependencies {
    // Plain JVM tests (./gradlew testReleaseTestUnitTest); org.json is Android's, so the tests bring their own.
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test:runner:1.6.2")
    testImplementation("org.json:json:20240303")
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.play.services.auth)
    implementation(libs.androidx.work.runtime)
    implementation(libs.mlkit.digital.ink)
    implementation(libs.mlkit.text)
    implementation(libs.play.services.base)
    implementation(libs.litertlm)
    implementation(libs.anthropic.java)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.icons)

    implementation(libs.androidx.ink.authoring)
    implementation(libs.androidx.ink.brush)
    implementation(libs.androidx.ink.geometry)
    implementation(libs.androidx.ink.rendering)
    implementation(libs.androidx.ink.storage)
    implementation(libs.androidx.ink.strokes)
    implementation(libs.androidx.input.motionprediction)
}

// A unit test compares these two, so a change in either must run the tests again.
tasks.withType<Test>().configureEach { inputs.files("build.gradle.kts", "src/main/assets/changelog.txt") }
