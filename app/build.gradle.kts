plugins {
    id("com.android.application")
}

android {
    namespace = "com.hearme.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.voxsila.cinema"
        minSdk = 29
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0-alpha"
    }
}
dependencies {
    implementation("com.google.mlkit:translate:17.0.3")
    implementation(files("libs/sherpa-onnx.aar"))
}
