plugins {
    id("com.android.application")
}

android {
    namespace = "com.hearme.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.voxsila.app"
        minSdk = 29
        targetSdk = 35
        versionCode = 2
        versionName = "1.0.1"
    }
}
dependencies {
    implementation("com.google.mlkit:translate:17.0.3")
    implementation(files("libs/sherpa-onnx.aar"))
}
