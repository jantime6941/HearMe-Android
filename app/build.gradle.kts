plugins {
    id("com.android.application")
}

android {
    namespace = "com.hearme.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.hearme.app"
        minSdk = 29
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }
}
dependencies {
    implementation("com.google.mlkit:translate:17.0.3")
    implementation(files("libs/sherpa-onnx.aar"))
}
