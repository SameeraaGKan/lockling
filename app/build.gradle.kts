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
        versionName = "1.0"
    }
    buildFeatures { buildConfig = true }

    // Set by release.ps1, so the password is never written to a file.
    val keyFile = System.getenv("REEL_KEY_FILE")
    if (keyFile != null) {
        val upload = signingConfigs.create("upload") {
            storeFile = file(keyFile)
            storePassword = System.getenv("REEL_KEY_PASSWORD")
            keyAlias = "upload"
            keyPassword = storePassword
        }
        buildTypes.getByName("release").signingConfig = upload
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
