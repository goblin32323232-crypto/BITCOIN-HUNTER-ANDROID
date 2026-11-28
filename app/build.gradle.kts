plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "pl.haron.bitcoinhunter"
    compileSdk = 35
    defaultConfig {
        applicationId = "pl.haron.bitcoinhunter"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "0.6.1"
    }
}