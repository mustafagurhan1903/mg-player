plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "tr.mg.ekran"
    compileSdk = 34

    defaultConfig {
        applicationId = "tr.mg.ekran"
        minSdk = 23
        targetSdk = 34
        // Her GitHub derlemesinde artar, böylece yeni APK eskisinin üstüne kurulur
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "1.1.$versionCode"
    }

    // Kişisel kullanım imzası: sabit olduğu için güncellemede kayıtlar silinmez
    signingConfigs {
        getByName("debug") {
            storeFile = rootProject.file("imza/kisisel.jks")
            storePassword = "mgekran"
            keyAlias = "mgekran"
            keyPassword = "mgekran"
        }
    }

    buildTypes {
        release {
            // Hata ayıklama kapalı olduğu için arayüz akıcı çalışır; imza aynı kaldığından eskisinin üstüne kurulur
            signingConfig = signingConfigs.getByName("debug")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
    buildFeatures { compose = true; buildConfig = true }
    lint { checkReleaseBuilds = false }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    val media3 = "1.4.1"
    implementation("androidx.media3:media3-exoplayer:$media3")
    implementation("androidx.media3:media3-exoplayer-hls:$media3")
    implementation("androidx.media3:media3-ui:$media3")
    implementation(platform("androidx.compose:compose-bom:2024.09.03"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("io.coil-kt:coil-compose:2.7.0")
}
