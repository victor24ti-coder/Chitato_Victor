plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.example.vtr_chitato"
    compileSdk {
        version = release(37) {
        }
    }


    defaultConfig {
        applicationId = "com.example.vtr_chitato"
        minSdk = 27
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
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
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        viewBinding = true
    }
}

dependencies {
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.material)
    // Fitur Baru 1: Biometric Authentication (AndroidX Biometric)
    implementation(libs.androidx.biometric)
    // Fitur Baru 2: MPAndroidChart (Grafik statistik interaktif)
    implementation(libs.mpandroidchart)
    // State Management: ViewModel + LiveData (data tetap aman saat rotasi layar)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.livedata.ktx)
    implementation(libs.androidx.fragment.ktx)
    // Pertemuan 14: membuat QR Code sertifikat (ZXing)
    implementation(libs.zxing.core)
    // Pertemuan 14: scan QR Code real-time (CameraX + ML Kit, offline)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.mlkit.barcode.scanning)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}