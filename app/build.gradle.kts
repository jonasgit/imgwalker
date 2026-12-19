plugins {
    id("com.android.application")
}

android {
    namespace = "com.mozoft.imgwalker"
    compileSdk = 37
    // The app is pure Java, so skip the Kotlin compiler.
    enableKotlin = false

    defaultConfig {
        applicationId = "com.mozoft.imgwalker"
        minSdk = 24
        targetSdk = 37
        versionCode = 5
        versionName = "1.12"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        // Let code that calls android.util.Log run in local unit tests.
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation("androidx.appcompat:appcompat:1.8.0")
    implementation("androidx.preference:preference:1.2.1")
    testImplementation("junit:junit:4.13.2")
}
