plugins {
    id("com.android.application") version "9.1.0"
}

android {
    namespace = "com.reelblocker.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.reelblocker.app"
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "0.1"
    }
    buildFeatures { buildConfig = true }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
