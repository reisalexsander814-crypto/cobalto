plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "io.github.reisalexsander814_crypto.cobalto"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.reisalexsander814_crypto.cobalto"
        minSdk = 30
        targetSdk = 36
        versionCode = 2
        versionName = "0.2.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        // Chave fixa e somente para testes: permite atualizar o APK sem desinstalar.
        // Nunca usar para publicar o aplicativo.
        getByName("debug") {
            storeFile = file("testes.keystore")
            storePassword = "android"
            keyAlias = "testes"
            keyPassword = "android"
        }
    }

    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    lint { abortOnError = true }
}

kotlin { jvmToolchain(17) }

dependencies {
    implementation(project(":nucleo"))
    implementation(project(":janelas"))
    implementation(project(":arquivos"))
    implementation(project(":monitor"))
    implementation(project(":terminal"))

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.core.ktx)

    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.test.runner)
    androidTestImplementation(libs.test.junit)
    debugImplementation(libs.compose.ui.test.manifest)
}
