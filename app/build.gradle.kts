plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "dev.simplelauncher"
    // Compose 1.13 / Material 3 1.5 need Android 17 QPR2's APIs (37.2) to compile against.
    // targetSdk stays at 35: a higher one changes runtime behaviour (e.g. predictive back).
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "dev.simplelauncher"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    // An optional shared key at app/signing/shared.keystore (not in git): put the same file on
    // every machine that builds (cloud session, Mac, CI) and their APKs can update each other on
    // the phone. Without it, builds use the machine's own debug key.
    val sharedKeystore = file("signing/shared.keystore")
    signingConfigs {
        create("shared") {
            storeFile = sharedKeystore
            storePassword = "simplelauncher"
            keyAlias = "simplelauncher"
            keyPassword = "simplelauncher"
        }
    }
    val appSigning = signingConfigs.getByName(if (sharedKeystore.exists()) "shared" else "debug")

    buildTypes {
        debug {
            signingConfig = appSigning
        }
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = appSigning
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }

    // "Block recents" (an accessibility service) is opt-in: Play Protect refuses to install
    // sideloaded APKs that declare one. Build with -PrecentsBlocker=true to include it.
    if (providers.gradleProperty("recentsBlocker").orNull == "true") {
        sourceSets.getByName("debug").manifest.srcFile("src/recentsBlocker/AndroidManifest.xml")
        sourceSets.getByName("release").manifest.srcFile("src/recentsBlocker/AndroidManifest.xml")
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    val composeBom = platform("androidx.compose:compose-bom:2026.12.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.core:core-ktx:1.19.1")
    // Installs the baseline profiles that Compose ships, also for APKs installed with adb
    // (otherwise only Play applies them): much less jank in the first runs of each animation.
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
}
