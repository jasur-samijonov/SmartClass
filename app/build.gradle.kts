import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.gms.google-services")
}

// Read API keys from local.properties (never committed to source control)
val localProperties = Properties()
val localPropertiesFile = rootProject.file("local.properties")
if (localPropertiesFile.exists()) {
    localProperties.load(localPropertiesFile.inputStream())
}

android {
    namespace = "com.smartclass.ai"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.smartclass.ai"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }

        buildConfigField("String", "GEMINI_API_KEY", "\"${localProperties.getProperty("GEMINI_API_KEY", "")}\"")
        // Groq — primary AI for text-only calls (higher free-tier limits than Gemini)
        buildConfigField("String", "GROQ_API_KEY",   "\"${localProperties.getProperty("GROQ_API_KEY",   "")}\"")
        // Anthropic Claude — primary AI provider for text + vision (Gemini retained as audio + fallback)
        buildConfigField("String", "ANTHROPIC_API_KEY", "\"${localProperties.getProperty("ANTHROPIC_API_KEY", "")}\"")
        // Cloudflare Workers AI — Whisper transcription for audio pipeline
        buildConfigField("String", "CLOUDFLARE_ACCOUNT_ID", "\"${localProperties.getProperty("CLOUDFLARE_ACCOUNT_ID", "")}\"")
        buildConfigField("String", "CLOUDFLARE_API_TOKEN",  "\"${localProperties.getProperty("CLOUDFLARE_API_TOKEN",  "")}\"")
        // Azure Speech — pronunciation assessment for audio pipeline
        buildConfigField("String", "AZURE_SPEECH_KEY",    "\"${localProperties.getProperty("AZURE_SPEECH_KEY",    "")}\"")
        buildConfigField("String", "AZURE_SPEECH_REGION", "\"${localProperties.getProperty("AZURE_SPEECH_REGION", "eastus")}\"")
        // FCM server key for sending push notifications from the client (MVP only)
        // Get it from: Firebase Console → Project Settings → Cloud Messaging → Server key
        buildConfigField("String", "FCM_SERVER_KEY", "\"${localProperties.getProperty("FCM_SERVER_KEY", "")}\"")
        // JaaS (Jitsi as a Service) App ID for in-app video meetings.
        // Get it from: https://jaas.8x8.vc → API keys
        // Add to local.properties: JAAS_APP_ID=vpaas-magic-cookie-xxxx
        buildConfigField("String", "JAAS_APP_ID",    "\"${localProperties.getProperty("JAAS_APP_ID",    "")}\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("debug")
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
        compose = true
        buildConfig = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    lint {
        // False positive: fires on ComponentActivity.registerForActivityResult even though
        // activity-compose:1.10.1 already pulls in a Fragment version >= 1.3.0.
        disable += "InvalidFragmentVersionForActivityResult"
        // Don't let warnings block the release build.
        abortOnError = false
    }
}

dependencies {
    // Core
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.activity:activity-compose:1.10.1")

    // Chrome Custom Tabs — used for Jitsi Meet live lessons.
    // WebView blocks WebRTC camera; Custom Tabs run real Chrome with full WebRTC support.
    implementation("androidx.browser:browser:1.8.0")

    // Compose BOM
    implementation(platform("androidx.compose:compose-bom:2026.03.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    // Navigation
    implementation("androidx.navigation:navigation-compose:2.8.9")

    // ViewModel
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")

    // Firebase BOM (KTX extensions merged into base modules since BOM 34+)
    implementation(platform("com.google.firebase:firebase-bom:33.12.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    implementation("com.google.firebase:firebase-messaging")
    implementation("com.google.firebase:firebase-storage")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.9.0")

    // Coil for images
    implementation("io.coil-kt:coil-compose:2.7.0")

    // DataStore
    implementation("androidx.datastore:datastore-preferences:1.1.4")

    // Retrofit (for AI API calls)
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")

    // Jitsi Meet: using browser-based join via Intent (no native SDK needed)
    // implementation("org.jitsi.react:jitsi-meet-sdk:10.1.2")

    // Testing
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation(platform("androidx.compose:compose-bom:2026.03.00"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
