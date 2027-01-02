plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "com.itsdanyiraa.chesslab"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.itsdanyiraa.chesslab"
        minSdk = 26
        targetSdk = 35
        versionCode = 54
        versionName = "4.0.10"
    }
    signingConfigs { getByName("debug") { storeFile = file("debug.keystore") } }
    defaultConfig { ndk { abiFilters += "arm64-v8a" } }
    packaging { jniLibs { useLegacyPackaging = true; keepDebugSymbols += "**/libstockfish.so" } }
    buildTypes { getByName("debug") { isDebuggable = false } }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("com.github.bhlangonijr:chesslib:1.3.4")
    testImplementation("junit:junit:4.13.2")
}
