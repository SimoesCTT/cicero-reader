plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.simoesctt.cicero"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.simoesctt.cicero"
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") }
        minSdk = 26
        targetSdk = 34
        versionCode = 4
        versionName = "1.3.0"
    }
    buildTypes { release { isMinifyEnabled = false } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    signingConfigs {
        create("release") {
            val ks = System.getenv("KEYSTORE_PATH")
            if (ks != null) {
                storeFile = file(ks)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS") ?: "cicero"
                keyPassword = System.getenv("KEY_PASSWORD") ?: System.getenv("KEYSTORE_PASSWORD")
            }
        }
    }
    buildTypes { getByName("release") { if (System.getenv("KEYSTORE_PATH") != null) signingConfig = signingConfigs.getByName("release") } }
}
android { packaging { jniLibs { useLegacyPackaging = true } } }
dependencies {
    // Cicero voice engine runtime (sherpa-onnx, static-linked ONNX Runtime).
    // The AAR is fetched pinned + checksum-verified by CI (see workflow);
    // it is not committed to the repo.
    implementation(files("libs/sherpa-onnx-static-link-onnxruntime-1.13.4.aar"))
    // Unpacks the one-time voice pack download (.tar.bz2).
    implementation("org.apache.commons:commons-compress:1.26.1")
    testImplementation("junit:junit:4.13.2")
}
