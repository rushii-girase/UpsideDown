plugins {
    id("com.android.application")
}

android {
    namespace = "app.upsidedown.rotation"
    compileSdk = 36

    defaultConfig {
        applicationId = "app.upsidedown.rotation"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }
}

dependencies {
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    testImplementation("junit:junit:4.13.2")
}
