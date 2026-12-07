plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Each GitHub build gets a higher number, so a new download installs over the old one.
val buildNumber = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1

android {
    namespace = "io.github.domer2103bit.nope"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.domer2103bit.nope"
        minSdk = 26
        targetSdk = 35
        versionCode = buildNumber
        versionName = "0.1.$buildNumber"
    }

    signingConfigs {
        // Test-only key so every test build can update the previous one on your phone.
        // A separate, private key will be used for the Google Play version.
        create("test") {
            storeFile = file("nope-test.keystore")
            storePassword = "nopetest"
            keyAlias = "nope"
            keyPassword = "nopetest"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("test")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}
