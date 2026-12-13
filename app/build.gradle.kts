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
        // nomor versi naik otomatis tiap build di GitHub (dipakai untuk cek pembaruan)
        val nomorBuild = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionCode = nomorBuild
        versionName = "v$nomorBuild"
    }

    // Kunci tanda tangan tetap (dari Secrets GitHub) supaya aplikasi bisa di-update tanpa uninstall
    val berkasKunci = System.getenv("KS_FILE")
    if (berkasKunci != null && File(berkasKunci).exists()) {
        signingConfigs {
            create("rilis") {
                storeFile = File(berkasKunci)
                storePassword = System.getenv("KS_PASS")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASS")
            }
        }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("rilis") ?: signingConfigs.getByName("debug")
        }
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
    // Untuk membagikan file APK pembaruan ke pemasang Android
    implementation("androidx.core:core:1.12.0")
}
