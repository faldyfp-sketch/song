plugins {
    id("com.android.application")
}

// Aplikasi tiruan TANPA kode, hanya untuk menguji deteksi dan alur hapus.
android {
    namespace = "id.pembersihhp.testapp"
    compileSdk = 37

    defaultConfig {
        applicationId = "id.pembersihhp.testapp"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
    }
}