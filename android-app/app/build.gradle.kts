plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.geminifixer.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.geminifixer.app"
        minSdk = 24
        targetSdk = 35
        versionCode = 12
        versionName = "1.6.5"
    }

    signingConfigs {
        create("release") {
            val ks = file("gemini-fixer-signing.jks")
            if (ks.exists()) {
                storeFile = ks
                storePassword = "geminifixer-signing-pass"
                keyAlias = "geminifixer"
                keyPassword = "geminifixer-signing-pass"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            val ks = file("gemini-fixer-signing.jks")
            signingConfig = if (ks.exists()) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
        debug {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("androidx.webkit:webkit:1.12.1")
    implementation("androidx.biometric:biometric:1.1.0")
}
