plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

android {
    namespace = "app.videodownloader"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.videodownloader"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
        // Fill in real values before release (see README.md). Empty Sentry DSN = crash reporting off.
        buildConfigField("String", "SENTRY_DSN", "\"\"")
        // Adivery demo App ID (official test credentials). Replace with your own panel App ID.
        buildConfigField("String", "ADIVERY_APP_ID", "\"738c5e66-2e4f-4ff0-8118-ef6c8235a5e9\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        buildConfig = true
        compose = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.appcompat)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation.pager)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)

    // DI — Koin (no annotation processing)
    implementation(libs.koin.android)
    implementation(libs.koin.androidx.compose)

    // Networking — Retrofit + OkHttp + kotlinx-serialization
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.kotlinx.serialization)
    implementation(libs.okhttp)
    debugImplementation(libs.okhttp.logging.interceptor)
    implementation(libs.kotlinx.serialization.json)

    // Images
    implementation(libs.coil.compose)

    // Storage — Room (history) + DataStore (settings)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.datastore.preferences)

    // Background downloads
    implementation(libs.workmanager.ktx)

    // Crash reporting (placeholder DSN = off)
    implementation(libs.sentry.android)

    // IAP — one-time "remove_ads" product (placeholder, degrades gracefully)
    implementation(libs.billing.ktx)

    // Ads — Adivery (NOT AdMob). Demo placement IDs in AdConfig; replace with panel IDs.
    implementation(libs.adivery.sdk)
    // Pinned EXACTLY 18.0.1: 18.1.0+ crashes on Android 7 (NoClassDefFoundError).
    implementation(libs.play.services.ads.identifier)
}
