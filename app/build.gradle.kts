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
        // xosCodigo só existe para o teste que troca uma versão por outra: ver .github/testar.sh.
        versionCode = (findProperty("xosCodigo") as String?)?.toInt() ?: 14
        versionName = "0.9.3"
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
        // A chave de lançamento nunca fica no repositório: vem de variáveis protegidas.
        System.getenv("XOS_CHAVE_ARQUIVO")?.takeIf { it.isNotBlank() }?.let { arquivo ->
            create("lancamento") {
                storeFile = file(arquivo)
                storePassword = System.getenv("XOS_CHAVE_SENHA")
                keyAlias = System.getenv("XOS_CHAVE_APELIDO")
                keyPassword = System.getenv("XOS_CHAVE_SENHA")
            }
        }
    }

    buildTypes {
        release {
            // Versão entregue: menor, mais rápida e com menos memória que a de depuração.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "regras-r8.pro")
            val propria = signingConfigs.findByName("lancamento")
            signingConfig = propria ?: signingConfigs.getByName("debug")
            resValue("string", "assinatura", if (propria != null) "De lançamento" else "De testes")
        }
        debug { resValue("string", "assinatura", "De testes") }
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
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel)

    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.test.runner)
    androidTestImplementation(libs.test.junit)
    debugImplementation(libs.compose.ui.test.manifest)
}
