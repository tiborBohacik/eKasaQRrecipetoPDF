plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.example.ekasapdf"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.ekasapdf"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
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
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // Skenovanie QR kódov (Google Play Services)
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")

    // Google OAuth 2.0 autorizácia pre Drive API
    implementation("com.google.android.gms:play-services-auth:21.2.0")

    // Sieťová komunikácia a JSON
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.google.code.gson:gson:2.11.0")

    // Generovanie QR obrázka do PDF
    implementation("com.google.zxing:core:3.5.3")
}
