plugins {
    id("com.android.application")
}

android {
    namespace = "com.geblacks.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.geblacks.app"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    // Menyamakan versi Kotlin bawaan library supaya tidak bentrok
    implementation(platform("org.jetbrains.kotlin:kotlin-bom:1.9.24"))
    // Pemutar video CCTV (m3u8 / HLS)
    implementation("androidx.media3:media3-exoplayer:1.3.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.3.1")
    implementation("androidx.media3:media3-ui:1.3.1")
    // Tampilan menu (halaman web di dalam aplikasi)
    implementation("androidx.webkit:webkit:1.11.0")
}