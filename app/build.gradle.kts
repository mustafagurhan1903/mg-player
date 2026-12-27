plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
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
        versionName = "1.0.$versionCode"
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
}
