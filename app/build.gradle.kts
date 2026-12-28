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
        // Opt-in ARM handset test APK; ordinary builds retain all supported ABIs.
        if (project.findProperty("voxsilaArmOnly") == "true") {
            ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
        }
    }
}
dependencies {
    implementation("com.android.billingclient:billing:8.3.0")
    implementation("com.google.mlkit:translate:17.0.3")
    implementation("org.apache.commons:commons-compress:1.27.1")
    implementation(files("libs/sherpa-onnx.aar"))
}

// This lab branch is debug-only; do not generate commercial release artifacts.
androidComponents {
    beforeVariants(selector().withBuildType("release")) { it.enable = false }
}
