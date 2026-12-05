plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.spike.punkpet"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.spike.punkpet"
        minSdk = 26
        targetSdk = 35
        versionCode = 5
        versionName = "3.2.0"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
