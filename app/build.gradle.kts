plugins {
    id("com.android.application")
}

android {
    namespace = "com.hearme.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.voxsila.app"
        minSdk = 29
        targetSdk = 36
        versionCode = 3
        versionName = "1.0.2-beta"
    }
}
dependencies {
    implementation("com.google.mlkit:translate:17.0.3")
    implementation(files("libs/sherpa-onnx.aar"))
}
