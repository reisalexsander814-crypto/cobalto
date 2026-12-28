plugins { alias(libs.plugins.android.library) }

android {
    namespace = "com.termux.emulator"
    compileSdk = 36
    defaultConfig {
        minSdk = 30
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") }
        externalNativeBuild { ndkBuild { cFlags("-std=c11", "-Wall", "-Wextra", "-Os") } }
    }
    externalNativeBuild { ndkBuild { path = file("src/main/jni/Android.mk") } }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    testOptions { unitTests.isReturnDefaultValues = true }
}

dependencies {
    implementation(libs.annotation)
    testImplementation(libs.junit)
}
