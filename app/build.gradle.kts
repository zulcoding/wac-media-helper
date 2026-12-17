plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "id.rizeva.wacmedia"
    compileSdk = 34
    defaultConfig {
        applicationId = "id.rizeva.wacmedia"
        minSdk = 24
        targetSdk = 34
        versionCode = 3
        versionName = "0.1.2-debug"
    }
    signingConfigs { getByName("debug") { enableV1Signing = true; enableV2Signing = true; enableV3Signing = true } }
    buildTypes { release { isMinifyEnabled = false } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
}
